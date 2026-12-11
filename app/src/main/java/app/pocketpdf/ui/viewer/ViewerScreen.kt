package app.pocketpdf.ui.viewer

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.BrandingWatermark
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pocketpdf.PocketPdfApp
import app.pocketpdf.core.FlipSoundPlayer
import app.pocketpdf.core.Formatters
import app.pocketpdf.core.HapticHelper
import app.pocketpdf.core.PageTransition
import app.pocketpdf.core.ReadingTheme
import app.pocketpdf.core.Sharing
import app.pocketpdf.core.rememberFileSaver
import app.pocketpdf.data.db.PageEntity
import app.pocketpdf.engine.ocr.OcrLanguage
import app.pocketpdf.engine.pdf.AnnotationSummary
import app.pocketpdf.engine.pdf.CompressLevel
import app.pocketpdf.engine.pdf.FormFieldKind
import app.pocketpdf.engine.pdf.InkToolKind
import app.pocketpdf.engine.pdf.NormRect
import app.pocketpdf.engine.pdf.PdfAnnotationEngine
import app.pocketpdf.engine.pdf.PdfDirectEditor
import app.pocketpdf.engine.pdf.PdfOutlineAndSearch
import app.pocketpdf.engine.pdf.PdfTextRun
import app.pocketpdf.ui.sign.SignaturePlacementDialog
import app.pocketpdf.ui.sign.SignatureStore
import app.pocketpdf.ui.sign.SignatureWalletDialog
import app.pocketpdf.ui.sign.WalletSignaturePadDialog
import app.pocketpdf.ui.theme.PastelApricot
import app.pocketpdf.ui.theme.PastelButter
import app.pocketpdf.ui.theme.PastelLavender
import app.pocketpdf.ui.theme.PastelPeriwinkle
import app.pocketpdf.ui.theme.PastelRose
import app.pocketpdf.ui.theme.PastelSage
import app.pocketpdf.ui.theme.PastelSeafoam
import androidx.compose.ui.graphics.TransformOrigin
import app.pocketpdf.ui.theme.LocalReduceMotion
import app.pocketpdf.ui.theme.Motion
import app.pocketpdf.ui.theme.brutalGlassSurface
import app.pocketpdf.ui.theme.brutalShadow
import app.pocketpdf.ui.theme.glassSurface
import app.pocketpdf.ui.theme.hairlineBorderStrong
import app.pocketpdf.ui.tools.copyToCache
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

private sealed interface ViewerDialog {
    data object None : ViewerDialog
    data object Compress : ViewerDialog
    data object Watermark : ViewerDialog
    data object Password : ViewerDialog
    data object Rename : ViewerDialog
    data object Ocr : ViewerDialog
    data object SignatureWallet : ViewerDialog
    data class DrawWalletSignature(val isInitials: Boolean) : ViewerDialog
    data object PlaceSignature : ViewerDialog
    data object CertificateSign : ViewerDialog
    data object StampPicker : ViewerDialog
    data object AnnotationsPanel : ViewerDialog
    data object HeadersFooters : ViewerDialog
    data class FormFill(val focusFieldName: String? = null) : ViewerDialog
    data object PrintPrep : ViewerDialog
    data object ConfirmApplyRedactions : ViewerDialog
    data class CalloutPrompt(val pageIndex: Int, val box: NormRect) : ViewerDialog
    data class StickyNotePrompt(val pageIndex: Int, val nx: Float, val ny: Float) : ViewerDialog
    data class CommentThread(val parent: AnnotationSummary) : ViewerDialog
    data class TextBoxPrompt(val pageIndex: Int, val box: NormRect) : ViewerDialog
    data class LinkPrompt(val pageIndex: Int, val box: NormRect) : ViewerDialog
    data class FormFieldNamePrompt(val pageIndex: Int, val kind: FormFieldKind, val box: NormRect) : ViewerDialog
}

private val PenToolSet = setOf(
    AnnotateTool.Pen,
    AnnotateTool.Eraser,
    AnnotateTool.Pencil,
    AnnotateTool.CoverPen,
)

private enum class ViewerBottomTray {
    None,
    EditSign,
    More,
}

