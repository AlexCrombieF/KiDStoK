package com.kidstok.data

import android.content.Context
import android.util.Log
import com.kidstok.core.model.Subject
import java.time.LocalDate

/**
 * Records tasks shown / correct / incorrect (brief §4 SessionLog), now
 * persisted per-day/per-subject via ProgressStore so the parent progress view
 * survives restarts. Call [init] once (done in KidStokApp and defensively in
 * the service); before init the log methods are safe no-ops.
 */
object SessionLog {
    private const val TAG = "KiDStoK/Session"

    @Volatile
    private var store: ProgressStore? = null

    fun init(context: Context) {
        if (store == null) store = ProgressStore(context.applicationContext)
    }

    fun onTaskShown(taskId: String, subject: Subject, pkg: String) {
        Log.i(TAG, "shown task=$taskId subject=$subject app=$pkg")
        store?.recordShown(subject.name)
    }

    fun onResult(taskId: String, subject: Subject, correct: Boolean) {
        Log.i(TAG, "result task=$taskId subject=$subject correct=$correct")
        store?.recordResult(subject.name, correct)
    }

    // --- Read side, for the progress view ---

    data class Snapshot(val shown: Int, val correct: Int, val incorrect: Int) {
        val accuracy: Int
            get() {
                val answered = correct + incorrect
                return if (answered == 0) 0 else (correct * 100) / answered
            }
    }

    fun today(): Snapshot = aggregate(store?.day(LocalDate.now().toString()))

    fun todayBySubject(): Map<String, Snapshot> =
        store?.day(LocalDate.now().toString())?.subjects
            ?.mapValues { (_, c) -> Snapshot(c.shown, c.correct, c.incorrect) }
            ?: emptyMap()

    /** (date, totals) for the most recent [n] recorded days, newest first. */
    fun recentDays(n: Int = 7): List<Pair<String, Snapshot>> =
        store?.recentDays(n)?.map { (date, record) -> date to aggregate(record) } ?: emptyList()

    private fun aggregate(day: ProgressStore.DayRecord?): Snapshot {
        var shown = 0; var correct = 0; var incorrect = 0
        day?.subjects?.values?.forEach { shown += it.shown; correct += it.correct; incorrect += it.incorrect }
        return Snapshot(shown, correct, incorrect)
    }
}
