package app.pocketpdf.ui.tools

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.pocketpdf.PocketPdfApp
import app.pocketpdf.core.Formatters
import app.pocketpdf.core.Sharing
import app.pocketpdf.core.rememberFileSaver
import app.pocketpdf.core.rememberFolderSaver
import app.pocketpdf.data.db.DocumentEntity
import app.pocketpdf.ui.theme.BrutalGlassCard
import app.pocketpdf.ui.theme.StudioPrimaryButton
import app.pocketpdf.ui.theme.StudioSecondaryButton
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** A PDF a tool works on. Library documents point at the stored file and are only ever read. */
class PdfSource(val label: String, val file: File, val documentId: String? = null) {
    val baseName: String get() = label.removeSuffix(".pdf").removeSuffix(".PDF")
}

/** What a tool produced: a message, plus optionally new files, a library document, or text. */
class ToolResult(
    val message: String,
    val files: List<File> = emptyList(),
    val documentId: String? = null,
    val text: String? = null,
    val shareName: String? = null,
)

/** Busy / error / result state for one tool, with a runner that does the work off the main thread. */
class ToolState(private val scope: CoroutineScope) {
    var busy by mutableStateOf<String?>(null)
    var error by mutableStateOf<String?>(null)
    var result by mutableStateOf<ToolResult?>(null)

    fun reset() {
        error = null
        result = null
    }

    fun run(label: String, block: suspend () -> ToolResult?) {
        if (busy != null) return
        busy = label
        error = null
        result = null
        scope.launch {
            try {
                result = withContext(Dispatchers.IO) { block() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "That did not work."
            } finally {
                busy = null
            }
        }
    }
}

@Composable
fun rememberToolState(): ToolState {
    val scope = rememberCoroutineScope()
    return remember { ToolState(scope) }
}

fun Context.pocketApp(): PocketPdfApp = applicationContext as PocketPdfApp

/** A scratch file in the app cache for tool output. */
fun Context.toolFile(extension: String): File {
    val dir = File(cacheDir, "tools").apply { mkdirs() }
    return File(dir, "tool_${System.nanoTime()}.$extension")
}

fun Context.displayName(uri: Uri): String {
    var name: String? = null
    try {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) name = c.getString(0)
        }
    } catch (e: Exception) {
        // fall through to the default below
    }
    return name ?: uri.lastPathSegment ?: "document.pdf"
}

/** Copies a picked file into the cache so it can be read as a normal File. */
fun Context.copyToCache(uri: Uri, extension: String): File {
    val target = toolFile(extension)
    contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } }
        ?: throw IllegalStateException("Could not read that file.")
    return target
}

// ---- Shared pieces ---------------------------------------------------------------------------

@Composable
fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
}

