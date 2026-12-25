package com.reelagent.app.model

import android.net.Uri

enum class EditingStyle(val label: String, val subtitle: String) {
    AUTO_VIRAL("Auto Viral", "Fast cuts, punchy color & bold zoom"),
    CINEMATIC("Cinematic", "Smooth slow zooms & film grade"),
    CLEAN_VLOG("Clean Vlog", "Bright natural look & gentle pacing"),
    BALANCED("Balanced", "Clean 9:16 polish without over-editing")
}

enum class FramingMode(val label: String) {
    SMART_CROP_9_16("Smart Crop"),
    BLURRED_BG_9_16("Blur Fill")
}

enum class ZoomType(val label: String) {
    NONE("Static"),
    SLOW_ZOOM_IN("Slow In"),
    SLOW_ZOOM_OUT("Slow Out"),
    PUNCH_IN("Punch In")
}

enum class TransitionType(val label: String) {
    NONE("Hard Cut"),
    FADE_DARK("Dip Fade"),
    FLASH_CUT("Flash Cut"),
    ZOOM_PULSE("Zoom Pulse")
}

enum class ColorPreset(
    val label: String,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val warmth: Float,
    val vignette: Float
) {
    AUTO_PUNCHY("Auto Punchy", 0.03f, 1.14f, 1.18f, 0.03f, 0.22f),
    CINEMATIC("Cinematic", -0.02f, 1.18f, 0.94f, -0.02f, 0.34f),
    WARM_VIBRANT("Warm Vibrant", 0.04f, 1.10f, 1.24f, 0.09f, 0.16f),
    CLEAN_BRIGHT("Clean Bright", 0.07f, 1.08f, 1.08f, 0.02f, 0.08f),
    MOODY("Moody", -0.05f, 1.22f, 0.86f, -0.05f, 0.38f),
    NATURAL("Natural", 0.0f, 1.0f, 1.0f, 0.0f, 0.0f)
}

enum class BuiltInMusic(
    val id: String,
    val label: String,
    val bpm: Int,
    val vibe: String
) {
    NONE("none", "No Music", 0, "Original audio only"),
    UPBEAT_PULSE("upbeat_pulse", "Upbeat Pulse", 118, "Energetic reel beat"),
    CHILL_LOFI("chill_lofi", "Chill Lo-Fi", 86, "Warm soft vlog chords"),
    CINEMATIC_AMBIENT("cinematic_ambient", "Cinematic Pad", 72, "Wide atmospheric rise"),
    SOFT_ACOUSTIC("soft_acoustic", "Soft Groove", 98, "Light rhythmic pluck");

    companion object {
        fun fromId(id: String): BuiltInMusic = entries.firstOrNull { it.id == id } ?: UPBEAT_PULSE
    }
}

enum class ExportResolution(val label: String, val width: Int, val height: Int) {
    FULL_HD_9_16("1080×1920 (Full HD)", 1080, 1920),
    HD_9_16("720×1280 (Fast)", 720, 1280)
}

enum class TargetDuration(val label: String, val maxSeconds: Int?) {
    AUTO("Auto", null),
    SEC_15("15s", 15),
    SEC_30("30s", 30),
    SEC_60("60s", 60)
}

data class EditToggles(
    val smartFraming: Boolean = true,
    val autoTrimSilence: Boolean = true,
    val dynamicZoomTransitions: Boolean = true,
    val autoCaptions: Boolean = true,
    val colorGrading: Boolean = true,
    val backgroundMusicFade: Boolean = true
)

data class TimeRangeMs(
    val startMs: Long,
    val endMs: Long
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

data class EditSegment(
    val startMs: Long,
    val endMs: Long,
    val zoomType: ZoomType = ZoomType.NONE,
    val transitionIn: TransitionType = TransitionType.NONE,
    val label: String = "Clip"
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

data class CaptionCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val isHook: Boolean = false
)

data class VideoMetadata(
    val uri: Uri,
    val displayName: String,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int,
    val durationMs: Long,
    val hasAudio: Boolean,
    val fileSizeBytes: Long
) {
    val orientedWidth: Int
        get() = if (rotationDegrees == 90 || rotationDegrees == 270) height else width
    val orientedHeight: Int
        get() = if (rotationDegrees == 90 || rotationDegrees == 270) width else height
    val aspectRatio: Float
        get() = if (orientedHeight > 0) orientedWidth.toFloat() / orientedHeight.toFloat() else 16f / 9f
    val isLandscape: Boolean
        get() = orientedWidth > orientedHeight
}

data class VideoAnalysisResult(
    val metadata: VideoMetadata,
    val speechRanges: List<TimeRangeMs>,
    val silenceRanges: List<TimeRangeMs>,
    val energyBuckets: List<Float>,
    val averageLuma: Float,
    val averageSaturation: Float,
    val suggestedCropOffsetX: Float,
    val sceneChangeMs: List<Long>,
    val sampleFrameJpegs: List<ByteArray>
)

data class EditPlan(
    val title: String,
    val reasoning: String,
    val source: String, // "offline_smart" or "gemini_ai"
    val framingMode: FramingMode,
    val cropOffsetX: Float,
    val segments: List<EditSegment>,
    val captions: List<CaptionCue>,
    val hookText: String?,
    val colorPreset: ColorPreset,
    val brightnessOffset: Float,
    val contrastMultiplier: Float,
    val saturationMultiplier: Float,
    val warmth: Float,
    val vignette: Float,
    val musicTrackId: String,
    val customMusicUri: String? = null,
    val customMusicName: String? = null,
    val musicVolume: Float = 0.30f,
    val originalAudioVolume: Float = 1.0f,
    val fadeInMs: Long = 500L,
    val fadeOutMs: Long = 1000L,
    val enableDynamicEffects: Boolean = true,
    val enableCaptions: Boolean = true,
    val enableColorGrade: Boolean = true,
    val enableMusic: Boolean = true
) {
    val totalDurationMs: Long
        get() = segments.sumOf { it.durationMs }.coerceAtLeast(500L)
}

data class AgentLogEntry(
    val stepTitle: String,
    val detail: String,
    val isError: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

data class AppSettings(
    val hybridGeminiEnabled: Boolean = true,
    val geminiApiKey: String = "",
    val geminiModel: String = "gemini-2.5-flash",
    val exportResolution: ExportResolution = ExportResolution.FULL_HD_9_16,
    val targetDuration: TargetDuration = TargetDuration.AUTO,
    val defaultStyle: EditingStyle = EditingStyle.AUTO_VIRAL,
    val defaultFraming: FramingMode = FramingMode.BLURRED_BG_9_16,
    val defaultMusicId: String = BuiltInMusic.UPBEAT_PULSE.id
)

data class ExportRecord(
    val id: String,
    val title: String,
    val uriString: String,
    val originalDurationMs: Long,
    val editedDurationMs: Long,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val styleLabel: String,
    val createdAtMs: Long
)
