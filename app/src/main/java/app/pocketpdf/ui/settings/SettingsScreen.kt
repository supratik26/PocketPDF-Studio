package app.pocketpdf.ui.settings

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pocketpdf.BuildConfig
import app.pocketpdf.PocketPdfApp
import app.pocketpdf.core.Formatters
import app.pocketpdf.core.PageTransition
import app.pocketpdf.core.ReadingTheme
import app.pocketpdf.core.Sharing
import app.pocketpdf.data.db.DocumentEntity
import app.pocketpdf.data.repo.LibraryFilter
import app.pocketpdf.engine.ocr.OcrKind
import app.pocketpdf.engine.ocr.OcrLanguage
import app.pocketpdf.engine.scan.ScanFilter
import app.pocketpdf.core.ThemeMode
import app.pocketpdf.ui.theme.BrutalFilterChip
import app.pocketpdf.ui.theme.BrutalGlassBackdrop
import app.pocketpdf.ui.theme.BrutalGlassCard
import app.pocketpdf.ui.theme.BrutalSectionHeader
import app.pocketpdf.ui.theme.PastelRose
import app.pocketpdf.ui.theme.StudioPrimaryButton
import app.pocketpdf.ui.theme.StudioSecondaryButton
import app.pocketpdf.ui.theme.appBarColors
import app.pocketpdf.ui.theme.hairlineBorder
import app.pocketpdf.ui.theme.studioCoral
import app.pocketpdf.ui.theme.studioCoralSoft
import app.pocketpdf.ui.theme.studioSage
import app.pocketpdf.ui.viewer.ReadingThemes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: (() -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") onOpenDocument: (String) -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val app = context.applicationContext as PocketPdfApp
    val settings = app.container.settings
    val ocr = app.container.ocr
    val repo = app.container.repository
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    val themeMode by settings.theme.collectAsStateWithLifecycle()
    val pageTransition by settings.pageTransition.collectAsStateWithLifecycle()
    val readingTheme by settings.readingTheme.collectAsStateWithLifecycle()
    val flipSoundEnabled by settings.flipSoundEnabled.collectAsStateWithLifecycle()
    val hapticEnabled by settings.hapticEnabled.collectAsStateWithLifecycle()
    val twoPageMode by settings.twoPageMode.collectAsStateWithLifecycle()
    val reduceMotion by settings.reduceMotion.collectAsStateWithLifecycle()

    val activeDocs by repo.observeDocuments(LibraryFilter.All, null, "")
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val trashedDocs by repo.observeDocuments(LibraryFilter.Trash, null, "")
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var filter by remember { mutableStateOf(settings.defaultFilter) }
    var language by remember { mutableStateOf(settings.ocrLanguage) }
    var languageVersion by remember { mutableIntStateOf(0) }
    var working by remember { mutableStateOf<String?>(null) }
    var pendingLanguage by remember { mutableStateOf<OcrLanguage?>(null) }
    var trashExpanded by remember { mutableStateOf(true) }
    var confirmEmptyTrash by remember { mutableStateOf(false) }
    var confirmDeleteDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var showPrivacyPolicy by remember { mutableStateOf(false) }
    var showContactUs by remember { mutableStateOf(false) }

    fun say(message: String) {
        scope.launch { snackbar.showSnackbar(message) }
    }

    val languageFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val target = pendingLanguage
        pendingLanguage = null
        if (uri != null && target != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { ocr.installTrainedData(uri, target) }
                    languageVersion++
                    say("${target.label} is ready.")
                } catch (e: Exception) {
                    say(e.message ?: "Could not use that file.")
                }
            }
        }
    }

    val exportBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            scope.launch {
                working = "Writing backup…"
                try {
                    val count = app.container.backup.export(uri)
                    say("Backed up $count document(s).")
                } catch (e: Exception) {
                    say(e.message ?: "The backup failed.")
                } finally {
                    working = null
                }
            }
        }
    }
    val restoreBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                working = "Restoring… this renders every page, so it can take a while."
                try {
                    val count = app.container.backup.restore(uri)
                    say(if (count == 0) "Nothing new to restore." else "Restored $count document(s).")
                } catch (e: Exception) {
                    say(e.message ?: "The restore failed.")
                } finally {
                    working = null
                }
            }
        }
    }

    val activeBytes = remember(activeDocs) { activeDocs.sumOf { it.sizeBytes } }
    val trashBytes = remember(trashedDocs) { trashedDocs.sumOf { it.sizeBytes } }
    val tessBytes = remember(languageVersion) {
        val dir = File(context.filesDir, "tessdata")
        if (dir.exists()) dir.walkTopDown().filter { it.isFile }.sumOf { it.length() } else 0L
    }

    val scheme = MaterialTheme.colorScheme
    BrutalGlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                Column {
                    TopAppBar(
                        title = { Text("Settings", style = MaterialTheme.typography.titleLarge) },
                        navigationIcon = {
                            if (onBack != null) {
                                IconButton(onClick = onBack) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                                }
                            }
                        },
                        colors = appBarColors(),
                    )
                    HorizontalDivider(thickness = 1.dp, color = scheme.hairlineBorder)
                }
            },
            bottomBar = bottomBar,
        ) { inner ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .displayCutoutPadding(),
                contentAlignment = Alignment.TopCenter,
            ) {
            Column(
                Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 116.dp),
            ) {
                // ---- Trash & Recovery ------------------------------------------------------
                BrutalSectionHeader(
                    indexTag = "",
                    title = "Trash & Recovery",
                    modifier = Modifier.padding(bottom = 10.dp),
                )
                BrutalGlassCard(
                    containerColor = if (trashedDocs.isNotEmpty()) scheme.studioCoralSoft else scheme.surface,
                    elevationOffset = 2.5.dp,
                    cornerRadius = 22.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { trashExpanded = !trashExpanded },
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Trash Bin (${trashedDocs.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    if (trashedDocs.isEmpty()) {
                                        "Empty · Auto-purged after 30 days"
                                    } else {
                                        "${Formatters.fileSize(trashBytes)} · Auto-purged after 30 days"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                            if (trashedDocs.isNotEmpty()) {
                                StudioSecondaryButton(
                                    text = "Empty",
                                    contentColor = scheme.studioCoral,
                                    onClick = { confirmEmptyTrash = true },
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Icon(
                                imageVector = if (trashExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Toggle trash list",
                            )
                        }
                        if (trashExpanded && trashedDocs.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                trashedDocs.forEach { doc ->
                                    val daysLeft = doc.deletedAt?.let {
                                        Formatters.trashLabel(Formatters.trashDaysLeft(it, System.currentTimeMillis()))
                                    } ?: "Trashed"
                                    BrutalGlassCard(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        elevationOffset = 1.5.dp,
                                        cornerRadius = 16.dp,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    doc.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    "$daysLeft · ${Formatters.fileSize(doc.sizeBytes)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = scheme.onSurfaceVariant,
                                                )
                                            }
                                            IconButton(onClick = {
                                                scope.launch {
                                                    repo.restore(doc.id)
                                                    say("Restored “${doc.title}”.")
                                                }
                                            }) {
                                                Icon(Icons.Filled.Restore, contentDescription = "Restore")
                                            }
                                            IconButton(onClick = { confirmDeleteDoc = doc }) {
                                                Icon(
                                                    Icons.Filled.DeleteForever,
                                                    contentDescription = "Delete forever",
                                                    tint = scheme.error,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))

                // ---- Appearance ------------------------------------------------------------
                Group("Appearance") {
                    Text(
                        "App theme",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 6.dp),
                    ) {
                        for (mode in ThemeMode.entries) {
                            BrutalFilterChip(
                                selected = themeMode == mode,
                                label = mode.label,
                                onClick = { settings.setTheme(mode) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = scheme.hairlineBorder)
                    Spacer(Modifier.height(4.dp))
                    ToggleRow(
                        title = "Reduce motion",
                        subtitle = "Minimise slide and spring travel across screens and panels",
                        checked = reduceMotion,
                        onCheckedChange = { settings.setReduceMotion(it) },
                    )
                }

                // ---- Storage Breakdown -----------------------------------------------------
                Group("Storage") {
                    StorageBreakdownBar(
                        activeBytes = activeBytes,
                        trashBytes = trashBytes,
                        ocrBytes = tessBytes,
                    )
                }

                // ---- PDF Reader (Visual Swatches) ------------------------------------------
                Group("PDF reader") {
                    Text(
                        "Paper reading theme",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        for (rt in ReadingTheme.entries) {
                            val selected = readingTheme == rt
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = ReadingThemes.swatchColor(rt),
                                contentColor = ReadingThemes.swatchTextColor(rt),
                                border = BorderStroke(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) scheme.primary else scheme.hairlineBorder,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { settings.setReadingTheme(rt) },
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                                ) {
                                    Text("Aa", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        rt.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Page transition",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        for (tr in PageTransition.entries) {
                            BrutalFilterChip(
                                selected = pageTransition == tr,
                                label = tr.label,
                                onClick = { settings.setPageTransition(tr) },
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(4.dp))

                    ToggleRow(
                        title = "Two-page reading",
                        subtitle = "Show two pages side by side on landscape or wide screens",
                        checked = twoPageMode,
                        onCheckedChange = { settings.setTwoPageMode(it) },
                    )
                    ToggleRow(
                        title = "Page flip sound",
                        subtitle = "Subtle paper sound during 3D page turns",
                        checked = flipSoundEnabled,
                        onCheckedChange = { settings.setFlipSoundEnabled(it) },
                    )
                    ToggleRow(
                        title = "Haptic feedback",
                        subtitle = "Subtle vibration when turning pages",
                        checked = hapticEnabled,
                        onCheckedChange = { settings.setHapticEnabled(it) },
                    )
                }

                // ---- 04: Scan Filter -------------------------------------------------------
                Group("New scans start with the filter", indexTag = "04") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        for (f in ScanFilter.values()) {
                            BrutalFilterChip(
                                selected = filter == f,
                                label = f.label,
                                onClick = {
                                    filter = f
                                    settings.defaultFilter = f
                                },
                            )
                        }
                    }
                }

                // ---- 05: Text recognition (OCR) --------------------------------------------
                Group("Text recognition (OCR)", indexTag = "05") {
                    Text(
                        "Default language",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    for (l in OcrLanguage.values()) {
                        Choice(language == l, l.label) {
                            language = l
                            settings.ocrLanguage = l
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "English and Hindi, Marathi, Sanskrit (Devanagari) are built in. Bengali, Tamil, Telugu, " +
                            "Gujarati, Kannada, Malayalam and Urdu need one small language file each. Tap Download to fetch " +
                            "it directly or Import a local .traineddata file.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    if (languageVersion >= 0) {
                        for (l in OcrLanguage.values().filter { it.kind == OcrKind.Tesseract }) {
                            val installed = ocr.isInstalled(l)
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(l.label)
                                    Text(
                                        if (installed) "Installed" else "Not installed (${l.tessCode}.traineddata)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (installed) {
                                    TextButton(onClick = {
                                        ocr.removeTrainedData(l)
                                        languageVersion++
                                    }) { Text("Remove") }
                                } else {
                                    Row {
                                        TextButton(
                                            enabled = working == null,
                                            onClick = {
                                                scope.launch {
                                                    working = "Downloading ${l.label}…"
                                                    try {
                                                        app.container.tessDownloader.download(l)
                                                        languageVersion++
                                                        say("${l.label} downloaded and ready.")
                                                    } catch (e: Exception) {
                                                        say(e.message ?: "Download failed.")
                                                    } finally {
                                                        working = null
                                                    }
                                                }
                                            },
                                        ) { Text("Download") }
                                        TextButton(onClick = {
                                            pendingLanguage = l
                                            languageFile.launch(arrayOf("*/*"))
                                        }) { Text("Import") }
                                    }
                                }
                            }
                        }
                    }
                }

                // ---- 06: Backup ------------------------------------------------------------
                Group("Backup", indexTag = "06") {
                    Text(
                        "A backup is one zip with your folders, titles, favourites and every PDF. Trash is not included. " +
                            "Keep the zip somewhere safe, such as Drive or an SD card.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        StudioSecondaryButton(
                            text = "Back up library",
                            enabled = working == null,
                            onClick = {
                                exportBackup.launch(
                                    "PocketPDF backup " + Formatters.defaultTitle(System.currentTimeMillis(), prefix = "").trim() + ".zip",
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                        StudioSecondaryButton(
                            text = "Restore backup",
                            enabled = working == null,
                            onClick = { restoreBackup.launch(arrayOf("application/zip", "application/octet-stream")) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    working?.let {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.padding(end = 12.dp))
                            Text(it, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                // ---- 07: About & Legal -----------------------------------------------------
                Group("About & Legal", indexTag = "07") {
                    Text("Pocket PDF ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Local-first PDF toolkit with optional internet access for downloading remote/cloud links and OCR language packs. No ads, no tracking.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        StudioSecondaryButton(
                            text = "Privacy Policy",
                            icon = Icons.Filled.VerifiedUser,
                            onClick = { showPrivacyPolicy = true },
                            modifier = Modifier.weight(1f),
                        )
                        StudioSecondaryButton(
                            text = "Contact Us",
                            icon = Icons.Filled.Email,
                            onClick = { showContactUs = true },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(12.dp))
                    AuthorCreditFooter()
                }
            }
            }
        }
    }

    if (showPrivacyPolicy) {
        PrivacyPolicyDialog(onDismiss = { showPrivacyPolicy = false })
    }

    if (showContactUs) {
        ContactUsDialog(
            onCopied = {
                showContactUs = false
                say("Support info copied to clipboard.")
            },
            onSent = { showContactUs = false },
            onDismiss = { showContactUs = false },
        )
    }

    if (confirmEmptyTrash) {
        AlertDialog(
            onDismissRequest = { confirmEmptyTrash = false },
            shape = MaterialTheme.shapes.extraLarge,
            title = { Text("Empty trash?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("Every document in Trash will be deleted permanently.") },
            confirmButton = {
                StudioPrimaryButton(
                    text = "Empty Trash",
                    containerColor = scheme.studioCoral,
                    contentColor = Color.White,
                    onClick = {
                        confirmEmptyTrash = false
                        scope.launch {
                            repo.emptyTrash()
                            say("Trash emptied.")
                        }
                    },
                )
            },
            dismissButton = { TextButton(onClick = { confirmEmptyTrash = false }) { Text("Cancel") } },
        )
    }

    confirmDeleteDoc?.let { doc ->
        AlertDialog(
            onDismissRequest = { confirmDeleteDoc = null },
            shape = MaterialTheme.shapes.extraLarge,
            title = { Text("Delete “${doc.title}” forever?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("This cannot be undone.") },
            confirmButton = {
                StudioPrimaryButton(
                    text = "Delete",
                    containerColor = scheme.studioCoral,
                    contentColor = Color.White,
                    onClick = {
                        confirmDeleteDoc = null
                        scope.launch {
                            repo.deleteForever(doc.id)
                            say("Deleted permanently.")
                        }
                    },
                )
            },
            dismissButton = { TextButton(onClick = { confirmDeleteDoc = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun StorageBreakdownBar(
    activeBytes: Long,
    trashBytes: Long,
    ocrBytes: Long,
) {
    val total = (activeBytes + trashBytes + ocrBytes).coerceAtLeast(1L)
    val activeFrac = (activeBytes.toFloat() / total).coerceIn(0f, 1f)
    val trashFrac = (trashBytes.toFloat() / total).coerceIn(0f, 1f)
    val ocrFrac = (ocrBytes.toFloat() / total).coerceIn(0f, 1f)

    val scheme = MaterialTheme.colorScheme
    Text(
        "Total used: ${Formatters.fileSize(activeBytes + trashBytes + ocrBytes)}",
        style = MaterialTheme.typography.titleSmall,
    )
    Spacer(Modifier.height(10.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(14.dp)
            .clip(CircleShape)
            .background(scheme.surfaceVariant)
            .border(1.dp, scheme.hairlineBorder, CircleShape),
    ) {
        if (activeFrac > 0.01f) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .weight(activeFrac)
                    .background(scheme.primary),
            )
        }
        if (trashFrac > 0.01f) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .weight(trashFrac)
                    .background(scheme.studioCoral),
            )
        }
        if (ocrFrac > 0.01f) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .weight(ocrFrac)
                    .background(scheme.studioSage),
            )
        }
    }
    Spacer(Modifier.height(10.dp))
    Row(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.horizontalScroll(rememberScrollState()),
    ) {
        StorageLegendItem(scheme.primary, "PDFs", activeBytes)
        StorageLegendItem(scheme.studioCoral, "Trash", trashBytes)
        StorageLegendItem(scheme.studioSage, "OCR", ocrBytes)
    }
}

@Composable
private fun StorageLegendItem(color: Color, label: String, bytes: Long) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            "$label: ${Formatters.fileSize(bytes)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AuthorCreditFooter() {
    BrutalGlassCard(
        containerColor = PastelRose.copy(alpha = 0.35f),
        elevationOffset = 1.dp,
        cornerRadius = 18.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Made with ❤️ by Supratik",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PrivacyPolicyDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text("Privacy Policy", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                Text(
                    "Pocket PDF is designed as a private, offline-first document toolkit.",
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    "1. Local Storage: All scanned pages, PDFs, annotations, signatures, bookmarks, and backups are stored locally in private app storage on your device. Files only leave your device when you explicitly tap Share or Save.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "2. Camera & Media Access: Camera permission is used exclusively when you capture document pages or scan QR codes. Photos and PDFs you pick are processed directly on-device.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "3. Optional Network Requests: Internet access is used only when you explicitly download a file from a Web/Cloud URL or download an optional Tesseract OCR language pack.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "4. Zero Tracking: Pocket PDF contains no ads, no analytics SDKs, and collects no personal data or telemetry.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun ContactUsDialog(
    onCopied: () -> Unit,
    onSent: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var category by remember { mutableStateOf("Feedback") }
    var message by remember { mutableStateOf("") }
    val diagnostics = remember {
        "Pocket PDF v${BuildConfig.VERSION_NAME} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}"
    }

    fun buildPayload(): String = buildString {
        appendLine("[$category] Pocket PDF Support")
        appendLine("Device: $diagnostics")
        appendLine()
        append(message.trim().ifEmpty { "(Write your message here)" })
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text("Contact Us", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    listOf("Feedback", "Bug Report", "Feature Request").forEach { item ->
                        BrutalFilterChip(
                            selected = category == item,
                            label = item,
                            onClick = { category = item },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Message") },
                    placeholder = { Text("Describe your feedback or issue…") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Diagnostics included:\n$diagnostics",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                Sharing.shareText(
                    context = context,
                    text = buildPayload(),
                    subject = "Pocket PDF [$category]",
                )
                onSent()
            }) { Text("Send via App") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    Sharing.copyText(context, buildPayload())
                    onCopied()
                }) { Text("Copy Info") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun Group(title: String, @Suppress("UNUSED_PARAMETER") indexTag: String = "", content: @Composable () -> Unit) {
    BrutalSectionHeader(
        indexTag = "",
        title = title,
        modifier = Modifier.padding(top = 8.dp, bottom = 10.dp),
    )
    BrutalGlassCard(
        modifier = Modifier.fillMaxWidth(),
        elevationOffset = 2.5.dp,
        cornerRadius = 22.dp,
    ) {
        Column(Modifier.padding(16.dp)) { content() }
    }
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun Choice(selected: Boolean, label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label)
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            Modifier
                .weight(1f)
                .padding(end = 12.dp),
        ) {
            Text(title)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
