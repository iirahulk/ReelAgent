package com.reelagent.app.agent

import com.reelagent.app.model.BuiltInMusic
import com.reelagent.app.model.CaptionCue
import com.reelagent.app.model.ColorPreset
import com.reelagent.app.model.EditPlan
import com.reelagent.app.model.EditSegment
import com.reelagent.app.model.EditToggles
import com.reelagent.app.model.EditingStyle
import com.reelagent.app.model.FramingMode
import com.reelagent.app.model.TargetDuration
import com.reelagent.app.model.TimeRangeMs
import com.reelagent.app.model.TransitionType
import com.reelagent.app.model.VideoAnalysisResult
import com.reelagent.app.model.ZoomType

class OfflineEditPlanner {

    fun buildPlan(
        analysis: VideoAnalysisResult,
        style: EditingStyle,
        preferredFraming: FramingMode,
        toggles: EditToggles,
        targetDuration: TargetDuration,
        defaultMusicId: String
    ): EditPlan {
        val durationMs = analysis.metadata.durationMs
        val maxTotalMs = targetDuration.maxSeconds?.times(1000L) ?: durationMs

        // 1. Choose segments (silence trimming + punchy pacing cuts)
        val rawRanges = if (toggles.autoTrimSilence && analysis.speechRanges.isNotEmpty()) {
            val speechTotal = analysis.speechRanges.sumOf { it.durationMs }
            if (speechTotal >= 1200L && speechTotal < durationMs * 0.96f) {
                analysis.speechRanges
            } else {
                buildPacedRanges(durationMs, style, analysis.sceneChangeMs)
            }
        } else {
            buildPacedRanges(durationMs, style, analysis.sceneChangeMs)
        }

        val cappedRanges = capToTargetDuration(rawRanges, maxTotalMs, analysis.energyBuckets, durationMs)
        val segments = assignDynamicMotion(cappedRanges, style, toggles.dynamicZoomTransitions)

        // 2. Smart framing decision
        val framing = if (toggles.smartFraming) {
            preferredFraming
        } else {
            FramingMode.BLURRED_BG_9_16
        }

        // 3. Auto color grading tuned from video brightness/saturation
        val preset = when (style) {
            EditingStyle.AUTO_VIRAL -> ColorPreset.AUTO_PUNCHY
            EditingStyle.CINEMATIC -> ColorPreset.CINEMATIC
            EditingStyle.CLEAN_VLOG -> ColorPreset.CLEAN_BRIGHT
            EditingStyle.BALANCED -> ColorPreset.WARM_VIBRANT
        }
        val brightnessBoost = ((0.46f - analysis.averageLuma) * 0.28f).coerceIn(-0.06f, 0.12f)
        val satBoost = if (analysis.averageSaturation < 0.28f) 0.10f else 0f

        // 4. Music selection
        val musicId = when {
            !toggles.backgroundMusicFade -> BuiltInMusic.NONE.id
            defaultMusicId != BuiltInMusic.NONE.id -> defaultMusicId
            style == EditingStyle.CINEMATIC -> BuiltInMusic.CINEMATIC_AMBIENT.id
            style == EditingStyle.CLEAN_VLOG -> BuiltInMusic.CHILL_LOFI.id
            style == EditingStyle.BALANCED -> BuiltInMusic.SOFT_ACOUSTIC.id
            else -> BuiltInMusic.UPBEAT_PULSE.id
        }

        val cleanTitle = analysis.metadata.displayName
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
            .take(32)
            .ifBlank { "9:16 Reel Edit" }

        val editedTotal = segments.sumOf { it.durationMs }
        val hook = if (toggles.autoCaptions) cleanTitle.uppercase() else null
        val captions = if (toggles.autoCaptions) {
            buildStarterCaptions(cleanTitle, editedTotal, style)
        } else {
            emptyList()
        }

        val trimmedSeconds = ((durationMs - editedTotal) / 1000f).coerceAtLeast(0f)
        val reason = buildString {
            append("Offline Smart Agent applied ${style.label} style in 9:16 (${framing.label}). ")
            if (trimmedSeconds >= 0.8f) {
                append("Trimmed ${"%.1f".format(trimmedSeconds)}s of silence/slow parts across ${segments.size} clips. ")
            } else {
                append("Split into ${segments.size} dynamic segments for smooth pacing. ")
            }
            if (toggles.colorGrading) {
                append("Tuned ${preset.label} color grade from measured lighting. ")
            }
            if (toggles.autoCaptions) {
                append("Added editable hook & starter captions (add a Gemini API key in Settings for automatic speech transcription).")
            }
        }

        return EditPlan(
            title = cleanTitle,
            reasoning = reason.trim(),
            source = "offline_smart",
            framingMode = framing,
            cropOffsetX = if (framing == FramingMode.SMART_CROP_9_16) analysis.suggestedCropOffsetX else 0f,
            segments = segments,
            captions = captions,
            hookText = hook,
            colorPreset = preset,
            brightnessOffset = (preset.brightness + brightnessBoost).coerceIn(-0.18f, 0.22f),
            contrastMultiplier = preset.contrast,
            saturationMultiplier = (preset.saturation + satBoost).coerceIn(0.6f, 1.55f),
            warmth = preset.warmth,
            vignette = preset.vignette,
            musicTrackId = musicId,
            musicVolume = if (analysis.metadata.hasAudio) 0.24f else 0.72f,
            originalAudioVolume = if (analysis.metadata.hasAudio) 1.0f else 0.0f,
            fadeInMs = 500L,
            fadeOutMs = 1100L,
            enableDynamicEffects = toggles.dynamicZoomTransitions,
            enableCaptions = toggles.autoCaptions,
            enableColorGrade = toggles.colorGrading,
            enableMusic = toggles.backgroundMusicFade
        )
    }

