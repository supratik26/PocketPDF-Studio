package app.pocketpdf.ui.tools

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.pocketpdf.core.PageRanges
import app.pocketpdf.engine.ocr.OcrLanguage
import app.pocketpdf.engine.ocr.OcrWordBox
import app.pocketpdf.engine.pdf.HeaderFooterOptions
import app.pocketpdf.engine.pdf.HorizontalSlot
import app.pocketpdf.engine.pdf.NormRect
import app.pocketpdf.engine.pdf.OfficeConverter
import app.pocketpdf.engine.pdf.PageNumberFormat
import app.pocketpdf.engine.pdf.PdfDirectEditor
import app.pocketpdf.engine.pdf.ProtectionOptions
import app.pocketpdf.engine.pdf.VerticalSlot
import app.pocketpdf.engine.pdf.WatermarkBackgroundOptions
import app.pocketpdf.ui.pocketApp
import app.pocketpdf.ui.theme.BrutalFilterChip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
private fun FlowHint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ToggleLine(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

// ---- Headers, Footers & Page Numbers -------------------------------------------------------

@Composable
fun HeadersFootersFlow(onOpenDocument: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.pocketApp()
    val state = rememberToolState()

    var source by remember { mutableStateOf<PdfSource?>(null) }
    var customText by remember { mutableStateOf("") }
    var includeNum by remember { mutableStateOf(true) }
    var numFormat by remember { mutableStateOf(PageNumberFormat.PageOfTotal) }
    var vSlot by remember { mutableStateOf(VerticalSlot.Bottom) }
    var hSlot by remember { mutableStateOf(HorizontalSlot.Center) }
    var startNumText by remember { mutableStateOf("1") }
    var pageRangeText by remember { mutableStateOf("") }

    ToolScroll {
        FlowHint("Batch add customizable page numbers, headers, or footers. Supports {page}, {total}, and {date} tokens.")
        Spacer(Modifier.height(12.dp))
        SourcePicker(source, onPicked = { source = it; state.reset() }, onError = { state.error = it })

        SectionTitle("Text (optional)")
        OutlinedTextField(
            value = customText,
            onValueChange = { customText = it },
            placeholder = { Text("e.g. Confidential · {date}") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(8.dp))
        ToggleLine("Include page numbers", includeNum) { includeNum = it }

        if (includeNum) {
            SectionTitle("Number format")
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                PageNumberFormat.entries.forEach { fmt ->
                    BrutalFilterChip(selected = numFormat == fmt, label = fmt.label, onClick = { numFormat = fmt })
                }
            }
        }

        SectionTitle("Position")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VerticalSlot.entries.forEach { v ->
                BrutalFilterChip(selected = vSlot == v, label = v.label, onClick = { vSlot = v })
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HorizontalSlot.entries.forEach { h ->
                BrutalFilterChip(selected = hSlot == h, label = h.label, onClick = { hSlot = h })
            }
        }

        SectionTitle("Start number & page range")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = startNumText,
                onValueChange = { startNumText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Start #") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = pageRangeText,
                onValueChange = { pageRangeText = it },
                label = { Text("Pages (blank = all)") },
                placeholder = { Text("1-5, 8") },
                singleLine = true,
                modifier = Modifier.weight(2f),
            )
        }

        Spacer(Modifier.height(14.dp))
        Button(
            enabled = source != null && (includeNum || customText.isNotBlank()) && state.busy == null,
            onClick = {
                val src = source ?: return@Button
                state.run("Applying headers & footers…") {
                    val out = context.toolFile("pdf")
                    try {
                        val total = app.container.pdf.pageCount(src.file)
                        val indexes = if (pageRangeText.isBlank()) null else {
                            val parsed = PageRanges.parse(pageRangeText, total)
                                ?: throw IllegalArgumentException("Invalid page range (1–$total).")
                            PageRanges.indexes(parsed)
                        }
                        PdfDirectEditor.applyHeadersFooters(
                            src = src.file,
                            out = out,
                            options = HeaderFooterOptions(
                                customText = customText,
                                includePageNumber = includeNum,
                                pageNumberFormat = numFormat,
                                startNumber = startNumText.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                                verticalSlot = vSlot,
                                horizontalSlot = hSlot,
                                pageIndexes = indexes,
                            ),
                        )
                        val id = app.container.repository.importPdf(out, "${src.baseName} (Numbered)", null)
                        ToolResult("Created numbered PDF in library.", documentId = id)
                    } finally {
                        out.delete()
                    }
                }
            },
        ) { Text("Apply to PDF") }
        ToolOutcome(state, onOpenDocument)
    }
}

