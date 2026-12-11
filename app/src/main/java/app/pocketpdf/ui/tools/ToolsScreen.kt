package app.pocketpdf.ui.tools

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.BrandingWatermark
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pocketpdf.ui.library.StudioSearchField
import app.pocketpdf.ui.theme.BrutalFilterChip
import app.pocketpdf.ui.theme.BrutalGlassBackdrop
import app.pocketpdf.ui.theme.BrutalGlassCard
import app.pocketpdf.ui.theme.BrutalSectionHeader
import app.pocketpdf.ui.theme.InkBlack
import app.pocketpdf.ui.theme.LocalReduceMotion
import app.pocketpdf.ui.theme.Motion
import app.pocketpdf.ui.theme.TileColors
import app.pocketpdf.ui.theme.appBarColors
import app.pocketpdf.ui.theme.hairlineBorder
import app.pocketpdf.ui.theme.isDark
import app.pocketpdf.ui.theme.studioSage
import app.pocketpdf.ui.theme.studioSageSoft
import app.pocketpdf.ui.theme.studioSoftSurface

private enum class ToolKind {
    Merge, Split, Compress, Watermark, HeadersFooters, WatermarkBg,
    ExtractImages, RepairPdf, SearchableOcr,
    PdfToImage, PdfToLongImage, PdfToText, PdfToWord, PdfToExcel, PdfToPpt,
    ImageToPdf, TextToPdf, OfficeToPdf,
    AddPassword, ProtectPermissions, RemovePassword, DigitalSign,
    Signature, Qr, IdPhoto, RemoteUrl,
}

private data class Tool(
    val label: String,
    val description: String,
    val icon: ImageVector,
    val kind: ToolKind,
)

private data class ToolSection(val indexTag: String, val title: String, val tools: List<Tool>)

private val sections = listOf(
    ToolSection(
        "01",
        "Edit & Organize",
        listOf(
            Tool("Merge PDFs", "Combine & order", Icons.Filled.CallMerge, ToolKind.Merge),
            Tool("Split Pages", "Visual page picker", Icons.Filled.CallSplit, ToolKind.Split),
            Tool("Compress", "Size estimator", Icons.Filled.UnfoldLess, ToolKind.Compress),
            Tool("Watermark & BG", "Stamp & tint pages", Icons.Filled.BrandingWatermark, ToolKind.WatermarkBg),
            Tool("Page Numbers", "Headers & footers", Icons.Filled.FormatListNumbered, ToolKind.HeadersFooters),
            Tool("Extract Images", "Save embedded art", Icons.Filled.Collections, ToolKind.ExtractImages),
            Tool("Repair PDF", "Fix broken files", Icons.Filled.Build, ToolKind.RepairPdf),
            Tool("Searchable OCR", "Make scans searchable", Icons.Filled.DocumentScanner, ToolKind.SearchableOcr),
        ),
    ),
    ToolSection(
        "02",
        "Convert From PDF",
        listOf(
            Tool("PDF to Word", "Editable .docx", Icons.Filled.Description, ToolKind.PdfToWord),
            Tool("PDF to Excel", "Editable .xlsx", Icons.Filled.GridOn, ToolKind.PdfToExcel),
            Tool("PDF to PPT", "Editable .pptx", Icons.Filled.Slideshow, ToolKind.PdfToPpt),
            Tool("PDF to Image", "Export crisp PNGs", Icons.Filled.Image, ToolKind.PdfToImage),
            Tool("Long Image", "Stitched scroll view", Icons.Filled.ViewAgenda, ToolKind.PdfToLongImage),
            Tool("PDF to Text", "Plain extracted text", Icons.Filled.TextFields, ToolKind.PdfToText),
        ),
    ),
    ToolSection(
        "03",
        "Convert To PDF",
        listOf(
            Tool("Office to PDF", "DOCX, XLSX & PPTX", Icons.Filled.PictureAsPdf, ToolKind.OfficeToPdf),
            Tool("Images to PDF", "Batch photo pack", Icons.Filled.Image, ToolKind.ImageToPdf),
            Tool("Text to PDF", "Notes & scripts", Icons.Filled.TextFields, ToolKind.TextToPdf),
            Tool("Web / Cloud URL", "Drive & HTTPS links", Icons.Filled.CloudDownload, ToolKind.RemoteUrl),
        ),
    ),
    ToolSection(
        "04",
        "Security & Sign",
        listOf(
            Tool("Lock PDF", "Password & perms", Icons.Filled.Lock, ToolKind.ProtectPermissions),
            Tool("Unlock PDF", "Remove password", Icons.Filled.LockOpen, ToolKind.RemovePassword),
            Tool("Digital Cert", "PKCS#12 .p12 sign", Icons.Filled.VerifiedUser, ToolKind.DigitalSign),
            Tool("Sign & Wallet", "Saved ink & initials", Icons.Filled.Gesture, ToolKind.Signature),
        ),
    ),
    ToolSection(
        "05",
        "Utilities",
        listOf(
            Tool("QR Scanner", "UPI, Wi-Fi & links", Icons.Filled.QrCodeScanner, ToolKind.Qr),
            Tool("ID Photo", "Passport & 4×6 print", Icons.Filled.AccountBox, ToolKind.IdPhoto),
        ),
    ),
)