private enum class ReaderOrientationMode(val label: String) {
    Auto("Auto"),
    Portrait("Portrait"),
    Landscape("Landscape"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen(
    documentId: String? = null,
    externalToken: String? = null,
    onBack: () -> Unit,
    onOrganize: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val app = context.applicationContext as PocketPdfApp
    val settings = app.container.settings
    val vmKey = if (externalToken != null) "external_$externalToken" else "viewer_$documentId"
    val vm: ViewerViewModel = viewModel(
        key = vmKey,
        factory = viewerFactory(documentId = documentId, externalToken = externalToken),
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val ttsState by vm.ttsState.collectAsStateWithLifecycle()
    val savedSignatures by vm.savedSignatures.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    var dialog by remember { mutableStateOf<ViewerDialog>(ViewerDialog.None) }
    var menuOpen by remember { mutableStateOf(false) }
    var readerSettingsOpen by remember { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var navSheetOpen by remember { mutableStateOf(false) }
    var reflowMode by rememberSaveable { mutableStateOf(false) }
    var interactionMode by remember { mutableStateOf(ViewerInteractionMode.Read) }
    var annotateConfig by remember { mutableStateOf(AnnotateConfig()) }
    var directEditTool by remember { mutableStateOf(DirectEditTool.TextBox) }
    var formCreateKind by remember { mutableStateOf(FormFieldKind.Text) }
    var redactOverlayText by remember { mutableStateOf("REDACTED") }
    val liveInkStrokes = remember { mutableStateListOf<PdfAnnotationEngine.InkStrokeInput>() }
    var liveInkPage by remember { mutableIntStateOf(0) }
    var pickedEditImage by remember { mutableStateOf<File?>(null) }
    var pageTextRunsMap by remember { mutableStateOf<Map<Int, List<PdfTextRun>>>(emptyMap()) }
    var zoomed by remember { mutableStateOf(false) }
    var activeZoomScale by remember { mutableFloatStateOf(1f) }
    var zoomResetTrigger by remember { mutableIntStateOf(0) }
    var signature by remember { mutableStateOf<Bitmap?>(null) }
    var activeTray by remember { mutableStateOf(ViewerBottomTray.None) }

    val pickEditImageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                pickedEditImage = withContext(Dispatchers.IO) { context.copyToCache(uri, "png") }
            }
        }
    }

    // Reactive reader preferences (persisted in SharedPreferences via SettingsStore).
    val pageTransition by settings.pageTransition.collectAsStateWithLifecycle()
    val readingTheme by settings.readingTheme.collectAsStateWithLifecycle()
    val flipSoundEnabled by settings.flipSoundEnabled.collectAsStateWithLifecycle()
    val hapticEnabled by settings.hapticEnabled.collectAsStateWithLifecycle()
    val twoPageSetting by settings.twoPageMode.collectAsStateWithLifecycle()

    var orientationMode by rememberSaveable { mutableStateOf(ReaderOrientationMode.Auto) }

    // Allow the reader to rotate into landscape (for Two-Page mode) and restore portrait on exit.
    DisposableEffect(orientationMode) {
        val activity = context.findActivity()
        if (activity != null) {
            activity.requestedOrientation = when (orientationMode) {
                ReaderOrientationMode.Auto -> ActivityInfo.SCREEN_ORIENTATION_USER
                ReaderOrientationMode.Portrait -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                ReaderOrientationMode.Landscape -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    // Flip sound player (released when leaving viewer).
    val flipSound = remember { FlipSoundPlayer(context) }
    DisposableEffect(Unit) { onDispose { flipSound.release() } }

    // Coming back from the organize screen: pick up the edited PDF.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) vm.reload()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.message) {
        val m = state.message
        if (m != null) {
            snackbar.showSnackbar(m)
            vm.clearMessage()
        }
    }

    val pages = state.pages
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isCompactHud = isLandscape || config.screenWidthDp >= 560
    val reduceMotion = LocalReduceMotion.current
    val activeTwoPage = ReaderLayout.shouldUseTwoPageLayout(
        twoPageEnabled = twoPageSetting,
        pageCount = pages.size,
        screenWidthDp = config.screenWidthDp,
        isLandscape = isLandscape,
    )

    val spreadRanges = remember(pages.size, activeTwoPage) {
        ReaderLayout.buildSpreads(pages.size, activeTwoPage)
    }

    val pagerState = rememberPagerState { spreadRanges.size }
    val listState = rememberLazyListState()
    var curlSpreadIndex by rememberSaveable { mutableIntStateOf(0) }
    var anchorRealPage by rememberSaveable { mutableIntStateOf(0) }
    var appliedTwoPage by remember { mutableStateOf(activeTwoPage) }
    var appliedTransition by remember { mutableStateOf(pageTransition) }
    var suppressNextPagerHaptic by remember { mutableStateOf(true) }

    val verticalSpreadIndex by remember(spreadRanges.size) {
        derivedStateOf {
            val info = listState.layoutInfo
            val visible = info.visibleItemsInfo
            if (visible.isEmpty() || spreadRanges.isEmpty()) {
                listState.firstVisibleItemIndex.coerceIn(0, (spreadRanges.size - 1).coerceAtLeast(0))
            } else {
                val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2
                val best = visible.firstOrNull { viewportCenter in it.offset..(it.offset + it.size) }
                    ?: visible.maxByOrNull { item ->
                        val start = maxOf(item.offset, info.viewportStartOffset)
                        val end = minOf(item.offset + item.size, info.viewportEndOffset)
                        (end - start).coerceAtLeast(0)
                    }
                (best?.index ?: listState.firstVisibleItemIndex).coerceIn(0, spreadRanges.lastIndex)
            }
        }
    }

    val activeSpreadIndex = if (spreadRanges.isEmpty()) {
        0
    } else when (pageTransition) {
        PageTransition.PageFlip3D -> curlSpreadIndex.coerceIn(0, spreadRanges.lastIndex)
        PageTransition.VerticalScroll -> verticalSpreadIndex.coerceIn(0, spreadRanges.lastIndex)
        PageTransition.HorizontalSwipe -> pagerState.currentPage.coerceIn(0, spreadRanges.lastIndex)
    }

    // Keep anchorRealPage synced only while layout mode & transition mode are stable.
    LaunchedEffect(activeSpreadIndex) {
        if (appliedTwoPage == activeTwoPage && appliedTransition == pageTransition) {
            spreadRanges.getOrNull(activeSpreadIndex)?.first?.let { anchorRealPage = it }
        }
    }

    // Preserve the reader's current page across rotation, two-page toggle, transition switch, or edits.
    LaunchedEffect(activeTwoPage, pageTransition, pages.size) {
        if (pages.isEmpty() || spreadRanges.isEmpty()) {
            curlSpreadIndex = 0
            appliedTwoPage = activeTwoPage
            appliedTransition = pageTransition
            return@LaunchedEffect
        }
        val target = ReaderLayout.spreadIndexForPage(anchorRealPage, pages.size, activeTwoPage)
        curlSpreadIndex = target
        when (pageTransition) {
            PageTransition.PageFlip3D -> Unit
            PageTransition.VerticalScroll -> {
                if (listState.firstVisibleItemIndex != target) {
                    listState.scrollToItem(target)
                }
            }
            PageTransition.HorizontalSwipe -> {
                if (pagerState.currentPage != target) {
                    suppressNextPagerHaptic = true
                    pagerState.scrollToPage(target)
                }
            }
        }
        appliedTwoPage = activeTwoPage
        appliedTransition = pageTransition
        zoomed = false
        activeZoomScale = 1f
    }

    // Haptic feedback when user swipes to a new page in HorizontalSwipe mode.
    LaunchedEffect(pagerState.settledPage, pageTransition) {
        if (pageTransition == PageTransition.HorizontalSwipe) {
            if (suppressNextPagerHaptic) {
                suppressNextPagerHaptic = false
            } else if (hapticEnabled && pages.size > 1) {
                HapticHelper.performFlipHaptic(view)
            }
        }
    }

    val currentProgress = remember(activeSpreadIndex, pages.size, activeTwoPage) {
        ReaderLayout.progressForSpread(activeSpreadIndex, pages.size, activeTwoPage)
    }
    val displayedPage = currentProgress.firstPage

    fun jumpToPage(targetPage: Int) {
        if (pages.isEmpty()) return
        val p = targetPage.coerceIn(0, pages.lastIndex)
        val targetSpread = ReaderLayout.spreadIndexForPage(p, pages.size, activeTwoPage)
        anchorRealPage = p
        when (pageTransition) {
            PageTransition.PageFlip3D -> curlSpreadIndex = targetSpread
            PageTransition.VerticalScroll -> scope.launch { listState.scrollToItem(targetSpread) }
            PageTransition.HorizontalSwipe -> {
                suppressNextPagerHaptic = true
                scope.launch { pagerState.scrollToPage(targetSpread) }
            }
        }
    }

    LaunchedEffect(state.searchMatches) {
        state.searchMatches.getOrNull(state.activeMatchIndex)?.let { jumpToPage(it.pageIndex) }
    }

    LaunchedEffect(ttsState.active, ttsState.currentPage) {
        if (ttsState.active && ttsState.currentPage != displayedPage) {
            jumpToPage(ttsState.currentPage)
        }
    }

    LaunchedEffect(reflowMode, displayedPage, state.version) {
        if (reflowMode && pages.isNotEmpty()) {
            vm.loadReflow(displayedPage)
        }
    }

    val isMarkupTool = interactionMode == ViewerInteractionMode.Annotate &&
        annotateConfig.tool in setOf(
            AnnotateTool.Highlight,
            AnnotateTool.Underline,
            AnnotateTool.Strikeout,
            AnnotateTool.Squiggly,
        )
    LaunchedEffect(isMarkupTool, displayedPage, state.version) {
        if (isMarkupTool && pages.isNotEmpty()) {
            val file = vm.pdfFile()
            val targetIndices = ((displayedPage - 1)..(displayedPage + 1)).filter { it in pages.indices }
            pageTextRunsMap = withContext(Dispatchers.IO) {
                targetIndices.associateWith { idx ->
                    runCatching { PdfOutlineAndSearch.extractTextRunsForPage(file, idx) }.getOrDefault(emptyList())
                }
            }
        } else if (!isMarkupTool) {
            pageTextRunsMap = emptyMap()
        }
    }

    val saver = rememberFileSaver("application/pdf") { ok ->
        scope.launch { snackbar.showSnackbar(if (ok) "Saved." else "Not saved.") }
    }

    // Scrubber preview state (updates viewer only when user releases the slider).
    var scrubbing by remember { mutableStateOf(false) }
    var scrubTargetPage by remember { mutableIntStateOf(0) }

    val themeColorFilter = remember(readingTheme) { ReadingThemes.composeColorFilter(readingTheme) }
    val readerBackdrop = ReadingThemes.backdropColor(readingTheme) ?: MaterialTheme.colorScheme.background
    val isCurrentBookmarked = remember(state.bookmarks, displayedPage) {
        state.bookmarks.any { it.pageIndex == displayedPage }
    }
    val interactionLocked = interactionMode != ViewerInteractionMode.Read &&
        interactionMode != ViewerInteractionMode.FormFill &&
        !(interactionMode == ViewerInteractionMode.Annotate && annotateConfig.tool == AnnotateTool.Inspect)
    var hudVisible by rememberSaveable { mutableStateOf(true) }
    val showHud = hudVisible ||
        searchOpen ||
        activeTray != ViewerBottomTray.None ||
        scrubbing ||
        interactionMode != ViewerInteractionMode.Read ||
        reflowMode ||
        ttsState.active ||
        pages.isEmpty() ||
        state.errorMessage != null

    LaunchedEffect(interactionMode, navSheetOpen, searchOpen, hudVisible) {
        if (interactionMode != ViewerInteractionMode.Read || navSheetOpen || !hudVisible) {
            activeTray = ViewerBottomTray.None
        }
    }

    BackHandler(enabled = activeTray != ViewerBottomTray.None || searchOpen || menuOpen) {
        when {
            menuOpen -> menuOpen = false
            activeTray != ViewerBottomTray.None -> activeTray = ViewerBottomTray.None
            searchOpen -> {
                searchOpen = false
                vm.clearSearch()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(readerBackdrop),
    ) {
        // ---- Full-Screen Edge-to-Edge PDF Viewport -----------------------------------------
        when {
            !state.loaded -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            state.errorMessage != null -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(48.dp),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "Unable to open PDF",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    state.errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = onBack) {
                    Text("Go back")
                }
            }
            pages.isEmpty() -> Text(
                "This document has no pages.",
                modifier = Modifier.align(Alignment.Center),
            )
            reflowMode -> MobileReflowView(
                pageIndex = displayedPage,
                totalPages = pages.size,
                blocks = state.reflowBlocks,
                readingTheme = readingTheme,
                onPrevPage = { jumpToPage(displayedPage - 1) },
                onNextPage = { jumpToPage(displayedPage + 1) },
                onOpenOcr = {
                    vm.showCachedText()
                    dialog = ViewerDialog.Ocr
                },
                onExit = { reflowMode = false },
                topClearance = if (isCompactHud) 62.dp else 76.dp,
                bottomClearance = if (isCompactHud) 118.dp else 136.dp,
            )
            else -> {
                val renderOverlay: @Composable (PageEntity, FittedBounds) -> Unit = { page, fitted ->
                    ViewerPageOverlay(
                        pageIndex = page.index,
                        fitted = fitted,
                        interactionMode = interactionMode,
                        annotateConfig = annotateConfig,
                        directEditTool = directEditTool,
                        formCreateKind = formCreateKind,
                        searchMatches = state.searchMatches,
                        activeMatchIndex = state.activeMatchIndex,
                        links = state.links,
                        annotations = state.annotations,
                        formFields = state.formFields,
                        liveInkStrokes = if (page.index == liveInkPage) liveInkStrokes else emptyList(),
                        textRuns = pageTextRunsMap[page.index].orEmpty(),
                        onAddLiveInkStroke = { stroke ->
                            if (liveInkStrokes.isNotEmpty() && liveInkPage != page.index) {
                                val kind = when (annotateConfig.tool) {
                                    AnnotateTool.Pencil -> InkToolKind.Pencil
                                    AnnotateTool.CoverPen -> InkToolKind.CoverPen
                                    else -> InkToolKind.Pen
                                }
                                vm.addInk(liveInkPage, liveInkStrokes.toList(), kind)
                                liveInkStrokes.clear()
                            }
                            liveInkPage = page.index
                            liveInkStrokes.add(stroke)
                        },
                        onCommitMarkup = { kind, rects ->
                            vm.addMarkup(page.index, kind, rects, annotateConfig.colorArgb)
                        },
                        onCommitShape = { kind, start, end ->
                            vm.addShape(
                                pageIndex = page.index,
                                kind = kind,
                                start = start,
                                end = end,
                                strokeColorArgb = annotateConfig.colorArgb,
                                fillColorArgb = if (annotateConfig.fillShape) annotateConfig.colorArgb else null,
                            )
                        },
                        onRequestCallout = { box -> dialog = ViewerDialog.CalloutPrompt(page.index, box) },
                        onRequestStickyNote = { nx, ny -> dialog = ViewerDialog.StickyNotePrompt(page.index, nx, ny) },
                        onCommitStamp = { box ->
                            vm.addStamp(page.index, annotateConfig.stamp.label, box, annotateConfig.stamp.colorArgb)
                        },
                        onRequestTextBox = { box -> dialog = ViewerDialog.TextBoxPrompt(page.index, box) },
                        onCommitImageBox = { box ->
                            val img = pickedEditImage
                            if (img == null) {
                                pickEditImageLauncher.launch("image/*")
                            } else {
                                vm.insertImage(page.index, img, box)
                            }
                        },
                        onRequestLinkBox = { box -> dialog = ViewerDialog.LinkPrompt(page.index, box) },
                        onRequestFormFieldBox = { kind, box -> dialog = ViewerDialog.FormFieldNamePrompt(page.index, kind, box) },
                        onCommitRedactionBox = { box ->
                            vm.markRedaction(page.index, box, redactOverlayText.ifBlank { "REDACTED" })
                        },
                        onTapAnnotation = { annot -> dialog = ViewerDialog.CommentThread(annot) },
                        onEraseLiveInk = { i -> if (i in liveInkStrokes.indices) liveInkStrokes.removeAt(i) },
                        onDeleteAnnotation = { a -> vm.deleteAnnotation(a.pageIndex, a.annotIndex) },
                        onTapLink = { link ->
                            when {
                                !link.url.isNullOrBlank() -> runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.url)))
                                }
                                link.targetPage != null -> jumpToPage(link.targetPage)
                            }
                        },
                        onTapFormField = { field ->
                            dialog = ViewerDialog.FormFill(focusFieldName = field.fqName)
                        },
                    )
                }

                val forceSinglePageInteractive = interactionMode != ViewerInteractionMode.Read &&
                    (pageTransition == PageTransition.PageFlip3D || activeTwoPage)

                if (forceSinglePageInteractive) {
                    val page = pages.getOrNull(displayedPage)
                    if (page != null) {
                        ZoomableSpread(
                            spread = listOf(page),
                            vm = vm,
                            version = state.version,
                            colorFilter = themeColorFilter,
                            placeholderColor = ReadingThemes.swatchColor(readingTheme),
                            isCurrent = true,
                            resetTrigger = zoomResetTrigger,
                            interactionLocked = interactionLocked,
                            onZoomChanged = { z -> zoomed = z },
                            onScaleChanged = { s -> activeZoomScale = s },
                            pageOverlay = renderOverlay,
                        )
                    }
                } else {
                    when (pageTransition) {
                        PageTransition.VerticalScroll -> {
                            ContinuousVerticalReader(
                                spreadRanges = spreadRanges,
                                pages = pages,
                                listState = listState,
                                vm = vm,
                                version = state.version,
                                colorFilter = themeColorFilter,
                                placeholderColor = ReadingThemes.swatchColor(readingTheme),
                                resetTrigger = zoomResetTrigger,
                                interactionLocked = interactionLocked,
                                onTap = {
                                    if (activeTray != ViewerBottomTray.None) {
                                        activeTray = ViewerBottomTray.None
                                    } else if (interactionMode == ViewerInteractionMode.Read) {
                                        hudVisible = !hudVisible
                                    }
                                },
                                onZoomChanged = { z -> zoomed = z },
                                onScaleChanged = { s -> activeZoomScale = s },
                                pageOverlay = renderOverlay,
                                topClearance = if (isCompactHud) 62.dp else 76.dp,
                                bottomClearance = if (isCompactHud) 118.dp else 136.dp,
                            )
                        }

                        PageTransition.HorizontalSwipe -> {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.fillMaxSize(),
                                userScrollEnabled = !zoomed && !interactionLocked,
                                key = { idx ->
                                    spreadRanges.getOrNull(idx)?.let { r ->
                                        "${pages.getOrNull(r.first)?.id}_${pages.getOrNull(r.last)?.id}"
                                    } ?: idx
                                },
                            ) { index ->
                                val range = spreadRanges.getOrNull(index)
                                val spread = range?.mapNotNull { pages.getOrNull(it) }.orEmpty()
                                if (spread.isNotEmpty()) {
                                    ZoomableSpread(
                                        spread = spread,
                                        vm = vm,
                                        version = state.version,
                                        colorFilter = themeColorFilter,
                                        placeholderColor = ReadingThemes.swatchColor(readingTheme),
                                        isCurrent = index == pagerState.currentPage,
                                        resetTrigger = if (index == pagerState.currentPage) zoomResetTrigger else 0,
                                        interactionLocked = interactionLocked,
                                        onTap = {
                                            if (activeTray != ViewerBottomTray.None) {
                                                activeTray = ViewerBottomTray.None
                                            } else if (interactionMode == ViewerInteractionMode.Read) {
                                                hudVisible = !hudVisible
                                            }
                                        },
                                        onZoomChanged = { z -> zoomed = z },
                                        onScaleChanged = { s -> activeZoomScale = s },
                                        pageOverlay = renderOverlay,
                                    )
                                }
                            }
                        }

                        PageTransition.PageFlip3D -> {
                            PageCurlView(
                                spreadRanges = spreadRanges,
                                loadPageFile = { idx -> vm.awaitPageFile(idx) },
                                currentSpread = curlSpreadIndex,
                                reloadKey = state.version,
                                readingTheme = readingTheme,
                                onSpreadChanged = { next -> curlSpreadIndex = next },
                                onFlipComplete = {
                                    if (flipSoundEnabled) flipSound.play()
                                    if (hapticEnabled) HapticHelper.performFlipHaptic(view)
                                },
                                onZoomChanged = { z -> zoomed = z },
                                onScaleChanged = { s -> activeZoomScale = s },
                                onTap = {
                                    if (activeTray != ViewerBottomTray.None) {
                                        activeTray = ViewerBottomTray.None
                                    } else if (interactionMode == ViewerInteractionMode.Read) {
                                        hudVisible = !hudVisible
                                    }
                                },
                                resetTrigger = zoomResetTrigger,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }

        // ---- Floating Top Pill Bar + Search Bar --------------------------------------------
        AnimatedVisibility(
            visible = showHud,
            enter = if (reduceMotion) fadeIn(Motion.quick()) else fadeIn(Motion.panelOpen()) + slideInVertically(Motion.panelOpen()) { -it / 2 },
            exit = if (reduceMotion) fadeOut(Motion.exit()) else fadeOut(Motion.exit()) + slideOutVertically(Motion.exit()) { -it / 2 },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Column(Modifier.fillMaxWidth()) {
                ViewerTopPillBar(
                    title = state.title,
                    isExternal = state.isExternal,
                    hasDocument = state.errorMessage == null && pages.isNotEmpty(),
                    interactionMode = interactionMode,
                    canUndo = state.canUndo,
                    canRedo = state.canRedo,
                    searchOpen = searchOpen,
                    isBookmarked = isCurrentBookmarked,
                    menuOpen = menuOpen,
                    isCompact = isCompactHud,
                    onBack = onBack,
                    onTitleClick = if (!state.isExternal && state.errorMessage == null) {
                        { dialog = ViewerDialog.Rename }
                    } else {
                        null
                    },
                    onUndo = { vm.undo() },
                    onRedo = { vm.redo() },
                    onToggleSearch = {
                        if (searchOpen) {
                            searchOpen = false
                            vm.clearSearch()
                        } else {
                            searchOpen = true
                        }
                    },
                    onToggleBookmark = { vm.toggleBookmark(displayedPage) },
                    onOpenSettings = { readerSettingsOpen = true },
                    onMenuOpenChange = { menuOpen = it },
                    menuContent = {
                        @Composable
                        fun item(label: String, enabled: Boolean = true, action: () -> Unit) {
                            DropdownMenuItem(
                                text = { Text(label) },
                                enabled = enabled,
                                onClick = {
                                    menuOpen = false
                                    action()
                                },
                            )
                        }
                        item("Pages, Outline & Bookmarks") { navSheetOpen = true }
                        item(if (reflowMode) "Exit Mobile Reflow" else "Mobile Reflow") {
                            reflowMode = !reflowMode
                            if (reflowMode) interactionMode = ViewerInteractionMode.Read
                        }
                        item("Read Aloud (TTS)") { vm.startTts(displayedPage) { } }
                        item("Reading settings") { readerSettingsOpen = true }
                        HorizontalDivider()
                        if (state.isExternal) {
                            item(
                                label = if (state.savedDocumentId != null) "Saved to Library" else "Save to Library",
                                enabled = state.savedDocumentId == null,
                            ) { vm.saveExternalToLibrary() }
                        } else {
                            item("Annotate & Draw") {
                                reflowMode = false
                                interactionMode = ViewerInteractionMode.Annotate
                            }
                            item("Annotations & Export (${state.annotations.size})") {
                                dialog = ViewerDialog.AnnotationsPanel
                            }
                            item("Direct Edit (Text / Image / Link)") {
                                reflowMode = false
                                interactionMode = ViewerInteractionMode.DirectEdit
                            }
                            item("Headers & Footers") { dialog = ViewerDialog.HeadersFooters }
                            item("Forms (Fill & Create)") {
                                reflowMode = false
                                interactionMode = ViewerInteractionMode.FormFill
                                if (state.formFields.isNotEmpty()) {
                                    dialog = ViewerDialog.FormFill()
                                }
                            }
                            item("Sign (Wallet)") { dialog = ViewerDialog.SignatureWallet }
                            item("Digital Certificate (.p12)") { dialog = ViewerDialog.CertificateSign }
                            item("Redact") {
                                reflowMode = false
                                interactionMode = ViewerInteractionMode.Redact
                            }
                            HorizontalDivider()
                            item("Undo last change", enabled = state.canUndo) { vm.undo() }
                            item("Redo change", enabled = state.canRedo) { vm.redo() }
                            item("Rotate page 90°") { vm.rotatePage(displayedPage, 90) }
                            item("Delete current page", enabled = pages.size > 1) { vm.deletePage(displayedPage) }
                            item("Compress") { dialog = ViewerDialog.Compress }
                            item("Watermark & Background") { dialog = ViewerDialog.Watermark }
                        }
                        HorizontalDivider()
                        item("Password & Permissions Copy") { dialog = ViewerDialog.Password }
                        item("Share PDF") { Sharing.shareFile(context, vm.pdfFile(), "${state.title}.pdf") }
                        item("Save PDF to…") { saver(vm.pdfFile(), "${state.title}.pdf") }
                        item("Print Options") { dialog = ViewerDialog.PrintPrep }
                        if (!state.isExternal) {
                            item("Rename") { dialog = ViewerDialog.Rename }
                        }
                    },
                )
                if (searchOpen && state.errorMessage == null && pages.isNotEmpty()) {
                    ViewerSearchBar(
                        query = state.searchQuery,
                        matchCount = state.searchMatches.size,
                        activeIndex = state.activeMatchIndex,
                        onSearch = { vm.searchText(it) },
                        onPrev = { vm.prevSearchMatch()?.let { jumpToPage(it.pageIndex) } },
                        onNext = { vm.nextSearchMatch()?.let { jumpToPage(it.pageIndex) } },
                        onClose = {
                            searchOpen = false
                            vm.clearSearch()
                        },
                    )
                }
            }
        }

        // ---- Zoom Indicator Pill ------------------------------------------------------------
        val zoomTopPad by animateDpAsState(
            targetValue = when {
                !showHud -> 12.dp
                searchOpen -> if (isCompactHud) 128.dp else 138.dp
                else -> if (isCompactHud) 64.dp else 74.dp
            },
            animationSpec = Motion.maybeInstant(reduceMotion, Motion.standard()),
            label = "zoomTopPad",
        )
        AnimatedVisibility(
            visible = state.loaded && pages.isNotEmpty() && abs(activeZoomScale - 1f) > 0.04f,
            enter = fadeIn(Motion.quick()),
            exit = fadeOut(Motion.exit()),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(top = zoomTopPad, end = 16.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xD9181615),
                contentColor = Color.White,
                border = BorderStroke(1.dp, Color(0x28FFFFFF)),
                modifier = Modifier.clickable { zoomResetTrigger++ },
            ) {
                Text(
                    "${(activeZoomScale * 100f).roundToInt()}% · Reset",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        // ---- Floating Bottom HUD: Preview, Toolbars, Quick Trays, Scrubber & 5-Slot Pill ----
        AnimatedVisibility(
            visible = showHud && state.errorMessage == null && pages.isNotEmpty(),
            enter = if (reduceMotion) fadeIn(Motion.quick()) else fadeIn(Motion.panelOpen()) + slideInVertically(Motion.panelOpen()) { it / 2 },
            exit = if (reduceMotion) fadeOut(Motion.exit()) else fadeOut(Motion.exit()) + slideOutVertically(Motion.exit()) { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (isCompactHud) 6.dp else 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (isCompactHud) 8.dp else 12.dp),
            ) {
                // Scrubber page thumbnail preview popup (decodes only hovered page)
                AnimatedVisibility(
                    visible = scrubbing && pages.isNotEmpty(),
                    enter = if (reduceMotion) fadeIn(Motion.quick()) else fadeIn(Motion.panelOpen()) + scaleIn(
                        animationSpec = Motion.panelOpen(),
                        initialScale = 0.92f,
                        transformOrigin = TransformOrigin(0.5f, 1f),
                    ),
                    exit = if (reduceMotion) fadeOut(Motion.exit()) else fadeOut(Motion.exit()) + scaleOut(
                        animationSpec = Motion.exit(),
                        targetScale = 0.95f,
                        transformOrigin = TransformOrigin(0.5f, 1f),
                    ),
                ) {
                    val previewPage = pages.getOrNull(scrubTargetPage)
                    if (previewPage != null) {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.hairlineBorderStrong),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 104.dp, height = 140.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ReadingThemes.swatchColor(readingTheme)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val previewFile by produceState<File?>(
                                        initialValue = vm.cachedPageFileOrNull(previewPage),
                                        previewPage.id,
                                        state.version,
                                    ) {
                                        value = vm.awaitPageFile(previewPage.index, thumbnailOnly = true)
                                    }
                                    val pf = previewFile
                                    if (pf != null) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(pf)
                                                .memoryCacheKey("scrub_${previewPage.id}_${state.version}")
                                                .size(220, 300)
                                                .crossfade(false)
                                                .build(),
                                            contentDescription = "Page ${scrubTargetPage + 1} preview",
                                            contentScale = ContentScale.Fit,
                                            colorFilter = themeColorFilter,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                val previewPct = ((scrubTargetPage + 1) * 100 / pages.size).coerceIn(0, 100)
                                Text(
                                    "Page ${scrubTargetPage + 1} of ${pages.size} ($previewPct%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }

                if (ttsState.active) {
                    val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                    TtsMiniPlayerBar(
                        ttsState = ttsState,
                        onPrev = { vm.prevTtsSentence() },
                        onTogglePlayPause = { vm.toggleTtsPlayPause() },
                        onNext = { vm.nextTtsSentence() },
                        onCycleSpeed = {
                            val nextIdx = (speeds.indexOfFirst { abs(it - ttsState.speed) < 0.1f } + 1) % speeds.size
                            vm.setTtsSpeed(speeds[nextIdx])
                        },
                        onStop = { vm.stopTts() },
                    )
                }

                val trayKey = when (interactionMode) {
                    ViewerInteractionMode.Read -> activeTray.name
                    ViewerInteractionMode.FormFill, ViewerInteractionMode.FormCreate -> "FormMode"
                    else -> interactionMode.name
                }
                AnimatedContent(
                    targetState = trayKey,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(Motion.quick()) togetherWith fadeOut(Motion.exit())
                        } else {
                            (fadeIn(Motion.panelOpen()) + scaleIn(
                                animationSpec = Motion.panelOpen(),
                                initialScale = 0.94f,
                                transformOrigin = TransformOrigin(0.5f, 1f),
                            )) togetherWith (fadeOut(Motion.exit()) + scaleOut(
                                animationSpec = Motion.exit(),
                                targetScale = 0.96f,
                                transformOrigin = TransformOrigin(0.5f, 1f),
                            ))
                        }
                    },
                    label = "viewerContextTray",
                ) { key ->
                    when (key) {
                        ViewerInteractionMode.Annotate.name -> AnnotateToolbar(
                            config = annotateConfig,
                            liveInkCount = liveInkStrokes.size,
                            annotCount = state.annotations.size,
                            onConfigChange = { annotateConfig = it },
                            onUndoLiveInk = { if (liveInkStrokes.isNotEmpty()) liveInkStrokes.removeAt(liveInkStrokes.lastIndex) },
                            onClearLiveInk = { liveInkStrokes.clear() },
                            onSaveLiveInk = {
                                val kind = when (annotateConfig.tool) {
                                    AnnotateTool.Pencil -> InkToolKind.Pencil
                                    AnnotateTool.CoverPen -> InkToolKind.CoverPen
                                    else -> InkToolKind.Pen
                                }
                                vm.addInk(liveInkPage, liveInkStrokes.toList(), kind)
                                liveInkStrokes.clear()
                            },
                            onOpenStampPicker = { dialog = ViewerDialog.StampPicker },
                            onOpenAnnotPanel = { dialog = ViewerDialog.AnnotationsPanel },
                            onDone = {
                                liveInkStrokes.clear()
                                interactionMode = ViewerInteractionMode.Read
                            },
                        )

                        ViewerInteractionMode.DirectEdit.name -> DirectEditToolbar(
                            activeTool = directEditTool,
                            hasPickedImage = pickedEditImage != null,
                            onSelectTool = { directEditTool = it },
                            onPickImage = { pickEditImageLauncher.launch("image/*") },
                            onOpenHeadersFooters = { dialog = ViewerDialog.HeadersFooters },
                            onOpenWatermarkBg = { dialog = ViewerDialog.Watermark },
                            onDone = { interactionMode = ViewerInteractionMode.Read },
                        )

                        "FormMode" -> FormModeToolbar(
                            interactionMode = interactionMode,
                            formFieldsCount = state.formFields.size,
                            createKind = formCreateKind,
                            onSwitchToFill = { interactionMode = ViewerInteractionMode.FormFill },
                            onSwitchToCreate = { kind ->
                                formCreateKind = kind
                                interactionMode = ViewerInteractionMode.FormCreate
                            },
                            onOpenFillSheet = { dialog = ViewerDialog.FormFill() },
                            onDone = { interactionMode = ViewerInteractionMode.Read },
                        )

                        ViewerInteractionMode.Redact.name -> {
                            val redactCount = state.annotations.count { it.subType == "Redact" }
                            RedactToolbar(
                                overlayText = redactOverlayText,
                                redactCount = redactCount,
                                onOverlayTextChange = { redactOverlayText = it },
                                onApplyRedactions = { dialog = ViewerDialog.ConfirmApplyRedactions },
                                onDone = { interactionMode = ViewerInteractionMode.Read },
                            )
                        }

                        ViewerBottomTray.EditSign.name -> if (!state.isExternal) {
                            ViewerQuickActionTray(
                                title = "Edit & Sign",
                                isCompact = isCompactHud,
                                onDismiss = { activeTray = ViewerBottomTray.None },
                                items = listOf(
                                    ViewerQuickChipSpec("Sign", Icons.Filled.VerifiedUser, PastelButter) {
                                        dialog = ViewerDialog.SignatureWallet
                                    },
                                    ViewerQuickChipSpec("Edit PDF", Icons.Filled.EditNote, PastelSage) {
                                        reflowMode = false
                                        interactionMode = ViewerInteractionMode.DirectEdit
                                    },
                                    ViewerQuickChipSpec("Forms", Icons.Filled.CheckBoxOutlineBlank, PastelPeriwinkle) {
                                        reflowMode = false
                                        interactionMode = ViewerInteractionMode.FormFill
                                        if (state.formFields.isNotEmpty()) dialog = ViewerDialog.FormFill()
                                    },
                                    ViewerQuickChipSpec("Organize", Icons.Filled.Reorder, PastelApricot) {
                                        onOrganize()
                                    },
                                    ViewerQuickChipSpec("Redact", Icons.Filled.VisibilityOff, PastelRose) {
                                        reflowMode = false
                                        interactionMode = ViewerInteractionMode.Redact
                                    },
                                    ViewerQuickChipSpec("OCR Text", Icons.Filled.TextFields, PastelSeafoam) {
                                        vm.showCachedText()
                                        dialog = ViewerDialog.Ocr
                                    },
                                    ViewerQuickChipSpec("Rotate 90°", Icons.Filled.RotateRight, PastelLavender) {
                                        vm.rotatePage(displayedPage, 90)
                                    },
                                    ViewerQuickChipSpec("Cert Sign", Icons.Filled.Verified, PastelButter) {
                                        dialog = ViewerDialog.CertificateSign
                                    },
                                ),
                            )
                        }

                        ViewerBottomTray.More.name -> ViewerQuickActionTray(
                            title = if (state.isExternal) "Document Actions" else "More Tools",
                            isCompact = isCompactHud,
                            onDismiss = { activeTray = ViewerBottomTray.None },
                            items = if (state.isExternal) {
                                listOf(
                                    ViewerQuickChipSpec("OCR Text", Icons.Filled.TextFields, PastelSeafoam) {
                                        vm.showCachedText()
                                        dialog = ViewerDialog.Ocr
                                    },
                                    ViewerQuickChipSpec("Share", Icons.Filled.Share, PastelLavender) {
                                        Sharing.shareFile(context, vm.pdfFile(), "${state.title}.pdf")
                                    },
                                    ViewerQuickChipSpec("Save Copy", Icons.Filled.Save, PastelButter) {
                                        saver(vm.pdfFile(), "${state.title}.pdf")
                                    },
                                    ViewerQuickChipSpec("Print", Icons.Filled.Print, PastelSage) {
                                        dialog = ViewerDialog.PrintPrep
                                    },
                                )
                            } else {
                                listOf(
                                    ViewerQuickChipSpec(
                                        label = if (reflowMode) "Page View" else "Reflow",
                                        icon = Icons.Filled.Article,
                                        containerColor = PastelButter,
                                    ) {
                                        reflowMode = !reflowMode
                                        if (reflowMode) interactionMode = ViewerInteractionMode.Read
                                    },
                                    ViewerQuickChipSpec(
                                        label = "Annots (${state.annotations.size})",
                                        icon = Icons.Filled.FormatListBulleted,
                                        containerColor = PastelSage,
                                    ) {
                                        dialog = ViewerDialog.AnnotationsPanel
                                    },
                                    ViewerQuickChipSpec("Compress", Icons.Filled.UnfoldLess, PastelRose) {
                                        dialog = ViewerDialog.Compress
                                    },
                                    ViewerQuickChipSpec("Watermark", Icons.Filled.BrandingWatermark, PastelApricot) {
                                        dialog = ViewerDialog.Watermark
                                    },
                                    ViewerQuickChipSpec("Password", Icons.Filled.Lock, PastelSeafoam) {
                                        dialog = ViewerDialog.Password
                                    },
                                    ViewerQuickChipSpec("Share", Icons.Filled.Share, PastelLavender) {
                                        Sharing.shareFile(context, vm.pdfFile(), "${state.title}.pdf")
                                    },
                                    ViewerQuickChipSpec("Save Copy", Icons.Filled.Save, PastelPeriwinkle) {
                                        saver(vm.pdfFile(), "${state.title}.pdf")
                                    },
                                    ViewerQuickChipSpec("Print", Icons.Filled.Print, PastelButter) {
                                        dialog = ViewerDialog.PrintPrep
                                    },
                                )
                            },
                        )

                        else -> Unit
                    }
                }

                if (interactionMode == ViewerInteractionMode.Read) {
                    val sliderPos = if (scrubbing) {
                        scrubTargetPage.toFloat()
                    } else {
                        val anchor = if (activeSpreadIndex == spreadRanges.lastIndex) {
                            currentProgress.lastPage
                        } else {
                            currentProgress.firstPage
                        }
                        anchor.toFloat()
                    }
                    val progressLabel = if (scrubbing) {
                        val pct = ((scrubTargetPage + 1) * 100 / pages.size).coerceIn(0, 100)
                        "${scrubTargetPage + 1} / ${pages.size} · $pct%"
                    } else {
                        currentProgress.formatLabel()
                    }
                    ViewerPageScrubberPill(
                        progressLabel = progressLabel,
                        pageCount = pages.size,
                        sliderPos = sliderPos,
                        isCompact = isCompactHud,
                        onScrubChange = { target ->
                            scrubbing = true
                            scrubTargetPage = target
                        },
                        onScrubFinish = {
                            jumpToPage(scrubTargetPage)
                            scrubbing = false
                        },
                    )
                }

                ViewerBottomPillBar(
                    isExternal = state.isExternal,
                    isSavedExternal = state.savedDocumentId != null,
                    navSelected = navSheetOpen,
                    annotateSelected = interactionMode == ViewerInteractionMode.Annotate &&
                        annotateConfig.tool !in PenToolSet,
                    penSelected = interactionMode == ViewerInteractionMode.Annotate &&
                        annotateConfig.tool in PenToolSet,
                    reflowSelected = reflowMode,
                    centerActive = activeTray == ViewerBottomTray.EditSign ||
                        interactionMode in setOf(
                            ViewerInteractionMode.DirectEdit,
                            ViewerInteractionMode.FormFill,
                            ViewerInteractionMode.FormCreate,
                            ViewerInteractionMode.Redact,
                        ),
                    ttsActive = ttsState.active,
                    moreSelected = activeTray == ViewerBottomTray.More || (!state.isExternal && reflowMode),
                    isCompact = isCompactHud,
                    onPagesClick = {
                        activeTray = ViewerBottomTray.None
                        navSheetOpen = true
                    },
                    onSecondaryLeftClick = {
                        activeTray = ViewerBottomTray.None
                        if (state.isExternal) {
                            reflowMode = !reflowMode
                        } else {
                            reflowMode = false
                            if (interactionMode == ViewerInteractionMode.Annotate && annotateConfig.tool !in PenToolSet) {
                                interactionMode = ViewerInteractionMode.Read
                            } else {
                                // The pen has its own dock slot, so general annotating starts on Highlight.
                                if (annotateConfig.tool in PenToolSet) {
                                    annotateConfig = annotateConfig.copy(tool = AnnotateTool.Highlight)
                                }
                                interactionMode = ViewerInteractionMode.Annotate
                            }
                        }
                    },
                    onPenClick = {
                        activeTray = ViewerBottomTray.None
                        reflowMode = false
                        if (interactionMode == ViewerInteractionMode.Annotate && annotateConfig.tool in PenToolSet) {
                            // Leaving pen mode: save any unsaved strokes instead of dropping them.
                            if (liveInkStrokes.isNotEmpty()) {
                                val kind = when (annotateConfig.tool) {
                                    AnnotateTool.Pencil -> InkToolKind.Pencil
                                    AnnotateTool.CoverPen -> InkToolKind.CoverPen
                                    else -> InkToolKind.Pen
                                }
                                vm.addInk(liveInkPage, liveInkStrokes.toList(), kind)
                                liveInkStrokes.clear()
                            }
                            interactionMode = ViewerInteractionMode.Read
                        } else {
                            if (annotateConfig.tool !in PenToolSet) {
                                annotateConfig = annotateConfig.copy(tool = AnnotateTool.Pen)
                            }
                            interactionMode = ViewerInteractionMode.Annotate
                        }
                    },
                    onCenterClick = {
                        if (state.isExternal) {
                            if (state.savedDocumentId == null) vm.saveExternalToLibrary()
                        } else if (interactionMode in setOf(
                                ViewerInteractionMode.DirectEdit,
                                ViewerInteractionMode.FormFill,
                                ViewerInteractionMode.FormCreate,
                                ViewerInteractionMode.Redact,
                            )
                        ) {
                            interactionMode = ViewerInteractionMode.Read
                            activeTray = ViewerBottomTray.EditSign
                        } else {
                            interactionMode = ViewerInteractionMode.Read
                            activeTray = if (activeTray == ViewerBottomTray.EditSign) {
                                ViewerBottomTray.None
                            } else {
                                ViewerBottomTray.EditSign
                            }
                        }
                    },
                    onReadAloudClick = {
                        activeTray = ViewerBottomTray.None
                        if (ttsState.active) {
                            vm.stopTts()
                        } else {
                            vm.startTts(displayedPage) { }
                        }
                    },
                    onMoreClick = {
                        interactionMode = ViewerInteractionMode.Read
                        activeTray = if (activeTray == ViewerBottomTray.More) {
                            ViewerBottomTray.None
                        } else {
                            ViewerBottomTray.More
                        }
                    },
                )
            }
        }

        // ---- Compact Floating Page Pill when Immersive HUD is Hidden -----------------------
        AnimatedVisibility(
            visible = state.loaded && pages.isNotEmpty() && !showHud,
            enter = fadeIn(Motion.quick()),
            exit = fadeOut(Motion.exit()),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .displayCutoutPadding()
                .padding(bottom = 16.dp),
        ) {
            Box(
                modifier = Modifier
                    .brutalGlassSurface(
                        containerColor = MaterialTheme.colorScheme.glassSurface,
                        borderColor = MaterialTheme.colorScheme.hairlineBorderStrong,
                        shadowColor = MaterialTheme.colorScheme.brutalShadow,
                        cornerRadius = 999.dp,
                        borderWidth = 1.dp,
                        shadowOffset = 3.dp,
                    )
                    .clickable { hudVisible = true }
                    .padding(horizontal = 16.dp, vertical = 9.dp),
            ) {
                Text(
                    "${currentProgress.formatLabel()} · Show controls",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        // ---- Snackbar Host ------------------------------------------------------------------
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .displayCutoutPadding()
                .padding(bottom = if (showHud) (if (isCompactHud) 118.dp else 136.dp) else 60.dp),
        )

        val busy = state.busy
        if (busy != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x66000000)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(shape = MaterialTheme.shapes.medium, tonalElevation = 6.dp) {
                    Row(
                        Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(Modifier.height(28.dp))
                        Spacer(Modifier.height(0.dp))
                        Text(busy, modifier = Modifier.padding(start = 16.dp))
                    }
                }
            }
        }
    }

    // ---- Quick Reading Settings Sheet -------------------------------------------------------

    if (readerSettingsOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { readerSettingsOpen = false },
            sheetState = sheetState,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            ) {
                Text("Reading settings", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(16.dp))

                // Reading Theme
                Text("Reading theme", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (t in ReadingTheme.entries) {
                        val selected = readingTheme == t
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = ReadingThemes.swatchColor(t),
                            contentColor = ReadingThemes.swatchTextColor(t),
                            border = BorderStroke(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { settings.setReadingTheme(t) },
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                            ) {
                                Text("Aa", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    t.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Page Transition
                Text("Page transition", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (tr in PageTransition.entries) {
                        FilterChip(
                            selected = pageTransition == tr,
                            onClick = { settings.setPageTransition(tr) },
                            label = { Text(tr.label) },
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))

                // Two-page mode toggle
                SheetToggleRow(
                    title = "Two-page reading",
                    subtitle = if (twoPageSetting && !activeTwoPage && pages.size > 1) {
                        "Rotate to landscape or use a wider screen to view pages side by side"
                    } else {
                        "Display two pages side by side on wide or landscape screens"
                    },
                    checked = twoPageSetting,
                    onCheckedChange = { settings.setTwoPageMode(it) },
                )

                // Screen orientation quick selector for convenience when Auto-Rotate is off.
                if (twoPageSetting) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Screen:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        for (mode in ReaderOrientationMode.entries) {
                            FilterChip(
                                selected = orientationMode == mode,
                                onClick = { orientationMode = mode },
                                label = { Text(mode.label) },
                            )
                        }
                    }
                }

                // Flip Sound toggle
                SheetToggleRow(
                    title = "Page flip sound",
                    subtitle = "Subtle paper sound during 3D page turns",
                    checked = flipSoundEnabled,
                    onCheckedChange = { settings.setFlipSoundEnabled(it) },
                )

                // Haptic feedback toggle
                SheetToggleRow(
                    title = "Haptic feedback",
                    subtitle = "Subtle vibration when turning pages",
                    checked = hapticEnabled,
                    onCheckedChange = { settings.setHapticEnabled(it) },
                )
            }
        }
    }

    // ---- Navigation Sheet (Thumbnails / Outline / Bookmarks) --------------------------------

    if (navSheetOpen) {
        ViewerNavigationSheet(
            pages = pages,
            currentPage = displayedPage,
            outline = state.outline,
            bookmarks = state.bookmarks,
            isExternal = state.isExternal,
            colorFilter = themeColorFilter,
            cachedPageFile = { p -> vm.cachedPageFileOrNull(p) },
            awaitPageFile = { idx -> vm.awaitPageFile(idx, thumbnailOnly = true) },
            onJumpToPage = { idx -> jumpToPage(idx) },
            onToggleCurrentBookmark = { vm.toggleBookmark(displayedPage) },
            onRenameBookmark = { id, lbl -> vm.renameBookmark(id, lbl) },
            onDeleteBookmark = { id -> vm.deleteBookmark(id) },
            onDismiss = { navSheetOpen = false },
        )
    }

    // ---- Dialogs --------------------------------------------------------------------------

    when (val d = dialog) {
        ViewerDialog.None -> Unit
        ViewerDialog.Compress -> CompressDialog(
            currentSize = vm.pdfFile().length(),
            onApply = {
                dialog = ViewerDialog.None
                vm.compress(it)
            },
            onDismiss = { dialog = ViewerDialog.None },
        )
        ViewerDialog.Watermark -> WatermarkBgDialog(
            onApply = { opts ->
                dialog = ViewerDialog.None
                vm.applyWatermarkAndBg(opts)
            },
            onDismiss = { dialog = ViewerDialog.None },
        )
        ViewerDialog.Password -> EnhancedPasswordDialog(
            onConfirm = { options ->
                dialog = ViewerDialog.None
                scope.launch {
                    val out = File(context.cacheDir, "protected_${System.nanoTime()}.pdf")
                    try {
                        withContext(Dispatchers.IO) {
                            PdfDirectEditor.protectWithPermissions(vm.pdfFile(), out, options)
                        }
                        Sharing.shareFile(context, out, "${state.title} (protected).pdf")
                    } catch (e: Exception) {
                        snackbar.showSnackbar(e.message ?: "Could not protect the PDF.")
                    }
                }
            },
            onDismiss = { dialog = ViewerDialog.None },
        )
        ViewerDialog.Rename -> TextPromptDialog(
            title = "Rename document",
            label = "Name",
            initial = state.title,
            confirmLabel = "Save",
            onConfirm = {
                dialog = ViewerDialog.None
                vm.rename(it)
            },
            onDismiss = { dialog = ViewerDialog.None },
        )
        ViewerDialog.Ocr -> OcrDialog(
            vm = vm,
            ocrState = state.ocr,
            hasCache = vm.cachedText() != null,
            title = state.title,
            onClose = {
                vm.closeOcr()
                dialog = ViewerDialog.None
            },
        )
        ViewerDialog.SignatureWallet -> SignatureWalletDialog(
            signatures = savedSignatures,
            resolveFile = { sig -> vm.signatureWalletFile(sig) },
            legacySignature = SignatureStore.load(context),
            onPickBitmap = { bmp ->
                signature = bmp
                dialog = ViewerDialog.PlaceSignature
            },
            onDelete = { sig -> vm.deleteWalletSignature(sig) },
            onDrawNew = { isInit -> dialog = ViewerDialog.DrawWalletSignature(isInit) },
            onOpenCertificateSign = { dialog = ViewerDialog.CertificateSign },
            onDismiss = { dialog = ViewerDialog.None },
        )
        is ViewerDialog.DrawWalletSignature -> WalletSignaturePadDialog(
            initialIsInitials = d.isInitials,
            onSaved = { label, isInit, bmp ->
                vm.saveSignatureToWallet(label, isInit, bmp)
                signature = bmp
                dialog = ViewerDialog.PlaceSignature
            },
            onDismiss = { dialog = ViewerDialog.SignatureWallet },
        )
        ViewerDialog.PlaceSignature -> {
            val sig = signature
            val page = pages.getOrNull(displayedPage)
            if (sig != null && page != null) {
                SignaturePlacementDialog(
                    pageFile = vm.pageFile(page),
                    signature = sig,
                    onApply = { nx, ny, nw ->
                        dialog = ViewerDialog.None
                        vm.stamp(displayedPage, sig, nx, ny, nw)
                    },
                    onDismiss = { dialog = ViewerDialog.None },
                )
            } else {
                dialog = ViewerDialog.None
            }
        }
        ViewerDialog.CertificateSign -> CertificateSignDialog(
            currentPage = displayedPage,
            existingSignatures = state.signaturesInfo,
            onSign = { p12, pass, reason, loc, visPage ->
                dialog = ViewerDialog.None
                vm.signWithCertificate(p12, pass, reason, loc, visPage)
            },
            onDismiss = { dialog = ViewerDialog.None },
        )
        ViewerDialog.StampPicker -> StampPickerDialog(
            current = annotateConfig.stamp,
            onPick = { spec ->
                annotateConfig = annotateConfig.copy(tool = AnnotateTool.Stamp, stamp = spec)
                dialog = ViewerDialog.None
            },
            onDismiss = { dialog = ViewerDialog.None },
        )
        ViewerDialog.AnnotationsPanel -> AnnotationsPanelSheet(
            annotations = state.annotations,
            title = state.title,
            onJumpToPage = { p -> jumpToPage(p) },
            onReply = { parent -> dialog = ViewerDialog.CommentThread(parent) },
            onDelete = { a -> vm.deleteAnnotation(a.pageIndex, a.annotIndex) },
            onExportMarkdown = { vm.exportAnnotationsMarkdown() },
            onExportXfdf = { vm.exportAnnotationsXfdf() },
            onDismiss = { dialog = ViewerDialog.None },
        )
        ViewerDialog.HeadersFooters -> HeadersFootersDialog(
            totalPages = pages.size,
            onApply = { opts ->
                dialog = ViewerDialog.None
                vm.applyHeadersFooters(opts)
            },
            onDismiss = { dialog = ViewerDialog.None },
        )
        is ViewerDialog.FormFill -> FormFillSheet(
            fields = state.formFields,
            initialFocusFieldName = d.focusFieldName,
            onJumpToPage = { p -> jumpToPage(p) },
            onSave = { updates, checks, flatten ->
                dialog = ViewerDialog.None
                vm.saveFormValues(updates, checks, flatten)
            },
            onDismiss = { dialog = ViewerDialog.None },
        )
        ViewerDialog.PrintPrep -> PrintPrepDialog(
            totalPages = pages.size,
            onPrint = { opts ->
                dialog = ViewerDialog.None
                vm.preparePrint(context, opts)
            },
            onDismiss = { dialog = ViewerDialog.None },
        )
        ViewerDialog.ConfirmApplyRedactions -> AlertDialog(
            onDismissRequest = { dialog = ViewerDialog.None },
            title = { Text("APPLY REDACTIONS PERMANENTLY?") },
            text = {
                Text(
                    "Underlying text inside marked boxes will be scrubbed from the PDF content stream and replaced with solid black boxes.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    dialog = ViewerDialog.None
                    interactionMode = ViewerInteractionMode.Read
                    vm.applyAllRedactions()
                }) {
                    Text("Scrub Permanently", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { dialog = ViewerDialog.None }) { Text("Cancel") } },
        )
        is ViewerDialog.CalloutPrompt -> TextPromptDialog(
            title = "Add callout note",
            label = "Note text",
            initial = "",
            confirmLabel = "Place",
            onConfirm = { txt ->
                dialog = ViewerDialog.None
                val anchorX = (d.box.left - 0.08f).coerceAtLeast(0.02f)
                val anchorY = (d.box.top + d.box.bottom) * 0.5f
                vm.addCalloutOrTextBox(
                    pageIndex = d.pageIndex,
                    box = d.box,
                    text = txt,
                    colorArgb = annotateConfig.colorArgb,
                    isCallout = true,
                    anchor = anchorX to anchorY,
                )
            },
            onDismiss = { dialog = ViewerDialog.None },
        )
        is ViewerDialog.StickyNotePrompt -> TextPromptDialog(
            title = "Add sticky comment",
            label = "Comment",
            initial = "",
            confirmLabel = "Add",
            onConfirm = { txt ->
                dialog = ViewerDialog.None
                vm.addComment(d.pageIndex, d.nx, d.ny, txt)
            },
            onDismiss = { dialog = ViewerDialog.None },
        )
        is ViewerDialog.CommentThread -> {
            val replies = remember(state.annotations, d.parent) {
                state.annotations.filter {
                    it.pageIndex == d.parent.pageIndex && it.isReply && it.annotIndex > d.parent.annotIndex
                }
            }
            CommentThreadDialog(
                parent = d.parent,
                replies = replies,
                onReply = { txt ->
                    dialog = ViewerDialog.None
                    vm.addComment(
                        pageIndex = d.parent.pageIndex,
                        nx = d.parent.bounds.left,
                        ny = d.parent.bounds.top,
                        text = txt,
                        replyToAnnotIndex = d.parent.annotIndex,
                    )
                },
                onDelete = {
                    dialog = ViewerDialog.None
                    vm.deleteAnnotation(d.parent.pageIndex, d.parent.annotIndex)
                },
                onDismiss = { dialog = ViewerDialog.None },
            )
        }
        is ViewerDialog.TextBoxPrompt -> TextBoxDialog(
            box = d.box,
            onConfirm = { opts ->
                dialog = ViewerDialog.None
                vm.addTextBox(d.pageIndex, opts)
            },
            onDismiss = { dialog = ViewerDialog.None },
        )
        is ViewerDialog.LinkPrompt -> LinkDialog(
            totalPages = pages.size,
            onConfirm = { url, targetPage ->
                dialog = ViewerDialog.None
                vm.addLink(d.pageIndex, d.box, url, targetPage)
            },
            onDismiss = { dialog = ViewerDialog.None },
        )
        is ViewerDialog.FormFieldNamePrompt -> TextPromptDialog(
            title = "New ${d.kind.label} field",
            label = "Field name",
            initial = d.kind.name.lowercase(),
            confirmLabel = "Create",
            onConfirm = { name ->
                dialog = ViewerDialog.None
                vm.addFormField(d.pageIndex, d.kind, d.box, name)
            },
            onDismiss = { dialog = ViewerDialog.None },
        )
    }
}

@Composable
private fun SheetToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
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
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * Google-Drive-style continuous vertical PDF reader filling 100% of the screen width edge-to-edge,
 * with pre-measured page aspect ratios, smooth pinch zoom (25%–500%), double-tap zoom, and
 * seamless vertical pan-to-scroll handoff when zoomed in.
 */
@Composable
private fun ContinuousVerticalReader(
    spreadRanges: List<IntRange>,
    pages: List<PageEntity>,
    listState: LazyListState,
    vm: ViewerViewModel,
    version: Int,
    colorFilter: ColorFilter?,
    placeholderColor: Color,
    resetTrigger: Int,
    interactionLocked: Boolean,
    onTap: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
    onScaleChanged: (Float) -> Unit,
    pageOverlay: @Composable (PageEntity, FittedBounds) -> Unit,
    topClearance: Dp = 0.dp,
    bottomClearance: Dp = 0.dp,
) {
    val scope = rememberCoroutineScope()
    val aspectRatios = remember(version, pages.size) { mutableStateMapOf<Int, Float>() }
    // Only the first and last pages get this breathing room, so the document stays edge-to-edge
    // while scrolling but its first line and last line are never hidden under the floating pills.
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LaunchedEffect(pages, version) {
        val missing = pages.filter { !aspectRatios.containsKey(it.index) }
        if (missing.isNotEmpty()) {
            val measured = withContext(Dispatchers.IO) {
                missing.mapNotNull { page ->
                    val file = vm.cachedPageFileOrNull(page) ?: return@mapNotNull null
                    if (!file.exists()) return@mapNotNull null
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, opts)
                    if (opts.outWidth > 0 && opts.outHeight > 0) {
                        page.index to (opts.outWidth.toFloat() / opts.outHeight.toFloat()).coerceIn(0.25f, 4.0f)
                    } else {
                        null
                    }
                }
            }
            measured.forEach { (idx, ratio) -> aspectRatios[idx] = ratio }
        }
    }

    var scale by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var zoomAnimJob by remember { mutableStateOf<Job?>(null) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }

    val transform = rememberTransformableState { zoomChange, panChange, _ ->
        zoomAnimJob?.cancel()
        val vw = viewport.width.toFloat()
        val vh = viewport.height.toFloat()
        val newScale = (scale * zoomChange).coerceIn(ReaderLayout.MIN_ZOOM, ReaderLayout.MAX_ZOOM)
        val maxX = ((vw * newScale - vw) / 2f).coerceAtLeast(0f)
        val maxY = ((vh * newScale - vh) / 2f).coerceAtLeast(0f)
        val newPanX = if (maxX == 0f) 0f else (panX + panChange.x).coerceIn(-maxX, maxX)
        val rawPanY = panY + panChange.y
        val clampedPanY = if (maxY == 0f) 0f else rawPanY.coerceIn(-maxY, maxY)
        val overflowY = rawPanY - clampedPanY
        if (abs(overflowY) > 0.5f && newScale > ReaderLayout.ZOOM_THRESHOLD && !interactionLocked) {
            listState.dispatchRawDelta(-overflowY / newScale)
        }
        scale = newScale
        panX = newPanX
        panY = clampedPanY
    }

    LaunchedEffect(scale) {
        onZoomChanged(scale > ReaderLayout.ZOOM_THRESHOLD)
        onScaleChanged(scale)
    }

    fun animateZoomTo(targetScale: Float, targetX: Float, targetY: Float) {
        zoomAnimJob?.cancel()
        val startScale = scale
        val startX = panX
        val startY = panY
        zoomAnimJob = scope.launch {
            animate(0f, 1f, animationSpec = tween(250)) { t, _ ->
                scale = startScale + (targetScale - startScale) * t
                panX = startX + (targetX - startX) * t
                panY = startY + (targetY - startY) * t
            }
        }
    }

    LaunchedEffect(resetTrigger) {
        if (resetTrigger > 0) {
            animateZoomTo(1f, 0f, 0f)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { viewport = it }
            .pointerInput(viewport, interactionLocked) {
                if (!interactionLocked) {
                    detectTapGestures(
                        onTap = { onTap() },
                        onDoubleTap = { tap ->
                            if (ReaderLayout.shouldResetOnDoubleTap(scale)) {
                                animateZoomTo(1f, 0f, 0f)
                            } else {
                                val targetScale = ReaderLayout.DOUBLE_TAP_ZOOM
                                val vw = viewport.width.toFloat()
                                val vh = viewport.height.toFloat()
                                val maxX = ((vw * targetScale - vw) / 2f).coerceAtLeast(0f)
                                val maxY = ((vh * targetScale - vh) / 2f).coerceAtLeast(0f)
                                val targetX = ((vw / 2f - tap.x) * (targetScale - 1f)).coerceIn(-maxX, maxX)
                                val targetY = ((vh / 2f - tap.y) * (targetScale - 1f)).coerceIn(-maxY, maxY)
                                animateZoomTo(targetScale, targetX, targetY)
                            }
                        },
                    )
                }
            }
            .transformable(
                state = transform,
                canPan = { !interactionLocked && scale > ReaderLayout.ZOOM_THRESHOLD },
                enabled = !interactionLocked,
            ),
    ) {
        LazyColumn(
            state = listState,
            userScrollEnabled = !interactionLocked && scale <= ReaderLayout.ZOOM_THRESHOLD,
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
            contentPadding = PaddingValues(
                top = statusTop + topClearance,
                bottom = navBottom + bottomClearance,
            ),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = panX
                    translationY = panY
                },
        ) {
            items(
                count = spreadRanges.size,
                key = { idx ->
                    val r = spreadRanges[idx]
                    "${pages.getOrNull(r.first)?.id}_${pages.getOrNull(r.last)?.id}_$idx"
                },
            ) { index ->
                val spread = spreadRanges[index].mapNotNull { pages.getOrNull(it) }
                if (spread.size == 1) {
                    val page = spread[0]
                    val ratio = aspectRatios[page.index] ?: 0.707f
                    SinglePageCanvas(
                        page = page,
                        vm = vm,
                        version = version,
                        colorFilter = colorFilter,
                        placeholderColor = placeholderColor,
                        onDimensionsMeasured = { w, h ->
                            aspectRatios[page.index] = (w / h).coerceIn(0.25f, 4.0f)
                        },
                        pageOverlay = pageOverlay,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(ratio),
                    )
                } else if (spread.size == 2) {
                    val left = spread[0]
                    val right = spread[1]
                    val leftRatio = aspectRatios[left.index] ?: 0.707f
                    val rightRatio = aspectRatios[right.index] ?: 0.707f
                    val spreadRatio = (leftRatio + rightRatio).coerceIn(0.6f, 6.0f)
                    TwoPageSpreadRow(
                        left = left,
                        right = right,
                        vm = vm,
                        version = version,
                        colorFilter = colorFilter,
                        onDimensionsMeasured = { idx, w, h ->
                            aspectRatios[idx] = (w / h).coerceIn(0.25f, 4.0f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(spreadRatio),
                    )
                }
            }
        }
    }
}

/**
 * Displays either 1 page or 2 side-by-side pages edge-to-edge with smooth pinch zoom (25%–500%),
 * centered layout when zoomed out below Fit-to-Page, edge-safe panning when zoomed in,
 * animated double-tap zoom reset, and non-destructive reading theme filter.
 */
@Composable
private fun ZoomableSpread(
    spread: List<PageEntity>,
    vm: ViewerViewModel,
    version: Int,
    colorFilter: ColorFilter?,
    placeholderColor: Color,
    isCurrent: Boolean,
    resetTrigger: Int,
    interactionLocked: Boolean = false,
    onTap: () -> Unit = {},
    onZoomChanged: (Boolean) -> Unit,
    onScaleChanged: (Float) -> Unit,
    pageOverlay: @Composable (PageEntity, FittedBounds) -> Unit = { _, _ -> },
) {
    val scope = rememberCoroutineScope()

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var zoomAnimJob by remember { mutableStateOf<Job?>(null) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var contentW by remember { mutableFloatStateOf(if (spread.size == 2) 1414f else 1000f) }
    var contentH by remember { mutableFloatStateOf(1414f) }

    val transform = rememberTransformableState { zoomChange, panChange, _ ->
        zoomAnimJob?.cancel()
        val vw = viewport.width.toFloat()
        val vh = viewport.height.toFloat()
        val fitted = ReaderLayout.computeFittedBounds(vw, vh, contentW, contentH, paddingPx = 0f)
        val newScale = (scale * zoomChange).coerceIn(ReaderLayout.MIN_ZOOM, ReaderLayout.MAX_ZOOM)
        val newOffset = ReaderLayout.clampPanOffset(
            offset = offset + panChange,
            scale = newScale,
            viewportW = vw,
            viewportH = vh,
            fittedW = fitted.width,
            fittedH = fitted.height,
        )
        scale = newScale
        offset = newOffset
    }

    LaunchedEffect(isCurrent, scale) {
        if (isCurrent) {
            onZoomChanged(scale > ReaderLayout.ZOOM_THRESHOLD)
            onScaleChanged(scale)
        }
    }

    fun animateZoomTo(targetScale: Float, targetOffset: Offset) {
        zoomAnimJob?.cancel()
        val startScale = scale
        val startOffset = offset
        zoomAnimJob = scope.launch {
            animate(0f, 1f, animationSpec = tween(250)) { t, _ ->
                scale = startScale + (targetScale - startScale) * t
                offset = Offset(
                    x = startOffset.x + (targetOffset.x - startOffset.x) * t,
                    y = startOffset.y + (targetOffset.y - startOffset.y) * t,
                )
            }
        }
    }

    LaunchedEffect(resetTrigger) {
        if (resetTrigger > 0) {
            animateZoomTo(1f, Offset.Zero)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { viewport = it }
            .pointerInput(viewport, contentW, contentH, interactionLocked) {
                if (!interactionLocked) {
                    detectTapGestures(
                        onTap = { onTap() },
                        onDoubleTap = { tap ->
                            if (ReaderLayout.shouldResetOnDoubleTap(scale)) {
                                animateZoomTo(1f, Offset.Zero)
                            } else {
                                val targetScale = ReaderLayout.DOUBLE_TAP_ZOOM
                                val vw = viewport.width.toFloat()
                                val vh = viewport.height.toFloat()
                                val fitted = ReaderLayout.computeFittedBounds(vw, vh, contentW, contentH, paddingPx = 0f)
                                val center = Offset(vw / 2f, vh / 2f)
                                val rawOffset = (center - tap) * (targetScale - 1f)
                                val clamped = ReaderLayout.clampPanOffset(
                                    rawOffset, targetScale, vw, vh, fitted.width, fitted.height,
                                )
                                animateZoomTo(targetScale, clamped)
                            }
                        },
                    )
                }
            }
            .transformable(
                state = transform,
                canPan = { !interactionLocked && scale > ReaderLayout.ZOOM_THRESHOLD },
                enabled = !interactionLocked,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val layerModifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            }

        if (spread.size == 1) {
            SinglePageCanvas(
                page = spread[0],
                vm = vm,
                version = version,
                colorFilter = colorFilter,
                placeholderColor = placeholderColor,
                onDimensionsMeasured = { w, h ->
                    contentW = w
                    contentH = h
                },
                pageOverlay = pageOverlay,
                modifier = layerModifier,
            )
        } else {
            TwoPageSpreadRow(
                left = spread[0],
                right = spread[1],
                vm = vm,
                version = version,
                colorFilter = colorFilter,
                onDimensionsMeasured = { idx, w, h ->
                    if (idx == spread[0].index) {
                        contentW = w * 2f
                        contentH = h
                    }
                },
                modifier = layerModifier,
            )
        }
    }
}

@Composable
private fun SinglePageCanvas(
    page: PageEntity,
    vm: ViewerViewModel,
    version: Int,
    colorFilter: ColorFilter?,
    placeholderColor: Color,
    onDimensionsMeasured: (Float, Float) -> Unit,
    pageOverlay: @Composable (PageEntity, FittedBounds) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var loadingPage by remember(page.id, version) { mutableStateOf(false) }
    val resolvedFile by produceState<File?>(
        initialValue = vm.cachedPageFileOrNull(page),
        page.id,
        version,
    ) {
        if (value == null) {
            loadingPage = true
            value = vm.awaitPageFile(page.index)
            loadingPage = false
        }
    }
    var contentW by remember(page.id, version) { mutableFloatStateOf(1000f) }
    var contentH by remember(page.id, version) { mutableFloatStateOf(1414f) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier = modifier
            .background(placeholderColor)
            .onSizeChanged { boxSize = it },
        contentAlignment = Alignment.Center,
    ) {
        val file = resolvedFile
        when {
            loadingPage && file == null -> CircularProgressIndicator(Modifier.size(28.dp))
            file == null -> Text(
                "Could not render page ${page.index + 1}.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(file)
                        .memoryCacheKey("${page.imagePath}_${version}_${file.lastModified()}")
                        .size(Size.ORIGINAL)
                        .build(),
                    contentDescription = "Page ${page.index + 1}",
                    contentScale = ContentScale.Fit,
                    colorFilter = colorFilter,
                    onSuccess = { imgState ->
                        val s = imgState.painter.intrinsicSize
                        if (s.width.isFinite() && s.height.isFinite() && s.width > 1f && s.height > 1f) {
                            contentW = s.width
                            contentH = s.height
                            onDimensionsMeasured(s.width, s.height)
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                if (boxSize.width > 0 && boxSize.height > 0) {
                    val fitted = remember(boxSize, contentW, contentH) {
                        ReaderLayout.computeFittedBounds(
                            viewportW = boxSize.width.toFloat(),
                            viewportH = boxSize.height.toFloat(),
                            contentW = contentW,
                            contentH = contentH,
                            paddingPx = 0f,
                        )
                    }
                    pageOverlay(page, fitted)
                }
            }
        }
    }
}

@Composable
private fun TwoPageSpreadRow(
    left: PageEntity,
    right: PageEntity,
    vm: ViewerViewModel,
    version: Int,
    colorFilter: ColorFilter?,
    onDimensionsMeasured: (Int, Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val leftFileState by produceState<File?>(
        initialValue = vm.cachedPageFileOrNull(left),
        left.id,
        version,
    ) {
        value = vm.awaitPageFile(left.index)
    }
    val rightFileState by produceState<File?>(
        initialValue = vm.cachedPageFileOrNull(right),
        right.id,
        version,
    ) {
        value = vm.awaitPageFile(right.index)
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentAlignment = Alignment.CenterEnd,
        ) {
            val lf = leftFileState
            if (lf == null) {
                CircularProgressIndicator(Modifier.align(Alignment.Center).size(24.dp))
            } else {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(lf)
                        .memoryCacheKey("${left.imagePath}_${version}_${lf.lastModified()}")
                        .size(Size.ORIGINAL)
                        .build(),
                    contentDescription = "Page ${left.index + 1}",
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterEnd,
                    colorFilter = colorFilter,
                    onSuccess = { imgState ->
                        val s = imgState.painter.intrinsicSize
                        if (s.width.isFinite() && s.height.isFinite() && s.width > 1f && s.height > 1f) {
                            onDimensionsMeasured(left.index, s.width, s.height)
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Box(
            Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0x00000000), Color(0x28000000), Color(0x00000000)),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentAlignment = Alignment.CenterStart,
        ) {
            val rf = rightFileState
            if (rf == null) {
                CircularProgressIndicator(Modifier.align(Alignment.Center).size(24.dp))
            } else {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(rf)
                        .memoryCacheKey("${right.imagePath}_${version}_${rf.lastModified()}")
                        .size(Size.ORIGINAL)
                        .build(),
                    contentDescription = "Page ${right.index + 1}",
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    colorFilter = colorFilter,
                    onSuccess = { imgState ->
                        val s = imgState.painter.intrinsicSize
                        if (s.width.isFinite() && s.height.isFinite() && s.width > 1f && s.height > 1f) {
                            onDimensionsMeasured(right.index, s.width, s.height)
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

// ---- Dialogs -------------------------------------------------------------------------------

@Composable
fun TextPromptDialog(
    title: String,
    label: String,
    initial: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value) }, enabled = value.isNotBlank()) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun CompressDialog(currentSize: Long, onApply: (CompressLevel) -> Unit, onDismiss: () -> Unit) {
    var level by remember { mutableStateOf(CompressLevel.Balanced) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Compress") },
        text = {
            Column {
                Text("Current PDF: ${Formatters.fileSize(currentSize)}", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                for (l in CompressLevel.values()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { level = l },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = level == l, onClick = { level = l })
                        Column {
                            Text(l.label)
                            Text(
                                l.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Only the pictures are re-encoded. Selectable text stays selectable. You can undo this.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onApply(level) }) { Text("Compress") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun PasswordDialog(
    title: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    askTwice: Boolean = true,
) {
    var one by remember { mutableStateOf("") }
    var two by remember { mutableStateOf("") }
    val mismatch = askTwice && two.isNotEmpty() && one != two
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = one,
                    onValueChange = { one = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (askTwice) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = two,
                        onValueChange = { two = it },
                        label = { Text("Repeat password") },
                        singleLine = true,
                        isError = mismatch,
                        supportingText = if (mismatch) ({ Text("The passwords do not match.") }) else null,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "If you forget this password the PDF cannot be opened. Nothing here can recover it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = one.isNotEmpty() && (!askTwice || one == two),
                onClick = { onConfirm(one) },
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun OcrDialog(
    vm: ViewerViewModel,
    ocrState: OcrState,
    hasCache: Boolean,
    title: String,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as PocketPdfApp
    var language by remember { mutableStateOf(app.container.settings.ocrLanguage) }
    val saver = rememberFileSaver("text/plain") { }

    AlertDialog(
        onDismissRequest = { if (!ocrState.running) onClose() },
        title = { Text("Text from this document") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                when {
                    ocrState.running -> {
                        Text("Reading page ${ocrState.done + 1} of ${ocrState.total}…")
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { if (ocrState.total == 0) 0f else ocrState.done.toFloat() / ocrState.total },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    ocrState.text != null -> {
                        if (ocrState.text.isBlank()) {
                            Text("No text was found. Try another language, or a sharper scan.")
                        } else {
                            SelectionContainer { Text(ocrState.text) }
                        }
                    }
                    else -> {
                        if (ocrState.error != null) {
                            Text(ocrState.error, color = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.height(8.dp))
                        }
                        Text("Language of the text", style = MaterialTheme.typography.labelLarge)
                        for (l in OcrLanguage.values()) {
                            val reason = app.container.ocr.unavailableReason(l)
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { language = l },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = language == l, onClick = { language = l })
                                Column {
                                    Text(l.label)
                                    if (reason != null) {
                                        Text(
                                            "Needs its language file (Settings)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Printed text reads well. Handwriting usually does not: no on-device model fixes that.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            val text = ocrState.text
            when {
                ocrState.running -> TextButton(onClick = { vm.cancelOcr() }) { Text("Cancel") }
                text != null && text.isNotBlank() -> Row {
                    TextButton(onClick = { Sharing.copyText(context, text) }) { Text("Copy") }
                    TextButton(onClick = { Sharing.shareText(context, text, title) }) { Text("Share") }
                    TextButton(onClick = {
                        val file = File(context.cacheDir, "ocr_${System.nanoTime()}.txt")
                        file.writeText(text)
                        saver(file, "$title.txt")
                    }) { Text("Save .txt") }
                }
                text != null -> TextButton(onClick = { vm.closeOcr() }) { Text("Try again") }
                else -> TextButton(onClick = { vm.runOcr(language) }) { Text("Extract text") }
            }
        },
        dismissButton = {
            if (!ocrState.running) {
                Row {
                    if (ocrState.text == null && hasCache) {
                        TextButton(onClick = { vm.showCachedText() }) { Text("Saved text") }
                    }
                    if (ocrState.text != null) {
                        TextButton(onClick = { vm.closeOcr() }) { Text("Read again") }
                    }
                    TextButton(onClick = onClose) { Text("Close") }
                }
            }
        },
    )
}
