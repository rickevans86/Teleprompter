package dev.telepromptor.ui.host

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.telepromptor.data.ImportedScript
import dev.telepromptor.data.SavedScript
import dev.telepromptor.data.ScriptImportException
import dev.telepromptor.data.Scripts
import dev.telepromptor.data.importedScript
import dev.telepromptor.data.readScript
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ScriptEditorModel
    @Inject
    constructor(
        private val scripts: Scripts,
    ) : ViewModel() {
        val saved = scripts.observe()
        var id by mutableStateOf(UUID.randomUUID().toString())
        var title by mutableStateOf("")
        var body by mutableStateOf("")
        var status by mutableStateOf("")

        internal var pendingImport by mutableStateOf<ImportedScript?>(null)
            private set
        private var loadingImport: Job? = null

        fun importShared(
            resolver: ContentResolver,
            intent: Intent,
        ) {
            loadImport {
                val uri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                if (uri != null) {
                    loadFile(resolver, uri)
                } else {
                    importedScript(
                        intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty(),
                        intent.getStringExtra(Intent.EXTRA_SUBJECT),
                    )
                }
            }
        }

        fun importFile(
            resolver: ContentResolver,
            uri: Uri,
        ) = loadImport { loadFile(resolver, uri) }

        private fun loadImport(load: () -> ImportedScript) {
            loadingImport?.cancel()
            loadingImport =
                viewModelScope.launch {
                    try {
                        val script = withContext(Dispatchers.IO) { load() }
                        pendingImport = script
                        if (title.isBlank() && body.isBlank()) applyImport()
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: ScriptImportException) {
                        status = error.message.orEmpty()
                    } catch (_: Exception) {
                        status = "Could not read the script. Choose a UTF-8 or UTF-16 TXT or Markdown file."
                    }
                }
        }

        private fun loadFile(
            resolver: ContentResolver,
            uri: Uri,
        ): ImportedScript {
            require(uri.scheme == ContentResolver.SCHEME_CONTENT)
            val name =
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
            return checkNotNull(resolver.openInputStream(uri)).use { readScript(it, name) }
        }

        fun applyImport() {
            val script = pendingImport ?: return
            pendingImport = null
            id = UUID.randomUUID().toString()
            title = script.title
            body = script.text
            status = "Script imported. Save to keep it in your library."
        }

        fun dismissImport() {
            pendingImport = null
        }

        fun save(draft: SavedScript) {
            viewModelScope.launch {
                try {
                    scripts.save(draft)
                    status = "Script saved"
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    status = "Could not save the script"
                }
            }
        }

        fun delete(script: SavedScript) {
            viewModelScope.launch {
                try {
                    scripts.delete(script)
                    if (id == script.id) id = UUID.randomUUID().toString()
                    status = "Script deleted"
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    status = "Could not delete the script"
                }
            }
        }
    }
