package com.kidstok.core.engine

import com.kidstok.core.model.ContentPack
import com.kidstok.core.model.ParentSettings
import com.kidstok.core.model.Subject
import com.kidstok.core.model.Task

/**
 * Selects the next task from the active content packs, filtered by the parent's
 * rules (active subjects + age band) and avoiding recent repeats (brief §4).
 *
 * Pure logic, no Android imports — unit-testable and reusable by a future web build.
 */
class TaskEngine(
    private val packs: List<ContentPack>,
    private val historySize: Int = 10
) {
    // IDs of the most recently shown tasks, newest last.
    private val recent = ArrayDeque<String>()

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
     * if everything has been seen recently.
     */
    fun nextTask(settings: ParentSettings): Task? {
        val pool = eligible(settings)
        if (pool.isEmpty()) return null

        val fresh = pool.filter { it.id !in recent }
        val chosen = (fresh.ifEmpty { pool }).random()

        recent.addLast(chosen.id)
        while (recent.size > historySize) recent.removeFirst()
        return chosen
    }

    /** Returns an easier task than [task] for the EASIER_TASK failure policy, if any. */
    fun easierThan(task: Task, settings: ParentSettings): Task? =
        eligible(settings)
            .filter { it.subject == task.subject && it.difficulty < task.difficulty }
            .minByOrNull { task.difficulty - it.difficulty }

    val hasContent: Boolean get() = packs.any { it.tasks.isNotEmpty() }
}
