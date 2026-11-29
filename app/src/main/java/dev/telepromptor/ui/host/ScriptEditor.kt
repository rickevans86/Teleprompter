package dev.telepromptor.ui.host

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.telepromptor.data.SavedScript
import dev.telepromptor.protocol.MAX_SCRIPT_BYTES
import dev.telepromptor.ui.AppPage
import dev.telepromptor.ui.PageCard
import dev.telepromptor.ui.PageHeading
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScriptEditor(
    back: () -> Unit,
    live: ((SavedScript) -> Unit)? = null,
    model: ScriptEditorModel = hiltViewModel(),
    sharedScript: Intent? = null,
    consumeSharedScript: () -> Unit = {},
) {
    val resolver = LocalContext.current.contentResolver
    val importFile =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) model.importFile(resolver, uri)
        }
    LaunchedEffect(sharedScript) {
        if (sharedScript != null) {
            model.importShared(resolver, sharedScript)
            consumeSharedScript()
        }
    }
    val saved by model.saved.collectAsStateWithLifecycle(emptyList())
    var pendingDelete by remember { mutableStateOf<SavedScript?>(null) }
    val draft = SavedScript(model.id, model.title.trim().ifBlank { "Untitled script" }, model.body)
    val valid =
        model.title.length <= 200 &&
            model.body.isNotBlank() &&
            remember(model.body) { model.body.encodeToByteArray().size <= MAX_SCRIPT_BYTES }
    val words = remember(model.body) { Regex("""\S+""").findAll(model.body).count() }
    AppPage {
        PageHeading("Script editor", back)
        PageCard("Current script") {
            OutlinedTextField(model.title, { model.title = it }, Modifier.fillMaxWidth(), label = { Text("Title") }, singleLine = true)
            OutlinedTextField(model.body, { model.body = it }, Modifier.fillMaxWidth(), label = { Text("Script") }, minLines = 7)
            ReadingEstimate(words)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { model.save(draft) }, enabled = valid) { Text("Save") }
                OutlinedButton(onClick = {
                    model.id = UUID.randomUUID().toString()
                    model.title = ""
                    model.body = ""
                    model.status = ""
                }) { Text("New") }
                OutlinedButton(
                    onClick = { importFile.launch(arrayOf("text/plain", "text/markdown", "text/x-markdown", "application/octet-stream")) },
                ) { Text("Import script") }
                if (live != null) Button({ live(draft) }, enabled = valid) { Text("Go live") }
            }
            if (model.title.length > 200) Text("Use 200 characters or fewer for the title.")
            if (model.body.isNotBlank() && !valid && model.title.length <= 200) Text("Script exceeds the 2 MB limit.")
            if (model.status.isNotBlank()) Text(model.status)
        }
        PageCard("Saved scripts") {
            if (saved.isEmpty()) Text("No saved scripts")
            saved.forEach { script ->
                Row {
                    TextButton(onClick = {
                        model.id = script.id
                        model.title = script.title
                        model.body = script.text
                        model.status = ""
                    }, modifier = Modifier.weight(1f)) { Text(script.title) }
                    TextButton({ pendingDelete = script }) { Text("Delete") }
                }
            }
        }
    }
    ConfirmImport(model)
    pendingDelete?.let { script ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete this saved script?") },
            text = { Text(script.title) },
            confirmButton = {
                TextButton({
                    pendingDelete = null
                    model.delete(script)
                }) { Text("Delete") }
            },
            dismissButton = { TextButton({ pendingDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ReadingEstimate(words: Int) {
    if (words > 0) {
        val seconds = (words * 60 + 149) / 150
        Text("$words words · About ${seconds / 60} min ${seconds % 60} sec", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ConfirmImport(model: ScriptEditorModel) {
    if (model.pendingImport != null) {
        AlertDialog(
            onDismissRequest = model::dismissImport,
            title = { Text("Replace the current draft?") },
            text = { Text("The imported script opens as a new draft. Your saved scripts stay in the library.") },
            confirmButton = { TextButton(model::applyImport) { Text("Import") } },
            dismissButton = { TextButton(model::dismissImport) { Text("Cancel") } },
        )
    }
}
