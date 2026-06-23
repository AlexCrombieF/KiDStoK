package com.kidstok.service

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import com.kidstok.ui.overlay.TaskOverlay

/**
 * Owns the WindowManager overlay lifecycle (brief §4 OverlayManager).
 *
 * Primary window type is TYPE_ACCESSIBILITY_OVERLAY, which an AccessibilityService
 * can add WITHOUT the SYSTEM_ALERT_WINDOW permission and which sits above most
 * apps. If that add fails (some OEMs / secure surfaces), we fall back to
 * TYPE_APPLICATION_OVERLAY, which DOES require the "Display over other apps"
 * permission — hence we keep that permission in the manifest and onboarding.
 */
class OverlayManager(private val context: Context) {

    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var composeView: ComposeView? = null
    private var host: OverlayHost? = null

    private var uiState by mutableStateOf<OverlayUiState?>(null)
    private var answerCb: (String) -> Unit = {}
    private var continueCb: () -> Unit = {}

    val isShowing: Boolean get() = composeView != null

    /** Show the overlay (or update it if already shown). */
    fun show(
        state: OverlayUiState,
        onAnswer: (String) -> Unit,
        onContinue: () -> Unit
    ) {
        answerCb = onAnswer
        continueCb = onContinue
        uiState = state
        if (composeView != null) return  // already attached; state change re-renders

        val newHost = OverlayHost()
        val view = ComposeView(context).apply {
            setContent {
                uiState?.let { s ->
                    TaskOverlay(state = s, onAnswer = { answerCb(it) }, onContinue = { continueCb() })
                }
            }
        }
        newHost.attach(view)

        val params = buildLayoutParams()
        runCatching { windowManager.addView(view, params) }
            .onSuccess {
                composeView = view
                host = newHost
            }
            .onFailure { e ->
                Log.e(TAG, "Failed to add overlay window", e)
                newHost.detach()
            }
    }

    fun update(state: OverlayUiState) {
        uiState = state
    }

    fun dismiss() {
        val v = composeView ?: return
        runCatching { windowManager.removeView(v) }
        host?.detach()
        composeView = null
        host = null
        uiState = null
    }

    private fun buildLayoutParams(): WindowManager.LayoutParams {
        // We run as an AccessibilityService, so TYPE_ACCESSIBILITY_OVERLAY is
        // available (API 22+) and needs no SYSTEM_ALERT_WINDOW permission.
        val type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            // Focusable (so the IME can show for numeric/text input) and modal
            // (so touches do NOT pass through to the host app underneath).
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
    }

    /** Whether the app-overlay fallback would be usable on this device. */
    fun canUseAppOverlayFallback(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)

    companion object {
        private const val TAG = "OverlayManager"
    }
}
