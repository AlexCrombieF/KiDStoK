package com.kidstok.data

import android.content.Context
import android.util.Log
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate

/**
 * Persists per-day, per-subject counters to a small JSON file so progress
 * survives process death (upgrading the in-memory SessionLog from v0.1).
 *
 * Deliberately file-based rather than Room for the MVP: the data is tiny
 * (one record per day), and this keeps the build dependency-free. The
 * SessionLog facade is the only caller, so swapping in Room later is contained.
 */
class ProgressStore(context: Context) {

    @Serializable
    data class SubjectCounters(var shown: Int = 0, var correct: Int = 0, var incorrect: Int = 0)

    @Serializable
    data class DayRecord(val subjects: MutableMap<String, SubjectCounters> = mutableMapOf())

    @Serializable
    private data class ProgressFile(val days: MutableMap<String, DayRecord> = mutableMapOf())

    private val file = File(context.filesDir, "progress.json")
    private val json = Json { ignoreUnknownKeys = true }

    private val data: ProgressFile = runCatching {
        if (file.exists()) json.decodeFromString<ProgressFile>(file.readText()) else ProgressFile()
    }.getOrElse {
        Log.w(TAG, "progress file unreadable; starting fresh", it)
        ProgressFile()
    }

    @Synchronized
    fun recordShown(subject: String) {
        counters(subject).shown++
        save()
    }

    @Synchronized
    fun recordResult(subject: String, correct: Boolean) {
        val c = counters(subject)
        if (correct) c.correct++ else c.incorrect++
        save()
    }

    @Synchronized
    fun day(date: String): DayRecord? = data.days[date]

    /** Most recent [n] recorded days, newest first, as (date, record). */
    @Synchronized
    fun recentDays(n: Int): List<Pair<String, DayRecord>> =
        data.days.entries.sortedByDescending { it.key }.take(n).map { it.key to it.value }

    private fun counters(subject: String): SubjectCounters {
        val today = LocalDate.now().toString()
        val day = data.days.getOrPut(today) { DayRecord() }
        return day.subjects.getOrPut(subject) { SubjectCounters() }
    }

    private fun save() {
        // Keep the file bounded: retain the most recent 60 days.
        if (data.days.size > 60) {
            data.days.keys.sortedDescending().drop(60).forEach { data.days.remove(it) }
        }
        runCatching { file.writeText(json.encodeToString(data)) }
            .onFailure { Log.w(TAG, "failed to persist progress", it) }
    }

    companion object {
        private const val TAG = "KiDStoK/Progress"
    }
}
