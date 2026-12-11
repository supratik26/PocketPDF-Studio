package app.pocketpdf.ui.library

import android.content.res.Configuration
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pocketpdf.PocketPdfApp
import app.pocketpdf.core.Formatters
import app.pocketpdf.data.db.DocumentEntity
import app.pocketpdf.data.db.FolderEntity
import app.pocketpdf.data.db.FolderWithCount
import app.pocketpdf.data.repo.LibraryFilter
import app.pocketpdf.data.repo.OcrMatchPreview
import app.pocketpdf.engine.pdf.OfficeConverter
import app.pocketpdf.ui.AppViewModelProvider
import app.pocketpdf.ui.theme.BrutalFilterChip
import app.pocketpdf.ui.theme.BrutalGlassBackdrop
import app.pocketpdf.ui.theme.BrutalGlassCard
import app.pocketpdf.ui.theme.BrutalSectionHeader
import app.pocketpdf.ui.theme.LocalReduceMotion
import app.pocketpdf.ui.theme.Motion
import app.pocketpdf.ui.theme.StudioPrimaryButton
import app.pocketpdf.ui.theme.StudioSecondaryButton
import app.pocketpdf.ui.theme.TileColors
import app.pocketpdf.ui.theme.appBarColors
import app.pocketpdf.ui.theme.brutalGlassSurface
import app.pocketpdf.ui.theme.brutalShadow
import app.pocketpdf.ui.theme.hairlineBorder
import app.pocketpdf.ui.theme.hairlineBorderStrong
import app.pocketpdf.ui.theme.snappyItem
import app.pocketpdf.ui.theme.studioAccentSoft
import app.pocketpdf.ui.theme.studioCoral
import app.pocketpdf.ui.theme.studioCoralSoft
import app.pocketpdf.ui.theme.studioOchre
import app.pocketpdf.ui.theme.studioPrimaryFill
import app.pocketpdf.ui.theme.studioPrimaryInk
import app.pocketpdf.ui.theme.studioSage
import app.pocketpdf.ui.theme.studioSageSoft
import app.pocketpdf.ui.theme.studioSoftSurface
import app.pocketpdf.ui.tools.importPdfFromUri
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private sealed interface LibraryDialog {
    data object NewFolder : LibraryDialog
    data object ImportUrl : LibraryDialog
    data object ConfirmEmptyTrash : LibraryDialog
    data class ConfirmDeleteForever(val doc: DocumentEntity) : LibraryDialog
    data class RenameFolder(val folder: FolderEntity) : LibraryDialog
    data class DeleteFolder(val folder: FolderEntity) : LibraryDialog
    data class RenameDocument(val doc: DocumentEntity) : LibraryDialog
    data class MoveDocument(val doc: DocumentEntity) : LibraryDialog
    data class BatchMove(val ids: Set<String>) : LibraryDialog
}