    private fun buildPacedRanges(
        durationMs: Long,
        style: EditingStyle,
        sceneChanges: List<Long>
    ): List<TimeRangeMs> {
        val idealShotMs = when (style) {
            EditingStyle.AUTO_VIRAL -> 3500L
            EditingStyle.CINEMATIC -> 6000L
            EditingStyle.CLEAN_VLOG -> 4800L
            EditingStyle.BALANCED -> 5200L
        }

        if (durationMs <= idealShotMs + 1200L) {
            return listOf(TimeRangeMs(0L, durationMs))
        }

        // Prefer natural scene change boundaries when available
        val validCuts = sceneChanges
            .filter { it in 1200L..(durationMs - 1200L) }
            .sorted()

        val points = mutableListOf(0L)
        if (validCuts.isNotEmpty()) {
            for (cut in validCuts) {
                if (cut - points.last() >= 1800L) {
                    points.add(cut)
                }
            }
        }
        if (points.size < 2) {
            var t = idealShotMs
            while (t < durationMs - 1400L) {
                points.add(t)
                t += idealShotMs
            }
        }
        points.add(durationMs)

        return points.zipWithNext { a, b -> TimeRangeMs(a, b) }
            .filter { it.durationMs >= 700L }
            .ifEmpty { listOf(TimeRangeMs(0L, durationMs)) }
    }

    private fun capToTargetDuration(
        ranges: List<TimeRangeMs>,
        maxTotalMs: Long,
        energyBuckets: List<Float>,
        totalVideoMs: Long
    ): List<TimeRangeMs> {
        val currentTotal = ranges.sumOf { it.durationMs }
        if (currentTotal <= maxTotalMs) return ranges

        if (energyBuckets.isEmpty()) {
            // Keep opening hook + sequential clips up to cap
            val out = mutableListOf<TimeRangeMs>()
            var acc = 0L
            for (r in ranges) {
                if (acc >= maxTotalMs) break
                val take = r.durationMs.coerceAtMost(maxTotalMs - acc)
                if (take >= 600L) {
                    out.add(TimeRangeMs(r.startMs, r.startMs + take))
                    acc += take
                }
            }
            return out.ifEmpty { listOf(TimeRangeMs(0L, maxTotalMs.coerceAtMost(totalVideoMs))) }
        }

        // Score ranges by average audio energy and keep highest-impact highlights in chronological order
        val scored = ranges.mapIndexed { index, range ->
            val startB = ((range.startMs.toFloat() / totalVideoMs) * energyBuckets.size).toInt()
                .coerceIn(0, energyBuckets.lastIndex)
            val endB = ((range.endMs.toFloat() / totalVideoMs) * energyBuckets.size).toInt()
                .coerceIn(startB, energyBuckets.lastIndex)
            var sum = 0f
            for (b in startB..endB) sum += energyBuckets[b]
            val avg = sum / (endB - startB + 1)
            val hookBonus = if (index == 0) 0.15f else 0f
            Triple(range, avg + hookBonus, index)
        }.sortedByDescending { it.second }

        val chosen = mutableListOf<TimeRangeMs>()
        var acc = 0L
        for ((range, _, _) in scored) {
            if (acc >= maxTotalMs) break
            val take = range.durationMs.coerceAtMost(maxTotalMs - acc)
            if (take >= 700L) {
                chosen.add(TimeRangeMs(range.startMs, range.startMs + take))
                acc += take
            }
        }
        return chosen.sortedBy { it.startMs }
            .ifEmpty { listOf(TimeRangeMs(0L, maxTotalMs.coerceAtMost(totalVideoMs))) }
    }

