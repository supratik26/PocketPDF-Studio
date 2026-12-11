package app.pocketpdf.ui.viewer

import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.FormatAlignRight
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pocketpdf.core.PageRanges
import app.pocketpdf.core.PrintParity
import app.pocketpdf.core.PrintPrepOptions
import app.pocketpdf.core.ReadingTheme
import app.pocketpdf.core.Sharing
import app.pocketpdf.core.TtsState
import app.pocketpdf.core.rememberFileSaver
import app.pocketpdf.data.db.BookmarkEntity
import app.pocketpdf.data.db.PageEntity
import app.pocketpdf.engine.pdf.AnnotationSummary
import app.pocketpdf.engine.pdf.FontFamilyOption
import app.pocketpdf.engine.pdf.FormFieldItem
import app.pocketpdf.engine.pdf.FormFieldKind
import app.pocketpdf.engine.pdf.HeaderFooterOptions
import app.pocketpdf.engine.pdf.HorizontalSlot
import app.pocketpdf.engine.pdf.MarkupKind
import app.pocketpdf.engine.pdf.NormRect
import app.pocketpdf.engine.pdf.OutlineItem
import app.pocketpdf.engine.pdf.PageNumberFormat
import app.pocketpdf.engine.pdf.PdfAnnotationEngine
import app.pocketpdf.engine.pdf.PdfLinkItem
import app.pocketpdf.engine.pdf.PdfTextRun
import app.pocketpdf.engine.pdf.ProtectionOptions
import app.pocketpdf.engine.pdf.ReflowBlock
import app.pocketpdf.engine.pdf.SearchMatch
import app.pocketpdf.engine.pdf.ShapeKind
import app.pocketpdf.engine.pdf.SignatureInfo
import app.pocketpdf.engine.pdf.TextAlignMode
import app.pocketpdf.engine.pdf.TextInsertOptions
import app.pocketpdf.engine.pdf.VerticalSlot
import app.pocketpdf.engine.pdf.WatermarkBackgroundOptions
import app.pocketpdf.ui.theme.BrutalCenterPillItem
import app.pocketpdf.ui.theme.BrutalFilterChip
import app.pocketpdf.ui.theme.BrutalGlassCard
import app.pocketpdf.ui.theme.BrutalGlassPillDock
import app.pocketpdf.ui.theme.BrutalPillDockItem
import app.pocketpdf.ui.theme.InkBlack
import app.pocketpdf.ui.theme.LocalReduceMotion
import app.pocketpdf.ui.theme.Motion
import app.pocketpdf.ui.theme.PastelButter
import app.pocketpdf.ui.theme.PastelCoral
import app.pocketpdf.ui.theme.PastelRose
import app.pocketpdf.ui.theme.PastelSage
import app.pocketpdf.ui.theme.brutalBorder
import app.pocketpdf.ui.theme.brutalGlassSurface
import app.pocketpdf.ui.theme.brutalShadow
import app.pocketpdf.ui.theme.glassSurface
import app.pocketpdf.ui.theme.hairlineBorder
import app.pocketpdf.ui.theme.hairlineBorderStrong
import app.pocketpdf.ui.theme.isDark
import app.pocketpdf.ui.theme.studioAccentSoft
import app.pocketpdf.ui.theme.studioPrimaryFill
import app.pocketpdf.ui.theme.studioPrimaryInk
import app.pocketpdf.ui.theme.studioSage
import app.pocketpdf.ui.theme.studioSageSoft
import app.pocketpdf.ui.theme.studioSoftSurface
import app.pocketpdf.ui.tools.copyToCache
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// ---- Shared Interaction Models -------------------------------------------------------------

enum class ViewerInteractionMode {
    Read,
    Annotate,
    DirectEdit,
    FormFill,
    FormCreate,
    Redact,
}

enum class AnnotateTool(val label: String) {
    Inspect("Inspect"),
    Pen("Pen"),
    Eraser("Eraser"),
    Pencil("Pencil"),
    CoverPen("Coverpen"),
    Highlight("Highlight"),
    Underline("Underline"),
    Strikeout("Strike"),
    Squiggly("Squiggly"),
    Line("Line"),
    Arrow("Arrow"),
    DoubleArrow("2-Arrow"),
    Rectangle("Rect"),
    Circle("Circle"),
    Callout("Callout"),
    StickyNote("Note"),
    Stamp("Stamp"),
}

enum class DirectEditTool(val label: String) {
    TextBox("Text Box"),
    Image("Insert Image"),
    Link("Add Link"),
}

data class StampSpec(
    val label: String = "APPROVED",
    val colorArgb: Int = 0xFF2E7D32.toInt(),
)

data class AnnotateConfig(
    val tool: AnnotateTool = AnnotateTool.Pen,
    val colorArgb: Int = 0xFFE69F00.toInt(),
    val strokeWidthDp: Float = 3.5f,
    val opacity: Float = 0.85f,
    val fillShape: Boolean = false,
    val stylusOnly: Boolean = false,
    val stamp: StampSpec = StampSpec(),
)

val AnnotatePalette = listOf(
    0xFF141517.toInt(), // Ink Black
    0xFFD32F2F.toInt(), // Crimson
    0xFF1858B8.toInt(), // Cobalt
    0xFF2E7D32.toInt(), // Forest Green
    0xFFE69F00.toInt(), // Amber Gold
    0xFF7B1FA2.toInt(), // Violet
    0xFFFFFFFF.toInt(), // White (CoverPen)
)

// ---- Search Bar ----------------------------------------------------------------------------

@Composable
fun ViewerSearchBar(
    query: String,
    matchCount: Int,
    activeIndex: Int,
    onSearch: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    var draft by remember(query) { mutableStateOf(query) }
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .brutalGlassSurface(
                containerColor = scheme.surface,
                borderColor = scheme.hairlineBorderStrong,
                shadowColor = scheme.brutalShadow,
                cornerRadius = 999.dp,
                borderWidth = 1.dp,
                shadowOffset = 3.dp,
            )
            .padding(start = 16.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        TextField(
            value = draft,
            onValueChange = { draft = it },
            placeholder = { Text("Find inside PDF…", style = MaterialTheme.typography.bodyMedium) },
            singleLine = true,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch(draft) }),
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(if (draft.isNotBlank()) scheme.studioPrimaryFill else scheme.studioSoftSurface)
                .clickable(enabled = draft.isNotBlank()) { onSearch(draft) }
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Text(
                "Find",
                style = MaterialTheme.typography.labelLarge,
                color = if (draft.isNotBlank()) scheme.studioPrimaryInk else scheme.onSurfaceVariant,
            )
        }
        if (matchCount > 0) {
            Text(
                "${activeIndex + 1}/$matchCount",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
            IconButton(onClick = onPrev, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Previous match")
            }
            IconButton(onClick = onNext, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Next match")
            }
        }
        IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Filled.Close, contentDescription = "Close search")
        }
    }
}

// ---- TTS Mini-Player Bar -------------------------------------------------------------------

@Composable
fun TtsMiniPlayerBar(
    ttsState: TtsState,
    onPrev: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleSpeed: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val reduceMotion = LocalReduceMotion.current
    BrutalGlassCard(
        containerColor = scheme.surface,
        borderColor = scheme.hairlineBorderStrong,
        cornerRadius = 22.dp,
        elevationOffset = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (ttsState.playing && !reduceMotion && ttsState.error == null) {
                    TtsWaveformBars(color = scheme.primary)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    if (ttsState.error != null) {
                        ttsState.error
                    } else {
                        "Read Aloud · P.${ttsState.currentPage + 1} · ${ttsState.currentIndex + 1}/${ttsState.totalSentences}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (ttsState.error != null) scheme.error else scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(scheme.studioSoftSurface)
                        .border(1.dp, scheme.hairlineBorder, CircleShape)
                        .clickable(onClick = onCycleSpeed)
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text("${ttsState.speed}x", style = MaterialTheme.typography.labelMedium, color = scheme.onSurface)
                }
                Spacer(Modifier.width(6.dp))
                IconButton(onClick = onStop, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Stop reading aloud", modifier = Modifier.size(18.dp))
                }
            }
            if (ttsState.currentText.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    ttsState.currentText,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(onClick = onPrev, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous sentence")
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(scheme.studioPrimaryFill)
                        .clickable(onClick = onTogglePlayPause),
                ) {
                    Icon(
                        if (ttsState.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (ttsState.playing) "Pause" else "Play",
                        tint = scheme.studioPrimaryInk,
                    )
                }
                IconButton(onClick = onNext, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Filled.SkipNext, contentDescription = "Next sentence")
                }
            }
        }
    }
}

