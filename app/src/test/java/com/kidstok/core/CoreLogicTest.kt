package com.kidstok.core

import com.kidstok.core.engine.AttemptController
import com.kidstok.core.engine.TaskEngine
import com.kidstok.core.model.ContentPack
import com.kidstok.core.model.FailurePolicy
import com.kidstok.core.model.ParentSettings
import com.kidstok.core.model.Subject
import com.kidstok.core.model.Task
import com.kidstok.core.model.TaskType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests proving the core (Task / TaskEngine / AttemptController) has no
 * Android dependency and the rules behave as specified (brief §4 decoupling).
 */
class CoreLogicTest {

    private fun task(
        id: String, subject: Subject = Subject.MATHS, type: TaskType = TaskType.NUMERIC_INPUT,
        min: Int = 6, max: Int = 8, difficulty: Int = 2, answer: String = "13"
    ) = Task(id, subject, type, min, max, difficulty, "prompt", null, answer, null)

    @Test fun numericAnswer_isLenient() {
        val t = task("n", type = TaskType.NUMERIC_INPUT, answer = "13")
        assertTrue(t.isCorrect(" 13 "))
        assertTrue(t.isCorrect("13.0"))
        assertFalse(t.isCorrect("14"))
        assertFalse(t.isCorrect(""))
    }

    @Test fun multipleChoice_isCaseInsensitive() {
        val t = task("mc", type = TaskType.MULTIPLE_CHOICE, answer = "Cat")
        assertTrue(t.isCorrect("cat"))
        assertFalse(t.isCorrect("dog"))
    }

    @Test fun engine_filtersBySubjectAndAge() {
        val pack = ContentPack(
            "p", "t", "builtin", listOf(Subject.MATHS, Subject.LANGUAGE),
            listOf(
                task("maths-young", Subject.MATHS, min = 6, max = 8),
                task("lang-old", Subject.LANGUAGE, min = 11, max = 14)
            )
        )
        val engine = TaskEngine(listOf(pack))
        val settings = ParentSettings(activeSubjects = setOf(Subject.MATHS), ageBandMin = 6, ageBandMax = 8)
        repeat(5) { assertEquals("maths-young", engine.nextTask(settings)?.id) }
    }

    @Test fun engine_returnsNull_whenNoContentMatches() {
        val pack = ContentPack("p", "t", "builtin", listOf(Subject.MATHS), listOf(task("m", Subject.MATHS)))
        val engine = TaskEngine(listOf(pack))
        assertNull(engine.nextTask(ParentSettings(activeSubjects = setOf(Subject.LANGUAGE))))
    }

    @Test fun attempts_exhaust_thenRevealPolicy() {
        val t = task("a", answer = "42")
        val ctrl = AttemptController(t, maxAttempts = 3, onFailure = FailurePolicy.REVEAL_AND_DISMISS)
        assertTrue(ctrl.submit("0", 60) is AttemptController.Outcome.Retry)
        assertTrue(ctrl.submit("0", 60) is AttemptController.Outcome.Retry)
        val last = ctrl.submit("0", 60)
        assertTrue(last is AttemptController.Outcome.Reveal)
        assertEquals("42", (last as AttemptController.Outcome.Reveal).answer)
    }

    @Test fun attempts_correctImmediately() {
        val t = task("a", answer = "42")
        val ctrl = AttemptController(t, 3, FailurePolicy.LOCK_COOLDOWN)
        assertTrue(ctrl.submit("42", 60) is AttemptController.Outcome.Correct)
    }
}
