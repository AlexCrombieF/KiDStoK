package com.kidstok.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kidstok.data.SettingsRepository
import kotlinx.coroutines.launch

/**
 * Shared PIN gate (brief §7): protects the parent settings AND teacher mode.
 * On first use it prompts to create a 4-digit PIN; afterwards it verifies.
 */
@Composable
fun PinGate(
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
