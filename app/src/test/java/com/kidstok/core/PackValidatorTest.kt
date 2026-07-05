package com.kidstok.core

import com.kidstok.core.content.PackValidator
import com.kidstok.core.model.ContentPack
import com.kidstok.core.model.Subject
import com.kidstok.core.model.Task
import com.kidstok.core.model.TaskType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** PackValidator guards both the teacher editor and pack import. */
class PackValidatorTest {

    private fun validTask() = Task(
        id = "t1", subject = Subject.MATHS, type = TaskType.MULTIPLE_CHOICE,
        ageBandMin = 6, ageBandMax = 8, difficulty = 2,
        prompt = "What is 2 + 2?", choices = listOf("3", "4", "5"), answer = "4",
        explanation = null
    )

    @Test fun validTask_passes() {
        assertTrue(PackValidator.validateTask(validTask()).isEmpty())
    }

    @Test fun multipleChoice_answerMustBeAChoice() {
        val bad = validTask().copy(answer = "7")
        assertFalse(PackValidator.validateTask(bad).isEmpty())
    }

    @Test fun multipleChoice_needsAtLeastTwoChoices() {
        val bad = validTask().copy(choices = listOf("4"), answer = "4")
        assertFalse(PackValidator.validateTask(bad).isEmpty())
    }

    @Test fun numeric_answerMustBeANumber() {
        val bad = validTask().copy(type = TaskType.NUMERIC_INPUT, choices = null, answer = "four")
        assertFalse(PackValidator.validateTask(bad).isEmpty())
    }

    @Test fun blankPrompt_fails() {
        assertFalse(PackValidator.validateTask(validTask().copy(prompt = "  ")).isEmpty())
    }

    @Test fun difficultyOutOfRange_fails() {
        assertFalse(PackValidator.validateTask(validTask().copy(difficulty = 9)).isEmpty())
    }

    @Test fun invertedAgeBand_fails() {
        assertFalse(PackValidator.validateTask(validTask().copy(ageBandMin = 10, ageBandMax = 6)).isEmpty())
    }

    @Test fun validPack_passes() {
        val pack = ContentPack("p1", "My pack", "teacher", listOf(Subject.MATHS), listOf(validTask()))
        assertTrue(PackValidator.validatePack(pack).isEmpty())
    }

    @Test fun emptyPack_fails() {
        val pack = ContentPack("p1", "My pack", "teacher", emptyList(), emptyList())
        assertFalse(PackValidator.validatePack(pack).isEmpty())
    }

    @Test fun duplicateTaskIds_fail() {
        val pack = ContentPack(
            "p1", "My pack", "teacher", listOf(Subject.MATHS),
            listOf(validTask(), validTask())
        )
        assertFalse(PackValidator.validatePack(pack).isEmpty())
    }

    @Test fun untitledPack_fails() {
        val pack = ContentPack("p1", "", "teacher", listOf(Subject.MATHS), listOf(validTask()))
        assertFalse(PackValidator.validatePack(pack).isEmpty())
    }
}
