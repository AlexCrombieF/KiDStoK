package com.kidstok.service

import com.kidstok.core.model.TaskType

/**
 * Immutable snapshot the overlay renders. The service computes a new state after
 * every answer and hands it to OverlayManager — the Compose layer stays dumb.
 */
data class OverlayUiState(
    val prompt: String,
    val type: TaskType,
    val choices: List<String>?,
    val attemptsRemaining: Int,
    val phase: Phase,
    val feedback: String? = null,
    val revealAnswer: String? = null,
    val lockSecondsLeft: Int? = null
) {
    enum class Phase {
        /** Child can answer. */
        ANSWERING,
        /** Correct answer — brief celebration, then auto-dismiss. */
        CORRECT,
        /** Answer revealed (failure policy REVEAL); show Continue. */
        REVEALED,
        /** Host app locked for a cooldown; show countdown. */
        LOCKED
    }
}
