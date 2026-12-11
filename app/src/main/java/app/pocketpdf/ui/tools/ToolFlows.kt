package app.pocketpdf.ui.tools

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.pocketpdf.core.BitmapUtils
import app.pocketpdf.core.Formatters
import app.pocketpdf.core.PageRanges
import app.pocketpdf.core.Sharing
import app.pocketpdf.engine.ocr.OcrLanguage
import app.pocketpdf.engine.pdf.CompressLevel
import app.pocketpdf.engine.pdf.PasswordRequiredException
import app.pocketpdf.engine.pdf.PdfEngine
import app.pocketpdf.engine.pdf.WrongPasswordException
import app.pocketpdf.ui.sign.SignaturePadDialog
import app.pocketpdf.ui.sign.SignatureStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

@Composable
private fun OptionRow(selected: Boolean, label: String, detail: String? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column {
            Text(label)
            if (detail != null) {
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

// ---- Merge ---------------------------------------------------------------------------------

@Composable
fun MergeFlow(onOpenDocument: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.pocketApp()
    val state = rememberToolState()
    val scope = rememberCoroutineScope()
    var sources by remember { mutableStateOf<List<PdfSource>>(emptyList()) }
    var title by remember { mutableStateOf(Formatters.defaultTitle(System.currentTimeMillis(), prefix = "Merged")) }
    var showLibrary by remember { mutableStateOf(false) }

    val files = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                try {
                    val added = withContext(Dispatchers.IO) {
                        uris.map { uri ->
                            val copy = context.copyToCache(uri, "pdf")
                            if (app.container.pdf.needsPassword(copy)) {
                                copy.delete()
                                throw IllegalStateException(
                                    "${context.displayName(uri)} is password protected. Remove its password first.",
                                )
                            }
                            PdfSource(context.displayName(uri), copy)
                        }
                    }
                    sources = sources + added
                } catch (e: Exception) {
                    state.error = e.message ?: "Could not open one of the files."
                }
            }
        }
    }

    ToolScroll {
        Hint("Combine several PDFs into one new document, in the order listed. The originals are not changed.")
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { showLibrary = true }) { Text("Add from library") }
            OutlinedButton(onClick = { files.launch(arrayOf("application/pdf")) }) { Text("Add from files") }
        }
        Spacer(Modifier.height(8.dp))
        ReorderList(
            items = sources,
            label = { it.label },
            onMove = { from, to -> sources = PageRanges.move(sources, from, to) },
            onRemove = { index -> sources = sources.filterIndexed { i, _ -> i != index } },
        )
        SectionTitle("Name")
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        Button(
            enabled = sources.size >= 2 && state.busy == null,
            onClick = {
                val chosen = sources
                state.run("Merging…") {
                    val out = context.toolFile("pdf")
                    try {
                        app.container.pdf.merge(chosen.map { it.file }, out)
                        val name = title.trim().ifEmpty { "Merged" }
                        val id = app.container.repository.importPdf(out, name, null)
                        ToolResult("Merged ${chosen.size} PDFs into “$name”.", documentId = id)
                    } finally {
                        out.delete()
                    }
                }
            },
        ) { Text("Merge") }
        if (sources.size < 2) {
            Spacer(Modifier.height(6.dp))
            Hint("Add at least two PDFs.")
        }
        ToolOutcome(state, onOpenDocument)
    }

    if (showLibrary) {
        LibraryPickerDialog(
            onPick = { doc ->
                showLibrary = false
                sources = sources + PdfSource(doc.title, app.container.repository.pdfFile(doc.id), doc.id)
            },
            onDismiss = { showLibrary = false },
        )
    }
}

// ---- Split ---------------------------------------------------------------------------------

