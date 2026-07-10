package com.kidstok.ui.teacher

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kidstok.core.content.ContentRepository
import com.kidstok.core.content.PackValidator
import com.kidstok.core.model.ContentPack
import com.kidstok.data.PackStore
import com.kidstok.data.SettingsRepository
import com.kidstok.ui.PinGate
import java.util.UUID

/**
 * Teacher Mode (brief §9 "teacher packs", pulled forward): PIN-gated authoring
 * of content packs on-device, plus JSON import/export so teachers can share
 * packs with parents/other devices with no backend. Files use the exact same
 * schema as the bundled asset packs.
 */
@Composable
fun TeacherModeScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val settingsRepo = remember { SettingsRepository(context) }
    var unlocked by remember { mutableStateOf(false) }

    if (!unlocked) {
        PinGate(repo = settingsRepo, onUnlocked = { unlocked = true }, onBack = onBack)
        return
    }

    val packStore = remember { PackStore(context) }
    val contentRepo = remember { ContentRepository(context, packStore) }

    var refresh by remember { mutableIntStateOf(0) }
    val customPacks = remember(refresh) { packStore.loadAll().sortedBy { it.title.lowercase() } }
    val builtinPacks = remember { contentRepo.loadBuiltInPacks() }

    var editing by remember { mutableStateOf<ContentPack?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    // --- Export: stash the JSON, then let the user pick where to save it. ---
    var pendingExport by remember { mutableStateOf<String?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val content = pendingExport
        if (uri != null && content != null) {
            message = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
                "Pack exported — share the file with anyone."
            }.getOrElse { "Export failed: ${it.message}" }
        }
        pendingExport = null
    }

    // --- Import: pick a JSON file, validate, save. ---
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            message = runCatching {
                val text = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()?.use { it.readText() }
                    ?: error("Could not read the file")
                val pack = packStore.decode(text)
                val problems = PackValidator.validatePack(pack)
                if (problems.isNotEmpty()) {
                    "That pack has problems: ${problems.first()}"
                } else {
                    packStore.save(pack.copy(source = "teacher"))
                    refresh++
                    "Imported \"${pack.title}\" (${pack.tasks.size} tasks)."
                }
            }.getOrElse { "Import failed — that file isn't a valid pack." }
        }
    }

    fun export(pack: ContentPack) {
        pendingExport = packStore.encode(pack)
        val slug = pack.title.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
            .ifEmpty { "pack" }
        exportLauncher.launch("$slug.json")
    }

    val current = editing
    if (current != null) {
        PackEditorScreen(
            initial = current,
            onSave = { pack ->
                packStore.save(pack)
                editing = null
                refresh++
                message = "Saved \"${pack.title}\" (${pack.tasks.size} tasks)."
            },
            onCancel = { editing = null }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Teacher Mode", fontSize = 26.sp)
        Text(
            "Create your own task packs, or share them as files. Anything you make " +
                "here is used the next time a task pops up.",
            fontSize = 14.sp
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                editing = ContentPack(
                    id = "teacher-" + UUID.randomUUID().toString().take(8),
                    title = "",
                    source = "teacher",
                    subjects = emptyList(),
                    tasks = emptyList()
                )
            }, modifier = Modifier.weight(1f)) { Text("New pack") }
            OutlinedButton(
                onClick = { importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
                modifier = Modifier.weight(1f)
            ) { Text("Import pack") }
        }

        message?.let { Text(it, fontSize = 14.sp) }

        Text("My packs", fontSize = 18.sp)
        if (customPacks.isEmpty()) {
            Text("No packs yet — create one or import a shared file.", fontSize = 14.sp)
        }
        customPacks.forEach { pack ->
            PackRow(
                pack = pack,
                subtitle = "${pack.tasks.size} tasks • ${pack.subjects.joinToString { it.name.lowercase() }}",
                actions = {
                    TextButton(onClick = { editing = pack }) { Text("Edit") }
                    TextButton(onClick = { export(pack) }) { Text("Export") }
                    TextButton(onClick = {
                        packStore.delete(pack.id)
                        refresh++
                        message = "Deleted \"${pack.title}\"."
                    }) { Text("Delete") }
                }
            )
        }

        Text("Built-in packs", fontSize = 18.sp)
        builtinPacks.forEach { pack ->
            PackRow(
                pack = pack,
                subtitle = "${pack.tasks.size} tasks • built-in (read-only)",
                actions = {
                    TextButton(onClick = {
                        // Copy to an editable teacher pack — handy as a template.
                        editing = pack.copy(
                            id = "teacher-" + UUID.randomUUID().toString().take(8),
                            title = pack.title + " (copy)",
                            source = "teacher"
                        )
                    }) { Text("Copy") }
                    TextButton(onClick = { export(pack) }) { Text("Export") }
                }
            )
        }

        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
    }
}

@Composable
private fun PackRow(
    pack: ContentPack,
    subtitle: String,
    actions: @Composable () -> Unit
) {
    val title: String = pack.title.ifBlank { "(untitled pack)" }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontSize = 16.sp)
            Text(subtitle, fontSize = 12.sp)
            Row { actions() }
        }
    }
}
