package com.kidstok.core.model

import kotlinx.serialization.Serializable

/**
 * Content & rules data models (brief §6).
 *
 * These are pure data with NO Android or rendering dependencies, so the same
 * content can later drive a web/revision build. Tasks are authored as JSON
 * content packs (JSON files under assets/content) — never hardcoded in the engine.
 */

@Serializable
enum class Subject { MATHS, LANGUAGE }

@Serializable
enum class TaskType { MULTIPLE_CHOICE, NUMERIC_INPUT, TEXT_INPUT }

@Serializable
enum class FailurePolicy { REVEAL_AND_DISMISS, LOCK_COOLDOWN, EASIER_TASK }

@Serializable
data class Task(
    val id: String,
    val subject: Subject,
    val type: TaskType,
    val ageBandMin: Int,
    val ageBandMax: Int,
    val difficulty: Int,           // 1–5
    val prompt: String,
    val choices: List<String>? = null,  // null for input types
    val answer: String,
    val explanation: String? = null
) {
    /**
     * Canonical answer comparison. For numeric input we compare numerically so
     * "13", "13.0" and " 13 " all match; otherwise we trim + case-fold.
     */
    fun isCorrect(input: String): Boolean {
        val given = input.trim()
        if (given.isEmpty()) return false
        return when (type) {
            TaskType.NUMERIC_INPUT -> {
                val a = answer.trim().toDoubleOrNull()
                val b = given.toDoubleOrNull()
                if (a != null && b != null) a == b else answer.trim() == given
            }
            else -> answer.trim().equals(given, ignoreCase = true)
        }
    }
}

@Serializable
data class ContentPack(
    val id: String,
    val title: String,
    val source: String,            // "builtin" | "teacher" | "revision"
    val subjects: List<Subject>,
    val tasks: List<Task>
)
