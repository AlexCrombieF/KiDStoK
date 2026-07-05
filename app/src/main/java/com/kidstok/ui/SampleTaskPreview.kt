package com.kidstok.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kidstok.core.content.ContentRepository
import com.kidstok.core.engine.AttemptController
import com.kidstok.core.engine.TaskEngine
import com.kidstok.core.model.FailurePolicy
import com.kidstok.core.model.Task
import com.kidstok.data.SettingsRepository
import com.kidstok.service.OverlayUiState
import com.kidstok.ui.overlay.TaskOverlay
import kotlinx.coroutines.delay

/**
 * In-app preview of the exact overlay the child sees, using the real content
 * packs and settings — so parents/teachers can test tasks WITHOUT opening
 * TikTok or granting the accessibility permission. Renders TaskOverlay inside
 * the activity (no WindowManager), and always uses the REVEAL policy so a
 * preview can't lock anything.
 */
@Composable
fun SampleTaskPreview(onClose: () -> Unit) {
    val context = LocalContext.current
    var state by remember { mutableStateOf<OverlayUiState?>(null) }
    var noContent by remember { mutableStateOf(false) }
    val taskRef = remember { mutableStateOf<Task?>(null) }
    val ctrlRef = remember { mutableStateOf<AttemptController?>(null) }

    LaunchedEffect(Unit) {
        val settings = SettingsRepository(context).current()
        val packs = ContentRepository(context).loadAllPacks()
        val task = TaskEngine(packs).nextTask(settings)
        if (task == null) {
            noContent = true
        } else {
            taskRef.value = task
            ctrlRef.value = AttemptController(task, settings.attemptsPerTask, FailurePolicy.REVEAL_AND_DISMISS)
            state = OverlayUiState(
                prompt = task.prompt, type = task.type, choices = task.choices,
                attemptsRemaining = settings.attemptsPerTask,
                phase = OverlayUiState.Phase.ANSWERING
            )
        }
    }

    // Auto-close shortly after a correct answer, mirroring the real overlay.
    LaunchedEffect(state?.phase) {
        if (state?.phase == OverlayUiState.Phase.CORRECT) {
            delay(1400)
            onClose()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (noContent) {
            Card(modifier = Modifier.align(Alignment.Center).padding(24.dp)) {
                Text(
                    "No tasks match the current settings — check the active subjects " +
                        "and age band in Parent Settings.",
                    modifier = Modifier.padding(24.dp)
                )
            }
        }

        state?.let { s ->
            TaskOverlay(
                state = s,
                onAnswer = { input ->
                    val task = taskRef.value
                    val ctrl = ctrlRef.value
                    if (task != null && ctrl != null) {
                        state = when (val outcome = ctrl.submit(input, 0)) {
                            is AttemptController.Outcome.Correct -> s.copy(
                                phase = OverlayUiState.Phase.CORRECT,
                                feedback = task.explanation
                            )
                            is AttemptController.Outcome.Retry -> s.copy(
                                attemptsRemaining = outcome.attemptsRemaining,
                                feedback = "Not quite — try again."
                            )
                            is AttemptController.Outcome.Reveal -> s.copy(
                                phase = OverlayUiState.Phase.REVEALED,
                                revealAnswer = outcome.answer,
                                feedback = outcome.explanation,
                                attemptsRemaining = 0
                            )
                            // Lock/Easier can't happen with REVEAL policy; fall back safely.
                            else -> s.copy(
                                phase = OverlayUiState.Phase.REVEALED,
                                revealAnswer = task.answer,
                                feedback = task.explanation,
                                attemptsRemaining = 0
                            )
                        }
                    }
                },
                onContinue = onClose
            )
        }

        Button(
            onClick = onClose,
            modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
        ) { Text("Close") }
    }
}
