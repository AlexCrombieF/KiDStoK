package com.kidstok.ui.teacher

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
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kidstok.core.content.PackValidator
import com.kidstok.core.model.ContentPack
import com.kidstok.core.model.Subject
import com.kidstok.core.model.Task
import com.kidstok.core.model.TaskType
import java.util.UUID

/** Sentinel index meaning "adding a new task" (vs. editing an existing index). */
private const val NEW_TASK = -1

/**
 * Editor for one teacher pack: title + task list, with a per-task form.
 * Validation is PackValidator (shared with import), so teachers see the same
 * friendly errors whether they type a task or import a broken file.
 */
@Composable
fun PackEditorScreen(
    initial: ContentPack,
    onSave: (ContentPack) -> Unit,
    onCancel: () -> Unit
) {
    var title by remember { mutableStateOf(initial.title) }
    val tasks = remember { mutableStateListOf(*initial.tasks.toTypedArray()) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var errors by remember { mutableStateOf<List<String>>(emptyList()) }

    val index = editingIndex
    if (index != null) {
        TaskEditorForm(
            initial = tasks.getOrNull(index),
            onDone = { task ->
                if (index in tasks.indices) tasks[index] = task else tasks.add(task)
                editingIndex = null
            },
            onCancel = { editingIndex = null }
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
        Text("Edit pack", fontSize = 24.sp)

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Pack title (e.g. Year 3 Times Tables)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Tasks (${tasks.size})", fontSize = 18.sp)
        tasks.forEachIndexed { i, task ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(task.prompt, fontSize = 15.sp, maxLines = 2)
                    Text(
                        "${task.subject.name.lowercase()} • ${task.type.name.lowercase().replace('_', ' ')} • " +
                            "difficulty ${task.difficulty} • ages ${task.ageBandMin}–${task.ageBandMax}",
                        fontSize = 12.sp
                    )
                    Row {
                        TextButton(onClick = { editingIndex = i }) { Text("Edit") }
                        TextButton(onClick = { tasks.removeAt(i) }) { Text("Remove") }
                    }
                }
            }
        }
        Button(onClick = { editingIndex = NEW_TASK }, modifier = Modifier.fillMaxWidth()) {
            Text("Add task")
        }

        if (errors.isNotEmpty()) {
            HorizontalDivider()
            errors.forEach { Text("• $it", fontSize = 13.sp) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val pack = initial.copy(
                        title = title.trim(),
                        subjects = tasks.map { it.subject }.distinct(),
                        tasks = tasks.toList(),
                        source = "teacher"
                    )
                    val problems = PackValidator.validatePack(pack)
                    if (problems.isEmpty()) onSave(pack) else errors = problems
                },
                modifier = Modifier.weight(1f)
            ) { Text("Save pack") }
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
        }
    }
}

@Composable
private fun TaskEditorForm(
    initial: Task?,
    onDone: (Task) -> Unit,
    onCancel: () -> Unit
) {
    var subject by remember { mutableStateOf(initial?.subject ?: Subject.MATHS) }
    var type by remember { mutableStateOf(initial?.type ?: TaskType.MULTIPLE_CHOICE) }
    var prompt by remember { mutableStateOf(initial?.prompt ?: "") }
    var choice1 by remember { mutableStateOf(initial?.choices?.getOrNull(0) ?: "") }
    var choice2 by remember { mutableStateOf(initial?.choices?.getOrNull(1) ?: "") }
    var choice3 by remember { mutableStateOf(initial?.choices?.getOrNull(2) ?: "") }
    var choice4 by remember { mutableStateOf(initial?.choices?.getOrNull(3) ?: "") }
    var answer by remember { mutableStateOf(initial?.answer ?: "") }
    var explanation by remember { mutableStateOf(initial?.explanation ?: "") }
    var difficulty by remember { mutableStateOf((initial?.difficulty ?: 2).toString()) }
    var ageMin by remember { mutableStateOf((initial?.ageBandMin ?: 6).toString()) }
    var ageMax by remember { mutableStateOf((initial?.ageBandMax ?: 8).toString()) }
    var errors by remember { mutableStateOf<List<String>>(emptyList()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(if (initial == null) "New task" else "Edit task", fontSize = 24.sp)

        Text("Subject", fontSize = 14.sp)
        Row {
            RadioOption("Maths", subject == Subject.MATHS) { subject = Subject.MATHS }
            RadioOption("Language", subject == Subject.LANGUAGE) { subject = Subject.LANGUAGE }
        }

        Text("Answer style", fontSize = 14.sp)
        Row {
            RadioOption("Choices", type == TaskType.MULTIPLE_CHOICE) { type = TaskType.MULTIPLE_CHOICE }
            RadioOption("Number", type == TaskType.NUMERIC_INPUT) { type = TaskType.NUMERIC_INPUT }
            RadioOption("Text", type == TaskType.TEXT_INPUT) { type = TaskType.TEXT_INPUT }
        }

        OutlinedTextField(
            value = prompt, onValueChange = { prompt = it },
            label = { Text("Question (e.g. What is 7 × 6?)") },
            modifier = Modifier.fillMaxWidth()
        )

        if (type == TaskType.MULTIPLE_CHOICE) {
            Text("Choices (leave blanks unused)", fontSize = 14.sp)
            OutlinedTextField(choice1, { choice1 = it }, label = { Text("Choice 1") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(choice2, { choice2 = it }, label = { Text("Choice 2") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(choice3, { choice3 = it }, label = { Text("Choice 3") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(choice4, { choice4 = it }, label = { Text("Choice 4") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }

        OutlinedTextField(
            value = answer, onValueChange = { answer = it },
            label = {
                Text(
                    when (type) {
                        TaskType.MULTIPLE_CHOICE -> "Correct answer (must match a choice exactly)"
                        TaskType.NUMERIC_INPUT -> "Correct answer (a number)"
                        TaskType.TEXT_INPUT -> "Correct answer (spelling matters, case doesn't)"
                    }
                )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = explanation, onValueChange = { explanation = it },
            label = { Text("Explanation shown to the child (optional)") },
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = difficulty, onValueChange = { if (it.all(Char::isDigit)) difficulty = it },
                label = { Text("Difficulty 1–5") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = ageMin, onValueChange = { if (it.all(Char::isDigit)) ageMin = it },
                label = { Text("Age from") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = ageMax, onValueChange = { if (it.all(Char::isDigit)) ageMax = it },
                label = { Text("Age to") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }

        errors.forEach { Text("• $it", fontSize = 13.sp) }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val choices = listOf(choice1, choice2, choice3, choice4)
                        .map { it.trim() }.filter { it.isNotBlank() }
                    val task = Task(
                        id = initial?.id ?: ("t-" + UUID.randomUUID().toString().take(8)),
                        subject = subject,
                        type = type,
                        ageBandMin = ageMin.toIntOrNull() ?: 6,
                        ageBandMax = ageMax.toIntOrNull() ?: 8,
                        difficulty = difficulty.toIntOrNull() ?: 0,
                        prompt = prompt.trim(),
                        choices = if (type == TaskType.MULTIPLE_CHOICE) choices else null,
                        answer = answer.trim(),
                        explanation = explanation.trim().ifBlank { null }
                    )
                    val problems = PackValidator.validateTask(task)
                    if (problems.isEmpty()) onDone(task) else errors = problems
                },
                modifier = Modifier.weight(1f)
            ) { Text("Done") }
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
        }
    }
}

@Composable
private fun RadioOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, fontSize = 14.sp)
    }
}
