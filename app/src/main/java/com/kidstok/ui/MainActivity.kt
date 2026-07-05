package com.kidstok.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.kidstok.data.SessionLog
import com.kidstok.ui.teacher.TeacherModeScreen

/**
 * Single-activity UI (brief §5 item 4, §7).
 *
 * Home: permission/onboarding status, progress readout, sample-task preview.
 * Settings: PIN-gated parent controls. Teacher: PIN-gated pack authoring.
 * Navigation is a simple screen enum to avoid a nav library for the MVP.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    var screen by remember { mutableStateOf(Screen.HOME) }
                    when (screen) {
                        Screen.HOME -> HomeScreen(
                            onOpenSettings = { screen = Screen.SETTINGS },
                            onOpenTeacher = { screen = Screen.TEACHER }
                        )
                        Screen.SETTINGS -> ParentSettingsScreen(onBack = { screen = Screen.HOME })
                        Screen.TEACHER -> TeacherModeScreen(onBack = { screen = Screen.HOME })
                    }
                }
            }
        }
    }

    private enum class Screen { HOME, SETTINGS, TEACHER }
}

@Composable
private fun HomeScreen(onOpenSettings: () -> Unit, onOpenTeacher: () -> Unit) {
    val context = LocalContext.current

    // Re-check permission state every time the screen resumes (user returns from
    // system Settings) so the status reflects reality; the same tick refreshes stats.
    var accessibilityOn by remember { mutableStateOf(false) }
    var overlayOn by remember { mutableStateOf(false) }
    var statsTick by remember { mutableIntStateOf(0) }
    var showPreview by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessibilityOn = AccessibilityUtils.isServiceEnabled(context)
                overlayOn = Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
                    Settings.canDrawOverlays(context)
                statsTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val today = remember(statsTick) { SessionLog.today() }
    val bySubject = remember(statsTick) { SessionLog.todayBySubject() }
    val recentDays = remember(statsTick) { SessionLog.recentDays(7) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("KiDStoK", fontSize = 28.sp)
            Text(
                "Turns scrolling into quick learning moments. Grant the two permissions " +
                    "below, then open a supported app (e.g. TikTok).",
                fontSize = 14.sp
            )

            StatusCard(
                title = if (accessibilityOn) "Swipe monitor: ENABLED" else "Swipe monitor: DISABLED",
                actionLabel = "Enable Swipe Monitor (Accessibility)",
                onAction = {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            )

            StatusCard(
                title = if (overlayOn) "Overlay permission: GRANTED" else "Overlay permission: NOT GRANTED",
                actionLabel = "Grant Overlay Permission",
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:" + context.packageName)
                            )
                        )
                    }
                }
            )

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Progress", fontSize = 18.sp)
                    Text("Today: ${today.shown} tasks • ${today.accuracy}% correct")
                    bySubject.forEach { (subject, s) ->
                        Text(
                            "• ${subject.lowercase().replaceFirstChar { it.uppercase() }}: " +
                                "${s.shown} shown, ${s.accuracy}% correct",
                            fontSize = 14.sp
                        )
                    }
                    if (recentDays.size > 1) {
                        Text("Recent days", fontSize = 14.sp)
                        recentDays.forEach { (date, s) ->
                            Text("$date — ${s.shown} tasks, ${s.accuracy}% correct", fontSize = 13.sp)
                        }
                    }
                }
            }

            OutlinedButton(onClick = { showPreview = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Try a sample task")
            }
            Button(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                Text("Parent Settings")
            }
            Button(onClick = onOpenTeacher, modifier = Modifier.fillMaxWidth()) {
                Text("Teacher Mode")
            }
        }

        if (showPreview) {
            SampleTaskPreview(onClose = { showPreview = false })
        }
    }
}

@Composable
private fun StatusCard(title: String, actionLabel: String, onAction: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontSize = 16.sp)
            Button(onClick = onAction, modifier = Modifier.fillMaxWidth()) { Text(actionLabel) }
        }
    }
}
