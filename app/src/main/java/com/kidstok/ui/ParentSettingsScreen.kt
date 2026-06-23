package com.kidstok.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kidstok.core.model.ParentSettings
import com.kidstok.core.model.Subject
import com.kidstok.data.SettingsRepository
import kotlinx.coroutines.launch

/**
 * PIN-gated parent controls (brief §5 item 4, §7). The PIN must be entered (or
 * created on first use) before the settings form is shown, so a child can't
 * change the rules.
 */
@Composable
fun ParentSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { SettingsRepository(context) }

    var unlocked by remember { mutableStateOf(false) }

    if (!unlocked) {
        PinGate(repo = repo, onUnlocked = { unlocked = true }, onBack = onBack)
    } else {
        SettingsForm(repo = repo, onBack = onBack)
    }
}

@Composable
private fun PinGate(
    repo: SettingsRepository,
    onUnlocked: () -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var pinAlreadySet by remember { mutableStateOf<Boolean?>(null) }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { pinAlreadySet = repo.isPinSet() }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            if (pinAlreadySet == false) "Create a parent PIN (4 digits)" else "Enter parent PIN",
            fontSize = 22.sp
        )
        OutlinedTextField(
            value = pin,
            onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin = it },
            label = { Text("PIN") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth()
        )
        error?.let { Text(it) }
        Button(
            onClick = {
                scope.launch {
                    if (pinAlreadySet == false) {
                        if (pin.length == 4) {
                            repo.setPin(pin); onUnlocked()
                        } else error = "PIN must be 4 digits"
                    } else {
                        if (repo.checkPin(pin)) onUnlocked() else error = "Incorrect PIN"
                    }
                }
            },
            enabled = pinAlreadySet != null,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (pinAlreadySet == false) "Create PIN" else "Unlock") }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
    }
}

@Composable
private fun SettingsForm(repo: SettingsRepository, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(false) }
    var swipes by remember { mutableStateOf("5") }
    var attempts by remember { mutableStateOf("3") }
    var maths by remember { mutableStateOf(true) }
    var language by remember { mutableStateOf(true) }
    var base by remember { mutableStateOf(ParentSettings()) }
    var saved by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val s = repo.current()
        base = s
        swipes = s.swipesPerTask.toString()
        attempts = s.attemptsPerTask.toString()
        maths = Subject.MATHS in s.activeSubjects
        language = Subject.LANGUAGE in s.activeSubjects
        loaded = true
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Parent Settings", fontSize = 24.sp)

        OutlinedTextField(
            value = swipes,
            onValueChange = { if (it.all(Char::isDigit)) swipes = it },
            label = { Text("Swipes per task") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = attempts,
            onValueChange = { if (it.all(Char::isDigit)) attempts = it },
            label = { Text("Attempts per task") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )

        Text("Active subjects", fontSize = 16.sp)
        SubjectToggle("Maths", maths) { maths = it }
        SubjectToggle("Language", language) { language = it }

        Button(
            enabled = loaded,
            onClick = {
                val subjects = buildSet {
                    if (maths) add(Subject.MATHS)
                    if (language) add(Subject.LANGUAGE)
                }
                val updated = base.copy(
                    swipesPerTask = swipes.toIntOrNull()?.coerceIn(1, 100) ?: base.swipesPerTask,
                    attemptsPerTask = attempts.toIntOrNull()?.coerceIn(1, 10) ?: base.attemptsPerTask,
                    activeSubjects = subjects.ifEmpty { setOf(Subject.MATHS) }
                )
                scope.launch {
                    repo.update(updated)
                    base = updated
                    saved = true
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Save") }

        if (saved) Text("Saved.")
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
    }
}

@Composable
private fun SubjectToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label)
    }
}