// ---- Watermarks (Text/Image/Tiled) & Page Backgrounds --------------------------------------

@Composable
fun WatermarkAndBgFlow(onOpenDocument: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.pocketApp()
    val state = rememberToolState()
    val scope = rememberCoroutineScope()

    var source by remember { mutableStateOf<PdfSource?>(null) }
    var wmText by remember { mutableStateOf("CONFIDENTIAL") }
    var wmImage by remember { mutableStateOf<File?>(null) }
    var opacity by remember { mutableFloatStateOf(0.25f) }
    var angle by remember { mutableFloatStateOf(45f) }
    var tiled by remember { mutableStateOf(false) }
    var bgColorChoice by remember { mutableStateOf<Int?>(null) }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                wmImage = withContext(Dispatchers.IO) { context.copyToCache(uri, "png") }
            }
        }
    }

    val bgChoices = listOf(
        "None" to null,
        "Cream" to 0xFFF7F2E4.toInt(),
        "Sage" to 0xFFEAF3EC.toInt(),
        "Butter" to 0xFFFBF5DA.toInt(),
        "Mist" to 0xFFEBF0F7.toInt(),
    )

    ToolScroll {
        FlowHint("Add single or tiled text/image watermarks and tint page backgrounds behind content.")
        Spacer(Modifier.height(12.dp))
        SourcePicker(source, onPicked = { source = it; state.reset() }, onError = { state.error = it })

        SectionTitle("Watermark text (or leave blank for image)")
        OutlinedTextField(
            value = wmText,
            onValueChange = { wmText = it },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { pickImage.launch("image/*") }) {
                Text(if (wmImage == null) "Pick watermark image" else "Change image")
            }
            if (wmImage != null) {
                OutlinedButton(onClick = { wmImage = null }) { Text("Clear image") }
            }
        }

        SectionTitle("Opacity (${(opacity * 100).toInt()}%)")
        Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0.08f..0.85f)

        SectionTitle("Angle (${angle.toInt()}°)")
        Slider(value = angle, onValueChange = { angle = it }, valueRange = 0f..90f)

        ToggleLine("Tile watermark pattern across page", tiled) { tiled = it }

        SectionTitle("Page background tint")
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            bgChoices.forEach { (label, argb) ->
                BrutalFilterChip(selected = bgColorChoice == argb, label = label, onClick = { bgColorChoice = argb })
            }
        }

        Spacer(Modifier.height(14.dp))
        Button(
            enabled = source != null && (wmText.isNotBlank() || wmImage != null || bgColorChoice != null) && state.busy == null,
            onClick = {
                val src = source ?: return@Button
                state.run("Applying watermark & background…") {
                    val out = context.toolFile("pdf")
                    try {
                        PdfDirectEditor.applyWatermarkAndBackground(
                            src = src.file,
                            out = out,
                            options = WatermarkBackgroundOptions(
                                watermarkText = wmText,
                                watermarkImage = wmImage,
                                opacity = opacity,
                                angleDegrees = angle,
                                tiled = tiled,
                                backgroundColorArgb = bgColorChoice,
                            ),
                        )
                        val id = app.container.repository.importPdf(out, "${src.baseName} (Styled)", null)
                        ToolResult("Created styled PDF in library.", documentId = id)
                    } finally {
                        out.delete()
                    }
                }
            },
        ) { Text("Apply") }
        ToolOutcome(state, onOpenDocument)
    }
}

// ---- Extract Embedded Images ---------------------------------------------------------------

