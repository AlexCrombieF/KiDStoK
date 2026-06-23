package com.kidstok.core.engine

import com.kidstok.core.model.FailurePolicy
import com.kidstok.core.model.Task

/**
 * Tracks attempts for the currently-shown task and decides what happens on a
 * wrong answer (brief §4 / §6 FailurePolicy). Pure logic; the overlay renders
 * whatever [Outcome] this returns.
 */
class AttemptController(
    private var task: Task,
    private val maxAttempts: Int,
    private val onFailure: FailurePolicy
) {
    private var attemptsUsed = 0

    val attemptsRemaining: Int get() = (maxAttempts - attemptsUsed).coerceAtLeast(0)

    sealed interface Outcome {
        /** Answer was correct — dismiss overlay and reset the swipe counter. */
        data object Correct : Outcome
        /** Wrong but attempts remain — let the child retry. */
        data class Retry(val attemptsRemaining: Int) : Outcome
        /** Attempts exhausted: reveal the answer, then dismiss. */
        data class Reveal(val answer: String, val explanation: String?) : Outcome
        /** Attempts exhausted: lock the host app for [seconds]. */
        data class Lock(val seconds: Int) : Outcome
        /** Attempts exhausted: swap in an easier task (handled by caller). */
        data object Easier : Outcome
    }

    /** Submit an answer. [cooldownSeconds] is only used for the LOCK policy. */
    fun submit(input: String, cooldownSeconds: Int): Outcome {
        if (task.isCorrect(input)) return Outcome.Correct

        attemptsUsed++
        if (attemptsRemaining > 0) return Outcome.Retry(attemptsRemaining)

        return when (onFailure) {
            FailurePolicy.REVEAL_AND_DISMISS -> Outcome.Reveal(task.answer, task.explanation)
            FailurePolicy.LOCK_COOLDOWN -> Outcome.Lock(cooldownSeconds)
            FailurePolicy.EASIER_TASK -> Outcome.Easier
        }
    }
}
