package com.kidstok.service

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.kidstok.core.content.ContentRepository
import com.kidstok.core.engine.AttemptController
import com.kidstok.core.engine.TaskEngine
import com.kidstok.core.model.ParentSettings
import com.kidstok.core.model.Task
import com.kidstok.data.PackStore
import com.kidstok.data.SessionLog
import com.kidstok.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Core mechanism (brief §2/§4 SwipeMonitorService).
 *
 * Responsibilities:
 *  - Track the foreground package (TYPE_WINDOW_STATE_CHANGED).
 *  - Count vertical swipes in supported apps (TYPE_VIEW_SCROLLED) — UNRELIABLE,
 *    see notes below — and fire a task every N swipes.
 *  - Drive the overlay + attempt flow.
 *
 * RELIABILITY NOTES (important):
 *  - TYPE_VIEW_SCROLLED fires many times per fling, so we debounce to ~1 count
 *    per gesture. It can also fire for horizontal scrolls; on API 28+ we use
 *    scrollDeltaY to keep only vertical movement.
 *  - TikTok's video feed sometimes emits NO scroll events at all (custom view).
 *    Hence the time-based fallback: if the child sits in a supported app long
 *    enough without us counting enough swipes, we fire a task anyway.
 */
class SwipeMonitorService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var settingsRepo: SettingsRepository
    private lateinit var overlay: OverlayManager
    private lateinit var packStore: PackStore
    private lateinit var contentRepo: ContentRepository
    private var engine: TaskEngine? = null
    private var contentStamp = Long.MIN_VALUE

    @Volatile private var settings: ParentSettings = ParentSettings()

    private var currentPackage: String? = null
    private var swipeCount = 0
    private var lastSwipeTime = 0L
    private var lastTaskTime = 0L
    private var enteredSupportedAt = 0L

    // Active task state while the overlay is up.
    private var currentTask: Task? = null
    private var attempts: AttemptController? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        SessionLog.init(applicationContext)
        settingsRepo = SettingsRepository(applicationContext)
        // Must be the service's own context: TYPE_ACCESSIBILITY_OVERLAY windows
        // are tied to the accessibility service's window token; using
        // applicationContext throws BadTokenException on addView.
        overlay = OverlayManager(this)
        packStore = PackStore(applicationContext)
        contentRepo = ContentRepository(applicationContext, packStore)

        reloadContentIfChanged()
        Log.i(TAG, "connected")

        // Keep settings hot.
        scope.launch {
            settingsRepo.settings.collectLatest { settings = it }
        }

        lastTaskTime = SystemClock.elapsedRealtime()
        handler.postDelayed(fallbackCheck, FALLBACK_POLL_MS)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> onWindowChanged(event)
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> onScrolled(event)
        }
    }

    private fun onWindowChanged(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        // Ignore our own overlay/app windows.
        if (pkg == packageName) return

        if (pkg != currentPackage) {
            currentPackage = pkg
            val supported = pkg in settings.supportedApps
            if (supported) {
                enteredSupportedAt = SystemClock.elapsedRealtime()
                Log.d(TAG, "entered supported app: $pkg")
            } else {
                // Left the supported app — clear any pending overlay/state.
                if (overlay.isShowing) dismissOverlay()
                resetCounters()
            }
        }
    }

    private fun onScrolled(event: AccessibilityEvent) {
        val pkg = currentPackage ?: return
        if (pkg !in settings.supportedApps) return
        if (overlay.isShowing) return

        if (!isVertical(event)) return

        val now = SystemClock.elapsedRealtime()
        if (now - lastSwipeTime < SWIPE_DEBOUNCE_MS) return  // collapse one fling -> one swipe
        lastSwipeTime = now

        swipeCount++
        Log.d(TAG, "swipe $swipeCount / ${settings.swipesPerTask} in $pkg")
        if (swipeCount >= settings.swipesPerTask) triggerTask()
    }

    /** On API 28+ use scroll deltas to keep vertical-only; older APIs accept all. */
    private fun isVertical(event: AccessibilityEvent): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return true
        val dy = event.scrollDeltaY
        val dx = event.scrollDeltaX
        // -1 means "unknown" on some sources; treat unknown as vertical (lenient).
        if (dy == -1 && dx == -1) return true
        return kotlin.math.abs(dy) >= kotlin.math.abs(dx) && dy != 0
    }

    // Time-based fallback when scroll events are sparse/absent (see class notes).
    private val fallbackCheck = object : Runnable {
        override fun run() {
            val pkg = currentPackage
            val now = SystemClock.elapsedRealtime()
            if (pkg != null && pkg in settings.supportedApps && !overlay.isShowing &&
                now - lastTaskTime >= FALLBACK_IDLE_MS && now - enteredSupportedAt >= FALLBACK_IDLE_MS
            ) {
                Log.d(TAG, "fallback trigger (sparse scroll events)")
                triggerTask()
            }
            handler.postDelayed(this, FALLBACK_POLL_MS)
        }
    }

    /**
     * Teacher packs can be added/edited while we're running (PackStore files);
     * re-read content only when the store's stamp changes.
     */
    private fun reloadContentIfChanged() {
        val stamp = packStore.stamp()
        if (stamp == contentStamp && engine != null) return
        contentStamp = stamp
        val packs = contentRepo.loadAllPacks()
        engine?.updatePacks(packs) ?: run { engine = TaskEngine(packs) }
        Log.i(TAG, "content loaded: ${packs.sumOf { it.tasks.size }} tasks in ${packs.size} pack(s)")
    }

    private fun triggerTask() {
        reloadContentIfChanged()
        val eng = engine ?: return
        val task = eng.nextTask(settings) ?: run {
            Log.w(TAG, "no eligible task for current settings; skipping")
            resetCounters()
            return
        }
        currentTask = task
        attempts = AttemptController(task, settings.attemptsPerTask, settings.onFailure)
        SessionLog.onTaskShown(task.id, task.subject, currentPackage ?: "?")

        overlay.show(
            state = answeringState(task, settings.attemptsPerTask, null),
            onAnswer = ::onAnswer,
            onContinue = ::onContinuePressed
        )
    }

    private fun onAnswer(input: String) {
        val task = currentTask ?: return
        val ctrl = attempts ?: return
        when (val outcome = ctrl.submit(input, settings.cooldownSeconds)) {
            is AttemptController.Outcome.Correct -> {
                SessionLog.onResult(task.id, task.subject, true)
                engine?.recordResult(task.subject, true)
                overlay.update(
                    OverlayUiState(
                        prompt = task.prompt, type = task.type, choices = task.choices,
                        attemptsRemaining = 0, phase = OverlayUiState.Phase.CORRECT,
                        feedback = task.explanation
                    )
                )
                handler.postDelayed(correctDismiss, CORRECT_FLASH_MS)
            }
            is AttemptController.Outcome.Retry -> {
                overlay.update(answeringState(task, outcome.attemptsRemaining, feedback = "Not quite — try again."))
            }
            is AttemptController.Outcome.Reveal -> {
                SessionLog.onResult(task.id, task.subject, false)
                engine?.recordResult(task.subject, false)
                overlay.update(
                    OverlayUiState(
                        prompt = task.prompt,
                        type = task.type,
                        choices = task.choices,
                        attemptsRemaining = 0,
                        phase = OverlayUiState.Phase.REVEALED,
                        revealAnswer = outcome.answer,
                        feedback = outcome.explanation
                    )
                )
            }
            is AttemptController.Outcome.Lock -> {
                SessionLog.onResult(task.id, task.subject, false)
                engine?.recordResult(task.subject, false)
                startLockCountdown(outcome.seconds)
            }
            is AttemptController.Outcome.Easier -> {
                SessionLog.onResult(task.id, task.subject, false)
                engine?.recordResult(task.subject, false)
                val easier = engine?.easierThan(task, settings)
                if (easier != null) {
                    currentTask = easier
                    attempts = AttemptController(easier, settings.attemptsPerTask, settings.onFailure)
                    SessionLog.onTaskShown(easier.id, easier.subject, currentPackage ?: "?")
                    overlay.update(answeringState(easier, settings.attemptsPerTask, feedback = "Let's try an easier one."))
                } else {
                    // No easier task available — reveal as a safe default.
                    overlay.update(
                        OverlayUiState(
                            prompt = task.prompt, type = task.type, choices = task.choices,
                            attemptsRemaining = 0, phase = OverlayUiState.Phase.REVEALED,
                            revealAnswer = task.answer, feedback = task.explanation
                        )
                    )
                }
            }
        }
    }

    private fun onContinuePressed() {
        dismissOverlay()
        resetCounters()
    }

    private val correctDismiss = Runnable {
        dismissOverlay()
        resetCounters()
    }

    private var lockSecondsLeft = 0
    private val lockTick = object : Runnable {
        override fun run() {
            lockSecondsLeft--
            val task = currentTask
            if (lockSecondsLeft <= 0 || task == null) {
                dismissOverlay()
                resetCounters()
                return
            }
            overlay.update(
                OverlayUiState(
                    prompt = task.prompt, type = task.type, choices = task.choices,
                    attemptsRemaining = 0, phase = OverlayUiState.Phase.LOCKED,
                    lockSecondsLeft = lockSecondsLeft
                )
            )
            handler.postDelayed(this, 1000)
        }
    }

    private fun startLockCountdown(seconds: Int) {
        val task = currentTask ?: return
        lockSecondsLeft = seconds
        overlay.update(
            OverlayUiState(
                prompt = task.prompt, type = task.type, choices = task.choices,
                attemptsRemaining = 0, phase = OverlayUiState.Phase.LOCKED,
                lockSecondsLeft = lockSecondsLeft
            )
        )
        handler.postDelayed(lockTick, 1000)
    }

    private fun answeringState(task: Task, attemptsRemaining: Int, feedback: String?) =
        OverlayUiState(
            prompt = task.prompt,
            type = task.type,
            choices = task.choices,
            attemptsRemaining = attemptsRemaining,
            phase = OverlayUiState.Phase.ANSWERING,
            feedback = feedback
        )

    private fun dismissOverlay() {
        handler.removeCallbacks(lockTick)
        handler.removeCallbacks(correctDismiss)
        overlay.dismiss()
        currentTask = null
        attempts = null
    }

    private fun resetCounters() {
        swipeCount = 0
        lastTaskTime = SystemClock.elapsedRealtime()
        enteredSupportedAt = SystemClock.elapsedRealtime()
    }

    override fun onInterrupt() { /* required override; nothing to clean up per-interrupt */ }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        handler.removeCallbacksAndMessages(null)
        if (::overlay.isInitialized && overlay.isShowing) overlay.dismiss()
        scope.cancel()
        return super.onUnbind(intent)
    }

    companion object {
        private const val TAG = "KiDStoK/Service"

        /** Collapse the many scroll events of one fling into a single swipe. */
        private const val SWIPE_DEBOUNCE_MS = 250L

        /** How long the "Correct!" celebration stays up before auto-dismissing. */
        private const val CORRECT_FLASH_MS = 1400L

        /** How often the fallback timer checks. */
        private const val FALLBACK_POLL_MS = 5_000L

        /**
         * If we've been in a supported app this long since the last task without
         * reaching the swipe count, fire a task anyway. Generous so it only kicks
         * in when scroll events are genuinely not firing.
         */
        private const val FALLBACK_IDLE_MS = 90_000L
    }
}