@Composable
fun ExtractImagesFlow(onOpenDocument: (String) -> Unit) {
    val context = LocalContext.current
    val state = rememberToolState()
    var source by remember { mutableStateOf<PdfSource?>(null) }

    ToolScroll {
        FlowHint("Extract all embedded images from a PDF at their original resolution.")
        Spacer(Modifier.height(12.dp))
        SourcePicker(source, onPicked = { source = it; state.reset() }, onError = { state.error = it })
        Spacer(Modifier.height(14.dp))
        Button(
            enabled = source != null && state.busy == null,
            onClick = {
                val src = source ?: return@Button
                state.run("Extracting embedded images…") {
                    val outDir = File(context.cacheDir, "extract_${System.nanoTime()}").apply { mkdirs() }
                    val images = PdfDirectEditor.extractEmbeddedImages(src.file, outDir)
                    if (images.isEmpty()) {
                        outDir.deleteRecursively()
                        ToolResult("No embedded images were found in this PDF.")
                    } else {
                        ToolResult(
                            message = "Extracted ${images.size} image(s).",
                            files = images,
                            shareName = if (images.size == 1) "${src.baseName}_image.png" else null,
                        )
                    }
                }
            },
        ) { Text("Extract images") }
        ToolOutcome(state, onOpenDocument)
    }
}

// ---- Repair Damaged PDF --------------------------------------------------------------------

@Composable
fun RepairPdfFlow(onOpenDocument: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.pocketApp()
    val state = rememberToolState()
    var source by remember { mutableStateOf<PdfSource?>(null) }

    ToolScroll {
        FlowHint("Rebuild broken cross-reference tables and stream wrappers to recover damaged PDFs.")
        Spacer(Modifier.height(12.dp))
        SourcePicker(source, onPicked = { source = it; state.reset() }, onError = { state.error = it }, allowProtected = true)
        Spacer(Modifier.height(14.dp))
        Button(
            enabled = source != null && state.busy == null,
            onClick = {
                val src = source ?: return@Button
                state.run("Repairing PDF structure…") {
                    val out = context.toolFile("pdf")
                    try {
                        PdfDirectEditor.repairPdf(src.file, out)
                        val id = app.container.repository.importPdf(out, "${src.baseName} (Repaired)", null)
                        ToolResult("PDF repaired and imported into Library.", documentId = id)
                    } finally {
                        out.delete()
                    }
                }
            },
        ) { Text("Repair PDF") }
        ToolOutcome(state, onOpenDocument)
    }
}

// ---- Searchable OCR PDF --------------------------------------------------------------------

