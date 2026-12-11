package app.pocketpdf.ui.viewer

import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pocketpdf.core.PageRanges
import app.pocketpdf.engine.pdf.NormRect
import app.pocketpdf.ui.theme.BrutalGlassBackdrop
import app.pocketpdf.ui.theme.BrutalGlassCard
import app.pocketpdf.ui.theme.appBarColors
import app.pocketpdf.ui.theme.glassSurface
import app.pocketpdf.ui.theme.hairlineBorder
import app.pocketpdf.ui.tools.copyToCache
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class OrgPage(val original: Int, val pageId: String, val imagePath: String, val rotation: Int = 0)

/** Reorder, rotate, delete, insert blank/external pages, crop margins, and extract pages. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganizeScreen(documentId: String, onBack: () -> Unit) {
    val vm: ViewerViewModel = viewModel(key = "organize_$documentId", factory = viewerFactory(documentId))
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var initial by remember { mutableStateOf<List<OrgPage>>(emptyList()) }
    var items by remember { mutableStateOf<List<OrgPage>>(emptyList()) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showCropDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.pages) {
        if (state.pages.isNotEmpty()) {
            val list = state.pages.mapIndexed { i, p -> OrgPage(i, p.id, p.imagePath) }
            initial = list
            items = list
            selectedIds = emptySet()
        }
    }

    var sawApply by remember { mutableStateOf(false) }
    LaunchedEffect(state.busy) {
        if (state.busy == "Applying changes…") {
            sawApply = true
        } else if (sawApply && state.busy == null && !state.failed) {
            onBack()
        }
    }
    LaunchedEffect(state.message) {
        val m = state.message
        if (m != null) {
            snackbar.showSnackbar(m)
            vm.clearMessage()
        }
    }

    val pickExternalPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val copy = withContext(Dispatchers.IO) { context.copyToCache(uri, "pdf") }
                vm.insertExternalPdf(copy, items.size)
            }
        }
    }

    val changed = items != initial
    val scheme = MaterialTheme.colorScheme

    BrutalGlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                Column {
                    TopAppBar(
                        title = { Text("Organize Pages", style = MaterialTheme.typography.titleLarge) },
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
            bottomBar = {
                Surface(color = scheme.glassSurface) {
                    Column(Modifier.navigationBarsPadding()) {
                        HorizontalDivider(thickness = 1.dp, color = scheme.hairlineBorder)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                enabled = state.busy == null && items.isNotEmpty(),
                                shape = CircleShape,
                                onClick = { vm.insertBlankPage(items.size) },
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Blank page", style = MaterialTheme.typography.labelLarge)
                            }
                            OutlinedButton(
                                enabled = state.busy == null,
                                shape = CircleShape,
                                onClick = { pickExternalPdf.launch(arrayOf("application/pdf")) },
                            ) {
                                Icon(Icons.Filled.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Insert PDF", style = MaterialTheme.typography.labelLarge)
                            }
                            OutlinedButton(
                                enabled = state.busy == null && items.isNotEmpty(),
                                shape = CircleShape,
                                onClick = { showCropDialog = true },
                            ) {
                                Icon(Icons.Filled.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Crop margins", style = MaterialTheme.typography.labelLarge)
                            }
                            if (selectedIds.isNotEmpty()) {
                                OutlinedButton(
                                    enabled = state.busy == null,
                                    shape = CircleShape,
                                    onClick = {
                                        val idxs = items.filter { it.pageId in selectedIds }.map { it.original }
                                        vm.extractPagesToLibrary(idxs, "${state.title} (Extracted)")
                                    },
                                ) {
                                    Icon(Icons.Filled.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" Extract (${selectedIds.size})", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            Button(
                                enabled = changed && items.isNotEmpty() && state.busy == null,
                                shape = CircleShape,
                                onClick = {
                                    vm.applyOrganize(
                                        order = items.map { it.original },
                                        rotation = items.filter { it.rotation != 0 }.associate { it.original to it.rotation },
                                    )
                                },
                            ) { Text("Apply changes", style = MaterialTheme.typography.labelLarge) }
                        }
                    }
                }
            },
        ) { inner ->
            val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .displayCutoutPadding(),
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(if (isLandscape) 2 else 1),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(items, key = { it.pageId }) { item ->
                        val position = items.indexOf(item)
                        val checked = item.pageId in selectedIds
                        BrutalGlassCard(elevationOffset = 2.5.dp, cornerRadius = 20.dp) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        selectedIds = if (it) selectedIds + item.pageId else selectedIds - item.pageId
                                    },
                                )
                                Box(
                                    Modifier
                                        .size(width = 52.dp, height = 70.dp)
                                        .clip(MaterialTheme.shapes.small)
                                        .background(scheme.surfaceVariant),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AsyncImage(
                                        model = vm.pageFileByPath(item.imagePath),
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(width = 52.dp, height = 70.dp)
                                            .graphicsLayer { rotationZ = item.rotation.toFloat() },
                                    )
                                }
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .padding(start = 10.dp),
                                ) {
                                    Text("Page ${position + 1}", style = MaterialTheme.typography.titleSmall)
                                    if (item.original != position) {
                                        Text(
                                            "was page ${item.original + 1}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = scheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                IconButton(
                                    enabled = position > 0,
                                    onClick = { items = PageRanges.move(items, position, position - 1) },
                                ) { Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up") }
                                IconButton(
                                    enabled = position < items.lastIndex,
                                    onClick = { items = PageRanges.move(items, position, position + 1) },
                                ) { Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down") }
                                IconButton(onClick = {
                                    items = items.map {
                                        if (it.pageId == item.pageId) it.copy(rotation = (it.rotation + 90) % 360) else it
                                    }
                                }) { Icon(Icons.Filled.RotateRight, contentDescription = "Rotate") }
                                IconButton(
                                    enabled = items.size > 1,
                                    onClick = { items = items.filter { it.pageId != item.pageId } },
                                ) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
                            }
                        }
                    }
                }
                if (state.busy != null) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color(0x66000000)),
                        contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator() }
                }
            }
        }
    }

    if (showCropDialog) {
        var marginPct by remember { mutableFloatStateOf(0.08f) }
        AlertDialog(
            onDismissRequest = { showCropDialog = false },
            shape = MaterialTheme.shapes.extraLarge,
            title = { Text("Crop page margins") },
            text = {
                Column {
                    Text("Trim ${(marginPct * 100).toInt()}% from each edge across ${if (selectedIds.isEmpty()) "all pages" else "${selectedIds.size} selected page(s)"}.")
                    Spacer(Modifier.height(8.dp))
                    Slider(value = marginPct, onValueChange = { marginPct = it }, valueRange = 0.02f..0.25f)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val crop = NormRect(marginPct, marginPct, 1f - marginPct, 1f - marginPct)
                    val targets = if (selectedIds.isEmpty()) null else items.filter { it.pageId in selectedIds }.map { it.original }
                    showCropDialog = false
                    vm.cropMargins(crop, targets)
                }) { Text("Crop") }
            },
            dismissButton = { TextButton(onClick = { showCropDialog = false }) { Text("Cancel") } },
        )
    }
}