@Composable
private fun TtsWaveformBars(color: Color) {
    val transition = rememberInfiniteTransition(label = "ttsEq")
    val bars = listOf(0, 140, 280).mapIndexed { i, delayMs ->
        transition.animateFloat(
            initialValue = 4f,
            targetValue = 15f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 520 + i * 90, delayMillis = delayMs, easing = Motion.EaseOut),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "eqBar$i",
        )
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(16.dp),
    ) {
        bars.forEach { heightState ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(heightState.value.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

// ---- Mobile Reflow View --------------------------------------------------------------------

@Composable
fun MobileReflowView(
    pageIndex: Int,
    totalPages: Int,
    blocks: List<ReflowBlock>,
    readingTheme: ReadingTheme,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onOpenOcr: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    topClearance: Dp = 0.dp,
    bottomClearance: Dp = 0.dp,
) {
    var fontScale by remember { mutableFloatStateOf(1.05f) }
    val bg = ReadingThemes.swatchColor(readingTheme)
    val fg = ReadingThemes.swatchTextColor(readingTheme)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
            .padding(top = topClearance, bottom = bottomClearance),
    ) {
        val scheme = MaterialTheme.colorScheme
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .brutalGlassSurface(
                    containerColor = scheme.glassSurface,
                    borderColor = scheme.hairlineBorderStrong,
                    shadowColor = scheme.brutalShadow,
                    cornerRadius = 24.dp,
                    borderWidth = 1.dp,
                    shadowOffset = 3.dp,
                )
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Text(
                "Reflow · Page ${pageIndex + 1}/$totalPages",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = { fontScale = (fontScale - 0.1f).coerceAtLeast(0.75f) },
                modifier = Modifier.size(40.dp),
            ) {
                Icon(Icons.Filled.Remove, contentDescription = "Smaller text")
            }
            Text("${(fontScale * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
            IconButton(
                onClick = { fontScale = (fontScale + 0.1f).coerceAtMost(1.85f) },
                modifier = Modifier.size(40.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Larger text")
            }
            TextButton(onClick = onExit) { Text("Exit") }
        }

        if (blocks.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
            ) {
                Text(
                    "No selectable text on page ${pageIndex + 1}. Run OCR to extract text for mobile reflow.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = fg,
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = onOpenOcr) { Text("Run OCR") }
            }
        } else {
            SelectionContainer(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.TopCenter,
                ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                ) {
                    blocks.forEach { block ->
                        when (block) {
                            is ReflowBlock.Heading -> Text(
                                text = block.text,
                                color = fg,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = ((if (block.isMajor) 21f else 18f) * fontScale).sp,
                                lineHeight = ((if (block.isMajor) 27f else 24f) * fontScale).sp,
                            )
                            is ReflowBlock.Paragraph -> Text(
                                text = block.text,
                                color = fg,
                                fontSize = (15.5f * fontScale).sp,
                                lineHeight = (24f * fontScale).sp,
                            )
                        }
                    }
                }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.glassSurface)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            OutlinedButton(onClick = onPrevPage, enabled = pageIndex > 0) { Text("Prev Page") }
            Text("Page ${pageIndex + 1} / $totalPages", style = MaterialTheme.typography.labelLarge)
            OutlinedButton(onClick = onNextPage, enabled = pageIndex < totalPages - 1) { Text("Next Page") }
        }
    }
}

// ---- Navigation Sheet: Thumbnails / Outline / Bookmarks ------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerNavigationSheet(
    pages: List<PageEntity>,
    currentPage: Int,
    outline: List<OutlineItem>,
    bookmarks: List<BookmarkEntity>,
    isExternal: Boolean,
    colorFilter: ColorFilter?,
    cachedPageFile: (PageEntity) -> File?,
    awaitPageFile: suspend (Int) -> File?,
    onJumpToPage: (Int) -> Unit,
    onToggleCurrentBookmark: () -> Unit,
    onRenameBookmark: (String, String) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tab by remember { mutableIntStateOf(0) } // 0=Pages, 1=Outline, 2=Bookmarks
    var renamingBookmark by remember { mutableStateOf<BookmarkEntity?>(null) }
    val bookmarkedPages = remember(bookmarks) { bookmarks.map { it.pageIndex }.toSet() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 340.dp, max = 560.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BrutalFilterChip(selected = tab == 0, label = "Pages (${pages.size})", onClick = { tab = 0 })
                BrutalFilterChip(selected = tab == 1, label = "Outline (${outline.size})", onClick = { tab = 1 })
                if (!isExternal) {
                    BrutalFilterChip(selected = tab == 2, label = "Marks (${bookmarks.size})", onClick = { tab = 2 })
                }
            }
            Spacer(Modifier.height(12.dp))

            when (tab) {
                0 -> LazyVerticalGrid(
                    columns = GridCells.Fixed(if (isLandscape) 5 else 3),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(pages, key = { it.id }) { page ->
                        val isCurrent = page.index == currentPage
                        val isBm = page.index in bookmarkedPages
                        val file by produceState<File?>(cachedPageFile(page), page.id) {
                            if (value == null) value = awaitPageFile(page.index)
                        }
                        BrutalGlassCard(
                            onClick = {
                                onJumpToPage(page.index)
                                onDismiss()
                            },
                            containerColor = MaterialTheme.colorScheme.surface,
                            borderColor = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.hairlineBorder,
                            borderWidth = if (isCurrent) 2.5.dp else 1.dp,
                            cornerRadius = 18.dp,
                            elevationOffset = if (isCurrent) 3.dp else 1.5.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.72f)
                                    .background(Color.White),
                                contentAlignment = Alignment.Center,
                            ) {
                                val f = file
                                if (f != null) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(f)
                                            .size(220, 300)
                                            .build(),
                                        contentDescription = "Page ${page.index + 1}",
                                        contentScale = ContentScale.Fit,
                                        colorFilter = colorFilter,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                }
                                if (isBm) {
                                    Icon(
                                        Icons.Filled.Bookmark,
                                        contentDescription = null,
                                        tint = PastelCoral,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(18.dp),
                                    )
                                }
                            }
                            Text(
                                "${page.index + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .padding(vertical = 4.dp),
                            )
                        }
                    }
                }

                1 -> if (outline.isEmpty()) {
                    Text(
                        "This PDF does not contain an embedded Table of Contents.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(outline) { item ->
                            BrutalGlassCard(
                                onClick = {
                                    onJumpToPage(item.pageIndex)
                                    onDismiss()
                                },
                                containerColor = if (item.pageIndex == currentPage) MaterialTheme.colorScheme.studioAccentSoft else MaterialTheme.colorScheme.surface,
                                cornerRadius = 18.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = (item.level.coerceAtMost(4) * 14).dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        item.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (item.level == 0) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "p.${item.pageIndex + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }
                    }
                }

                2 -> Column(Modifier.fillMaxSize()) {
                    OutlinedButton(
                        onClick = onToggleCurrentBookmark,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        val hasCurrent = currentPage in bookmarkedPages
                        Icon(
                            if (hasCurrent) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = null,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (hasCurrent) "Remove Bookmark (Page ${currentPage + 1})" else "Bookmark Page ${currentPage + 1}")
                    }
                    Spacer(Modifier.height(10.dp))
                    if (bookmarks.isEmpty()) {
                        Text(
                            "No bookmarks yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(bookmarks, key = { it.id }) { bm ->
                                BrutalGlassCard(
                                    onClick = {
                                        onJumpToPage(bm.pageIndex)
                                        onDismiss()
                                    },
                                    containerColor = if (bm.pageIndex == currentPage) MaterialTheme.colorScheme.studioAccentSoft else MaterialTheme.colorScheme.surface,
                                    cornerRadius = 18.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            "P.${bm.pageIndex + 1}",
                                            style = MaterialTheme.typography.labelLarge,
                                            modifier = Modifier.padding(end = 10.dp),
                                        )
                                        Text(
                                            bm.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(onClick = { renamingBookmark = bm }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Rename bookmark")
                                        }
                                        IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                            Icon(
                                                Icons.Filled.Delete,
                                                contentDescription = "Delete bookmark",
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renamingBookmark?.let { bm ->
        TextPromptDialog(
            title = "Rename bookmark",
            label = "Label",
            initial = bm.label,
            confirmLabel = "Save",
            onConfirm = { newLabel ->
                onRenameBookmark(bm.id, newLabel)
                renamingBookmark = null
            },
            onDismiss = { renamingBookmark = null },
        )
    }
}

// ---- Page Canvas & Gesture Overlay ----------------------------------------------------------

@Composable
fun ViewerPageOverlay(
    pageIndex: Int,
    fitted: FittedBounds,
    interactionMode: ViewerInteractionMode,
    annotateConfig: AnnotateConfig,
    directEditTool: DirectEditTool,
    formCreateKind: FormFieldKind,
    searchMatches: List<SearchMatch>,
    activeMatchIndex: Int,
    links: List<PdfLinkItem>,
    annotations: List<AnnotationSummary>,
    formFields: List<FormFieldItem>,
    liveInkStrokes: List<PdfAnnotationEngine.InkStrokeInput>,
    textRuns: List<PdfTextRun>,
    onAddLiveInkStroke: (PdfAnnotationEngine.InkStrokeInput) -> Unit,
    onCommitMarkup: (MarkupKind, List<NormRect>) -> Unit,
    onCommitShape: (ShapeKind, Pair<Float, Float>, Pair<Float, Float>) -> Unit,
    onRequestCallout: (NormRect) -> Unit,
    onRequestStickyNote: (Float, Float) -> Unit,
    onCommitStamp: (NormRect) -> Unit,
    onRequestTextBox: (NormRect) -> Unit,
    onCommitImageBox: (NormRect) -> Unit,
    onRequestLinkBox: (NormRect) -> Unit,
    onRequestFormFieldBox: (FormFieldKind, NormRect) -> Unit,
    onCommitRedactionBox: (NormRect) -> Unit,
    onTapAnnotation: (AnnotationSummary) -> Unit,
    onTapLink: (PdfLinkItem) -> Unit,
    onTapFormField: (FormFieldItem) -> Unit,
    modifier: Modifier = Modifier,
    onEraseLiveInk: (Int) -> Unit = {},
    onDeleteAnnotation: (AnnotationSummary) -> Unit = {},
) {
    var activeStroke by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    var dragStart by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var dragEnd by remember { mutableStateOf<Pair<Float, Float>?>(null) }

    fun toNorm(pos: Offset): Pair<Float, Float> {
        val nx = ((pos.x - fitted.left) / fitted.width.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val ny = ((pos.y - fitted.top) / fitted.height.coerceAtLeast(1f)).coerceIn(0f, 1f)
        return nx to ny
    }

    fun toNormRect(a: Pair<Float, Float>, b: Pair<Float, Float>): NormRect = NormRect(
        left = minOf(a.first, b.first),
        top = minOf(a.second, b.second),
        right = maxOf(a.first, b.first),
        bottom = maxOf(a.second, b.second),
    )

    val pageMatches = remember(searchMatches, pageIndex, activeMatchIndex) {
        searchMatches.mapIndexedNotNull { globalIdx, m ->
            if (m.pageIndex == pageIndex) (globalIdx == activeMatchIndex) to m else null
        }
    }
    val pageLinks = remember(links, pageIndex) { links.filter { it.pageIndex == pageIndex } }
    val pageAnnots = remember(annotations, pageIndex) { annotations.filter { it.pageIndex == pageIndex } }
    val pageForms = remember(formFields, pageIndex) { formFields.filter { it.pageIndex == pageIndex } }

    val isInkTool = interactionMode == ViewerInteractionMode.Annotate &&
        (annotateConfig.tool == AnnotateTool.Pen ||
            annotateConfig.tool == AnnotateTool.Pencil ||
            annotateConfig.tool == AnnotateTool.CoverPen)

    val isDragBoxTool = when (interactionMode) {
        ViewerInteractionMode.Annotate -> annotateConfig.tool in setOf(
            AnnotateTool.Highlight,
            AnnotateTool.Underline,
            AnnotateTool.Strikeout,
            AnnotateTool.Squiggly,
            AnnotateTool.Line,
            AnnotateTool.Arrow,
            AnnotateTool.DoubleArrow,
            AnnotateTool.Rectangle,
            AnnotateTool.Circle,
            AnnotateTool.Callout,
            AnnotateTool.Stamp,
        )
        ViewerInteractionMode.DirectEdit,
        ViewerInteractionMode.FormCreate,
        ViewerInteractionMode.Redact,
        -> true
        else -> false
    }

    val isTapPlaceTool = interactionMode == ViewerInteractionMode.Annotate &&
        annotateConfig.tool == AnnotateTool.StickyNote

    val isEraserTool = interactionMode == ViewerInteractionMode.Annotate &&
        annotateConfig.tool == AnnotateTool.Eraser
    val latestLiveInk by rememberUpdatedState(liveInkStrokes)
    val latestPageAnnots by rememberUpdatedState(pageAnnots)

    val gestureModifier = when {
        isEraserTool -> Modifier.pointerInput(pageIndex, fitted) {
            awaitEachGesture {
                val first = awaitFirstDown(requireUnconsumed = false)
                first.consume()
                var erasedLive = false
                var hitSaved: AnnotationSummary? = null

                fun eraseAt(pos: Offset) {
                    val (nx, ny) = toNorm(pos)
                    // 1) strokes drawn this session but not saved yet: precise point-distance erase
                    val r = 0.03f
                    val liveIdx = latestLiveInk.indexOfLast { stroke ->
                        stroke.points.any { p -> abs(p.first - nx) < r && abs(p.second - ny) < r }
                    }
                    if (liveIdx >= 0) {
                        erasedLive = true
                        onEraseLiveInk(liveIdx)
                        return
                    }
                    // 2) saved ink strokes: each stroke is its own annotation, matched by its bounds
                    if (!erasedLive && hitSaved == null) {
                        hitSaved = latestPageAnnots.lastOrNull {
                            it.subType == "Ink" &&
                                nx in (it.bounds.left - 0.01f)..(it.bounds.right + 0.01f) &&
                                ny in (it.bounds.top - 0.01f)..(it.bounds.bottom + 0.01f)
                        }
                    }
                }

                eraseAt(first.position)
                while (true) {
                    val event = awaitPointerEvent()
                    val ch = event.changes.firstOrNull { it.id == first.id } ?: break
                    if (!ch.pressed) {
                        ch.consume()
                        break
                    }
                    ch.consume()
                    eraseAt(ch.position)
                }
                val toDelete = hitSaved
                if (!erasedLive && toDelete != null) onDeleteAnnotation(toDelete)
            }
        }

        isInkTool -> Modifier.pointerInput(pageIndex, annotateConfig, fitted) {
            awaitEachGesture {
                val first = awaitFirstDown(requireUnconsumed = false)
                if (annotateConfig.stylusOnly && first.type != PointerType.Stylus && first.type != PointerType.Eraser) {
                    return@awaitEachGesture
                }
                val activeId = first.id
                val pts = mutableListOf(toNorm(first.position))
                activeStroke = pts.toList()
                first.consume()

                while (true) {
                    val event = awaitPointerEvent()
                    val pressedCount = event.changes.count { it.pressed }
                    if (pressedCount > 1) {
                        // Multi-touch palm rejection guard: cancel accidental palm stroke
                        activeStroke = emptyList()
                        break
                    }
                    val ch = event.changes.firstOrNull { it.id == activeId } ?: break
                    if (!ch.pressed) {
                        ch.consume()
                        if (pts.size >= 2) {
                            onAddLiveInkStroke(
                                PdfAnnotationEngine.InkStrokeInput(
                                    points = pts.toList(),
                                    colorArgb = if (annotateConfig.tool == AnnotateTool.CoverPen) 0xFFFFFFFF.toInt() else annotateConfig.colorArgb,
                                    widthDp = annotateConfig.strokeWidthDp,
                                    opacity = annotateConfig.opacity,
                                ),
                            )
                        }
                        activeStroke = emptyList()
                        break
                    }
                    ch.consume()
                    val nextPt = toNorm(ch.position)
                    val prevPt = pts.last()
                    if (abs(nextPt.first - prevPt.first) > 0.002f || abs(nextPt.second - prevPt.second) > 0.002f) {
                        pts.add(nextPt)
                        activeStroke = pts.toList()
                    }
                }
            }
        }

        isTapPlaceTool -> Modifier.pointerInput(pageIndex, fitted) {
            detectTapGestures { pos ->
                val (nx, ny) = toNorm(pos)
                onRequestStickyNote(nx, ny)
            }
        }

        isDragBoxTool -> Modifier.pointerInput(
            pageIndex,
            interactionMode,
            annotateConfig,
            directEditTool,
            formCreateKind,
            fitted,
            textRuns,
        ) {
            detectDragGestures(
                onDragStart = { pos ->
                    val pt = toNorm(pos)
                    dragStart = pt
                    dragEnd = pt
                },
                onDrag = { change, _ ->
                    change.consume()
                    dragEnd = toNorm(change.position)
                },
                onDragEnd = {
                    val s = dragStart
                    val e = dragEnd
                    dragStart = null
                    dragEnd = null
                    if (s == null || e == null) return@detectDragGestures
                    val dx = abs(e.first - s.first)
                    val dy = abs(e.second - s.second)
                    if (dx < 0.015f && dy < 0.015f) {
                        // Small tap fallback for stamp / text box
                        val defaultBox = NormRect(
                            left = (s.first - 0.14f).coerceIn(0f, 0.72f),
                            top = (s.second - 0.03f).coerceIn(0f, 0.90f),
                            right = (s.first + 0.14f).coerceIn(0.28f, 1f),
                            bottom = (s.second + 0.04f).coerceIn(0.08f, 1f),
                        )
                        when (interactionMode) {
                            ViewerInteractionMode.Annotate -> when (annotateConfig.tool) {
                                AnnotateTool.Stamp -> onCommitStamp(defaultBox)
                                AnnotateTool.Callout -> onRequestCallout(defaultBox)
                                else -> Unit
                            }
                            ViewerInteractionMode.DirectEdit -> if (directEditTool == DirectEditTool.TextBox) {
                                onRequestTextBox(defaultBox)
                            }
                            else -> Unit
                        }
                        return@detectDragGestures
                    }

                    val box = toNormRect(s, e)
                    when (interactionMode) {
                        ViewerInteractionMode.Annotate -> when (annotateConfig.tool) {
                            AnnotateTool.Highlight -> onCommitMarkup(MarkupKind.Highlight, snapMarkupRects(box, textRuns))
                            AnnotateTool.Underline -> onCommitMarkup(MarkupKind.Underline, snapMarkupRects(box, textRuns))
                            AnnotateTool.Strikeout -> onCommitMarkup(MarkupKind.Strikeout, snapMarkupRects(box, textRuns))
                            AnnotateTool.Squiggly -> onCommitMarkup(MarkupKind.Squiggly, snapMarkupRects(box, textRuns))
                            AnnotateTool.Line -> onCommitShape(ShapeKind.Line, s, e)
                            AnnotateTool.Arrow -> onCommitShape(ShapeKind.Arrow, s, e)
                            AnnotateTool.DoubleArrow -> onCommitShape(ShapeKind.DoubleArrow, s, e)
                            AnnotateTool.Rectangle -> onCommitShape(ShapeKind.Rectangle, s, e)
                            AnnotateTool.Circle -> onCommitShape(ShapeKind.Circle, s, e)
                            AnnotateTool.Callout -> onRequestCallout(box)
                            AnnotateTool.Stamp -> onCommitStamp(box)
                            else -> Unit
                        }
                        ViewerInteractionMode.DirectEdit -> when (directEditTool) {
                            DirectEditTool.TextBox -> onRequestTextBox(box)
                            DirectEditTool.Image -> onCommitImageBox(box)
                            DirectEditTool.Link -> onRequestLinkBox(box)
                        }
                        ViewerInteractionMode.FormCreate -> onRequestFormFieldBox(formCreateKind, box)
                        ViewerInteractionMode.Redact -> onCommitRedactionBox(box)
                        else -> Unit
                    }
                },
                onDragCancel = {
                    dragStart = null
                    dragEnd = null
                },
            )
        }

        // Read / Inspect / FormFill tap handling for links, sticky comments, and form fields.
        // Only consumes the tap if a target is hit so double-tap zoom keeps working on blank areas.
        else -> Modifier.pointerInput(pageIndex, interactionMode, annotateConfig.tool, pageLinks, pageAnnots, pageForms, fitted) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                if ((up.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                    return@awaitEachGesture
                }
                val (nx, ny) = toNorm(up.position)
                if (interactionMode == ViewerInteractionMode.FormFill) {
                    val field = pageForms.firstOrNull {
                        nx in (it.bounds.left - 0.015f)..(it.bounds.right + 0.015f) &&
                            ny in (it.bounds.top - 0.015f)..(it.bounds.bottom + 0.015f)
                    }
                    if (field != null) {
                        up.consume()
                        onTapFormField(field)
                        return@awaitEachGesture
                    }
                }
                val isInspect = interactionMode == ViewerInteractionMode.Annotate && annotateConfig.tool == AnnotateTool.Inspect
                val hitAnnot = pageAnnots.firstOrNull {
                    !it.isReply &&
                        (isInspect || it.subType == "Text" || it.contents.isNotBlank()) &&
                        nx in (it.bounds.left - 0.025f)..(it.bounds.right + 0.025f) &&
                        ny in (it.bounds.top - 0.025f)..(it.bounds.bottom + 0.025f)
                }
                if (hitAnnot != null) {
                    up.consume()
                    onTapAnnotation(hitAnnot)
                    return@awaitEachGesture
                }
                val link = pageLinks.firstOrNull {
                    nx in it.bounds.left..it.bounds.right && ny in it.bounds.top..it.bounds.bottom
                }
                if (link != null) {
                    up.consume()
                    onTapLink(link)
                }
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize().then(gestureModifier)) {
        fun pxOffset(nx: Float, ny: Float) = Offset(
            x = fitted.left + nx * fitted.width,
            y = fitted.top + ny * fitted.height,
        )

        fun drawNormBox(r: NormRect, fill: Color?, stroke: Color?, strokeW: Float = 2f, dashed: Boolean = false) {
            val tl = pxOffset(r.left, r.top)
            val sz = Size((r.right - r.left) * fitted.width, (r.bottom - r.top) * fitted.height)
            if (fill != null) drawRect(fill, topLeft = tl, size = sz)
            if (stroke != null) {
                drawRect(
                    stroke,
                    topLeft = tl,
                    size = sz,
                    style = Stroke(
                        width = strokeW,
                        pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(10f, 6f)) else null,
                    ),
                )
            }
        }

        // 1. Search highlights
        for ((isActive, match) in pageMatches) {
            val fill = if (isActive) Color(0x88FF9800) else Color(0x55FFEB3B)
            val stroke = if (isActive) Color(0xFFE65100) else null
            for (b in match.boxes) {
                drawNormBox(b, fill = fill, stroke = stroke, strokeW = 2.5f)
            }
        }

        // 2. Link hotspots (subtle dashed indicator)
        for (link in pageLinks) {
            drawNormBox(
                link.bounds,
                fill = Color(0x183E5E96),
                stroke = Color(0x703E5E96),
                strokeW = 1.5f,
                dashed = true,
            )
        }

        // 3. Sticky comment pins & redaction mark previews
        for (annot in pageAnnots) {
            if (!annot.isReply && annot.subType == "Text") {
                val center = pxOffset(
                    (annot.bounds.left + annot.bounds.right) * 0.5f,
                    (annot.bounds.top + annot.bounds.bottom) * 0.5f,
                )
                drawCircle(Color(annot.colorArgb), radius = 11f, center = center)
                drawCircle(InkBlack, radius = 11f, center = center, style = Stroke(2f))
            } else if (annot.subType == "Redact") {
                drawNormBox(
                    annot.bounds,
                    fill = Color(0x38D32F2F),
                    stroke = Color(0xFFD32F2F),
                    strokeW = 2.5f,
                    dashed = true,
                )
            }
        }

        // 4. Form field indicators when in FormFill or FormCreate
        if (interactionMode == ViewerInteractionMode.FormFill || interactionMode == ViewerInteractionMode.FormCreate) {
            for (field in pageForms) {
                drawNormBox(
                    field.bounds,
                    fill = Color(0x283E5E96),
                    stroke = Color(0xFF3E5E96),
                    strokeW = 2f,
                )
            }
        }

        // 5. Uncommitted live ink strokes
        val allInk = if (activeStroke.size >= 2) {
            liveInkStrokes + PdfAnnotationEngine.InkStrokeInput(
                points = activeStroke,
                colorArgb = if (annotateConfig.tool == AnnotateTool.CoverPen) 0xFFFFFFFF.toInt() else annotateConfig.colorArgb,
                widthDp = annotateConfig.strokeWidthDp,
                opacity = annotateConfig.opacity,
            )
        } else {
            liveInkStrokes
        }
        for (s in allInk) {
            if (s.points.size < 2) continue
            val path = Path().apply {
                val first = pxOffset(s.points[0].first, s.points[0].second)
                moveTo(first.x, first.y)
                for (i in 1 until s.points.size) {
                    val p = pxOffset(s.points[i].first, s.points[i].second)
                    lineTo(p.x, p.y)
                }
            }
            val alpha = when (annotateConfig.tool) {
                AnnotateTool.CoverPen -> 1f
                AnnotateTool.Pencil -> (s.opacity * 0.75f).coerceIn(0.15f, 1f)
                else -> s.opacity.coerceIn(0.15f, 1f)
            }
            drawPath(
                path = path,
                color = Color(s.colorArgb).copy(alpha = alpha),
                style = Stroke(width = s.widthDp.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        // 6. Live drag shape / box preview
        val s = dragStart
        val e = dragEnd
        if (s != null && e != null) {
            val p1 = pxOffset(s.first, s.second)
            val p2 = pxOffset(e.first, e.second)
            val previewRect = toNormRect(s, e)
            if (interactionMode == ViewerInteractionMode.Annotate &&
                (annotateConfig.tool == AnnotateTool.Line ||
                    annotateConfig.tool == AnnotateTool.Arrow ||
                    annotateConfig.tool == AnnotateTool.DoubleArrow)
            ) {
                val strokeColor = Color(annotateConfig.colorArgb)
                drawLine(strokeColor, p1, p2, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                if (annotateConfig.tool != AnnotateTool.Line) {
                    val angle = atan2((p2.y - p1.y).toDouble(), (p2.x - p1.x).toDouble())
                    val head = 22f
                    val a1 = Offset((p2.x - head * cos(angle - 0.5)).toFloat(), (p2.y - head * sin(angle - 0.5)).toFloat())
                    val a2 = Offset((p2.x - head * cos(angle + 0.5)).toFloat(), (p2.y - head * sin(angle + 0.5)).toFloat())
                    drawLine(strokeColor, p2, a1, strokeWidth = 3.dp.toPx())
                    drawLine(strokeColor, p2, a2, strokeWidth = 3.dp.toPx())
                }
            } else if (interactionMode == ViewerInteractionMode.Annotate && annotateConfig.tool == AnnotateTool.Circle) {
                val tl = pxOffset(previewRect.left, previewRect.top)
                val sz = Size((previewRect.right - previewRect.left) * fitted.width, (previewRect.bottom - previewRect.top) * fitted.height)
                drawOval(Color(annotateConfig.colorArgb), topLeft = tl, size = sz, style = Stroke(3.dp.toPx()))
            } else {
                val col = when (interactionMode) {
                    ViewerInteractionMode.Redact -> Color(0xFFD32F2F)
                    ViewerInteractionMode.DirectEdit, ViewerInteractionMode.FormCreate -> Color(0xFF3E5E96)
                    else -> Color(annotateConfig.colorArgb)
                }
                drawNormBox(
                    previewRect,
                    fill = col.copy(alpha = 0.22f),
                    stroke = col,
                    strokeW = 2.5.dp.toPx(),
                    dashed = true,
                )
            }
        }
    }
}

private fun snapMarkupRects(dragBox: NormRect, runs: List<PdfTextRun>): List<NormRect> {
    if (runs.isEmpty()) return listOf(dragBox)
    val hits = runs.filter { it.bounds.intersects(dragBox) }
    if (hits.isEmpty()) return listOf(dragBox)
    val sorted = hits.sortedBy { (it.bounds.top + it.bounds.bottom) * 0.5f }
    val lines = ArrayList<MutableList<PdfTextRun>>()
    for (r in sorted) {
        val cy = (r.bounds.top + r.bounds.bottom) * 0.5f
        val prev = lines.lastOrNull()
        val prevCy = prev?.firstOrNull()?.let { (it.bounds.top + it.bounds.bottom) * 0.5f }
        val tol = (r.bounds.bottom - r.bounds.top).coerceAtLeast(0.012f) * 0.7f
        if (prev != null && prevCy != null && abs(cy - prevCy) <= tol) {
            prev.add(r)
        } else {
            lines.add(mutableListOf(r))
        }
    }
    return lines.map { grp ->
        NormRect(
            left = grp.minOf { it.bounds.left },
            top = grp.minOf { it.bounds.top },
            right = grp.maxOf { it.bounds.right },
            bottom = grp.maxOf { it.bounds.bottom },
        )
    }
}

// ---- Contextual Toolbars -------------------------------------------------------------------

@Composable
fun AnnotateToolbar(
    config: AnnotateConfig,
    liveInkCount: Int,
    annotCount: Int,
    onConfigChange: (AnnotateConfig) -> Unit,
    onUndoLiveInk: () -> Unit,
    onClearLiveInk: () -> Unit,
    onSaveLiveInk: () -> Unit,
    onOpenStampPicker: () -> Unit,
    onOpenAnnotPanel: () -> Unit,
    onDone: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val reduceMotion = LocalReduceMotion.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .brutalGlassSurface(
                containerColor = scheme.surface.copy(alpha = 0.96f),
                borderColor = scheme.hairlineBorderStrong,
                shadowColor = scheme.brutalShadow,
                cornerRadius = 26.dp,
                borderWidth = 1.dp,
                shadowOffset = 4.dp,
            )
            .padding(vertical = 10.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
        ) {
            AnnotateTool.entries.forEach { t ->
                val selected = config.tool == t
                val icon = when (t) {
                    AnnotateTool.Inspect -> Icons.Filled.Visibility
                    AnnotateTool.Pen -> Icons.Filled.Draw
                    AnnotateTool.Eraser -> EraserIcon
                    AnnotateTool.Pencil -> Icons.Filled.Edit
                    AnnotateTool.CoverPen -> Icons.Filled.Brush
                    AnnotateTool.Highlight -> Icons.Filled.Highlight
                    AnnotateTool.Underline -> Icons.Filled.FormatUnderlined
                    AnnotateTool.Strikeout -> Icons.Filled.FormatStrikethrough
                    AnnotateTool.Squiggly -> Icons.Filled.ShowChart
                    AnnotateTool.Line -> Icons.Filled.Remove
                    AnnotateTool.Arrow -> Icons.Filled.ArrowForward
                    AnnotateTool.DoubleArrow -> Icons.Filled.CompareArrows
                    AnnotateTool.Rectangle -> Icons.Filled.CheckBoxOutlineBlank
                    AnnotateTool.Circle -> Icons.Filled.RadioButtonUnchecked
                    AnnotateTool.Callout -> Icons.Filled.ChatBubbleOutline
                    AnnotateTool.StickyNote -> Icons.Filled.Comment
                    AnnotateTool.Stamp -> Icons.Filled.Verified
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clip(CircleShape)
                        .background(if (selected) scheme.studioPrimaryFill else scheme.studioSoftSurface)
                        .border(
                            width = 1.dp,
                            color = if (selected) scheme.studioPrimaryFill else scheme.hairlineBorder,
                            shape = CircleShape,
                        )
                        .clickable { onConfigChange(config.copy(tool = t)) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    val fg = if (selected) scheme.studioPrimaryInk else scheme.onSurface
                    Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
                    Text(t.label, style = MaterialTheme.typography.labelLarge, color = fg)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
        ) {
            val isInk = config.tool in setOf(AnnotateTool.Pen, AnnotateTool.Pencil, AnnotateTool.CoverPen)
            val needsColor = config.tool !in setOf(AnnotateTool.Inspect, AnnotateTool.StickyNote, AnnotateTool.Stamp, AnnotateTool.Eraser)

            if (needsColor) {
                AnnotatePalette.forEach { argb ->
                    if (argb == 0xFFFFFFFF.toInt() && config.tool != AnnotateTool.CoverPen) return@forEach
                    val selected = config.colorArgb == argb
                    val dotScale by animateFloatAsState(
                        targetValue = if (selected) 1.15f else 1f,
                        animationSpec = Motion.maybeInstant(reduceMotion, Motion.pop()),
                        label = "dotScale",
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .graphicsLayer {
                                scaleX = dotScale
                                scaleY = dotScale
                            }
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(if (selected) 2.5.dp else 1.dp, scheme.onSurface, CircleShape)
                            .clickable { onConfigChange(config.copy(colorArgb = argb)) },
                    )
                }
            }

            if (isInk) {
                BrutalFilterChip(
                    selected = config.stylusOnly,
                    label = "Stylus Only",
                    onClick = { onConfigChange(config.copy(stylusOnly = !config.stylusOnly)) },
                )
                listOf("S" to 2f, "M" to 4f, "L" to 8f).forEach { (lbl, w) ->
                    BrutalFilterChip(
                        selected = abs(config.strokeWidthDp - w) < 0.6f,
                        label = lbl,
                        onClick = { onConfigChange(config.copy(strokeWidthDp = w)) },
                    )
                }
                OutlinedButton(onClick = onUndoLiveInk, enabled = liveInkCount > 0, shape = CircleShape) { Text("Undo") }
                OutlinedButton(onClick = onClearLiveInk, enabled = liveInkCount > 0, shape = CircleShape) { Text("Clear") }
                Button(onClick = onSaveLiveInk, enabled = liveInkCount > 0, shape = CircleShape) { Text("Save ($liveInkCount)") }
            } else if (config.tool == AnnotateTool.Rectangle || config.tool == AnnotateTool.Circle) {
                BrutalFilterChip(
                    selected = config.fillShape,
                    label = "Fill",
                    onClick = { onConfigChange(config.copy(fillShape = !config.fillShape)) },
                )
            } else if (config.tool == AnnotateTool.Stamp) {
                OutlinedButton(onClick = onOpenStampPicker) {
                    Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Stamp: ${config.stamp.label}")
                }
            } else {
                val hint = when (config.tool) {
                    AnnotateTool.Inspect -> "Tap a comment pin on the page"
                    AnnotateTool.StickyNote -> "Tap anywhere on the page to add a comment"
                    AnnotateTool.Eraser -> "Drag over a drawing to erase it"
                    AnnotateTool.Highlight, AnnotateTool.Underline, AnnotateTool.Strikeout, AnnotateTool.Squiggly ->
                        "Drag across text to mark"
                    else -> "Drag on page to place"
                }
                Text(hint, style = MaterialTheme.typography.bodySmall)
            }

            OutlinedButton(onClick = onOpenAnnotPanel, shape = CircleShape) {
                Icon(Icons.Filled.FormatListBulleted, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("List ($annotCount)")
            }
            Button(onClick = onDone, shape = CircleShape) { Text("Done") }
        }
    }
}

@Composable
fun DirectEditToolbar(
    activeTool: DirectEditTool,
    hasPickedImage: Boolean,
    onSelectTool: (DirectEditTool) -> Unit,
    onPickImage: () -> Unit,
    onOpenHeadersFooters: () -> Unit,
    onOpenWatermarkBg: () -> Unit,
    onDone: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .brutalGlassSurface(
                containerColor = scheme.surface.copy(alpha = 0.96f),
                borderColor = scheme.hairlineBorderStrong,
                shadowColor = scheme.brutalShadow,
                cornerRadius = 26.dp,
                borderWidth = 1.dp,
                shadowOffset = 4.dp,
            )
            .padding(vertical = 10.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
        ) {
            DirectEditTool.entries.forEach { t ->
                BrutalFilterChip(
                    selected = activeTool == t,
                    label = t.label,
                    onClick = {
                        onSelectTool(t)
                        if (t == DirectEditTool.Image && !hasPickedImage) onPickImage()
                    },
                )
            }
            if (activeTool == DirectEditTool.Image) {
                OutlinedButton(onClick = onPickImage, shape = CircleShape) {
                    Text(if (hasPickedImage) "Change Image" else "Pick Image")
                }
            }
            OutlinedButton(onClick = onOpenHeadersFooters, shape = CircleShape) { Text("Headers/Footers") }
            OutlinedButton(onClick = onOpenWatermarkBg, shape = CircleShape) { Text("Watermark & BG") }
            Button(onClick = onDone, shape = CircleShape) { Text("Done") }
        }
        Spacer(Modifier.height(4.dp))
        val hint = when (activeTool) {
            DirectEditTool.TextBox -> "Tap or drag a box on the page to add text."
            DirectEditTool.Image -> if (hasPickedImage) "Drag a box on the page to place the picked image." else "Pick an image first, then drag where to place it."
            DirectEditTool.Link -> "Drag a box on the page to add a clickable URL or page link."
        }
        Text(hint, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 12.dp))
    }
}

@Composable
fun FormModeToolbar(
    interactionMode: ViewerInteractionMode,
    formFieldsCount: Int,
    createKind: FormFieldKind,
    onSwitchToFill: () -> Unit,
    onSwitchToCreate: (FormFieldKind) -> Unit,
    onOpenFillSheet: () -> Unit,
    onDone: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .brutalGlassSurface(
                containerColor = scheme.surface.copy(alpha = 0.96f),
                borderColor = scheme.hairlineBorderStrong,
                shadowColor = scheme.brutalShadow,
                cornerRadius = 26.dp,
                borderWidth = 1.dp,
                shadowOffset = 4.dp,
            )
            .padding(vertical = 10.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
        ) {
            BrutalFilterChip(
                selected = interactionMode == ViewerInteractionMode.FormFill,
                label = "Fill ($formFieldsCount)",
                onClick = onSwitchToFill,
            )
            OutlinedButton(onClick = onOpenFillSheet, enabled = formFieldsCount > 0, shape = CircleShape) {
                Text("Form Sheet")
            }
            listOf(FormFieldKind.Text, FormFieldKind.Checkbox, FormFieldKind.Date).forEach { kind ->
                BrutalFilterChip(
                    selected = interactionMode == ViewerInteractionMode.FormCreate && createKind == kind,
                    label = "+ ${kind.label}",
                    onClick = { onSwitchToCreate(kind) },
                )
            }
            Button(onClick = onDone, shape = CircleShape) { Text("Done") }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            if (interactionMode == ViewerInteractionMode.FormFill) {
                "Tap a blue field on the page or open Form Sheet to fill & flatten."
            } else {
                "Drag a box on the page to create a ${createKind.label} field."
            },
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}

@Composable
fun RedactToolbar(
    overlayText: String,
    redactCount: Int,
    onOverlayTextChange: (String) -> Unit,
    onApplyRedactions: () -> Unit,
    onDone: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .brutalGlassSurface(
                containerColor = scheme.surface.copy(alpha = 0.96f),
                borderColor = scheme.hairlineBorderStrong,
                shadowColor = scheme.brutalShadow,
                cornerRadius = 26.dp,
                borderWidth = 1.dp,
                shadowOffset = 4.dp,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedTextField(
                value = overlayText,
                onValueChange = onOverlayTextChange,
                label = { Text("Stamp label") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = onApplyRedactions,
                enabled = redactCount > 0,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            ) {
                Text("Apply ($redactCount)")
            }
            OutlinedButton(onClick = onDone) { Text("Done") }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Drag across sensitive text or regions to mark redactions, then tap Apply to scrub permanently.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

// ---- Dialogs & Sheets ----------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnotationsPanelSheet(
    annotations: List<AnnotationSummary>,
    title: String,
    onJumpToPage: (Int) -> Unit,
    onReply: (AnnotationSummary) -> Unit,
    onDelete: (AnnotationSummary) -> Unit,
    onExportMarkdown: suspend () -> String,
    onExportXfdf: suspend () -> String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val saveMd = rememberFileSaver("text/markdown") { }
    val saveXfdf = rememberFileSaver("application/xml") { }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 280.dp, max = 520.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
        ) {
            Text("ANNOTATIONS & COMMENTS (${annotations.size})", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                OutlinedButton(onClick = {
                    scope.launch {
                        val md = onExportMarkdown()
                        Sharing.shareText(context, md, "$title annotations")
                    }
                }) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share .md")
                }
                OutlinedButton(onClick = {
                    scope.launch {
                        val md = onExportMarkdown()
                        val f = File(context.cacheDir, "annots_${System.nanoTime()}.md").apply { writeText(md) }
                        saveMd(f, "$title-annotations.md")
                    }
                }) { Text("Save .md") }
                OutlinedButton(onClick = {
                    scope.launch {
                        val xfdf = onExportXfdf()
                        val f = File(context.cacheDir, "annots_${System.nanoTime()}.xfdf").apply { writeText(xfdf) }
                        saveXfdf(f, "$title-annotations.xfdf")
                    }
                }) { Text("Save .xfdf") }
            }
            Spacer(Modifier.height(10.dp))

            if (annotations.isEmpty()) {
                Text(
                    "No annotations in this document yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(annotations, key = { "${it.pageIndex}_${it.annotIndex}" }) { a ->
                        BrutalGlassCard(
                            onClick = {
                                onJumpToPage(a.pageIndex)
                                onDismiss()
                            },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = if (a.isReply) 20.dp else 0.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                            ) {
                                Box(
                                    Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color(a.colorArgb))
                                        .border(1.dp, MaterialTheme.colorScheme.brutalBorder, CircleShape),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "P.${a.pageIndex + 1} · ${a.label}" + if (a.author.isNotBlank()) " (${a.author})" else "",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                    if (a.contents.isNotBlank()) {
                                        Text(
                                            a.contents,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (!a.isReply) {
                                    IconButton(onClick = { onReply(a) }) {
                                        Icon(Icons.Filled.Comment, contentDescription = "Reply")
                                    }
                                }
                                IconButton(onClick = { onDelete(a) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CommentThreadDialog(
    parent: AnnotationSummary,
    replies: List<AnnotationSummary>,
    onReply: (String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var replyText by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("COMMENT · P.${parent.pageIndex + 1}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                BrutalGlassCard(containerColor = PastelButter.copy(alpha = 0.7f), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp)) {
                        if (parent.author.isNotBlank()) {
                            Text(parent.author, style = MaterialTheme.typography.labelSmall)
                        }
                        Text(parent.contents.ifBlank { parent.label }, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (replies.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("REPLIES", style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(4.dp))
                    replies.forEach { r ->
                        BrutalGlassCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                            Column(Modifier.padding(8.dp)) {
                                if (r.author.isNotBlank()) Text(r.author, style = MaterialTheme.typography.labelSmall)
                                Text(r.contents, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = replyText,
                    onValueChange = { replyText = it },
                    label = { Text("Write a reply…") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = replyText.isNotBlank(),
                onClick = { onReply(replyText.trim()) },
            ) { Text("Reply") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        },
    )
}

@Composable
fun StampPickerDialog(
    current: StampSpec,
    onPick: (StampSpec) -> Unit,
    onDismiss: () -> Unit,
) {
    val presets = listOf(
        "APPROVED" to 0xFF2E7D32.toInt(),
        "CONFIDENTIAL" to 0xFFD32F2F.toInt(),
        "DRAFT" to 0xFF1858B8.toInt(),
        "FINAL" to 0xFF141517.toInt(),
        "PAID" to 0xFF2E7D32.toInt(),
        "REVIEWED" to 0xFF7B1FA2.toInt(),
        "VOID" to 0xFFD32F2F.toInt(),
    )
    var customText by remember { mutableStateOf(current.label) }
    var customColor by remember { mutableIntStateOf(current.colorArgb) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("RUBBER STAMP") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Presets", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            row.forEach { (lbl, col) ->
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .background(Color.White, RoundedCornerShape(8.dp))
                                        .border(2.dp, Color(col), RoundedCornerShape(8.dp))
                                        .clickable { onPick(StampSpec(lbl, col)) }
                                        .padding(vertical = 8.dp),
                                ) {
                                    Text(lbl, color = Color(col), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = customText,
                    onValueChange = { customText = it },
                    label = { Text("Custom stamp label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AnnotatePalette.filter { it != 0xFFFFFFFF.toInt() }.forEach { col ->
                        val sel = customColor == col
                        Box(
                            modifier = Modifier
                                .size(if (sel) 28.dp else 24.dp)
                                .clip(CircleShape)
                                .background(Color(col))
                                .border(if (sel) 2.5.dp else 1.dp, MaterialTheme.colorScheme.brutalBorder, CircleShape)
                                .clickable { customColor = col },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = customText.isNotBlank(),
                onClick = { onPick(StampSpec(customText.trim().uppercase(), customColor)) },
            ) { Text("Use Custom") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun TextBoxDialog(
    box: NormRect,
    onConfirm: (TextInsertOptions) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf("") }
    var family by remember { mutableStateOf(FontFamilyOption.Sans) }
    var fontSize by remember { mutableFloatStateOf(14f) }
    var bold by remember { mutableStateOf(false) }
    var italic by remember { mutableStateOf(false) }
    var align by remember { mutableStateOf(TextAlignMode.Left) }
    var colorArgb by remember { mutableIntStateOf(0xFF141517.toInt()) }
    var coverBehind by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ADD TEXT BOX") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Text (supports Unicode)") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FontFamilyOption.entries.forEach { f ->
                        BrutalFilterChip(selected = family == f, label = f.name, onClick = { family = f })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Size: ${fontSize.toInt()} pt", style = MaterialTheme.typography.labelMedium)
                Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 8f..36f)

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = { bold = !bold }) {
                        Icon(
                            Icons.Filled.FormatBold,
                            contentDescription = "Bold",
                            tint = if (bold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { italic = !italic }) {
                        Icon(
                            Icons.Filled.FormatItalic,
                            contentDescription = "Italic",
                            tint = if (italic) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { align = TextAlignMode.Left }) {
                        Icon(Icons.Filled.FormatAlignLeft, contentDescription = "Align left", tint = if (align == TextAlignMode.Left) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { align = TextAlignMode.Center }) {
                        Icon(Icons.Filled.FormatAlignCenter, contentDescription = "Align center", tint = if (align == TextAlignMode.Center) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { align = TextAlignMode.Right }) {
                        Icon(Icons.Filled.FormatAlignRight, contentDescription = "Align right", tint = if (align == TextAlignMode.Right) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AnnotatePalette.filter { it != 0xFFFFFFFF.toInt() }.forEach { col ->
                        val sel = colorArgb == col
                        Box(
                            modifier = Modifier
                                .size(if (sel) 26.dp else 22.dp)
                                .clip(CircleShape)
                                .background(Color(col))
                                .border(if (sel) 2.5.dp else 1.dp, MaterialTheme.colorScheme.brutalBorder, CircleShape)
                                .clickable { colorArgb = col },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = coverBehind, onCheckedChange = { coverBehind = it })
                    Text("White background behind text", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = text.isNotBlank(),
                onClick = {
                    onConfirm(
                        TextInsertOptions(
                            text = text,
                            boxNorm = box,
                            fontFamily = family,
                            fontSizePt = fontSize,
                            colorArgb = colorArgb,
                            bold = bold,
                            italic = italic,
                            align = align,
                            coverBehind = coverBehind,
                        ),
                    )
                },
            ) { Text("Place Text") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun LinkDialog(
    totalPages: Int,
    onConfirm: (url: String?, targetPageZeroBased: Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    var isUrl by remember { mutableStateOf(true) }
    var url by remember { mutableStateOf("https://") }
    var pageText by remember { mutableStateOf("1") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ADD HYPERLINK") },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BrutalFilterChip(selected = isUrl, label = "Web URL", onClick = { isUrl = true })
                    BrutalFilterChip(selected = !isUrl, label = "Go to Page", onClick = { isUrl = false })
                }
                Spacer(Modifier.height(10.dp))
                if (isUrl) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("URL (https://, mailto:, tel:)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    OutlinedTextField(
                        value = pageText,
                        onValueChange = { pageText = it.filter { c -> c.isDigit() } },
                        label = { Text("Page number (1–$totalPages)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            val valid = if (isUrl) {
                url.trim().startsWith("https://") || url.trim().startsWith("http://") ||
                    url.trim().startsWith("mailto:") || url.trim().startsWith("tel:")
            } else {
                val p = pageText.toIntOrNull()
                p != null && p in 1..totalPages
            }
            TextButton(
                enabled = valid,
                onClick = {
                    if (isUrl) {
                        onConfirm(url.trim(), null)
                    } else {
                        onConfirm(null, (pageText.toInt() - 1).coerceIn(0, totalPages - 1))
                    }
                },
            ) { Text("Add Link") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun HeadersFootersDialog(
    totalPages: Int,
    onApply: (HeaderFooterOptions) -> Unit,
    onDismiss: () -> Unit,
) {
    var customText by remember { mutableStateOf("") }
    var includeNum by remember { mutableStateOf(true) }
    var format by remember { mutableStateOf(PageNumberFormat.PageOfTotal) }
    var vSlot by remember { mutableStateOf(VerticalSlot.Bottom) }
    var hSlot by remember { mutableStateOf(HorizontalSlot.Center) }
    var startNum by remember { mutableStateOf("1") }
    var pageRangeText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("HEADERS & FOOTERS") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = customText,
                    onValueChange = { customText = it },
                    label = { Text("Custom text (tokens: {page}, {total}, {date})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = includeNum, onCheckedChange = { includeNum = it })
                    Text("Include page number")
                }
                if (includeNum) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        PageNumberFormat.entries.forEach { f ->
                            BrutalFilterChip(selected = format == f, label = f.label, onClick = { format = f })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VerticalSlot.entries.forEach { v ->
                        BrutalFilterChip(selected = vSlot == v, label = v.label, onClick = { vSlot = v })
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalSlot.entries.forEach { h ->
                        BrutalFilterChip(selected = hSlot == h, label = h.label, onClick = { hSlot = h })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startNum,
                        onValueChange = { startNum = it.filter { c -> c.isDigit() } },
                        label = { Text("Start #") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = pageRangeText,
                        onValueChange = { pageRangeText = it },
                        label = { Text("Pages (blank=all)") },
                        singleLine = true,
                        modifier = Modifier.weight(2f),
                    )
                }
            }
        },
        confirmButton = {
            val parsedIndexes = if (pageRangeText.isBlank()) null else {
                PageRanges.parse(pageRangeText, totalPages)?.let { PageRanges.indexes(it) }
            }
            val validRange = pageRangeText.isBlank() || parsedIndexes != null
            TextButton(
                enabled = validRange && (includeNum || customText.isNotBlank()),
                onClick = {
                    onApply(
                        HeaderFooterOptions(
                            customText = customText,
                            includePageNumber = includeNum,
                            pageNumberFormat = format,
                            startNumber = startNum.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                            verticalSlot = vSlot,
                            horizontalSlot = hSlot,
                            pageIndexes = parsedIndexes,
                        ),
                    )
                },
            ) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun WatermarkBgDialog(
    onApply: (WatermarkBackgroundOptions) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var wmText by remember { mutableStateOf("CONFIDENTIAL") }
    var wmImage by remember { mutableStateOf<File?>(null) }
    var opacity by remember { mutableFloatStateOf(0.25f) }
    var angle by remember { mutableFloatStateOf(45f) }
    var tiled by remember { mutableStateOf(false) }
    var bgColor by remember { mutableStateOf<Int?>(null) }

    val pickImg = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                wmImage = withContext(Dispatchers.IO) { context.copyToCache(uri, "png") }
            }
        }
    }
    val bgOptions = listOf(
        "None" to null,
        "Cream" to 0xFFF7F2E4.toInt(),
        "Sage" to 0xFFEAF3EC.toInt(),
        "Butter" to 0xFFFBF5DA.toInt(),
        "Mist" to 0xFFEBF0F7.toInt(),
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("WATERMARK & BACKGROUND") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = wmText,
                    onValueChange = { wmText = it },
                    label = { Text("Watermark text (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickImg.launch("image/*") }) {
                        Text(if (wmImage == null) "Pick Image" else "Change Image")
                    }
                    if (wmImage != null) {
                        OutlinedButton(onClick = { wmImage = null }) { Text("Clear") }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Opacity: ${(opacity * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0.08f..0.80f)
                Text("Angle: ${angle.toInt()}°", style = MaterialTheme.typography.labelMedium)
                Slider(value = angle, onValueChange = { angle = it }, valueRange = -60f..60f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = tiled, onCheckedChange = { tiled = it })
                    Text("Tile watermark across page")
                }
                Spacer(Modifier.height(6.dp))
                Text("Page background tint", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    bgOptions.forEach { (lbl, col) ->
                        BrutalFilterChip(selected = bgColor == col, label = lbl, onClick = { bgColor = col })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = wmText.isNotBlank() || wmImage != null || bgColor != null,
                onClick = {
                    onApply(
                        WatermarkBackgroundOptions(
                            watermarkText = wmText.trim(),
                            watermarkImage = wmImage,
                            opacity = opacity,
                            angleDegrees = angle,
                            tiled = tiled,
                            backgroundColorArgb = bgColor,
                        ),
                    )
                },
            ) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormFillSheet(
    fields: List<FormFieldItem>,
    initialFocusFieldName: String? = null,
    onJumpToPage: (Int) -> Unit,
    onSave: (updates: Map<String, String>, checkboxes: Map<String, Boolean>, flatten: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val textValues = remember(fields) {
        mutableStateMapOf<String, String>().apply {
            fields.filter { it.kind != FormFieldKind.Checkbox }.forEach { put(it.fqName, it.value) }
        }
    }
    val checkValues = remember(fields) {
        mutableStateMapOf<String, Boolean>().apply {
            fields.filter { it.kind == FormFieldKind.Checkbox }.forEach { put(it.fqName, it.checked) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 260.dp, max = 560.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
        ) {
            Text("FILLABLE FORM FIELDS (${fields.size})", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(10.dp))

            if (fields.isEmpty()) {
                Text(
                    "No AcroForm fields found. Switch to + Text / + Checkbox / + Date to add fields.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(fields, key = { it.fqName }) { f ->
                        val focused = f.fqName == initialFocusFieldName
                        BrutalGlassCard(
                            containerColor = if (focused) PastelButter.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        "${f.label} · P.${f.pageIndex + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { onJumpToPage(f.pageIndex) },
                                    )
                                    Text(f.kind.label.uppercase(), style = MaterialTheme.typography.labelSmall)
                                }
                                Spacer(Modifier.height(6.dp))
                                when (f.kind) {
                                    FormFieldKind.Checkbox -> {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Checkbox(
                                                checked = checkValues[f.fqName] == true,
                                                enabled = !f.readOnly,
                                                onCheckedChange = { checkValues[f.fqName] = it },
                                            )
                                            Text(if (checkValues[f.fqName] == true) "Checked" else "Unchecked")
                                        }
                                    }
                                    FormFieldKind.Radio, FormFieldKind.Dropdown -> {
                                        if (f.options.isNotEmpty()) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            ) {
                                                f.options.forEach { opt ->
                                                    BrutalFilterChip(
                                                        selected = textValues[f.fqName] == opt,
                                                        label = opt,
                                                        onClick = { if (!f.readOnly) textValues[f.fqName] = opt },
                                                    )
                                                }
                                            }
                                        } else {
                                            OutlinedTextField(
                                                value = textValues[f.fqName].orEmpty(),
                                                onValueChange = { textValues[f.fqName] = it },
                                                enabled = !f.readOnly,
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }
                                    FormFieldKind.Date -> {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = textValues[f.fqName].orEmpty(),
                                                onValueChange = { textValues[f.fqName] = it },
                                                placeholder = { Text("YYYY-MM-DD") },
                                                enabled = !f.readOnly,
                                                singleLine = true,
                                                modifier = Modifier.weight(1f),
                                            )
                                            OutlinedButton(
                                                enabled = !f.readOnly,
                                                onClick = {
                                                    textValues[f.fqName] = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                                },
                                            ) { Text("Today") }
                                        }
                                    }
                                    FormFieldKind.Text -> {
                                        OutlinedTextField(
                                            value = textValues[f.fqName].orEmpty(),
                                            onValueChange = { textValues[f.fqName] = it },
                                            enabled = !f.readOnly,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onSave(textValues.toMap(), checkValues.toMap(), false) },
                        modifier = Modifier.weight(1f),
                    ) { Text("Save Form") }
                    Button(
                        onClick = { onSave(textValues.toMap(), checkValues.toMap(), true) },
                        modifier = Modifier.weight(1f),
                    ) { Text("Save & Flatten") }
                }
            }
        }
    }
}

@Composable
fun CertificateSignDialog(
    currentPage: Int,
    existingSignatures: List<SignatureInfo>,
    onSign: (p12File: File, password: String, reason: String, location: String, visiblePageIndex: Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var p12File by remember { mutableStateOf<File?>(null) }
    var p12Name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("Approved") }
    var location by remember { mutableStateOf("") }
    var addVisibleBox by remember { mutableStateOf(true) }

    val pickCert = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                p12File = withContext(Dispatchers.IO) { context.copyToCache(uri, "p12") }
                p12Name = uri.lastPathSegment ?: "certificate.p12"
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("DIGITAL CERTIFICATE (PKCS#12)") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (existingSignatures.isNotEmpty()) {
                    Text("EMBEDDED SIGNATURES (${existingSignatures.size})", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    existingSignatures.forEach { s ->
                        BrutalGlassCard(
                            containerColor = if (s.validIntegrity) PastelSage else PastelCoral,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        ) {
                            Column(Modifier.padding(8.dp)) {
                                Text(s.signerName, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${if (s.validIntegrity) "Integrity OK" else "Check failed"} · ${s.reason}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                }

                OutlinedButton(
                    onClick = { pickCert.launch(arrayOf("application/x-pkcs12", "application/pkcs12", "*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (p12File == null) "Select .p12 / .pfx Certificate" else p12Name)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Certificate password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Location (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = addVisibleBox, onCheckedChange = { addVisibleBox = it })
                    Text("Visible signature box on Page ${currentPage + 1}", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = p12File != null,
                onClick = {
                    val cert = p12File ?: return@TextButton
                    onSign(cert, password, reason, location, if (addVisibleBox) currentPage else null)
                },
            ) { Text("Sign PDF") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun EnhancedPasswordDialog(
    onConfirm: (ProtectionOptions) -> Unit,
    onDismiss: () -> Unit,
) {
    var openPass by remember { mutableStateOf("") }
    var ownerPass by remember { mutableStateOf("") }
    var allowPrint by remember { mutableStateOf(true) }
    var allowCopy by remember { mutableStateOf(true) }
    var allowModify by remember { mutableStateOf(false) }
    var allowAnnotate by remember { mutableStateOf(true) }
    var useAes256 by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("PROTECT & PERMISSIONS") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = openPass,
                    onValueChange = { openPass = it },
                    label = { Text("Open password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = ownerPass,
                    onValueChange = { ownerPass = it },
                    label = { Text("Owner permissions password (optional)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Text("Permissions", style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = allowPrint, onCheckedChange = { allowPrint = it })
                    Text("Allow printing")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = allowCopy, onCheckedChange = { allowCopy = it })
                    Text("Allow copying text/images")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = allowAnnotate, onCheckedChange = { allowAnnotate = it })
                    Text("Allow annotations & forms")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = allowModify, onCheckedChange = { allowModify = it })
                    Text("Allow page modifications")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = useAes256, onCheckedChange = { useAes256 = it })
                    Spacer(Modifier.width(8.dp))
                    Text("AES-256 Encryption", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = openPass.isNotEmpty() || ownerPass.isNotEmpty(),
                onClick = {
                    onConfirm(
                        ProtectionOptions(
                            openPassword = openPass,
                            ownerPassword = ownerPass,
                            allowPrint = allowPrint,
                            allowCopy = allowCopy,
                            allowModify = allowModify,
                            allowAnnotate = allowAnnotate,
                            useAes256 = useAes256,
                        ),
                    )
                },
            ) { Text("Create Protected Copy") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun PrintPrepDialog(
    totalPages: Int,
    onPrint: (PrintPrepOptions) -> Unit,
    onDismiss: () -> Unit,
) {
    var rangeText by remember { mutableStateOf("") }
    var parity by remember { mutableStateOf(PrintParity.All) }
    var reverseOrder by remember { mutableStateOf(false) }

    val rangeValid = rangeText.isBlank() || PageRanges.parse(rangeText, totalPages) != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("PRINT OPTIONS") },
        text = {
            Column {
                OutlinedTextField(
                    value = rangeText,
                    onValueChange = { rangeText = it },
                    label = { Text("Page range (blank = all 1–$totalPages)") },
                    placeholder = { Text("e.g. 1-5, 8") },
                    isError = !rangeValid,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Text("Page subset", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                PrintParity.entries.forEach { p ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { parity = p },
                    ) {
                        RadioButton(selected = parity == p, onClick = { parity = p })
                        Text(p.label)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { reverseOrder = !reverseOrder },
                ) {
                    Checkbox(checked = reverseOrder, onCheckedChange = { reverseOrder = it })
                    Text("Print in reverse order")
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = rangeValid,
                onClick = { onPrint(PrintPrepOptions(rangeText.trim(), parity, reverseOrder)) },
            ) {
                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Print")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}


// ---- Floating Google-Drive-Style Full-Screen Brutal-Glass Viewer HUD -----------------------

data class ViewerQuickChipSpec(
    val label: String,
    val icon: ImageVector,
    val containerColor: Color,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

@Composable
fun ViewerTopPillBar(
    title: String,
    isExternal: Boolean,
    hasDocument: Boolean,
    interactionMode: ViewerInteractionMode,
    canUndo: Boolean,
    canRedo: Boolean,
    searchOpen: Boolean,
    isBookmarked: Boolean,
    menuOpen: Boolean,
    isCompact: Boolean,
    onBack: () -> Unit,
    onTitleClick: (() -> Unit)?,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleSearch: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenSettings: () -> Unit,
    onMenuOpenChange: (Boolean) -> Unit,
    menuContent: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val modeLabel = when (interactionMode) {
        ViewerInteractionMode.Read -> null
        ViewerInteractionMode.Annotate -> "ANNOTATE"
        ViewerInteractionMode.DirectEdit -> "DIRECT EDIT"
        ViewerInteractionMode.FormFill -> "FILL FORMS"
        ViewerInteractionMode.FormCreate -> "CREATE FORM"
        ViewerInteractionMode.Redact -> "REDACT"
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .displayCutoutPadding()
            .padding(horizontal = 14.dp, vertical = if (isCompact) 6.dp else 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (isCompact) 50.dp else 56.dp)
                .brutalGlassSurface(
                    containerColor = scheme.glassSurface,
                    borderColor = scheme.hairlineBorderStrong,
                    shadowColor = scheme.brutalShadow,
                    cornerRadius = 28.dp,
                    borderWidth = 1.dp,
                    shadowOffset = 5.dp,
                )
                .padding(horizontal = 8.dp, vertical = 2.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(42.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(if (onTitleClick != null) Modifier.clickable(onClick = onTitleClick) else Modifier)
                    .padding(horizontal = 4.dp),
            ) {
                Text(
                    text = title.ifBlank { "Document" },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (modeLabel != null) {
                    Text(
                        text = modeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
            }

            if (hasDocument) {
                val showUndoRedo = !isExternal && interactionMode != ViewerInteractionMode.Read
                if (showUndoRedo) {
                    IconButton(
                        onClick = onUndo,
                        enabled = canUndo,
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(Icons.Filled.Undo, contentDescription = "Undo")
                    }
                    IconButton(
                        onClick = onRedo,
                        enabled = canRedo,
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(Icons.Filled.Redo, contentDescription = "Redo")
                    }
                }

                IconButton(
                    onClick = onToggleSearch,
                    modifier = Modifier
                        .size(40.dp)
                        .then(
                            if (searchOpen) {
                                Modifier
                                    .clip(CircleShape)
                                    .background(scheme.studioAccentSoft)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Search",
                        tint = if (searchOpen) scheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }

                if (!showUndoRedo || isCompact) {
                    if (!isExternal) {
                        IconButton(
                            onClick = onToggleBookmark,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = "Bookmark page",
                                tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "Reading settings",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { onMenuOpenChange(true) },
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "More",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { onMenuOpenChange(false) },
                        content = menuContent,
                    )
                }
            }
        }
    }
}

@Composable
fun ViewerPageScrubberPill(
    progressLabel: String,
    pageCount: Int,
    sliderPos: Float,
    isCompact: Boolean,
    onScrubChange: (Int) -> Unit,
    onScrubFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (pageCount <= 0) return
    val scheme = MaterialTheme.colorScheme
    val maxPillWidth = if (isCompact) 480.dp else 520.dp

    if (pageCount == 1) {
        Box(
            modifier = modifier
                .wrapContentWidth()
                .brutalGlassSurface(
                    containerColor = scheme.glassSurface,
                    borderColor = scheme.hairlineBorderStrong,
                    shadowColor = scheme.brutalShadow,
                    cornerRadius = 999.dp,
                    borderWidth = 1.dp,
                    shadowOffset = 3.dp,
                )
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                text = progressLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
        }
        return
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .widthIn(max = maxPillWidth)
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .brutalGlassSurface(
                containerColor = scheme.glassSurface,
                borderColor = scheme.hairlineBorderStrong,
                shadowColor = scheme.brutalShadow,
                cornerRadius = 24.dp,
                borderWidth = 1.dp,
                shadowOffset = 3.5.dp,
            )
            .padding(horizontal = 16.dp, vertical = if (isCompact) 2.dp else 4.dp),
    ) {
        Text(
            text = progressLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
        )
        Slider(
            value = sliderPos,
            onValueChange = { raw ->
                onScrubChange(raw.roundToInt().coerceIn(0, pageCount - 1))
            },
            onValueChangeFinished = onScrubFinish,
            valueRange = 0f..(pageCount - 1).toFloat(),
            steps = if (pageCount <= 25) (pageCount - 2).coerceAtLeast(0) else 0,
            modifier = Modifier
                .weight(1f)
                .height(if (isCompact) 32.dp else 36.dp)
                .padding(start = 10.dp),
        )
    }
}

@Composable
fun ViewerBottomPillBar(
    isExternal: Boolean,
    isSavedExternal: Boolean,
    navSelected: Boolean,
    annotateSelected: Boolean,
    reflowSelected: Boolean,
    centerActive: Boolean,
    ttsActive: Boolean,
    moreSelected: Boolean,
    isCompact: Boolean,
    onPagesClick: () -> Unit,
    onSecondaryLeftClick: () -> Unit,
    onCenterClick: () -> Unit,
    onReadAloudClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    penSelected: Boolean = false,
    onPenClick: () -> Unit = {},
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .displayCutoutPadding()
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        BrutalGlassPillDock(isCompact = isCompact) {
            BrutalPillDockItem(
                selected = navSelected,
                icon = Icons.Filled.GridView,
                contentDescription = "Pages, Outline & Bookmarks",
                onClick = onPagesClick,
                modifier = Modifier.weight(1f),
            )
            if (isExternal) {
                BrutalPillDockItem(
                    selected = reflowSelected,
                    icon = Icons.Filled.Article,
                    contentDescription = "Mobile Reflow",
                    onClick = onSecondaryLeftClick,
                    modifier = Modifier.weight(1f),
                )
                BrutalCenterPillItem(
                    icon = if (isSavedExternal) Icons.Filled.CheckCircle else Icons.Filled.LibraryAdd,
                    contentDescription = if (isSavedExternal) "Saved to Library" else "Save to Library",
                    showAccentDot = !isSavedExternal,
                    active = isSavedExternal,
                    onClick = onCenterClick,
                    modifier = Modifier.weight(1f),
                )
            } else {
                BrutalPillDockItem(
                    selected = annotateSelected,
                    icon = Icons.Filled.Highlight,
                    contentDescription = "Annotate",
                    onClick = onSecondaryLeftClick,
                    modifier = Modifier.weight(1f),
                )
                BrutalCenterPillItem(
                    icon = Icons.Filled.EditNote,
                    contentDescription = "Edit & Sign Tools",
                    showAccentDot = true,
                    active = centerActive,
                    onClick = onCenterClick,
                    modifier = Modifier.weight(1f),
                )
            }
            if (isExternal) {
                BrutalPillDockItem(
                    selected = ttsActive,
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Read Aloud",
                    onClick = onReadAloudClick,
                    modifier = Modifier.weight(1f),
                )
            } else {
                BrutalPillDockItem(
                    selected = penSelected,
                    icon = Icons.Filled.Draw,
                    contentDescription = "Pen & Eraser",
                    onClick = onPenClick,
                    modifier = Modifier.weight(1f),
                )
            }
            BrutalPillDockItem(
                selected = moreSelected,
                icon = Icons.Filled.MoreHoriz,
                contentDescription = "More Tools",
                onClick = onMoreClick,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun ViewerQuickActionTray(
    title: String,
    items: List<ViewerQuickChipSpec>,
    isCompact: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.isDark
    BrutalGlassCard(
        containerColor = scheme.surface.copy(alpha = 0.96f),
        borderColor = scheme.hairlineBorderStrong,
        cornerRadius = 26.dp,
        borderWidth = 1.dp,
        elevationOffset = 5.dp,
        modifier = modifier
            .then(if (isCompact) Modifier.widthIn(max = 480.dp) else Modifier.widthIn(max = 520.dp))
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(scheme.studioSoftSurface)
                        .padding(horizontal = 11.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = title.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            items.chunked(4).forEach { rowItems ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    rowItems.forEach { spec ->
                        val alpha = if (spec.enabled) 1f else 0.45f
                        val tileBg = if (dark) spec.containerColor.copy(alpha = 0.18f * alpha) else spec.containerColor.copy(alpha = 0.44f * alpha)
                        val tileFg = if (dark) spec.containerColor.copy(alpha = alpha) else InkBlack.copy(alpha = alpha)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 64.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(tileBg)
                                .border(1.dp, scheme.hairlineBorder, RoundedCornerShape(18.dp))
                                .clickable(enabled = spec.enabled) {
                                    onDismiss()
                                    spec.onClick()
                                }
                                .padding(horizontal = 6.dp, vertical = 10.dp),
                        ) {
                            Icon(
                                imageVector = spec.icon,
                                contentDescription = spec.label,
                                tint = tileFg,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.height(5.dp))
                            Text(
                                text = spec.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = tileFg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    repeat(4 - rowItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