private val LibraryFiltersInLibrary = listOf(
    LibraryFilter.All,
    LibraryFilter.Recent,
    LibraryFilter.Favourite,
    LibraryFilter.Trash,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onScan: () -> Unit,
    onOpenDocument: (String) -> Unit,
    onSettings: () -> Unit,
    @Suppress("UNUSED_PARAMETER") bottomBar: @Composable () -> Unit,
    viewModel: LibraryViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val app = context.applicationContext as PocketPdfApp
    val repo = app.container.repository
    val scheme = MaterialTheme.colorScheme
    val reduceMotion = LocalReduceMotion.current
    val scope = rememberCoroutineScope()

    var gridView by rememberSaveable { mutableStateOf(true) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showAddSheet by remember { mutableStateOf(false) }
    var actionDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var dialog by remember { mutableStateOf<LibraryDialog?>(null) }

    val importer = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                Toast.makeText(context, "Importing…", Toast.LENGTH_SHORT).show()
                val message = importPdfFromUri(context, uri)
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    BackHandler(enabled = selectedIds.isNotEmpty()) {
        selectedIds = emptySet()
    }
    BackHandler(enabled = selectedIds.isEmpty() && state.folderId != null) {
        viewModel.selectFolder(null)
    }

    BrutalGlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            Text(
                                "Pocket PDF",
                                style = MaterialTheme.typography.titleLarge,
                                color = scheme.onBackground,
                            )
                        },
                        colors = appBarColors(),
                        actions = {
                            IconButton(
                                onClick = {
                                    selectedIds = if (selectedIds.isEmpty() && state.documents.isNotEmpty()) {
                                        setOf(state.documents.first().id)
                                    } else {
                                        emptySet()
                                    }
                                },
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selectedIds.isNotEmpty()) scheme.studioAccentSoft else Color.Transparent,
                                    ),
                            ) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = "Select multiple",
                                    tint = if (selectedIds.isNotEmpty()) scheme.primary else scheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = onSettings,
                                modifier = Modifier.size(42.dp),
                            ) {
                                Icon(
                                    Icons.Filled.Settings,
                                    contentDescription = "Settings",
                                    tint = scheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .height(42.dp)
                                    .clip(CircleShape)
                                    .background(scheme.studioPrimaryFill)
                                    .clickable { showAddSheet = true }
                                    .padding(horizontal = 16.dp),
                            ) {
                                Icon(
                                    Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = scheme.studioPrimaryInk,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    "Add",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = scheme.studioPrimaryInk,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                        },
                    )
                    HorizontalDivider(thickness = 1.dp, color = scheme.hairlineBorder)
                }
            },
        ) { inner ->
            val config = LocalConfiguration.current
            val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE || config.screenWidthDp >= 600
            val searching = state.query.isNotBlank()
            val showAsList = !gridView || state.filter == LibraryFilter.Trash || searching
            val gridColumns = when {
                showAsList && isLandscape -> 2
                showAsList -> 1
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 116.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    StudioSearchField(
                        value = state.query,
                        onValueChange = viewModel::setQuery,
                        placeholder = "Search titles & OCR text…",
                        scopeTag = "OCR + TITLE",
                        autoFocus = false,
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    FolderPillStrip(
                        folders = state.folders,
                        selectedId = state.folderId,
                        totalActiveDocs = if (state.folderId == null && state.filter == LibraryFilter.All && !searching) {
                            state.documents.size
                        } else {
                            state.folders.sumOf { it.docCount }
                        },
                        onSelect = {
                            if (state.filter == LibraryFilter.Trash) viewModel.setFilter(LibraryFilter.All)
                            viewModel.selectFolder(it)
                        },
                        onNewFolder = { dialog = LibraryDialog.NewFolder },
                    )
                }

                state.selectedFolder?.let { selected ->
                    if (state.filter != LibraryFilter.Trash) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            FolderHeader(
                                name = selected.folder.name,
                                onRename = { dialog = LibraryDialog.RenameFolder(selected.folder) },
                                onDelete = { dialog = LibraryDialog.DeleteFolder(selected.folder) },
                            )
                        }
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    FilterAndViewStrip(
                        selected = state.filter,
                        sort = state.sort,
                        trashCount = state.trashCount,
                        gridView = gridView,
                        onSelectFilter = viewModel::setFilter,
                        onCycleSort = {
                            val entries = LibrarySort.entries
                            viewModel.setSort(entries[(entries.indexOf(state.sort) + 1) % entries.size])
                        },
                        onToggleView = { gridView = !gridView },
                    )
                }

                if (state.filter == LibraryFilter.Trash && state.documents.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                "Auto-purged after 30 days",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                            StudioSecondaryButton(
                                text = "Empty Trash",
                                icon = Icons.Filled.DeleteForever,
                                contentColor = scheme.studioCoral,
                                onClick = { dialog = LibraryDialog.ConfirmEmptyTrash },
                            )
                        }
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    AnimatedVisibility(
                        visible = selectedIds.isNotEmpty(),
                        enter = if (reduceMotion) fadeIn(Motion.quick()) else fadeIn(Motion.panelOpen()) + expandVertically(Motion.panelOpen()),
                        exit = if (reduceMotion) fadeOut(Motion.exit()) else fadeOut(Motion.exit()) + shrinkVertically(Motion.exit()),
                    ) {
                        BatchActionBar(
                            count = selectedIds.size,
                            onMerge = {
                                val ordered = state.documents.filter { it.id in selectedIds }
                                if (ordered.size >= 2) {
                                    scope.launch {
                                        val out = File(context.cacheDir, "merge_${System.nanoTime()}.pdf")
                                        try {
                                            val newId = withContext(Dispatchers.IO) {
                                                app.container.pdf.merge(ordered.map { repo.pdfFile(it.id) }, out)
                                                repo.importPdf(out, "Merged ${ordered.size} PDFs", state.folderId)
                                            }
                                            selectedIds = emptySet()
                                            onOpenDocument(newId)
                                        } catch (e: Exception) {
                                            Toast.makeText(context, e.message ?: "Merge failed.", Toast.LENGTH_LONG).show()
                                        } finally {
                                            out.delete()
                                        }
                                    }
                                }
                            },
                            onMove = { dialog = LibraryDialog.BatchMove(selectedIds) },
                            onTrash = {
                                viewModel.moveAllToTrash(selectedIds)
                                selectedIds = emptySet()
                                Toast.makeText(context, "Moved to Library → Trash.", Toast.LENGTH_SHORT).show()
                            },
                            onClear = { selectedIds = emptySet() },
                        )
                    }
                }

                if (state.documents.isNotEmpty() && state.filter != LibraryFilter.Trash) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SummaryLine(state)
                    }
                }

                if (state.loaded && state.documents.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyState(filter = state.filter, searching = searching)
                    }
                }

                items(state.documents, key = { it.id }) { doc ->
                    val isSelected = doc.id in selectedIds
                    val hasOcr = doc.id in state.ocrDocumentIds
                    val ocrMatch = if (searching) state.ocrMatches[doc.id] else null
                    val onCardTap = {
                        if (state.filter == LibraryFilter.Trash) {
                            Toast.makeText(context, "Restore document to open it.", Toast.LENGTH_SHORT).show()
                        } else if (selectedIds.isNotEmpty()) {
                            selectedIds = if (isSelected) selectedIds - doc.id else selectedIds + doc.id
                        } else {
                            onOpenDocument(doc.id)
                        }
                    }
                    val onCardLongPress = {
                        if (state.filter != LibraryFilter.Trash) {
                            selectedIds = if (isSelected) selectedIds - doc.id else selectedIds + doc.id
                        }
                    }

                    if (!showAsList) {
                        DocumentCard(
                            modifier = snappyItem(),
                            doc = doc,
                            thumbnail = repo.thumbnailFile(doc.id),
                            hasOcr = hasOcr,
                            selected = isSelected,
                            onOpen = onCardTap,
                            onLongClick = onCardLongPress,
                            onOpenMenu = { actionDoc = doc },
                        )
                    } else {
                        DocumentListRow(
                            modifier = snappyItem(),
                            doc = doc,
                            thumbnail = repo.thumbnailFile(doc.id),
                            hasOcr = hasOcr,
                            ocrMatch = ocrMatch,
                            selected = isSelected,
                            trashed = state.filter == LibraryFilter.Trash,
                            onOpen = onCardTap,
                            onLongClick = onCardLongPress,
                            onOpenMenu = { actionDoc = doc },
                            onRestore = {
                                viewModel.restore(doc)
                                Toast.makeText(context, "Restored “${doc.title}”.", Toast.LENGTH_SHORT).show()
                            },
                            onDeleteForever = { dialog = LibraryDialog.ConfirmDeleteForever(doc) },
                        )
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = scheme.surface,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "Add to Library",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                )
                SheetActionRow(
                    icon = Icons.Filled.Description,
                    label = "Import PDF from Files",
                    subtitle = "Pick a local document from phone storage",
                    onClick = {
                        showAddSheet = false
                        importer.launch(arrayOf("application/pdf"))
                    },
                )
                SheetActionRow(
                    icon = Icons.Filled.CameraAlt,
                    label = "Scan with Camera",
                    subtitle = "Auto-detect corners & clean up lighting",
                    onClick = {
                        showAddSheet = false
                        onScan()
                    },
                )
                SheetActionRow(
                    icon = Icons.Filled.CloudDownload,
                    label = "Import from Web / Cloud URL",
                    subtitle = "Direct HTTPS, Google Drive, or Dropbox PDF link",
                    onClick = {
                        showAddSheet = false
                        dialog = LibraryDialog.ImportUrl
                    },
                )
                SheetActionRow(
                    icon = Icons.Filled.Add,
                    label = "Add Sample PDF",
                    subtitle = "Create a practice multi-page contract",
                    onClick = {
                        showAddSheet = false
                        viewModel.addSample()
                    },
                )
            }
        }
    }

    actionDoc?.let { doc ->
        ModalBottomSheet(
            onDismissRequest = { actionDoc = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = scheme.surface,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Column(Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                    Text(
                        doc.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${Formatters.pagesLabel(doc.pageCount)} · ${Formatters.fileSize(doc.sizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(6.dp))
                SheetActionRow(
                    icon = if (doc.isFavourite) Icons.Filled.StarBorder else Icons.Filled.Star,
                    label = if (doc.isFavourite) "Remove from Favourites" else "Add to Favourites",
                    iconTint = scheme.studioOchre,
                    onClick = {
                        actionDoc = null
                        viewModel.toggleFavourite(doc)
                    },
                )
                SheetActionRow(
                    icon = Icons.Filled.Edit,
                    label = "Rename Document",
                    onClick = {
                        actionDoc = null
                        dialog = LibraryDialog.RenameDocument(doc)
                    },
                )
                SheetActionRow(
                    icon = Icons.Filled.Folder,
                    label = "Move to Folder",
                    onClick = {
                        actionDoc = null
                        dialog = LibraryDialog.MoveDocument(doc)
                    },
                )
                SheetActionRow(
                    icon = Icons.Filled.Delete,
                    label = "Move to Trash",
                    labelColor = scheme.studioCoral,
                    iconTint = scheme.studioCoral,
                    onClick = {
                        actionDoc = null
                        viewModel.moveToTrash(doc)
                        Toast.makeText(context, "Moved to Trash.", Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }
    }

    when (val d = dialog) {
        null -> Unit
        LibraryDialog.NewFolder -> TextInputDialog(
            title = "New folder",
            label = "Folder name",
            initial = "",
            confirmLabel = "Create",
            onConfirm = {
                viewModel.createFolder(it)
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        LibraryDialog.ImportUrl -> TextInputDialog(
            title = "Import from Web / Cloud URL",
            label = "HTTPS, Google Drive, or Dropbox URL",
            initial = "",
            confirmLabel = "Download",
            onConfirm = { rawUrl ->
                dialog = null
                scope.launch {
                    Toast.makeText(context, "Downloading…", Toast.LENGTH_SHORT).show()
                    try {
                        val newId = withContext(Dispatchers.IO) {
                            val dl = app.container.urlFetcher.download(rawUrl.trim())
                            val outPdf = File(context.cacheDir, "url_${System.nanoTime()}.pdf")
                            try {
                                when (dl.extension) {
                                    "pdf" -> repo.importPdf(dl.file, dl.suggestedName, state.folderId)
                                    "docx", "xlsx", "pptx" -> {
                                        OfficeConverter.officeToPdf(dl.file, dl.extension, outPdf)
                                        repo.importPdf(outPdf, dl.suggestedName, state.folderId)
                                    }
                                    "txt" -> {
                                        app.container.pdf.textToPdf(dl.file.readText(), outPdf)
                                        repo.importPdf(outPdf, dl.suggestedName, state.folderId)
                                    }
                                    "jpg", "png" -> {
                                        app.container.pdf.imagesToPdf(listOf(dl.file), outPdf)
                                        repo.importPdf(outPdf, dl.suggestedName, state.folderId)
                                    }
                                    else -> repo.importPdf(dl.file, dl.suggestedName, state.folderId)
                                }
                            } finally {
                                dl.file.delete()
                                outPdf.delete()
                            }
                        }
                        onOpenDocument(newId)
                    } catch (e: Exception) {
                        Toast.makeText(context, e.message ?: "Download failed.", Toast.LENGTH_LONG).show()
                    }
                }
            },
            onDismiss = { dialog = null },
        )
        LibraryDialog.ConfirmEmptyTrash -> ConfirmDialog(
            title = "Empty Trash?",
            message = "All trashed PDFs will be permanently deleted.",
            confirmLabel = "Empty Trash",
            onConfirm = {
                viewModel.emptyTrash()
                dialog = null
                Toast.makeText(context, "Trash emptied.", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { dialog = null },
        )
        is LibraryDialog.ConfirmDeleteForever -> ConfirmDialog(
            title = "Delete forever?",
            message = "“${d.doc.title}” will be removed permanently and cannot be restored.",
            confirmLabel = "Delete",
            onConfirm = {
                viewModel.deleteForever(d.doc)
                dialog = null
                Toast.makeText(context, "Deleted permanently.", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { dialog = null },
        )
        is LibraryDialog.RenameFolder -> TextInputDialog(
            title = "Rename folder",
            label = "Folder name",
            initial = d.folder.name,
            confirmLabel = "Save",
            onConfirm = {
                viewModel.renameFolder(d.folder.id, it)
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        is LibraryDialog.DeleteFolder -> ConfirmDialog(
            title = "Delete “${d.folder.name}”?",
            message = "Documents inside stay in All Files.",
            confirmLabel = "Delete",
            onConfirm = {
                viewModel.deleteFolder(d.folder.id)
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        is LibraryDialog.RenameDocument -> TextInputDialog(
            title = "Rename document",
            label = "Name",
            initial = d.doc.title,
            confirmLabel = "Save",
            onConfirm = {
                viewModel.rename(d.doc, it)
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        is LibraryDialog.MoveDocument -> MoveDialog(
            folders = state.folders,
            current = d.doc.folderId,
            onPick = { target ->
                viewModel.moveToFolder(d.doc, target)
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        is LibraryDialog.BatchMove -> MoveDialog(
            folders = state.folders,
            current = state.folderId,
            onPick = { target ->
                viewModel.moveAllToFolder(d.ids, target)
                selectedIds = emptySet()
                dialog = null
            },
            onDismiss = { dialog = null },
        )
    }
}

/** Dedicated global search tab in the floating pill dock. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibrarySearchScreen(
    onOpenDocument: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") bottomBar: @Composable () -> Unit,
    viewModel: LibraryViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val repo = (context.applicationContext as PocketPdfApp).container.repository
    val scheme = MaterialTheme.colorScheme
    var renameDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var actionDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var moveDoc by remember { mutableStateOf<DocumentEntity?>(null) }

    BrutalGlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("Search", style = MaterialTheme.typography.titleLarge)
                                Box(
                                    modifier = Modifier
                                        .background(scheme.studioSoftSurface, CircleShape)
                                        .border(1.dp, scheme.hairlineBorder, CircleShape)
                                        .padding(horizontal = 9.dp, vertical = 3.dp),
                                ) {
                                    Text(
                                        "${state.documents.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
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
            val searching = state.query.isNotBlank()
            LazyVerticalGrid(
                columns = GridCells.Fixed(if (isLandscape) 2 else 1),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .displayCutoutPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 116.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    StudioSearchField(
                        value = state.query,
                        onValueChange = viewModel::setQuery,
                        placeholder = "Search titles & OCR text…",
                        scopeTag = "OCR + TITLE",
                        autoFocus = true,
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    BrutalSectionHeader(
                        indexTag = if (!searching) "" else "${state.documents.size}",
                        title = if (!searching) "All Documents" else "Matching PDFs",
                    )
                }
                if (state.loaded && state.documents.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyState(filter = LibraryFilter.All, searching = true)
                    }
                }
                items(state.documents, key = { it.id }) { doc ->
                    DocumentListRow(
                        modifier = snappyItem(),
                        doc = doc,
                        thumbnail = repo.thumbnailFile(doc.id),
                        hasOcr = doc.id in state.ocrDocumentIds,
                        ocrMatch = if (searching) state.ocrMatches[doc.id] else null,
                        selected = false,
                        trashed = false,
                        onOpen = { onOpenDocument(doc.id) },
                        onLongClick = {},
                        onOpenMenu = { actionDoc = doc },
                        onRestore = {},
                        onDeleteForever = {},
                    )
                }
            }
        }
    }

    actionDoc?.let { doc ->
        ModalBottomSheet(
            onDismissRequest = { actionDoc = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = scheme.surface,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, bottom = 28.dp),
            ) {
                Text(
                    doc.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                )
                SheetActionRow(
                    icon = if (doc.isFavourite) Icons.Filled.StarBorder else Icons.Filled.Star,
                    label = if (doc.isFavourite) "Remove from Favourites" else "Add to Favourites",
                    iconTint = scheme.studioOchre,
                    onClick = {
                        actionDoc = null
                        viewModel.toggleFavourite(doc)
                    },
                )
                SheetActionRow(
                    icon = Icons.Filled.Edit,
                    label = "Rename Document",
                    onClick = {
                        actionDoc = null
                        renameDoc = doc
                    },
                )
                SheetActionRow(
                    icon = Icons.Filled.Folder,
                    label = "Move to Folder",
                    onClick = {
                        actionDoc = null
                        moveDoc = doc
                    },
                )
                SheetActionRow(
                    icon = Icons.Filled.Delete,
                    label = "Move to Trash",
                    labelColor = scheme.studioCoral,
                    iconTint = scheme.studioCoral,
                    onClick = {
                        actionDoc = null
                        viewModel.moveToTrash(doc)
                        Toast.makeText(context, "Moved to Trash.", Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }
    }

    renameDoc?.let { doc ->
        TextInputDialog(
            title = "Rename document",
            label = "Name",
            initial = doc.title,
            confirmLabel = "Save",
            onConfirm = {
                viewModel.rename(doc, it)
                renameDoc = null
            },
            onDismiss = { renameDoc = null },
        )
    }

    moveDoc?.let { doc ->
        MoveDialog(
            folders = state.folders,
            current = doc.folderId,
            onPick = { target ->
                viewModel.moveToFolder(doc, target)
                moveDoc = null
            },
            onDismiss = { moveDoc = null },
        )
    }
}

@Composable
fun StudioSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    scopeTag: String? = null,
    autoFocus: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val focus = remember { FocusRequester() }
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .brutalGlassSurface(
                containerColor = scheme.surface,
                borderColor = scheme.hairlineBorder,
                shadowColor = scheme.brutalShadow,
                cornerRadius = 999.dp,
                borderWidth = 1.dp,
                shadowOffset = 2.dp,
            )
            .padding(start = 16.dp, end = 10.dp),
    ) {
        Icon(
            Icons.Filled.Search,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        TextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            singleLine = true,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
                focusedTextColor = scheme.onSurface,
                unfocusedTextColor = scheme.onSurface,
            ),
            modifier = Modifier
                .weight(1f)
                .then(if (autoFocus) Modifier.focusRequester(focus) else Modifier),
        )
        if (value.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(scheme.studioSoftSurface)
                    .clickable { onValueChange("") }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text("Clear", style = MaterialTheme.typography.labelMedium, color = scheme.onSurface)
            }
        } else if (scopeTag != null) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(scheme.studioAccentSoft)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(scopeTag, style = MaterialTheme.typography.labelSmall, color = scheme.primary)
            }
        }
    }
    if (autoFocus) {
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    }
}

@Composable
private fun FolderPillStrip(
    folders: List<FolderWithCount>,
    selectedId: String?,
    totalActiveDocs: Int,
    onSelect: (String?) -> Unit,
    onNewFolder: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 2.dp),
    ) {
        item("all_files") {
            FolderPill(
                label = "All Files",
                count = totalActiveDocs,
                dotColor = null,
                selected = selectedId == null,
                onClick = { onSelect(null) },
            )
        }
        itemsIndexed(folders, key = { _, f -> f.folder.id }) { idx, f ->
            val selected = f.folder.id == selectedId
            FolderPill(
                label = f.folder.name,
                count = f.docCount,
                dotColor = TileColors[idx % TileColors.size],
                selected = selected,
                onClick = { onSelect(if (selected) null else f.folder.id) },
            )
        }
        item("new_folder") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .height(42.dp)
                    .brutalGlassSurface(
                        containerColor = scheme.surface,
                        borderColor = scheme.hairlineBorder,
                        shadowColor = scheme.brutalShadow,
                        cornerRadius = 999.dp,
                        borderWidth = 1.dp,
                        shadowOffset = 1.5.dp,
                    )
                    .clickable(onClick = onNewFolder)
                    .padding(horizontal = 14.dp),
            ) {
                Icon(Icons.Filled.CreateNewFolder, contentDescription = "New folder", tint = scheme.primary, modifier = Modifier.size(17.dp))
                Text("New", style = MaterialTheme.typography.labelLarge, color = scheme.onSurface)
            }
        }
    }
}

@Composable
private fun FolderPill(
    label: String,
    count: Int,
    dotColor: Color?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val bg = if (selected) scheme.studioPrimaryFill else scheme.surface
    val fg = if (selected) scheme.studioPrimaryInk else scheme.onSurface
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier
            .height(42.dp)
            .brutalGlassSurface(
                containerColor = bg,
                borderColor = if (selected) bg else scheme.hairlineBorder,
                shadowColor = scheme.brutalShadow,
                cornerRadius = 999.dp,
                borderWidth = 1.dp,
                shadowOffset = if (selected) 2.5.dp else 1.5.dp,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
    ) {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall,
            color = fg.copy(alpha = 0.7f),
        )
    }
}

@Composable
private fun FolderHeader(name: String, onRename: () -> Unit, onDelete: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    BrutalGlassCard(
        containerColor = scheme.surface,
        elevationOffset = 2.dp,
        cornerRadius = 20.dp,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        ) {
            Icon(Icons.Filled.Folder, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRename) { Text("Rename") }
            TextButton(onClick = onDelete) { Text("Delete", color = scheme.studioCoral) }
        }
    }
}

@Composable
private fun FilterAndViewStrip(
    selected: LibraryFilter,
    sort: LibrarySort,
    trashCount: Int,
    gridView: Boolean,
    onSelectFilter: (LibraryFilter) -> Unit,
    onCycleSort: () -> Unit,
    onToggleView: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
    ) {
        LibraryFiltersInLibrary.forEach { filter ->
            val label = when (filter) {
                LibraryFilter.All -> "All"
                LibraryFilter.Recent -> "Recent"
                LibraryFilter.Favourite -> "Starred"
                LibraryFilter.Trash -> if (trashCount > 0) "Trash ($trashCount)" else "Trash"
            }
            BrutalFilterChip(
                selected = filter == selected,
                label = label,
                onClick = { onSelectFilter(filter) },
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .height(42.dp)
                .brutalGlassSurface(
                    containerColor = scheme.surface,
                    borderColor = scheme.hairlineBorder,
                    shadowColor = scheme.brutalShadow,
                    cornerRadius = 999.dp,
                    borderWidth = 1.dp,
                    shadowOffset = 1.5.dp,
                )
                .clickable(onClick = onCycleSort)
                .padding(horizontal = 14.dp),
        ) {
            Icon(Icons.Filled.SwapVert, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            Text(sort.label, style = MaterialTheme.typography.labelLarge, color = scheme.onSurface)
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(42.dp)
                .brutalGlassSurface(
                    containerColor = scheme.surface,
                    borderColor = scheme.hairlineBorder,
                    shadowColor = scheme.brutalShadow,
                    cornerRadius = 999.dp,
                    borderWidth = 1.dp,
                    shadowOffset = 1.5.dp,
                )
                .clickable(onClick = onToggleView),
        ) {
            Icon(
                imageVector = if (gridView) Icons.Filled.ViewAgenda else Icons.Filled.GridView,
                contentDescription = if (gridView) "Switch to list view" else "Switch to grid view",
                tint = scheme.onSurface,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun BatchActionBar(
    count: Int,
    onMerge: () -> Unit,
    onMove: () -> Unit,
    onTrash: () -> Unit,
    onClear: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    BrutalGlassCard(
        containerColor = scheme.studioAccentSoft,
        borderColor = scheme.primary.copy(alpha = 0.28f),
        borderWidth = 1.5.dp,
        elevationOffset = 2.dp,
        cornerRadius = 22.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(
                "$count selected",
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onBackground,
            )
            Spacer(Modifier.weight(1f))
            if (count >= 2) {
                BrutalFilterChip(selected = false, label = "Merge", onClick = onMerge)
            }
            BrutalFilterChip(selected = false, label = "Move", onClick = onMove)
            Box(
                modifier = Modifier
                    .height(42.dp)
                    .clip(CircleShape)
                    .background(scheme.studioCoralSoft)
                    .clickable(onClick = onTrash)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Trash", style = MaterialTheme.typography.labelLarge, color = scheme.studioCoral)
            }
            IconButton(onClick = onClear, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Clear selection", tint = scheme.onBackground)
            }
        }
    }
}

@Composable
private fun SummaryLine(state: LibraryUiState) {
    val count = state.documents.size
    if (count > 0) {
        val noun = if (count == 1) "1 document" else "$count documents"
        Text(
            text = "$noun · ${Formatters.fileSize(state.totalBytes)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EmptyState(filter: LibraryFilter, searching: Boolean) {
    val (title, body) = when {
        searching -> "No matching PDFs" to "Try a different keyword or OCR phrase."
        filter == LibraryFilter.Favourite -> "No starred documents" to "Open a document's menu to star your important PDFs."
        filter == LibraryFilter.Recent -> "Nothing from the last 7 days" to "Newly scanned or edited documents appear here."
        filter == LibraryFilter.Trash -> "Trash is empty" to "Deleted documents stay recoverable here for 30 days."
        else -> "Your Studio is empty" to "Tap Scan in the dock below or + Add above to import a PDF."
    }
    BrutalGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        elevationOffset = 3.dp,
        cornerRadius = 24.dp,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 38.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.studioAccentSoft),
            ) {
                Icon(
                    Icons.Filled.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun DocumentCard(
    doc: DocumentEntity,
    thumbnail: File,
    hasOcr: Boolean,
    selected: Boolean,
    onOpen: () -> Unit,
    onLongClick: () -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val subtitle = "${Formatters.pagesLabel(doc.pageCount)} · ${Formatters.fileSize(doc.sizeBytes)}"

    BrutalGlassCard(
        modifier = modifier,
        onClick = onOpen,
        onLongClick = onLongClick,
        containerColor = scheme.surface,
        borderColor = if (selected) scheme.primary else scheme.hairlineBorder,
        borderWidth = if (selected) 2.5.dp else 1.dp,
        elevationOffset = 3.dp,
        cornerRadius = 22.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(scheme.studioSoftSurface)
                .padding(start = 12.dp, end = 12.dp, top = 12.dp),
        ) {
            AsyncImage(
                model = thumbnail,
                contentDescription = doc.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 3.45f)
                    .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                    .border(
                        BorderStroke(1.dp, scheme.hairlineBorder),
                        RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
                    )
                    .background(Color.White),
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(scheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = "Selected",
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (hasOcr) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(scheme.studioSageSoft)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text("OCR", style = MaterialTheme.typography.labelSmall, color = scheme.studioSage)
                        }
                    }
                    if (doc.isFavourite) {
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = "Starred",
                            tint = scheme.studioOchre,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
            IconButton(
                onClick = onOpenMenu,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    Icons.Filled.MoreVert,
                    contentDescription = "Options for ${doc.title}",
                    tint = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DocumentListRow(
    doc: DocumentEntity,
    thumbnail: File,
    hasOcr: Boolean,
    ocrMatch: OcrMatchPreview?,
    selected: Boolean,
    trashed: Boolean,
    onOpen: () -> Unit,
    onLongClick: () -> Unit,
    onOpenMenu: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val daysLeft = if (trashed && doc.deletedAt != null) {
        Formatters.trashLabel(Formatters.trashDaysLeft(doc.deletedAt, System.currentTimeMillis()))
    } else {
        null
    }

    BrutalGlassCard(
        onClick = onOpen,
        onLongClick = onLongClick,
        containerColor = scheme.surface,
        borderColor = if (selected) scheme.primary else scheme.hairlineBorder,
        borderWidth = if (selected) 2.5.dp else 1.dp,
        elevationOffset = 2.dp,
        cornerRadius = 20.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            AsyncImage(
                model = thumbnail,
                contentDescription = doc.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 50.dp, height = 64.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .border(1.dp, scheme.hairlineBorder, RoundedCornerShape(11.dp))
                    .background(Color.White),
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${Formatters.pagesLabel(doc.pageCount)} · ${Formatters.fileSize(doc.sizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                    if (daysLeft != null) {
                        Text(
                            text = daysLeft,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.studioCoral,
                        )
                    } else {
                        if (hasOcr) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(scheme.studioSageSoft)
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text("OCR", style = MaterialTheme.typography.labelSmall, color = scheme.studioSage)
                            }
                        }
                        if (doc.isFavourite) {
                            Icon(
                                Icons.Filled.Star,
                                contentDescription = "Starred",
                                tint = scheme.studioOchre,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
                if (ocrMatch != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "p.${ocrMatch.pageNumber} · “${ocrMatch.snippet}”",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(scheme.studioAccentSoft)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }
            if (trashed) {
                IconButton(onClick = onRestore, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Filled.Restore, contentDescription = "Restore", tint = scheme.onSurface)
                }
                IconButton(onClick = onDeleteForever, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Filled.DeleteForever, contentDescription = "Delete forever", tint = scheme.studioCoral)
                }
            } else if (selected) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = "Selected",
                    tint = scheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            } else {
                IconButton(onClick = onOpenMenu, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Options for ${doc.title}", tint = scheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    subtitle: String? = null,
    labelColor: Color = MaterialTheme.colorScheme.onSurface,
    iconTint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(iconTint.copy(alpha = 0.11f)),
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = labelColor)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun TextInputDialog(
    title: String,
    label: String,
    initial: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(label) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus),
            )
            LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        },
        confirmButton = {
            StudioPrimaryButton(
                text = confirmLabel,
                enabled = text.isNotBlank(),
                onClick = { onConfirm(text) },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            StudioPrimaryButton(
                text = confirmLabel,
                containerColor = MaterialTheme.colorScheme.studioCoral,
                contentColor = Color.White,
                onClick = onConfirm,
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun MoveDialog(
    folders: List<FolderWithCount>,
    current: String?,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text("Move to folder", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                MoveOption("All Files (No folder)", selected = current == null) { onPick(null) }
                folders.forEach { f ->
                    MoveOption(f.folder.name, selected = current == f.folder.id) { onPick(f.folder.id) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun MoveOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 8.dp))
    }
}