@Composable
fun SplitFlow(onOpenDocument: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.pocketApp()
    val state = rememberToolState()
    val scope = rememberCoroutineScope()
    var source by remember { mutableStateOf<PdfSource?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var everyPage by remember { mutableStateOf(false) }
    var separate by remember { mutableStateOf(false) }
    var rangeText by remember { mutableStateOf("") }

    ToolScroll {
        Hint("Pull pages out of a PDF into new documents. The original is not changed.")
        Spacer(Modifier.height(12.dp))
        SourcePicker(
            source = source,
            onError = { state.error = it },
            onPicked = { picked ->
                source = picked
                state.reset()
                scope.launch {
                    try {
                        pageCount = withContext(Dispatchers.IO) { app.container.pdf.pageCount(picked.file) }
                    } catch (e: Exception) {
                        state.error = e.message ?: "Could not read that PDF."
                    }
                }
            },
        )
        val src = source
        if (src != null && pageCount > 0) {
            Spacer(Modifier.height(8.dp))
            Text("${Formatters.pagesLabel(pageCount)} in this PDF.")
            SectionTitle("How to split")
            OptionRow(!everyPage, "Choose pages", "For example 1-3, 5, 8-$pageCount") { everyPage = false }
            OptionRow(everyPage, "Every page on its own", "One new document per page") { everyPage = true }
            if (!everyPage) {
                OutlinedTextField(
                    value = rangeText,
                    onValueChange = { rangeText = it },
                    label = { Text("Pages") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                OptionRow(!separate, "One document with those pages") { separate = false }
                OptionRow(separate, "A separate document for each range") { separate = true }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                enabled = state.busy == null,
                onClick = {
                    val n = pageCount
                    state.run("Splitting…") {
                        val ranges: List<IntRange> = if (everyPage) {
                            (1..n).map { it..it }
                        } else {
                            PageRanges.parse(rangeText, n)
                                ?: throw IllegalArgumentException("Type page numbers like 1-3, 5, 8-$n.")
                        }
                        val parts: List<List<IntRange>> =
                            if (everyPage || separate) ranges.map { listOf(it) } else listOf(ranges)
                        require(parts.size <= 60) { "That would make ${parts.size} documents. Choose fewer ranges." }
                        var firstId: String? = null
                        for (part in parts) {
                            val out = context.toolFile("pdf")
                            try {
                                app.container.pdf.rearrange(src.file, out, PageRanges.indexes(part))
                                val label = part.joinToString(", ") {
                                    if (it.first == it.last) "${it.first}" else "${it.first}-${it.last}"
                                }
                                val id = app.container.repository.importPdf(out, "${src.baseName} (pages $label)", null)
                                if (firstId == null) firstId = id
                            } finally {
                                out.delete()
                            }
                        }
                        ToolResult("Created ${parts.size} document(s) in your library.", documentId = firstId)
                    }
                },
            ) { Text("Split") }
        }
        ToolOutcome(state, onOpenDocument)
    }
}

// ---- Compress ------------------------------------------------------------------------------

@Composable
fun CompressFlow(onOpenDocument: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.pocketApp()
    val state = rememberToolState()
    var source by remember { mutableStateOf<PdfSource?>(null) }
    var level by remember { mutableStateOf(CompressLevel.Balanced) }

    ToolScroll {
        Hint("Shrinks the pictures inside a PDF. Selectable text is never turned into a picture.")
        Spacer(Modifier.height(12.dp))
        SourcePicker(source = source, onError = { state.error = it }, onPicked = {
            source = it
            state.reset()
        })
        val src = source
        if (src != null) {
            SectionTitle("Strength")
            for (l in CompressLevel.values()) OptionRow(level == l, l.label, l.detail) { level = l }
            Spacer(Modifier.height(12.dp))
            Button(
                enabled = state.busy == null,
                onClick = {
                    val chosen = level
                    state.run("Compressing…") {
                        val out = context.toolFile("pdf")
                        try {
                            val smaller = app.container.pdf.compress(src.file, out, chosen)
                            if (!smaller) {
                                ToolResult("No saving possible: the pictures in this PDF are already small.")
                            } else {
                                val after = out.length()
                                val id = app.container.repository.importPdf(out, "${src.baseName} (compressed)", null)
                                ToolResult(
                                    "${Formatters.fileSize(src.file.length())} to ${Formatters.fileSize(after)}. " +
                                        "Saved as a new document; the original is untouched.",
                                    documentId = id,
                                )
                            }
                        } finally {
                            out.delete()
                        }
                    }
                },
            ) { Text("Compress") }
        }
        ToolOutcome(state, onOpenDocument)
    }
}

// ---- Watermark -----------------------------------------------------------------------------

@Composable
fun WatermarkFlow(onOpenDocument: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.pocketApp()
    val state = rememberToolState()
    var source by remember { mutableStateOf<PdfSource?>(null) }
    var text by remember { mutableStateOf("CONFIDENTIAL") }
    var opacity by remember { mutableFloatStateOf(0.25f) }
    var size by remember { mutableFloatStateOf(64f) }
    var diagonal by remember { mutableStateOf(true) }

    ToolScroll {
        Hint("Stamp text across every page. Saved as a new document.")
        Spacer(Modifier.height(12.dp))
        SourcePicker(source = source, onError = { state.error = it }, onPicked = {
            source = it
            state.reset()
        })
        val src = source
        if (src != null) {
            SectionTitle("Text (Latin letters)")
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            SectionTitle("Opacity")
            Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0.08f..0.8f)
            SectionTitle("Size")
            Slider(value = size, onValueChange = { size = it }, valueRange = 24f..120f)
            OptionRow(diagonal, "Diagonal") { diagonal = true }
            OptionRow(!diagonal, "Straight") { diagonal = false }
            Spacer(Modifier.height(12.dp))
            Button(
                enabled = text.isNotBlank() && state.busy == null,
                onClick = {
                    val options = PdfEngine.WatermarkOptions(text.trim(), opacity, size, if (diagonal) 45f else 0f)
                    state.run("Adding watermark…") {
                        val out = context.toolFile("pdf")
                        try {
                            app.container.pdf.watermark(src.file, out, options)
                            val id = app.container.repository.importPdf(out, "${src.baseName} (watermarked)", null)
                            ToolResult("Watermark added. Saved as a new document.", documentId = id)
                        } finally {
                            out.delete()
                        }
                    }
                },
            ) { Text("Add watermark") }
        }
        ToolOutcome(state, onOpenDocument)
    }
}

// ---- PDF to image --------------------------------------------------------------------------

@Composable
fun PdfToImageFlow(onOpenDocument: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.pocketApp()
    val state = rememberToolState()
    var source by remember { mutableStateOf<PdfSource?>(null) }
    var png by remember { mutableStateOf(false) }
    var dpi by remember { mutableIntStateOf(150) }

    ToolScroll {
        Hint("Turn every page into a picture you can share or save.")
        Spacer(Modifier.height(12.dp))
        SourcePicker(source = source, onError = { state.error = it }, onPicked = {
            source = it
            state.reset()
        })
        val src = source
        if (src != null) {
            SectionTitle("Format")
            OptionRow(!png, "JPG", "Smaller files") { png = false }
            OptionRow(png, "PNG", "Sharper text, bigger files") { png = true }
            SectionTitle("Quality")
            for ((value, label) in listOf(72 to "72 dpi, screen", 150 to "150 dpi, good for most uses", 300 to "300 dpi, print")) {
                OptionRow(dpi == value, label) { dpi = value }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                enabled = state.busy == null,
                onClick = {
                    val asPng = png
                    val resolution = dpi
                    state.run("Rendering pages…") {
                        val dir = File(context.cacheDir, "tools/img_${System.nanoTime()}")
                        val images = app.container.pdf.exportImages(
                            src.file, dir, resolution, asPng, Sharing.sanitize(src.baseName),
                        )
                        ToolResult("Created ${images.size} image(s).", files = images)
                    }
                },
            ) { Text("Convert") }
        }
        ToolOutcome(state, onOpenDocument)
    }
}

// ---- PDF to text ---------------------------------------------------------------------------

@Composable
fun PdfToTextFlow(onOpenDocument: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.pocketApp()
    val state = rememberToolState()
    var source by remember { mutableStateOf<PdfSource?>(null) }
    var language by remember { mutableStateOf(app.container.settings.ocrLanguage) }

    ToolScroll {
        Hint(
            "Copies the text out of a PDF. If the PDF is only a picture of a page (a scan), " +
                "the text is read with OCR in the language chosen below.",
        )
        Spacer(Modifier.height(12.dp))
        SourcePicker(source = source, onError = { state.error = it }, onPicked = {
            source = it
            state.reset()
        })
        val src = source
        if (src != null) {
            SectionTitle("Language, if it has to be read from pictures")
            for (l in OcrLanguage.values()) {
                val reason = app.container.ocr.unavailableReason(l)
                OptionRow(
                    selected = language == l,
                    label = l.label,
                    detail = if (reason != null) "Needs its language file (Settings)" else null,
                ) { language = l }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                enabled = state.busy == null,
                onClick = {
                    val lang = language
                    state.run("Reading text…") {
                        val pdf = app.container.pdf
                        val text: String = if (pdf.hasTextLayer(src.file)) {
                            pdf.extractText(src.file)
                        } else {
                            val dir = File(context.cacheDir, "tools/ocr_${System.nanoTime()}")
                            try {
                                val pages = pdf.renderPages(src.file, dir, 2000)
                                val parts = ArrayList<String>()
                                for ((i, file) in pages.withIndex()) {
                                    state.busy = "Reading page ${i + 1} of ${pages.size}…"
                                    parts.add(app.container.ocr.recognizeFile(file, lang))
                                }
                                if (parts.size == 1) {
                                    parts[0]
                                } else {
                                    parts.mapIndexed { i, t -> "— Page ${i + 1} —\n$t" }.joinToString("\n\n")
                                }
                            } finally {
                                dir.deleteRecursively()
                            }
                        }
                        if (text.isBlank()) {
                            ToolResult("No text was found in this PDF.")
                        } else {
                            ToolResult("Found ${text.length} characters.", text = text, shareName = src.baseName)
                        }
                    }
                },
            ) { Text("Extract text") }
        }
        ToolOutcome(state, onOpenDocument)
    }
}

// ---- Image to PDF --------------------------------------------------------------------------

@Composable
fun ImageToPdfFlow(onOpenDocument: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.pocketApp()
    val state = rememberToolState()
    var images by remember { mutableStateOf<List<android.net.Uri>>(emptyList()) }
    var title by remember { mutableStateOf(Formatters.defaultTitle(System.currentTimeMillis(), prefix = "Images")) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        images = images + uris
    }

    ToolScroll {
        Hint("Make one PDF from pictures, one picture per page, in the order listed.")
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = { picker.launch("image/*") }) { Text("Add pictures") }
        Spacer(Modifier.height(8.dp))
        ReorderList(
            items = images,
            label = { context.displayName(it) },
            onMove = { from, to -> images = PageRanges.move(images, from, to) },
            onRemove = { index -> images = images.filterIndexed { i, _ -> i != index } },
        )
        SectionTitle("Name")
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        Button(
            enabled = images.isNotEmpty() && state.busy == null,
            onClick = {
                val chosen = images
                state.run("Building PDF…") {
                    val dir = File(context.cacheDir, "tools/pics_${System.nanoTime()}").apply { mkdirs() }
                    try {
                        val jpgs = ArrayList<File>()
                        for ((i, uri) in chosen.withIndex()) {
                            state.busy = "Reading picture ${i + 1} of ${chosen.size}…"
                            val bitmap = BitmapUtils.decodeUri(context, uri, 3000)
                                ?: throw IllegalStateException("Could not read picture ${i + 1}.")
                            val file = File(dir, Formatters.pageFileName(i + 1))
                            BitmapUtils.saveJpeg(BitmapUtils.flattenOnWhite(bitmap), file, 92)
                            bitmap.recycle()
                            jpgs.add(file)
                        }
                        state.busy = "Building PDF…"
                        val id = app.container.repository.createDocument(title.trim().ifEmpty { "Images" }, null, jpgs)
                        ToolResult("Created a ${Formatters.pagesLabel(jpgs.size)} document.", documentId = id)
                    } finally {
                        dir.deleteRecursively()
                    }
                }
            },
        ) { Text("Create PDF") }
        ToolOutcome(state, onOpenDocument)
    }
}

// ---- Text to PDF ---------------------------------------------------------------------------

@Composable
fun TextToPdfFlow(onOpenDocument: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.pocketApp()
    val state = rememberToolState()
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var title by remember { mutableStateOf(Formatters.defaultTitle(System.currentTimeMillis(), prefix = "Text")) }
    var fontSize by remember { mutableIntStateOf(12) }

    val loader = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    text = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { String(it.readBytes(), Charsets.UTF_8) }.orEmpty()
                    }
                } catch (e: Exception) {
                    state.error = "Could not read that file."
                }
            }
        }
    }

    ToolScroll {
        Hint("Type or paste text, or load a .txt file. Bengali, Hindi and other scripts work too.")
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Text") },
            minLines = 8,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { loader.launch(arrayOf("text/plain")) }) { Text("Load a .txt file") }
        SectionTitle("Text size")
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            for (s in listOf(11, 12, 14)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = fontSize == s, onClick = { fontSize = s })
                    Text("$s pt")
                }
            }
        }
        SectionTitle("Name")
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        Button(
            enabled = text.isNotBlank() && state.busy == null,
            onClick = {
                val body = text
                val size = fontSize.toFloat()
                state.run("Building PDF…") {
                    val out = context.toolFile("pdf")
                    try {
                        app.container.pdf.textToPdf(body, out, size)
                        val id = app.container.repository.importPdf(out, title.trim().ifEmpty { "Text" }, null)
                        ToolResult("Created the PDF.", documentId = id)
                    } finally {
                        out.delete()
                    }
                }
            },
        ) { Text("Create PDF") }
        ToolOutcome(state, onOpenDocument)
    }
}

