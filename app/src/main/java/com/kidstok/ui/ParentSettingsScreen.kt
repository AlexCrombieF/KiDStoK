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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kidstok.core.model.FailurePolicy
import com.kidstok.core.model.ParentSettings
import com.kidstok.core.model.Subject
import com.kidstok.data.SettingsRepository
import kotlinx.coroutines.launch

/**
 * PIN-gated parent controls (brief §5 item 4, §7): all the rules from
 * ParentSettings — swipes/attempts, subjects, age band, failure policy +
 * cooldown, adaptive difficulty, supported apps — plus changing the PIN.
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
private fun SettingsForm(repo: SettingsRepository, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(false) }
    var base by remember { mutableStateOf(ParentSettings()) }

    var swipes by remember { mutableStateOf("5") }
    var attempts by remember { mutableStateOf("3") }
    var maths by remember { mutableStateOf(true) }
    var language by remember { mutableStateOf(true) }
    var ageMin by remember { mutableStateOf("6") }
    var ageMax by remember { mutableStateOf("8") }
    var policy by remember { mutableStateOf(FailurePolicy.REVEAL_AND_DISMISS) }
    var cooldown by remember { mutableStateOf("60") }
    var adaptive by remember { mutableStateOf(true) }
    var tiktokOn by remember { mutableStateOf(true) }
    var instagramOn by remember { mutableStateOf(false) }
    var newPin by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val s = repo.current()
        base = s
        swipes = s.swipesPerTask.toString()
        attempts = s.attemptsPerTask.toString()
        maths = Subject.MATHS in s.activeSubjects
        language = Subject.LANGUAGE in s.activeSubjects
        ageMin = s.ageBandMin.toString()
        ageMax = s.ageBandMax.toString()
        policy = s.onFailure
        cooldown = s.cooldownSeconds.toString()
        adaptive = s.adaptiveDifficulty
        tiktokOn = s.supportedApps.any { it in ParentSettings.TIKTOK_PACKAGES }
        instagramOn = ParentSettings.INSTAGRAM_PACKAGE in s.supportedApps
        loaded = true
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Parent Settings", fontSize = 24.sp)

        NumberField(swipes, { swipes = it }, "Swipes per task")
        NumberField(attempts, { attempts = it }, "Attempts per task")

        SectionTitle("Active subjects")
        CheckRow("Maths", maths) { maths = it }
        CheckRow("Language", language) { language = it }

        SectionTitle("Age band")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField(ageMin, { ageMin = it }, "From age", Modifier.weight(1f))
            NumberField(ageMax, { ageMax = it }, "To age", Modifier.weight(1f))
        }

        SectionTitle("Difficulty")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = adaptive, onCheckedChange = { adaptive = it })
            Text(
                "Adaptive — make tasks harder when they're doing well, easier when they're struggling",
                fontSize = 13.sp,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        SectionTitle("When attempts run out")
        PolicyOption("Show the answer and continue", policy == FailurePolicy.REVEAL_AND_DISMISS) {
            policy = FailurePolicy.REVEAL_AND_DISMISS
        }
        PolicyOption("Lock the app for a short break", policy == FailurePolicy.LOCK_COOLDOWN) {
            policy = FailurePolicy.LOCK_COOLDOWN
        }
        PolicyOption("Give an easier task", policy == FailurePolicy.EASIER_TASK) {
            policy = FailurePolicy.EASIER_TASK
        }
        if (policy == FailurePolicy.LOCK_COOLDOWN) {
            NumberField(cooldown, { cooldown = it }, "Lock length (seconds)")
        }

        SectionTitle("Watched apps")
        CheckRow("TikTok (all variants)", tiktokOn) { tiktokOn = it }
        CheckRow("Instagram", instagramOn) { instagramOn = it }

        HorizontalDivider()

        Button(
            enabled = loaded,
            onClick = {
                val subjects = buildSet {
                    if (maths) add(Subject.MATHS)
                    if (language) add(Subject.LANGUAGE)
                }
                val apps = buildSet {
                    if (tiktokOn) addAll(ParentSettings.TIKTOK_PACKAGES)
                    if (instagramOn) add(ParentSettings.INSTAGRAM_PACKAGE)
                }
                val minAge = ageMin.toIntOrNull()?.coerceIn(3, 18) ?: base.ageBandMin
                val maxAge = ageMax.toIntOrNull()?.coerceIn(3, 18) ?: base.ageBandMax
                val updated = base.copy(
                    swipesPerTask = swipes.toIntOrNull()?.coerceIn(1, 100) ?: base.swipesPerTask,
                    attemptsPerTask = attempts.toIntOrNull()?.coerceIn(1, 10) ?: base.attemptsPerTask,
                    activeSubjects = subjects.ifEmpty { setOf(Subject.MATHS) },
                    ageBandMin = minOf(minAge, maxAge),
                    ageBandMax = maxOf(minAge, maxAge),
                    onFailure = policy,
                    cooldownSeconds = cooldown.toIntOrNull()?.coerceIn(10, 600) ?: base.cooldownSeconds,
                    adaptiveDifficulty = adaptive,
                    // If everything is switched off the app would do nothing —
                    // keep TikTok on rather than silently disabling.
                    supportedApps = apps.ifEmpty { ParentSettings.TIKTOK_PACKAGES }
                )
                scope.launch {
                    repo.update(updated)
                    base = updated
                    message = "Saved."
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Save") }

        SectionTitle("Change PIN")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newPin,
                onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPin = it },
                label = { Text("New 4-digit PIN") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                enabled = newPin.length == 4,
                onClick = {
                    scope.launch {
                        repo.setPin(newPin)
                        newPin = ""
                        message = "PIN changed."
                    }
                }
            ) { Text("Change") }
        }

        message?.let { Text(it) }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, fontSize = 16.sp)
}

@Composable
private fun NumberField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.all(Char::isDigit)) onChange(it) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
    )
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label)
    }
}

@Composable
private fun PolicyOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, fontSize = 14.sp)
    }
}