@Composable
fun SearchableOcrFlow(onOpenDocument: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.pocketApp()
    val state = rememberToolState()
    var source by remember { mutableStateOf<PdfSource?>(null) }
    var language by remember { mutableStateOf(app.container.settings.ocrLanguage) }

    ToolScroll {
        FlowHint("Run on-device OCR on scanned pages and embed an invisible searchable & selectable text layer directly into the PDF.")
        Spacer(Modifier.height(12.dp))
        SourcePicker(source, onPicked = { source = it; state.reset() }, onError = { state.error = it })

        SectionTitle("OCR Language")
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            OcrLanguage.entries.forEach { lang ->
                BrutalFilterChip(
                    selected = language == lang,
                    label = lang.label,
                    onClick = { language = lang },
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Button(
            enabled = source != null && state.busy == null,
            onClick = {
                val src = source ?: return@Button
                state.run("Running OCR & embedding text layer…") {
                    val renderDir = File(context.cacheDir, "ocr_pages_${System.nanoTime()}").apply { mkdirs() }
                    val out = context.toolFile("pdf")
                    try {
                        val images = app.container.pdf.renderPages(src.file, renderDir, maxEdge = 2000)
                        val wordMap = HashMap<Int, List<OcrWordBox>>()
                        val sizeMap = HashMap<Int, Pair<Int, Int>>()
                        images.forEachIndexed { idx, imgFile ->
                            val bmp = BitmapFactory.decodeFile(imgFile.absolutePath) ?: return@forEachIndexed
                            try {
                                sizeMap[idx] = bmp.width to bmp.height
                                wordMap[idx] = app.container.ocr.recognizeWordBoxes(bmp, language)
                            } finally {
                                bmp.recycle()
                            }
                        }
                        PdfDirectEditor.embedSearchableOcrLayer(src.file, out, wordMap, sizeMap)
                        val id = app.container.repository.importPdf(out, "${src.baseName} (Searchable)", null)
                        val wordCount = wordMap.values.sumOf { it.size }
                        ToolResult("Embedded $wordCount searchable words across ${images.size} page(s).", documentId = id)
                    } finally {
                        renderDir.deleteRecursively()
                        out.delete()
                    }
                }
            },
        ) { Text("Create Searchable PDF") }
        ToolOutcome(state, onOpenDocument)
    }
}

// ---- Format Conversions: From PDF (.docx, .xlsx, .pptx, Long Image) ------------------------

enum class FromPdfFormat(val label: String, val ext: String) {
    Docx("Word (.docx)", "docx"),
    Xlsx("Excel (.xlsx)", "xlsx"),
    Pptx("PowerPoint (.pptx)", "pptx"),
    LongImage("Long Stitched Image (.jpg)", "jpg"),
}

@Composable
fun PdfToOfficeOrLongFlow(initialFormat: FromPdfFormat, onOpenDocument: (String) -> Unit) {
    val context = LocalContext.current
    val state = rememberToolState()
    var source by remember { mutableStateOf<PdfSource?>(null) }
    var format by remember { mutableStateOf(initialFormat) }

    ToolScroll {
        FlowHint("Convert PDF pages into editable Office documents or a single vertical stitched image.")
        Spacer(Modifier.height(12.dp))
        SourcePicker(source, onPicked = { source = it; state.reset() }, onError = { state.error = it })

        SectionTitle("Output format")
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            FromPdfFormat.entries.forEach { fmt ->
                BrutalFilterChip(selected = format == fmt, label = fmt.label, onClick = { format = fmt })
            }
        }

        Spacer(Modifier.height(14.dp))
        Button(
            enabled = source != null && state.busy == null,
            onClick = {
                val src = source ?: return@Button
                state.run("Converting to ${format.ext.uppercase()}…") {
                    val out = context.toolFile(format.ext)
                    when (format) {
                        FromPdfFormat.Docx -> OfficeConverter.pdfToDocx(src.file, out)
                        FromPdfFormat.Xlsx -> OfficeConverter.pdfToXlsx(src.file, out)
                        FromPdfFormat.Pptx -> OfficeConverter.pdfToPptx(src.file, out)
                        FromPdfFormat.LongImage -> OfficeConverter.pdfToLongStitchedImage(src.file, out)
                    }
                    ToolResult(
                        message = "Converted to ${format.label}.",
                        files = listOf(out),
                        shareName = "${src.baseName}.${format.ext}",
                    )
                }
            },
        ) { Text("Convert") }
        ToolOutcome(state, onOpenDocument)
    }
}

// ---- Office (.docx / .xlsx / .pptx) -> PDF -------------------------------------------------

@Composable
fun OfficeToPdfFlow(onOpenDocument: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.pocketApp()
    val state = rememberToolState()
    val scope = rememberCoroutineScope()

    var pickedName by remember { mutableStateOf<String?>(null) }
    var pickedFile by remember { mutableStateOf<File?>(null) }
    var pickedExt by remember { mutableStateOf("docx") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val name = context.displayName(uri)
                val ext = name.substringAfterLast('.', "").lowercase()
                if (ext !in setOf("docx", "xlsx", "pptx")) {
                    state.error = "Choose a .docx, .xlsx, or .pptx file."
                    return@launch
                }
                val copy = withContext(Dispatchers.IO) { context.copyToCache(uri, ext) }
                pickedName = name
                pickedFile = copy
                pickedExt = ext
                state.reset()
            }
        }
    }

    ToolScroll {
        FlowHint("Convert Word (.docx), Excel (.xlsx), or PowerPoint (.pptx) files into PDFs.")
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = {
            picker.launch(
                arrayOf(
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                ),
            )
        }) {
            Text(pickedName ?: "Choose Office file (.docx, .xlsx, .pptx)")
        }

        Spacer(Modifier.height(14.dp))
        Button(
            enabled = pickedFile != null && state.busy == null,
            onClick = {
                val file = pickedFile ?: return@Button
                val title = (pickedName ?: "Document").substringBeforeLast('.')
                state.run("Converting to PDF…") {
                    val out = context.toolFile("pdf")
                    try {
                        OfficeConverter.officeToPdf(file, pickedExt, out)
                        val id = app.container.repository.importPdf(out, title, null)
                        ToolResult("Converted “$title” to PDF.", documentId = id)
                    } finally {
                        out.delete()
                    }
                }
            },
        ) { Text("Convert to PDF") }
        ToolOutcome(state, onOpenDocument)
    }
}