/** Pick one PDF, from the library or from the phone's files. */
@Composable
fun SourcePicker(
    source: PdfSource?,
    onPicked: (PdfSource) -> Unit,
    onError: (String) -> Unit,
    allowProtected: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val app = context.pocketApp()
    var showLibrary by remember { mutableStateOf(false) }

    val files = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val picked = withContext(Dispatchers.IO) {
                        val copy = context.copyToCache(uri, "pdf")
                        if (!allowProtected && app.container.pdf.needsPassword(copy)) {
                            copy.delete()
                            throw IllegalStateException(
                                "That PDF is password protected. Use Remove password first, then try again.",
                            )
                        }
                        PdfSource(context.displayName(uri), copy)
                    }
                    onPicked(picked)
                } catch (e: Exception) {
                    onError(e.message ?: "Could not open that PDF.")
                }
            }
        }
    }

    BrutalGlassCard(
        modifier = Modifier.fillMaxWidth(),
        elevationOffset = 3.dp,
        cornerRadius = 22.dp,
    ) {
        Column(Modifier.padding(16.dp)) {
            if (source != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(source.label, style = MaterialTheme.typography.titleSmall)
                        Text(
                            Formatters.fileSize(source.file.length()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            } else {
                Text("Choose a PDF", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(10.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StudioSecondaryButton(
                    text = "From library",
                    onClick = { showLibrary = true },
                    modifier = Modifier.weight(1f),
                )
                StudioSecondaryButton(
                    text = "From files",
                    onClick = { files.launch(arrayOf("application/pdf")) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    if (showLibrary) {
        LibraryPickerDialog(
            onPick = { doc ->
                showLibrary = false
                onPicked(PdfSource(doc.title, app.container.repository.pdfFile(doc.id), doc.id))
            },
            onDismiss = { showLibrary = false },
        )
    }
}

@Composable
fun LibraryPickerDialog(onPick: (DocumentEntity) -> Unit, onDismiss: () -> Unit) {
    val app = LocalContext.current.pocketApp()
    val repo = app.container.repository
    val docs by produceState<List<DocumentEntity>?>(null) { value = repo.activeDocuments() }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text("Choose from library", style = MaterialTheme.typography.titleLarge) },
        text = {
            val list = docs
            when {
                list == null -> CircularProgressIndicator()
                list.isEmpty() -> Text("Your library is empty.")
                else -> LazyColumn(Modifier.height(360.dp)) {
                    items(list, key = { it.id }) { doc ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onPick(doc) }
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(
                                model = repo.thumbnailFile(doc.id),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(width = 42.dp, height = 56.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(doc.title, maxLines = 1, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "${Formatters.pagesLabel(doc.pageCount)}, ${Formatters.fileSize(doc.sizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Busy spinner, error line and the result (with Open / Share / Save) under a tool's options. */
@Composable
fun ToolOutcome(state: ToolState, onOpenDocument: (String) -> Unit) {
    val busy = state.busy
    if (busy != null) {
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
            Text(busy, modifier = Modifier.padding(start = 12.dp))
        }
    }
    state.error?.let {
        Spacer(Modifier.height(12.dp))
        Text(it, color = MaterialTheme.colorScheme.error)
    }
    state.result?.let { ResultPanel(it, onOpenDocument) }
}

@Composable
private fun ResultPanel(result: ToolResult, onOpenDocument: (String) -> Unit) {
    val context = LocalContext.current
    var note by remember { mutableStateOf<String?>(null) }
    val fileSaver = rememberFileSaver(
        mime = result.files.firstOrNull()?.let { Sharing.mimeFor(it) } ?: "application/octet-stream",
        onDone = { ok -> note = if (ok) "Saved." else "Not saved." },
    )
    val folderSaver = rememberFolderSaver { count -> note = if (count > 0) "Saved $count file(s)." else "Not saved." }
    val textSaver = rememberFileSaver("text/plain") { ok -> note = if (ok) "Saved." else "Not saved." }

    Spacer(Modifier.height(16.dp))
    BrutalGlassCard(
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth(),
        elevationOffset = 3.dp,
        cornerRadius = 22.dp,
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(result.message, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                result.documentId?.let { id ->
                    StudioPrimaryButton(text = "Open", onClick = { onOpenDocument(id) })
                }
                if (result.files.isNotEmpty()) {
                    StudioSecondaryButton(text = "Share", onClick = {
                        if (result.files.size == 1 && result.shareName != null) {
                            Sharing.shareFile(context, result.files[0], result.shareName)
                        } else {
                            Sharing.shareFiles(context, result.files)
                        }
                    })
                    StudioSecondaryButton(
                        text = if (result.files.size == 1) "Save…" else "Save to folder…",
                        onClick = {
                            if (result.files.size == 1) {
                                fileSaver(result.files[0], result.shareName ?: result.files[0].name)
                            } else {
                                folderSaver(result.files)
                            }
                        },
                    )
                }
            }
            note?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
    }
    result.text?.let { text ->
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { Sharing.copyText(context, text) }) { Text("Copy") }
            OutlinedButton(onClick = { Sharing.shareText(context, text) }) { Text("Share") }
            OutlinedButton(onClick = {
                val file = context.toolFile("txt")
                file.writeText(text)
                textSaver(file, (result.shareName ?: "text") + ".txt")
            }) { Text("Save .txt") }
        }
        Spacer(Modifier.height(8.dp))
        BrutalGlassCard(
            modifier = Modifier.fillMaxWidth(),
            elevationOffset = 3.dp,
            cornerRadius = 22.dp,
        ) {
            SelectionContainer {
                Text(
                    text,
                    modifier = Modifier
                        .padding(12.dp)
                        .fillMaxWidth(),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

/** A reorderable list of names, used by Merge and Image to PDF. */
@Composable
fun <T> ReorderList(
    items: List<T>,
    label: (T) -> String,
    onMove: (from: Int, to: Int) -> Unit,
    onRemove: (Int) -> Unit,
) {
    Column {
        items.forEachIndexed { i, item ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("${i + 1}.", modifier = Modifier.padding(end = 8.dp))
                Text(label(item), maxLines = 1, modifier = Modifier.weight(1f))
                IconButton(enabled = i > 0, onClick = { onMove(i, i - 1) }) {
                    Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up")
                }
                IconButton(enabled = i < items.lastIndex, onClick = { onMove(i, i + 1) }) {
                    Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down")
                }
                IconButton(onClick = { onRemove(i) }) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove")
                }
            }
        }
    }
}

@Composable
fun ToolScroll(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) { content() }
}

/** Imports a picked PDF into the library. Returns a message for the person. */
suspend fun importPdfFromUri(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
    val app = context.pocketApp()
    val copy = context.copyToCache(uri, "pdf")
    try {
        if (app.container.pdf.needsPassword(copy)) {
            "That PDF is password protected. Use Tools, Remove password first."
        } else {
            val name = context.displayName(uri).removeSuffix(".pdf").removeSuffix(".PDF")
            app.container.repository.importPdf(copy, name, null)
            "Imported “$name”."
        }
    } catch (e: Exception) {
        e.message ?: "Could not import that PDF."
    } finally {
        copy.delete()
    }
}