private val allTools = sections.flatMap { it.tools }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen(
    @Suppress("UNUSED_PARAMETER") bottomBar: @Composable () -> Unit,
    onOpenDocument: (String) -> Unit,
    onOpenQr: () -> Unit,
    onOpenIdPhoto: () -> Unit,
    onSubFlowOpen: (Boolean) -> Unit = {},
) {
    var active by remember { mutableStateOf<Tool?>(null) }
    var query by remember { mutableStateOf("") }
    val reduceMotion = LocalReduceMotion.current

    LaunchedEffect(active != null) {
        onSubFlowOpen(active != null)
    }
    DisposableEffect(Unit) {
        onDispose { onSubFlowOpen(false) }
    }

    fun launchTool(tool: Tool) {
        when (tool.kind) {
            ToolKind.Qr -> onOpenQr()
            ToolKind.IdPhoto -> onOpenIdPhoto()
            else -> active = tool
        }
    }

    BackHandler(enabled = active != null) {
        active = null
    }

    AnimatedContent(
        targetState = active,
        transitionSpec = {
            if (reduceMotion) {
                fadeIn(Motion.quick()) togetherWith fadeOut(Motion.exit())
            } else if (targetState != null) {
                (fadeIn(Motion.quick()) + slideInHorizontally(Motion.panelOpen()) { it / 8 }) togetherWith
                    (fadeOut(Motion.exit()) + slideOutHorizontally(Motion.exit()) { -it / 12 })
            } else {
                (fadeIn(Motion.quick()) + slideInHorizontally(Motion.panelOpen()) { -it / 8 }) togetherWith
                    (fadeOut(Motion.exit()) + slideOutHorizontally(Motion.exit()) { it / 10 })
            }
        },
        label = "toolsFlowTransition",
    ) { current ->
        if (current != null) {
            ToolFlowContainer(
                tool = current,
                onBack = { active = null },
                onOpenDocument = onOpenDocument,
            )
        } else {
            ToolsCatalogScreen(
                query = query,
                onQueryChange = { query = it },
                onLaunchTool = ::launchTool,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolFlowContainer(
    tool: Tool,
    onBack: () -> Unit,
    onOpenDocument: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    BrutalGlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                Column {
                    TopAppBar(
                        title = { Text(tool.label, style = MaterialTheme.typography.titleLarge) },
                        navigationIcon = {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        },
                        colors = appBarColors(),
                    )
                    HorizontalDivider(thickness = 1.dp, color = scheme.hairlineBorder)
                }
            },
        ) { inner ->
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(inner),
            ) {
                when (tool.kind) {
                    ToolKind.Merge -> MergeFlow(onOpenDocument)
                    ToolKind.Split -> SplitFlow(onOpenDocument)
                    ToolKind.Compress -> CompressFlow(onOpenDocument)
                    ToolKind.Watermark -> WatermarkFlow(onOpenDocument)
                    ToolKind.WatermarkBg -> WatermarkAndBgFlow(onOpenDocument)
                    ToolKind.HeadersFooters -> HeadersFootersFlow(onOpenDocument)
                    ToolKind.ExtractImages -> ExtractImagesFlow(onOpenDocument)
                    ToolKind.RepairPdf -> RepairPdfFlow(onOpenDocument)
                    ToolKind.SearchableOcr -> SearchableOcrFlow(onOpenDocument)
                    ToolKind.PdfToImage -> PdfToImageFlow(onOpenDocument)
                    ToolKind.PdfToLongImage -> PdfToOfficeOrLongFlow(FromPdfFormat.LongImage, onOpenDocument)
                    ToolKind.PdfToText -> PdfToTextFlow(onOpenDocument)
                    ToolKind.PdfToWord -> PdfToOfficeOrLongFlow(FromPdfFormat.Docx, onOpenDocument)
                    ToolKind.PdfToExcel -> PdfToOfficeOrLongFlow(FromPdfFormat.Xlsx, onOpenDocument)
                    ToolKind.PdfToPpt -> PdfToOfficeOrLongFlow(FromPdfFormat.Pptx, onOpenDocument)
                    ToolKind.ImageToPdf -> ImageToPdfFlow(onOpenDocument)
                    ToolKind.TextToPdf -> TextToPdfFlow(onOpenDocument)
                    ToolKind.OfficeToPdf -> OfficeToPdfFlow(onOpenDocument)
                    ToolKind.AddPassword -> AddPasswordFlow(onOpenDocument)
                    ToolKind.ProtectPermissions -> ProtectPermissionsFlow(onOpenDocument)
                    ToolKind.RemovePassword -> RemovePasswordFlow(onOpenDocument)
                    ToolKind.DigitalSign -> DigitalSignFlow(onOpenDocument)
                    ToolKind.Signature -> SignatureFlow(onOpenDocument)
                    ToolKind.RemoteUrl -> RemoteUrlFlow(onOpenDocument)
                    ToolKind.Qr, ToolKind.IdPhoto -> Unit
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolsCatalogScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    onLaunchTool: (Tool) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val trimmed = query.trim()
    val quickAccess = remember {
        listOf(ToolKind.Merge, ToolKind.Split, ToolKind.PdfToWord, ToolKind.Compress)
            .mapNotNull { k -> allTools.firstOrNull { it.kind == k } }
    }
    val ocrHero = remember { allTools.firstOrNull { it.kind == ToolKind.SearchableOcr } }

    BrutalGlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                Column {
                    TopAppBar(
                        title = { Text("PDF Tools", style = MaterialTheme.typography.titleLarge) },
                        actions = {
                            Box(
                                modifier = Modifier
                                    .padding(end = 16.dp)
                                    .clip(CircleShape)
                                    .background(scheme.studioSoftSurface)
                                    .border(1.dp, scheme.hairlineBorder, CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = "${allTools.size} offline",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        },
                        colors = appBarColors(),
                    )
                    HorizontalDivider(thickness = 1.dp, color = scheme.hairlineBorder)
                }
            },
        ) { inner ->
            val config = LocalConfiguration.current
            val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE || config.screenWidthDp >= 600
            val gridColumns = when {
                config.screenWidthDp >= 840 -> 4
                isLandscape -> 3
                else -> 2
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .displayCutoutPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 116.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    StudioSearchField(
                        value = query,
                        onValueChange = onQueryChange,
                        placeholder = "Search ${allTools.size} offline PDF tools…",
                        scopeTag = null,
                        autoFocus = false,
                    )
                }

                if (trimmed.isNotEmpty()) {
                    val matches = allTools.filter {
                        it.label.contains(trimmed, ignoreCase = true) ||
                            it.description.contains(trimmed, ignoreCase = true)
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        BrutalSectionHeader(indexTag = "${matches.size}", title = "Matching Tools")
                    }
                    if (matches.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            BrutalGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                                Text(
                                    "No tools match “$trimmed”.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier.padding(18.dp),
                                )
                            }
                        }
                    } else {
                        items(matches, key = { it.kind }) { tool ->
                            ToolTile(
                                tool = tool,
                                color = TileColors[allTools.indexOf(tool) % TileColors.size],
                                onClick = { onLaunchTool(tool) },
                            )
                        }
                    }
                } else {
                    if (ocrHero != null) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            BrutalGlassCard(
                                onClick = { onLaunchTool(ocrHero) },
                                cornerRadius = 24.dp,
                                elevationOffset = 3.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(scheme.studioSageSoft),
                                    ) {
                                        Icon(
                                            ocrHero.icon,
                                            contentDescription = null,
                                            tint = scheme.studioSage,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(14.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "Make Scanned PDF Searchable",
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Text(
                                            "Embed selectable offline OCR text layer",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Icon(
                                        Icons.Filled.ChevronRight,
                                        contentDescription = null,
                                        tint = scheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            BrutalSectionHeader(indexTag = "", title = "Quick Access")
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(end = 4.dp),
                            ) {
                                items(quickAccess, key = { it.kind }) { tool ->
                                    BrutalFilterChip(
                                        selected = false,
                                        label = tool.label,
                                        onClick = { onLaunchTool(tool) },
                                    )
                                }
                            }
                        }
                    }

                    sections.forEach { section ->
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            BrutalSectionHeader(
                                indexTag = "",
                                title = section.title,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                        items(section.tools, key = { it.kind }) { tool ->
                            ToolTile(
                                tool = tool,
                                color = TileColors[allTools.indexOf(tool) % TileColors.size],
                                onClick = { onLaunchTool(tool) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolTile(tool: Tool, color: Color, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.isDark
    val iconBoxFill = if (dark) color.copy(alpha = 0.16f) else color.copy(alpha = 0.36f)
    val iconTint = if (dark) color else InkBlack

    BrutalGlassCard(
        onClick = onClick,
        elevationOffset = 2.5.dp,
        cornerRadius = 22.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            horizontalAlignment = Alignment.Start,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(iconBoxFill),
            ) {
                Icon(
                    tool.icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(23.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = tool.label,
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = tool.description,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