// ---- Security: Permissions + AES-256 Encryption --------------------------------------------

@Composable
fun ProtectPermissionsFlow(onOpenDocument: (String) -> Unit) {
    val context = LocalContext.current
    val state = rememberToolState()
    var source by remember { mutableStateOf<PdfSource?>(null) }
    var openPw by remember { mutableStateOf("") }
    var ownerPw by remember { mutableStateOf("") }
    var allowPrint by remember { mutableStateOf(true) }
    var allowCopy by remember { mutableStateOf(false) }
    var allowModify by remember { mutableStateOf(false) }
    var allowAnnotate by remember { mutableStateOf(true) }
    var useAes256 by remember { mutableStateOf(true) }

    ToolScroll {
        FlowHint("Encrypt a PDF with AES-256 / AES-128, set an Open Password, and restrict printing, copying, or editing via an Owner Password.")
        Spacer(Modifier.height(12.dp))
        SourcePicker(source, onPicked = { source = it; state.reset() }, onError = { state.error = it })

        SectionTitle("Passwords")
        OutlinedTextField(
            value = openPw,
            onValueChange = { openPw = it },
            label = { Text("Open password (optional)") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = ownerPw,
            onValueChange = { ownerPw = it },
            label = { Text("Permissions / Owner password") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        SectionTitle("Permissions")
        ToggleLine("Allow printing", allowPrint) { allowPrint = it }
        ToggleLine("Allow copying text & images", allowCopy) { allowCopy = it }
        ToggleLine("Allow editing pages", allowModify) { allowModify = it }
        ToggleLine("Allow annotations & form filling", allowAnnotate) { allowAnnotate = it }
        ToggleLine("Use AES-256 encryption", useAes256) { useAes256 = it }

        Spacer(Modifier.height(14.dp))
        Button(
            enabled = source != null && (openPw.isNotEmpty() || ownerPw.isNotEmpty()) && state.busy == null,
            onClick = {
                val src = source ?: return@Button
                state.run("Encrypting PDF…") {
                    val out = context.toolFile("pdf")
                    PdfDirectEditor.protectWithPermissions(
                        src = src.file,
                        out = out,
                        options = ProtectionOptions(
                            openPassword = openPw,
                            ownerPassword = ownerPw,
                            allowPrint = allowPrint,
                            allowCopy = allowCopy,
                            allowModify = allowModify,
                            allowAnnotate = allowAnnotate,
                            useAes256 = useAes256,
                        ),
                    )
                    ToolResult(
                        message = "Protected copy created (${if (useAes256) "AES-256" else "AES-128"}). Share or save it.",
                        files = listOf(out),
                        shareName = "${src.baseName}_protected.pdf",
                    )
                }
            },
        ) { Text("Protect PDF") }
        ToolOutcome(state, onOpenDocument)
    }
}

// ---- PKCS#12 Digital Certificate Signatures ------------------------------------------------

@Composable
fun DigitalSignFlow(onOpenDocument: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.pocketApp()
    val state = rememberToolState()
    val scope = rememberCoroutineScope()

    var source by remember { mutableStateOf<PdfSource?>(null) }
    var p12Name by remember { mutableStateOf<String?>(null) }
    var p12File by remember { mutableStateOf<File?>(null) }
    var p12Pass by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("Approved") }
    var location by remember { mutableStateOf("PocketPDF") }
    var visibleStamp by remember { mutableStateOf(true) }

    val pickCert = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val copy = withContext(Dispatchers.IO) { context.copyToCache(uri, "p12") }
                p12File = copy
                p12Name = context.displayName(uri)
            }
        }
    }

    ToolScroll {
        FlowHint("Apply a cryptographic PKCS#12 (.p12 / .pfx) digital signature using incremental PDF saving.")
        Spacer(Modifier.height(12.dp))
        SourcePicker(source, onPicked = { source = it; state.reset() }, onError = { state.error = it })

        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = { pickCert.launch(arrayOf("application/x-pkcs12", "*/*")) }) {
            Text(p12Name ?: "Choose certificate (.p12 / .pfx)")
        }

        SectionTitle("Certificate details")
        OutlinedTextField(
            value = p12Pass,
            onValueChange = { p12Pass = it },
            label = { Text("Certificate passphrase") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text("Reason") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = location,
                onValueChange = { location = it },
                label = { Text("Location") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(6.dp))
        ToggleLine("Place visible signature stamp on Page 1", visibleStamp) { visibleStamp = it }

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = source != null && p12File != null && state.busy == null,
                onClick = {
                    val src = source ?: return@Button
                    val cert = p12File ?: return@Button
                    state.run("Signing PDF…") {
                        val out = context.toolFile("pdf")
                        try {
                            PdfDirectEditor.signWithPkcs12(
                                src = src.file,
                                out = out,
                                p12File = cert,
                                p12Password = p12Pass,
                                reason = reason,
                                location = location,
                                visiblePageIndex = if (visibleStamp) 0 else null,
                                visibleRectNorm = if (visibleStamp) NormRect(0.60f, 0.85f, 0.94f, 0.94f) else null,
                            )
                            val id = app.container.repository.importPdf(out, "${src.baseName} (Signed)", null)
                            ToolResult("Digitally signed and saved to Library.", documentId = id)
                        } finally {
                            out.delete()
                        }
                    }
                },
            ) { Text("Sign PDF") }

            OutlinedButton(
                enabled = source != null && state.busy == null,
                onClick = {
                    val src = source ?: return@OutlinedButton
                    state.run("Inspecting signatures…") {
                        val sigs = PdfDirectEditor.inspectSignatures(src.file)
                        if (sigs.isEmpty()) {
                            ToolResult("No digital certificate signatures found in this PDF.")
                        } else {
                            val summary = sigs.mapIndexed { i, s ->
                                "${i + 1}. ${s.signerName} (${if (s.validIntegrity) "VALID" else "UNVERIFIED"}) — ${s.reason}"
                            }.joinToString("\n")
                            ToolResult("Found ${sigs.size} signature(s).", text = summary)
                        }
                    }
                },
            ) { Text("Verify") }
        }
        ToolOutcome(state, onOpenDocument)
    }
}

