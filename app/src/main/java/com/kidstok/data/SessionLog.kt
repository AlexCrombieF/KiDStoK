package com.kidstok.data

import android.util.Log
import java.util.concurrent.atomic.AtomicInteger

/**
 * Records tasks shown / correct / incorrect (brief §4 SessionLog).
 *
 * MVP stub: in-memory counters + Logcat. The intended evolution is Room-backed
 * rows (task id, app, timestamp, result) feeding a parent dashboard (brief §7/§9).
 * Kept as a process-wide singleton so the AccessibilityService and the UI can
 * read the same today-counters without a DB yet.
 */
object SessionLog {
    private const val TAG = "KiDStoK/Session"

    val shown = AtomicInteger(0)
    val correct = AtomicInteger(0)
    val incorrect = AtomicInteger(0)

    fun onTaskShown(taskId: String, pkg: String) {
        shown.incrementAndGet()
        Log.i(TAG, "shown task=$taskId app=$pkg")
    }

    fun onResult(taskId: String, isCorrect: Boolean) {
        if (isCorrect) correct.incrementAndGet() else incorrect.incrementAndGet()
        Log.i(TAG, "result task=$taskId correct=$isCorrect")
    }

    val accuracy: Int
        get() {
            val answered = correct.get() + incorrect.get()
            return if (answered == 0) 0 else (correct.get() * 100) / answered
        }
}