    private fun assignDynamicMotion(
        ranges: List<TimeRangeMs>,
        style: EditingStyle,
        enabled: Boolean
    ): List<EditSegment> {
        val zoomPattern = when (style) {
            EditingStyle.AUTO_VIRAL -> listOf(ZoomType.PUNCH_IN, ZoomType.SLOW_ZOOM_IN, ZoomType.SLOW_ZOOM_OUT)
            EditingStyle.CINEMATIC -> listOf(ZoomType.SLOW_ZOOM_IN, ZoomType.SLOW_ZOOM_OUT)
            EditingStyle.CLEAN_VLOG -> listOf(ZoomType.SLOW_ZOOM_IN, ZoomType.NONE, ZoomType.SLOW_ZOOM_OUT)
            EditingStyle.BALANCED -> listOf(ZoomType.SLOW_ZOOM_IN, ZoomType.NONE)
        }
        val transPattern = when (style) {
            EditingStyle.AUTO_VIRAL -> listOf(TransitionType.FLASH_CUT, TransitionType.ZOOM_PULSE, TransitionType.NONE)
            EditingStyle.CINEMATIC -> listOf(TransitionType.FADE_DARK, TransitionType.FADE_DARK)
            EditingStyle.CLEAN_VLOG -> listOf(TransitionType.ZOOM_PULSE, TransitionType.FADE_DARK)
            EditingStyle.BALANCED -> listOf(TransitionType.FADE_DARK, TransitionType.NONE)
        }

        return ranges.mapIndexed { idx, range ->
            val zoom = if (enabled) zoomPattern[idx % zoomPattern.size] else ZoomType.NONE
            val transition = when {
                !enabled -> TransitionType.NONE
                idx == 0 -> TransitionType.FADE_DARK
                else -> transPattern[idx % transPattern.size]
            }
            EditSegment(
                startMs = range.startMs,
                endMs = range.endMs,
                zoomType = zoom,
                transitionIn = transition,
                label = if (idx == 0) "Hook" else "Clip ${idx + 1}"
            )
        }
    }

    private fun buildStarterCaptions(
        title: String,
        totalDurationMs: Long,
        style: EditingStyle
    ): List<CaptionCue> {
        val cues = mutableListOf<CaptionCue>()
        val hookEnd = (2600L).coerceAtMost(totalDurationMs)
        cues.add(
            CaptionCue(
                startMs = 150L,
                endMs = hookEnd,
                text = title.take(36),
                isHook = true
            )
        )
        if (totalDurationMs > 4500L) {
            val midText = when (style) {
                EditingStyle.AUTO_VIRAL -> "Tap Edit Captions to customize"
                EditingStyle.CINEMATIC -> "Crafted in 9:16"
                EditingStyle.CLEAN_VLOG -> "Highlights"
                EditingStyle.BALANCED -> "Watch till the end"
            }
            cues.add(
                CaptionCue(
                    startMs = (totalDurationMs * 0.45).toLong(),
                    endMs = ((totalDurationMs * 0.45).toLong() + 2400L).coerceAtMost(totalDurationMs - 300L),
                    text = midText,
                    isHook = false
                )
            )
        }
        return cues
    }
}
