package com.kidstok.core.engine

import com.kidstok.core.model.ContentPack
import com.kidstok.core.model.ParentSettings
import com.kidstok.core.model.Subject
import com.kidstok.core.model.Task
import kotlin.math.abs

/**
 * Selects the next task from the active content packs, filtered by the parent's
 * rules (active subjects + age band) and avoiding recent repeats (brief §4).
 *
 * Adaptive difficulty (brief §9): per subject, a rolling window of recent
 * results moves a target difficulty up (accuracy ≥ 80%) or down (≤ 40%);
 * selection then prefers tasks closest to the target. Disabled via
 * ParentSettings.adaptiveDifficulty.
 *
 * Pure logic, no Android imports — unit-testable and reusable by a future web build.
 */
class TaskEngine(
    private var packs: List<ContentPack>,
    private val historySize: Int = 10
) {
    // IDs of the most recently shown tasks, newest last.
    private val recent = ArrayDeque<String>()

    // Adaptive difficulty state, per subject.
    private val resultWindow = mutableMapOf<Subject, ArrayDeque<Boolean>>()
    private val targetDifficulty = mutableMapOf<Subject, Int>()

    /** Swap in new content (e.g. a teacher pack was added) without losing history. */
    fun updatePacks(newPacks: List<ContentPack>) {
        packs = newPacks
    }

    /** All tasks that satisfy the current settings (subject + age band overlap). */
    private fun eligible(settings: ParentSettings): List<Task> =
        packs.asSequence()
            .flatMap { it.tasks.asSequence() }
            .filter { it.subject in settings.activeSubjects }
            .filter { it.ageBandMin <= settings.ageBandMax && it.ageBandMax >= settings.ageBandMin }
            .toList()

    /**
     * @return the next task, or null if no content matches the settings.
     * Prefers tasks not in recent history; falls back to the full eligible set
     * if everything has been seen recently. With adaptive difficulty on, picks
     * among the candidates closest to the subject's target difficulty.
     */
    fun nextTask(settings: ParentSettings): Task? {
        val pool = eligible(settings)
        if (pool.isEmpty()) return null

        val candidates = pool.filter { it.id !in recent }.ifEmpty { pool }
        val chosen = if (settings.adaptiveDifficulty) {
            val minDist = candidates.minOf { distanceToTarget(it) }
            candidates.filter { distanceToTarget(it) == minDist }.random()
        } else {
            candidates.random()
        }

        recent.addLast(chosen.id)
        while (recent.size > historySize) recent.removeFirst()
        return chosen
    }

    /**
     * Record the final outcome of a task (correct first-or-retry vs. failed
     * after exhausting attempts). Adjusts the subject's target difficulty when
     * the rolling window shows sustained success/struggle, then restarts the
     * window so one adjustment doesn't immediately cause another.
     */
    fun recordResult(subject: Subject, correct: Boolean) {
        val window = resultWindow.getOrPut(subject) { ArrayDeque() }
        window.addLast(correct)
        while (window.size > WINDOW_SIZE) window.removeFirst()
        if (window.size < MIN_SAMPLE) return

        val accuracy = window.count { it }.toDouble() / window.size
        val current = targetFor(subject)
        when {
            accuracy >= RAISE_AT -> {
                targetDifficulty[subject] = (current + 1).coerceAtMost(5)
                window.clear()
            }
            accuracy <= LOWER_AT -> {
                targetDifficulty[subject] = (current - 1).coerceAtLeast(1)
                window.clear()
            }
        }
    }

    fun targetFor(subject: Subject): Int =
        targetDifficulty.getOrDefault(subject, DEFAULT_TARGET)

    private fun distanceToTarget(task: Task): Int =
        abs(task.difficulty - targetFor(task.subject))

    /** Returns an easier task than [task] for the EASIER_TASK failure policy, if any. */
    fun easierThan(task: Task, settings: ParentSettings): Task? =
        eligible(settings)
            .filter { it.subject == task.subject && it.difficulty < task.difficulty }
            .minByOrNull { task.difficulty - it.difficulty }

    val hasContent: Boolean get() = packs.any { it.tasks.isNotEmpty() }

    companion object {
        private const val WINDOW_SIZE = 10
        private const val MIN_SAMPLE = 4
        private const val RAISE_AT = 0.8
        private const val LOWER_AT = 0.4
        private const val DEFAULT_TARGET = 2
    }
}
