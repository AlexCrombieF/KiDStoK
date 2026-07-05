package com.kidstok.core

import com.kidstok.core.engine.TaskEngine
import com.kidstok.core.model.ContentPack
import com.kidstok.core.model.ParentSettings
import com.kidstok.core.model.Subject
import com.kidstok.core.model.Task
import com.kidstok.core.model.TaskType
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Adaptive difficulty (brief §9): sustained success raises the target
 * difficulty, sustained struggle lowers it, and selection follows the target.
 */
class AdaptiveDifficultyTest {

    private fun taskOfDifficulty(d: Int) = Task(
        id = "d$d", subject = Subject.MATHS, type = TaskType.NUMERIC_INPUT,
        ageBandMin = 6, ageBandMax = 8, difficulty = d,
        prompt = "p", choices = null, answer = "1", explanation = null
    )

    // One task per difficulty 1..5; historySize = 0 disables the no-repeat
    // filter so selection is driven purely by the difficulty target.
    private fun engine() = TaskEngine(
        packs = listOf(
            ContentPack("p", "t", "builtin", listOf(Subject.MATHS), (1..5).map(::taskOfDifficulty))
        ),
        historySize = 0
    )

    private val settings = ParentSettings(activeSubjects = setOf(Subject.MATHS))

    @Test
    fun startsAtDefaultTarget() {
        assertEquals(2, engine().nextTask(settings)!!.difficulty)
    }

    @Test
    fun sustainedSuccess_raisesDifficulty() {
        val engine = engine()
        repeat(4) { engine.recordResult(Subject.MATHS, true) }   // 100% ≥ 80%
        assertEquals(3, engine.nextTask(settings)!!.difficulty)
        repeat(4) { engine.recordResult(Subject.MATHS, true) }
        assertEquals(4, engine.nextTask(settings)!!.difficulty)
    }

    @Test
    fun sustainedStruggle_lowersDifficulty() {
        val engine = engine()
        repeat(4) { engine.recordResult(Subject.MATHS, false) }  // 0% ≤ 40%
        assertEquals(1, engine.nextTask(settings)!!.difficulty)
    }

    @Test
    fun targetIsClampedTo1Through5() {
        val engine = engine()
        repeat(40) { engine.recordResult(Subject.MATHS, true) }
        assertEquals(5, engine.targetFor(Subject.MATHS))
        repeat(40) { engine.recordResult(Subject.MATHS, false) }
        assertEquals(1, engine.targetFor(Subject.MATHS))
    }

    @Test
    fun adaptiveOff_ignoresTarget() {
        val engine = engine()
        repeat(8) { engine.recordResult(Subject.MATHS, true) }
        // With adaptive off the pick is random over all difficulties — just
        // assert it returns something eligible rather than a specific level.
        val task = engine.nextTask(settings.copy(adaptiveDifficulty = false))!!
        assertEquals(Subject.MATHS, task.subject)
    }
}
