package com.kidstok.ui.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kidstok.core.model.TaskType
import com.kidstok.service.OverlayUiState

/**
 * Full-screen overlay content (brief §3/§5). Stateless w.r.t. app logic: it
 * renders [state] and reports answers via [onAnswer] / dismissal via [onContinue].
 * Local state here is only the in-progress choice/typed text.
 */
@Composable
fun TaskOverlay(
    state: OverlayUiState,
    onAnswer: (String) -> Unit,
    onContinue: () -> Unit
) {
    // Scrim that also blocks touches reaching the host app underneath.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xCC000000))
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when (state.phase) {
                    OverlayUiState.Phase.ANSWERING -> Answering(state, onAnswer)
                    OverlayUiState.Phase.CORRECT -> Correct(state)
                    OverlayUiState.Phase.REVEALED -> Revealed(state, onContinue)
                    OverlayUiState.Phase.LOCKED -> Locked(state)
                }
            }
        }
    }
}

@Composable
private fun Answering(state: OverlayUiState, onAnswer: (String) -> Unit) {
    Text("Quick question", fontSize = 14.sp)
    Text(state.prompt, fontSize = 24.sp, textAlign = TextAlign.Center)

    if (state.type == TaskType.MULTIPLE_CHOICE && state.choices != null) {
        state.choices.forEach { choice ->
            OutlinedButton(
                onClick = { onAnswer(choice) },
                modifier = Modifier.fillMaxWidth()
            ) { Text(choice, fontSize = 18.sp) }
        }
    } else {
        var text by remember { mutableStateOf("") }
        val numeric = state.type == TaskType.NUMERIC_INPUT
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Your answer") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { onAnswer(text) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Check") }
    }

    state.feedback?.let { Text(it, color = Color(0xFFD32F2F)) }
    Text("Attempts left: ${state.attemptsRemaining}", fontSize = 13.sp)
}

@Composable
private fun Correct(state: OverlayUiState) {
    Text("Correct! 🎉", fontSize = 28.sp, color = Color(0xFF2E7D32))
    state.feedback?.let { Text(it, textAlign = TextAlign.Center) }
    Text("Keep scrolling!", fontSize = 14.sp)
}

@Composable
private fun Revealed(state: OverlayUiState, onContinue: () -> Unit) {
    Text("Answer", fontSize = 14.sp)
    Text(state.revealAnswer ?: "", fontSize = 24.sp, textAlign = TextAlign.Center)
    state.feedback?.let { Text(it, textAlign = TextAlign.Center) }
    Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
        Text("Continue")
    }
}

@Composable
private fun Locked(state: OverlayUiState) {
    Text("Locked", fontSize = 18.sp)
    Text(
        "Take a short break — back in ${state.lockSecondsLeft ?: 0}s",
        fontSize = 20.sp,
        textAlign = TextAlign.Center
    )
}
