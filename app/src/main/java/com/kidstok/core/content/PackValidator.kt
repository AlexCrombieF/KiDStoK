package com.kidstok.core.content

import com.kidstok.core.model.ContentPack
import com.kidstok.core.model.Task
import com.kidstok.core.model.TaskType

/**
 * Validation for teacher-authored / imported content packs. Pure Kotlin so the
 * same rules can back a future web authoring portal (brief §9). Returns
 * human-readable problems; empty list means valid.
 */
object PackValidator {

    fun validateTask(task: Task): List<String> {
        val errors = mutableListOf<String>()
        if (task.prompt.isBlank()) errors += "The question text is empty"
        if (task.answer.isBlank()) errors += "The answer is empty"
        if (task.difficulty !in 1..5) errors += "Difficulty must be between 1 and 5"
        if (task.ageBandMin > task.ageBandMax) errors += "Minimum age is greater than maximum age"

        when (task.type) {
            TaskType.MULTIPLE_CHOICE -> {
                val choices = task.choices.orEmpty()
                if (choices.size < 2) errors += "Multiple choice needs at least 2 choices"
                if (choices.size != choices.distinct().size) errors += "Choices must all be different"
                if (choices.isNotEmpty() && task.answer !in choices)
                    errors += "The answer must be one of the choices"
            }
            TaskType.NUMERIC_INPUT ->
                if (task.answer.trim().toDoubleOrNull() == null)
                    errors += "The answer must be a number"
            TaskType.TEXT_INPUT -> Unit
        }
        return errors
    }

    fun validatePack(pack: ContentPack): List<String> {
        val errors = mutableListOf<String>()
        if (pack.title.isBlank()) errors += "The pack needs a title"
        if (pack.tasks.isEmpty()) errors += "The pack needs at least one task"

        val duplicates = pack.tasks.groupBy { it.id }.filterValues { it.size > 1 }.keys
        if (duplicates.isNotEmpty()) errors += "Duplicate task ids: ${duplicates.joinToString()}"

        pack.tasks.forEach { task ->
            validateTask(task).forEach { problem ->
                errors += "Task \"${task.prompt.take(30)}\": $problem"
            }
        }
        return errors
    }
}
