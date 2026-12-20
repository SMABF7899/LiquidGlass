package com.liquidglass.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.liquidglass.core.AppEntry
import com.liquidglass.core.ImageFormat
import com.liquidglass.engine.GlassParams
import com.liquidglass.processing.GlassIconProcessor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class PreviewMode { Original, Glass }

enum class ExportKind { Png, WebP, IconPack }

data class MainUiState(
    val loading: Boolean = true,
    val apps: List<AppEntry> = emptyList(),
    val selected: Set<String> = emptySet(),
    val applied: Set<String> = emptySet(),
    val params: GlassParams = GlassParams.Default,
    val mode: PreviewMode = PreviewMode.Glass,
    val focus: String? = null,
    val busy: Boolean = false,
    val message: String? = null,
) {
    val focusApp: AppEntry? get() = apps.firstOrNull { it.packageName == focus }
}

@OptIn(FlowPreview::class)
class MainViewModel(private val deps: UiDependencies) : ViewModel() {

    private val _state = MutableStateFlow(MainUiState())
    val state: StateFlow<MainUiState> = _state.asStateFlow()

    val processor: GlassIconProcessor get() = deps.processor

    private val paramEdits = MutableSharedFlow<GlassParams>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    init {
        viewModelScope.launch {
            val apps = deps.apps.loadLaunchableApps()
            val params = deps.settings.params.first()
            val stored = deps.settings.applied.first()
            val known = apps.mapTo(HashSet()) { it.packageName }
            _state.update {
                it.copy(
                    loading = false,
                    apps = apps,
                    params = params,
                    applied = stored.filterTo(HashSet()) { pkg -> pkg in known },
                    focus = apps.firstOrNull()?.packageName,
                )
            }
        }
        viewModelScope.launch {
            paramEdits.debounce(400).collect { deps.settings.saveParams(it) }
        }
    }

    fun toggle(packageName: String) {
        _state.update {
            val next = if (packageName in it.selected) it.selected - packageName else it.selected + packageName
            it.copy(selected = next, focus = packageName)
        }
    }

    fun selectAll() {
        _state.update { s ->
            val all = s.apps.mapTo(HashSet()) { it.packageName }
            s.copy(selected = if (s.selected.size == all.size) emptySet() else all)
        }
    }

    fun clearSelection() {
        _state.update { it.copy(selected = emptySet()) }
    }

    fun setMode(mode: PreviewMode) {
        _state.update { it.copy(mode = mode) }
    }

    fun updateParams(params: GlassParams) {
        val clean = params.sanitized()
        _state.update { it.copy(params = clean) }
        paramEdits.tryEmit(clean)
    }

    fun applyToSelection() {
        val s = _state.value
        if (s.selected.isEmpty()) {
            post("Select icons first.")
            return
        }
        val next = s.applied + s.selected
        _state.update { it.copy(applied = next) }
        viewModelScope.launch { deps.settings.saveApplied(next) }
        post("Liquid Glass applied to ${s.selected.size} icons inside this app. Export them to use them elsewhere.")
    }

    fun removeFromSelection() {
        val s = _state.value
        if (s.selected.isEmpty()) {
            post("Select icons first.")
            return
        }
        val next = s.applied - s.selected
        _state.update { it.copy(applied = next) }
        viewModelScope.launch { deps.settings.saveApplied(next) }
        post("Effect removed from ${s.selected.size} icons.")
    }

    fun resetToOriginal() {
        _state.update { it.copy(applied = emptySet(), selected = emptySet(), params = GlassParams.Default) }
        viewModelScope.launch {
            deps.settings.saveApplied(emptySet())
            deps.settings.saveParams(GlassParams.Default)
        }
        post("Everything reset to the original appearance.")
    }

    fun export(kind: ExportKind, uri: Uri) {
        val s = _state.value
        val names = if (s.selected.isNotEmpty()) s.selected else s.applied
        val targets = s.apps.filter { it.packageName in names }
        if (targets.isEmpty()) {
            post("Select icons or apply the effect before exporting.")
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            try {
                val count = withContext(Dispatchers.IO) {
                    val out = deps.contentResolver.openOutputStream(uri) ?: error("Cannot open the destination file")
                    when (kind) {
                        ExportKind.Png -> deps.exporter.exportImages(targets, s.params, ImageFormat.PNG, out)
                        ExportKind.WebP -> deps.exporter.exportImages(targets, s.params, ImageFormat.WEBP, out)
                        ExportKind.IconPack -> deps.exporter.exportIconPack(
                            targets,
                            s.params,
                            "com.liquidglass.iconpack",
                            "Liquid Glass Icon Pack",
                            out,
                        )
                    }
                }
                val text = when (kind) {
                    ExportKind.Png -> "Exported $count icons as PNG files in a ZIP."
                    ExportKind.WebP -> "Exported $count icons as WebP files in a ZIP."
                    ExportKind.IconPack -> "Exported an icon pack project with $count icons. Build it into an APK and select it in your launcher; nothing changes on the home screen until then."
                }
                post(text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                post("Export failed: ${e.message ?: "unknown error"}")
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    private fun post(text: String) {
        _state.update { it.copy(message = text) }
    }
}