// ---- Web / Cloud URL Download & Import -----------------------------------------------------

@Composable
fun RemoteUrlFlow(onOpenDocument: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.pocketApp()
    val state = rememberToolState()
    var urlText by remember { mutableStateOf("") }

    ToolScroll {
        FlowHint("Download a PDF, Office document (.docx/.xlsx/.pptx), or image directly from an HTTPS link, Google Drive share link, or Dropbox link.")
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = urlText,
            onValueChange = { urlText = it },
            label = { Text("Web or Cloud URL") },
            placeholder = { Text("https://…") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(14.dp))
        Button(
            enabled = urlText.isNotBlank() && state.busy == null,
            onClick = {
                val url = urlText.trim()
                state.run("Downloading from URL…") {
                    val dl = app.container.urlFetcher.download(url)
                    val outPdf = context.toolFile("pdf")
                    try {
                        val id = when (dl.extension) {
                            "pdf" -> app.container.repository.importPdf(dl.file, dl.suggestedName, null)
                            "docx", "xlsx", "pptx" -> {
                                OfficeConverter.officeToPdf(dl.file, dl.extension, outPdf)
                                app.container.repository.importPdf(outPdf, dl.suggestedName, null)
                            }
                            "txt" -> {
                                app.container.pdf.textToPdf(dl.file.readText(), outPdf)
                                app.container.repository.importPdf(outPdf, dl.suggestedName, null)
                            }
                            "jpg", "png" -> {
                                app.container.pdf.imagesToPdf(listOf(dl.file), outPdf)
                                app.container.repository.importPdf(outPdf, dl.suggestedName, null)
                            }
                            else -> app.container.repository.importPdf(dl.file, dl.suggestedName, null)
                        }
                        ToolResult("Imported “${dl.suggestedName}” into Library.", documentId = id)
                    } finally {
                        dl.file.delete()
                        outPdf.delete()
                    }
                }
            },
        ) { Text("Download & Open") }
        ToolOutcome(state, onOpenDocument)
    }
}