// ---- Passwords -----------------------------------------------------------------------------

@Composable
fun AddPasswordFlow(onOpenDocument: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.pocketApp()
    val state = rememberToolState()
    var source by remember { mutableStateOf<PdfSource?>(null) }
    var one by remember { mutableStateOf("") }
    var two by remember { mutableStateOf("") }

    ToolScroll {
        Hint("Makes a password-protected copy to share or save. It is not added to the library, because a locked PDF cannot be previewed.")
        Spacer(Modifier.height(12.dp))
        SourcePicker(source = source, onError = { state.error = it }, onPicked = {
            source = it
            state.reset()
        })
        val src = source
        if (src != null) {
            SectionTitle("Password")
            OutlinedTextField(
                value = one,
                onValueChange = { one = it },
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = two,
                onValueChange = { two = it },
                label = { Text("Repeat password") },
                singleLine = true,
                isError = two.isNotEmpty() && one != two,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Hint("If you forget the password the PDF cannot be opened, and nothing here can recover it.")
            Spacer(Modifier.height(12.dp))
            Button(
                enabled = one.isNotEmpty() && one == two && state.busy == null,
                onClick = {
                    val password = one
                    state.run("Protecting…") {
                        val out = context.toolFile("pdf")
                        app.container.pdf.addPassword(src.file, out, password)
                        ToolResult(
                            "Protected copy ready. Share it or save it.",
                            files = listOf(out),
                            shareName = "${src.baseName} (protected).pdf",
                        )
                    }
                },
            ) { Text("Add password") }
        }
        ToolOutcome(state, onOpenDocument)
    }
}

@Composable
fun RemovePasswordFlow(onOpenDocument: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.pocketApp()
    val state = rememberToolState()
    val scope = rememberCoroutineScope()
    var source by remember { mutableStateOf<PdfSource?>(null) }
    var needsPassword by remember { mutableStateOf<Boolean?>(null) }
    var password by remember { mutableStateOf("") }

    ToolScroll {
        Hint(
            "Removes a PDF's password. A PDF that opens without a prompt but blocks copying or printing " +
                "is unlocked straight away. One that asks for a password needs it typed in: nothing here guesses passwords.",
        )
        Spacer(Modifier.height(12.dp))
        SourcePicker(
            source = source,
            allowProtected = true,
            onError = { state.error = it },
            onPicked = { picked ->
                source = picked
                password = ""
                state.reset()
                scope.launch {
                    needsPassword = withContext(Dispatchers.IO) {
                        try {
                            app.container.pdf.needsPassword(picked.file)
                        } catch (e: Exception) {
                            null
                        }
                    }
                }
            },
        )
        val src = source
        if (src != null) {
            Spacer(Modifier.height(8.dp))
            if (needsPassword == true) {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Current password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Hint("This PDF opens without a password, so any restrictions can be removed without one.")
            }
            Spacer(Modifier.height(12.dp))
            Button(
                enabled = state.busy == null && (needsPassword != true || password.isNotEmpty()),
                onClick = {
                    val typed = password
                    state.run("Unlocking…") {
                        val out = context.toolFile("pdf")
                        try {
                            try {
                                app.container.pdf.removePassword(src.file, out, typed.ifEmpty { null })
                            } catch (e: PasswordRequiredException) {
                                throw e
                            } catch (e: WrongPasswordException) {
                                throw e
                            } catch (e: IOException) {
                                throw IllegalStateException(
                                    "This PDF uses a protection Pocket PDF cannot read. Some bank and government PDFs do.",
                                )
                            }
                            val name = "${src.baseName} (unlocked)"
                            val id = app.container.repository.importPdf(out, name, null)
                            val keep = context.toolFile("pdf")
                            out.copyTo(keep, overwrite = true)
                            ToolResult(
                                "Password removed. The unlocked copy is in your library.",
                                files = listOf(keep),
                                documentId = id,
                                shareName = "$name.pdf",
                            )
                        } finally {
                            out.delete()
                        }
                    }
                },
            ) { Text("Remove password") }
        }
        ToolOutcome(state, onOpenDocument)
    }
}

// ---- Signature -----------------------------------------------------------------------------

@Composable
fun SignatureFlow(onOpenDocument: (String) -> Unit) {
    val context = LocalContext.current
    var signature by remember { mutableStateOf(SignatureStore.load(context)) }
    var drawing by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }

    ToolScroll {
        Hint("Draw your signature once. It is stored on this phone as a transparent picture and can be placed on any page.")
        Spacer(Modifier.height(12.dp))
        val sig = signature
        if (sig != null) {
            Image(
                bitmap = sig.asImageBitmap(),
                contentDescription = "Your signature",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .padding(8.dp),
            )
        } else {
            Text("No signature saved yet.")
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { drawing = true }) { Text(if (sig == null) "Draw signature" else "Draw again") }
            if (sig != null) {
                OutlinedButton(onClick = {
                    SignatureStore.delete(context)
                    signature = null
                }) { Text("Delete") }
            }
        }
        SectionTitle("Sign a document")
        Hint("Open a document and choose Sign in its ⋮ menu, or pick one here.")
        Spacer(Modifier.height(8.dp))
        Button(onClick = { picking = true }) { Text("Pick a document") }
    }

    if (drawing) {
        SignaturePadDialog(
            onSaved = {
                signature = it
                drawing = false
            },
            onDismiss = { drawing = false },
        )
    }
    if (picking) {
        LibraryPickerDialog(
            onPick = {
                picking = false
                onOpenDocument(it.id)
            },
            onDismiss = { picking = false },
        )
    }
}
