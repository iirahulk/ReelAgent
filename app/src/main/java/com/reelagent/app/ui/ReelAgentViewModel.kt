package com.reelagent.app.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.reelagent.app.agent.AgentOrchestrator
import com.reelagent.app.data.SettingsStore
import com.reelagent.app.editor.GalleryExporter
import com.reelagent.app.editor.VideoRenderer
import com.reelagent.app.model.AgentLogEntry
import com.reelagent.app.model.AppSettings
import com.reelagent.app.model.ColorPreset
import com.reelagent.app.model.CaptionCue
import com.reelagent.app.model.EditPlan
import com.reelagent.app.model.EditToggles
import com.reelagent.app.model.EditingStyle
import com.reelagent.app.model.ExportRecord
import com.reelagent.app.model.FramingMode
import com.reelagent.app.model.VideoAnalysisResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class AppScreen { HOME, EDITOR, RESULT, SETTINGS }

data class ReelAgentUiState(
    val screen: AppScreen = AppScreen.HOME,
    val settings: AppSettings = AppSettings(),
    val selectedStyle: EditingStyle = EditingStyle.AUTO_VIRAL,
    val preferredFraming: FramingMode = FramingMode.BLURRED_BG_9_16,
    val toggles: EditToggles = EditToggles(),
    val selectedVideoUri: Uri? = null,
    val analysis: VideoAnalysisResult? = null,
    val editPlan: EditPlan? = null,
    val isPlanning: Boolean = false,
    val isRendering: Boolean = false,
    val renderProgress: Int = 0,
    val logs: List<AgentLogEntry> = emptyList(),
    val errorMessage: String? = null,
    val latestExport: ExportRecord? = null,
    val recentExports: List<ExportRecord> = emptyList()
)

@UnstableApi
class ReelAgentViewModel(application: Application) : AndroidViewModel(application) {
    private val store = SettingsStore(application)
    private val orchestrator = AgentOrchestrator(application)
    private val renderer = VideoRenderer(application)
    val exporter = GalleryExporter(application)

    private val _state = MutableStateFlow(
        store.loadSettings().let { loaded ->
            ReelAgentUiState(
                settings = loaded,
                selectedStyle = loaded.defaultStyle,
                preferredFraming = loaded.defaultFraming,
                recentExports = store.loadExports()
            )
        }
    )
    val state: StateFlow<ReelAgentUiState> = _state.asStateFlow()

    private var activeJob: Job? = null

    fun navigate(screen: AppScreen) {
        _state.update { it.copy(screen = screen, errorMessage = null) }
    }

    fun selectStyle(style: EditingStyle) {
        _state.update { it.copy(selectedStyle = style) }
    }

    fun selectFraming(mode: FramingMode) {
        _state.update { it.copy(preferredFraming = mode) }
    }

    fun updateToggles(transform: (EditToggles) -> EditToggles) {
        _state.update { it.copy(toggles = transform(it.toggles)) }
    }

    fun saveSettings(newSettings: AppSettings) {
        store.saveSettings(newSettings)
        _state.update {
            it.copy(
                settings = newSettings,
                selectedStyle = newSettings.defaultStyle,
                preferredFraming = newSettings.defaultFraming,
                screen = AppScreen.HOME
            )
        }
    }

    fun startAgentWithVideo(uri: Uri) {
        activeJob?.cancel()
        val snap = _state.value
        _state.update {
            it.copy(
                screen = AppScreen.EDITOR,
                selectedVideoUri = uri,
                analysis = null,
                editPlan = null,
                isPlanning = true,
                isRendering = false,
                renderProgress = 0,
                errorMessage = null,
                logs = listOf(AgentLogEntry("Agent started", "Preparing video pipeline for Samsung S24..."))
            )
        }

        activeJob = viewModelScope.launch {
            try {
                val result = orchestrator.runPlanningAgent(
                    videoUri = uri,
                    style = snap.selectedStyle,
                    preferredFraming = snap.preferredFraming,
                    toggles = snap.toggles,
                    settings = snap.settings,
                    onLog = { entry ->
                        _state.update { st -> st.copy(logs = st.logs + entry) }
                    }
                )
                _state.update {
                    it.copy(
                        analysis = result.analysis,
                        editPlan = result.plan,
                        isPlanning = false
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isPlanning = false,
                        errorMessage = e.message ?: "Failed to analyze video.",
                        logs = it.logs + AgentLogEntry("Error", e.message ?: "Unknown error", isError = true)
                    )
                }
            }
        }
    }

    fun rerunPlanner() {
        val uri = _state.value.selectedVideoUri ?: return
        startAgentWithVideo(uri)
    }

    fun updatePlanFraming(mode: FramingMode) {
        _state.update { st ->
            val plan = st.editPlan ?: return@update st
            val cropBias = if (mode == FramingMode.SMART_CROP_9_16) {
                st.analysis?.suggestedCropOffsetX ?: 0f
            } else 0f
            st.copy(editPlan = plan.copy(framingMode = mode, cropOffsetX = cropBias))
        }
    }

