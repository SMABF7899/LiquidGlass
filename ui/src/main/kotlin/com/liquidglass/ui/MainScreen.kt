package com.liquidglass.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.liquidglass.core.AppEntry
import com.liquidglass.engine.GlassParams
import com.liquidglass.processing.GlassIconProcessor
import com.liquidglass.ui.theme.AmbientBackground
import com.liquidglass.ui.theme.GlassSurface
import com.liquidglass.ui.theme.LiquidGlassTheme

private const val GRID_PX = 160
private const val PANEL_PX = 288

@Composable
fun MainRoute(dependencies: UiDependencies) {
    val vm: MainViewModel = viewModel(factory = viewModelFactory { initializer { MainViewModel(dependencies) } })
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var showSettings by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<ExportKind?>(null) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val kind = pending
        pending = null
        if (uri != null && kind != null) vm.export(kind, uri)
    }

    LaunchedEffect(state.message) {
        val text = state.message
        if (text != null) {
            snackbar.showSnackbar(text)
            vm.consumeMessage()
        }
    }

    LiquidGlassTheme {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            AmbientBackground()
            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(snackbar) },
                bottomBar = {
                    ActionBar(
                        state = state,
                        onSelectAll = vm::selectAll,
                        onApply = vm::applyToSelection,
                        onRemove = vm::removeFromSelection,
                        onSettings = { showSettings = true },
                        onExport = { kind ->
                            pending = kind
                            val name = when (kind) {
                                ExportKind.Png -> "liquid-glass-icons-png.zip"
                                ExportKind.WebP -> "liquid-glass-icons-webp.zip"
                                ExportKind.IconPack -> "liquid-glass-icon-pack-project.zip"
                            }
                            launcher.launch(name)
                        },
                    )
                },
            ) { padding ->
                Column(Modifier.padding(padding).fillMaxSize()) {
                    Header(state, vm::setMode, vm::clearSelection)
                    state.focusApp?.let { ComparePanel(it, state.params, vm.processor) }
                    if (state.loading) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    } else {
                        IconGrid(state, vm.processor, vm::toggle, Modifier.weight(1f))
                    }
                }
            }
            if (state.busy) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                    GlassSurface { CircularProgressIndicator(Modifier.padding(24.dp)) }
                }
            }
        }
        if (showSettings) {
            SettingsSheet(
                params = state.params,
                focusApp = state.focusApp,
                processor = vm.processor,
                onParams = vm::updateParams,
                onReset = vm::resetToOriginal,
                onDismiss = { showSettings = false },
            )
        }
    }
}

@Composable
private fun Header(state: MainUiState, onMode: (PreviewMode) -> Unit, onClear: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Liquid Glass", style = MaterialTheme.typography.headlineMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${state.apps.size} apps, ${state.selected.size} selected, ${state.applied.size} applied",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (state.selected.isNotEmpty()) {
                    TextButton(onClick = onClear, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text("Clear", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        ModeToggle(state.mode, onMode)
    }
}

@Composable
private fun ModeToggle(mode: PreviewMode, onMode: (PreviewMode) -> Unit) {
    GlassSurface(shape = RoundedCornerShape(50)) {
        Row(Modifier.padding(3.dp)) {
            PreviewMode.entries.forEach { item ->
                val selected = item == mode
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f) else Color.Transparent)
                        .clickable { onMode(item) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text(
                        if (item == PreviewMode.Original) "Original" else "Glass",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ComparePanel(app: AppEntry, params: GlassParams, processor: GlassIconProcessor) {
    GlassSurface(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompareColumn("Original", app, false, params, processor)
                Text("to", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                CompareColumn("Liquid Glass", app, true, params, processor)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Effects apply inside this app and in exports. A launcher shows them only after you import the exported icon pack.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun CompareColumn(
    title: String,
    app: AppEntry,
    glass: Boolean,
    params: GlassParams,
    processor: GlassIconProcessor,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconImage(app, glass, params, processor, 88.dp, PANEL_PX)
        Spacer(Modifier.height(6.dp))
        Text(title, style = MaterialTheme.typography.labelMedium)
        Text(
            app.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun IconGrid(
    state: MainUiState,
    processor: GlassIconProcessor,
    onToggle: (String) -> Unit,
    modifier: Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 76.dp),
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(state.apps, key = { it.packageName }) { app ->
            IconTile(
                app = app,
                params = state.params,
                glass = state.mode == PreviewMode.Glass,
                selected = app.packageName in state.selected,
                applied = app.packageName in state.applied,
                processor = processor,
                onClick = { onToggle(app.packageName) },
            )
        }
    }
}

@Composable
private fun IconTile(
    app: AppEntry,
    params: GlassParams,
    glass: Boolean,
    selected: Boolean,
    applied: Boolean,
    processor: GlassIconProcessor,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val primary = MaterialTheme.colorScheme.primary
    Column(
        Modifier
            .clip(shape)
            .background(if (selected) primary.copy(alpha = 0.16f) else Color.Transparent)
            .border(1.dp, if (selected) primary.copy(alpha = 0.7f) else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            IconImage(app, glass, params, processor, 56.dp, GRID_PX)
            if (applied) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(10.dp)
                        .background(primary, CircleShape),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            app.label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ActionBar(
    state: MainUiState,
    onSelectAll: () -> Unit,
    onApply: () -> Unit,
    onRemove: () -> Unit,
    onSettings: () -> Unit,
    onExport: (ExportKind) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val hasSelection = state.selected.isNotEmpty()
    val canRemove = state.selected.any { it in state.applied }
    GlassSurface(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarButton("All", true, onSelectAll)
            BarButton("Apply", hasSelection, onApply)
            BarButton("Remove", canRemove, onRemove)
            Box {
                BarButton("Export", !state.busy) { menu = true }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Icons as PNG (ZIP)") },
                        onClick = {
                            menu = false
                            onExport(ExportKind.Png)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Icons as WebP (ZIP)") },
                        onClick = {
                            menu = false
                            onExport(ExportKind.WebP)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Icon pack project (ZIP)") },
                        onClick = {
                            menu = false
                            onExport(ExportKind.IconPack)
                        },
                    )
                }
            }
            BarButton("Tune", true, onSettings)
        }
    }
}

@Composable
private fun BarButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, contentPadding = PaddingValues(horizontal = 10.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}