    fun updatePlanColorPreset(preset: ColorPreset) {
        _state.update { st ->
            val plan = st.editPlan ?: return@update st
            st.copy(
                editPlan = plan.copy(
                    colorPreset = preset,
                    brightnessOffset = preset.brightness,
                    contrastMultiplier = preset.contrast,
                    saturationMultiplier = preset.saturation,
                    warmth = preset.warmth,
                    vignette = preset.vignette,
                    enableColorGrade = preset != ColorPreset.NATURAL
                )
            )
        }
    }

    fun updatePlanMusic(trackId: String, customUri: Uri? = null) {
        val customName = customUri?.let { queryFileName(it) }
        _state.update { st ->
            val plan = st.editPlan ?: return@update st
            st.copy(
                editPlan = plan.copy(
                    musicTrackId = trackId,
                    customMusicUri = customUri?.toString(),
                    customMusicName = customName,
                    enableMusic = (trackId != "none" || customUri != null)
                )
            )
        }
    }

    fun updatePlanMusicVolume(volume: Float) {
        _state.update { st ->
            val plan = st.editPlan ?: return@update st
            st.copy(editPlan = plan.copy(musicVolume = volume.coerceIn(0f, 1f)))
        }
    }

    fun updatePlanCaptions(captions: List<CaptionCue>, hookText: String?, enabled: Boolean) {
        _state.update { st ->
            val plan = st.editPlan ?: return@update st
            st.copy(
                editPlan = plan.copy(
                    captions = captions,
                    hookText = hookText?.takeIf { it.isNotBlank() },
                    enableCaptions = enabled
                )
            )
        }
    }

    fun toggleDynamicEffects(enabled: Boolean) {
        _state.update { st ->
            val plan = st.editPlan ?: return@update st
            st.copy(editPlan = plan.copy(enableDynamicEffects = enabled))
        }
    }

    fun renderAndSave() {
        val st = _state.value
        val uri = st.selectedVideoUri ?: return
        val plan = st.editPlan ?: return
        val analysis = st.analysis ?: return
        if (st.isRendering) return

        activeJob?.cancel()
        _state.update {
            it.copy(
                isRendering = true,
                renderProgress = 0,
                errorMessage = null,
                logs = it.logs + AgentLogEntry(
                    "Step 4 · Rendering 9:16 MP4",
                    "Encoding ${st.settings.exportResolution.label} with Media3 GPU pipeline..."
                )
            )
        }

        activeJob = viewModelScope.launch {
            try {
                val renderedFile = renderer.renderToCache(
                    sourceUri = uri,
                    plan = plan,
                    resolution = st.settings.exportResolution,
                    hasSourceAudio = analysis.metadata.hasAudio,
                    onProgress = { pct ->
                        _state.update { cur -> cur.copy(renderProgress = pct) }
                    }
                )
                _state.update {
                    it.copy(
                        logs = it.logs + AgentLogEntry("Step 5 · Saving to Gallery", "Writing video to Movies/ReelAgent...")
                    )
                }
                val galleryUri = exporter.saveVideoToGallery(renderedFile, plan.title)
                val record = ExportRecord(
                    id = UUID.randomUUID().toString(),
                    title = plan.title,
                    uriString = galleryUri.toString(),
                    originalDurationMs = analysis.metadata.durationMs,
                    editedDurationMs = plan.totalDurationMs,
                    width = st.settings.exportResolution.width,
                    height = st.settings.exportResolution.height,
                    sizeBytes = renderedFile.length(),
                    styleLabel = st.selectedStyle.label,
                    createdAtMs = System.currentTimeMillis()
                )
                store.addExport(record)
                // Clean temp cache copy after safe Gallery save
                runCatching { renderedFile.delete() }

                _state.update {
                    it.copy(
                        isRendering = false,
                        renderProgress = 100,
                        latestExport = record,
                        recentExports = store.loadExports(),
                        screen = AppScreen.RESULT
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isRendering = false,
                        errorMessage = "Render failed: ${e.message ?: "Unknown error"}",
                        logs = it.logs + AgentLogEntry("Render error", e.message ?: "Unknown error", isError = true)
                    )
                }
            }
        }
    }

    fun cancelActiveTask() {
        activeJob?.cancel()
        _state.update {
            it.copy(
                isPlanning = false,
                isRendering = false,
                logs = it.logs + AgentLogEntry("Cancelled", "Stopped by user.")
            )
        }
    }

    fun openRecentExport(record: ExportRecord) {
        _state.update { it.copy(latestExport = record, screen = AppScreen.RESULT) }
    }

    private fun queryFileName(uri: Uri): String {
        var result = "Custom Audio"
        runCatching {
            getApplication<Application>().contentResolver.query(
                uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
            )?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && !c.isNull(idx)) result = c.getString(idx)
                }
            }
        }
        return result
    }
}
