package com.reelagent.app.agent

import android.util.Base64
import com.reelagent.app.model.BuiltInMusic
import com.reelagent.app.model.CaptionCue
import com.reelagent.app.model.ColorPreset
import com.reelagent.app.model.EditPlan
import com.reelagent.app.model.EditSegment
import com.reelagent.app.model.EditToggles
import com.reelagent.app.model.EditingStyle
import com.reelagent.app.model.FramingMode
import com.reelagent.app.model.TargetDuration
import com.reelagent.app.model.TransitionType
import com.reelagent.app.model.VideoAnalysisResult
import com.reelagent.app.model.ZoomType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class GeminiEditPlanner {

    suspend fun generatePlan(
        analysis: VideoAnalysisResult,
        style: EditingStyle,
        preferredFraming: FramingMode,
        toggles: EditToggles,
        targetDuration: TargetDuration,
        apiKey: String,
        model: String,
        fallbackMusicId: String
    ): Result<EditPlan> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanModel = model.trim().ifBlank { "gemini-2.5-flash" }
            val endpoint =
                "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent?key=${apiKey.trim()}"

            val meta = analysis.metadata
            val promptText = buildPrompt(analysis, style, preferredFraming, toggles, targetDuration)

            val parts = JSONArray()
            parts.put(JSONObject().put("text", promptText))
            // Attach up to 4 small JPEG keyframes so Gemini actually sees the video content
            analysis.sampleFrameJpegs.take(4).forEach { jpeg ->
                parts.put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject()
                            .put("mime_type", "image/jpeg")
                            .put("data", Base64.encodeToString(jpeg, Base64.NO_WRAP))
                    )
                )
            }

            val body = JSONObject()
                .put(
                    "contents",
                    JSONArray().put(JSONObject().put("parts", parts))
                )
                .put(
                    "generationConfig",
                    JSONObject()
                        .put("temperature", 0.4)
                        .put("responseMimeType", "application/json")
                )

            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 30_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(body.toString())
            }

            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val rawResponse = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            if (status !in 200..299) {
                error("Gemini API error ($status): ${rawResponse.take(200)}")
            }

            val responseJson = JSONObject(rawResponse)
            val text = responseJson
                .getJSONArray("candidates")
                .getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
                .getJSONObject(0)
                .getString("text")

            parseEditPlanJson(
                jsonText = text,
                analysis = analysis,
                preferredFraming = preferredFraming,
                toggles = toggles,
                fallbackMusicId = fallbackMusicId
            )
        }
    }

    private fun buildPrompt(
        analysis: VideoAnalysisResult,
        style: EditingStyle,
        preferredFraming: FramingMode,
        toggles: EditToggles,
        targetDuration: TargetDuration
    ): String {
        val m = analysis.metadata
        val speechSummary = analysis.speechRanges.take(12).joinToString(", ") {
            "${it.startMs}-${it.endMs}ms"
        }
        val maxSecText = targetDuration.maxSeconds?.let { "${it}s max" } ?: "natural best length"
        return """
            You are an expert short-form video editor AI creating a 9:16 vertical video edit plan.
            Input video metadata:
            - Filename: ${m.displayName}
            - Dimensions: ${m.orientedWidth}x${m.orientedHeight} (landscape=${m.isLandscape})
            - Duration: ${m.durationMs}ms
            - Has audio: ${m.hasAudio}
            - Detected active speech/sound ranges: $speechSummary
            - Scene changes (ms): ${analysis.sceneChangeMs.joinToString(", ")}
            - Average brightness (0-1): ${"%.2f".format(analysis.averageLuma)}
            - Average saturation (0-1): ${"%.2f".format(analysis.averageSaturation)}
            - Suggested horizontal crop bias (-0.45..0.45): ${"%.2f".format(analysis.suggestedCropOffsetX)}
            - User style preference: ${style.label} (${style.subtitle})
            - User framing preference: ${preferredFraming.name}
            - Target duration: $maxSecText
            - Enabled features: smartFraming=${toggles.smartFraming}, autoTrim=${toggles.autoTrimSilence}, dynamicZoom=${toggles.dynamicZoomTransitions}, captions=${toggles.autoCaptions}, colorGrade=${toggles.colorGrading}, music=${toggles.backgroundMusicFade}

            Study the attached video keyframes and return ONLY a valid JSON object matching this exact schema:
            {
              "title": "Short catchy title (max 5 words)",
              "reasoning": "1-2 sentences explaining the editing choices you made based on what you saw in the frames",
              "framingMode": "SMART_CROP_9_16" or "BLURRED_BG_9_16",
              "cropOffsetX": number between -0.45 and 0.45,
              "colorPreset": "AUTO_PUNCHY" | "CINEMATIC" | "WARM_VIBRANT" | "CLEAN_BRIGHT" | "MOODY" | "NATURAL",
              "musicTrackId": "upbeat_pulse" | "chill_lofi" | "cinematic_ambient" | "soft_acoustic" | "none",
              "hookText": "Punchy short opening hook (max 6 words)",
              "segments": [
                {
                  "startMs": integer,
                  "endMs": integer,
                  "zoomType": "NONE" | "SLOW_ZOOM_IN" | "SLOW_ZOOM_OUT" | "PUNCH_IN",
                  "transitionIn": "NONE" | "FADE_DARK" | "FLASH_CUT" | "ZOOM_PULSE",
                  "label": "Short label"
                }
              ],
              "captions": [
                {
                  "startMs": integer (relative to EDITED timeline starting at 0),
                  "endMs": integer,
                  "text": "Short visual reaction or descriptive caption for the scene",
                  "isHook": boolean
                }
              ]
            }
            Rules:
            - Keep segments strictly inside 0..${m.durationMs}ms and sorted chronologically, each >= 800ms.
            - Create 2 to 6 crisp, relevant visual captions/hooks describing what appears in the frames.
        """.trimIndent()
    }

    private fun parseEditPlanJson(
        jsonText: String,
        analysis: VideoAnalysisResult,
        preferredFraming: FramingMode,
        toggles: EditToggles,
        fallbackMusicId: String
    ): EditPlan {
        val clean = jsonText.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val obj = JSONObject(clean)
        val durationMs = analysis.metadata.durationMs

        val framing = runCatching {
            FramingMode.valueOf(obj.optString("framingMode", preferredFraming.name))
        }.getOrDefault(preferredFraming)

        val preset = runCatching {
            ColorPreset.valueOf(obj.optString("colorPreset", ColorPreset.AUTO_PUNCHY.name))
        }.getOrDefault(ColorPreset.AUTO_PUNCHY)

        val rawSegs = obj.optJSONArray("segments") ?: JSONArray()
        val segments = buildList {
            for (i in 0 until rawSegs.length()) {
                val s = rawSegs.getJSONObject(i)
                val start = s.optLong("startMs", 0L).coerceIn(0L, (durationMs - 500L).coerceAtLeast(0L))
                val end = s.optLong("endMs", durationMs).coerceIn(start + 500L, durationMs)
                val zoom = runCatching { ZoomType.valueOf(s.optString("zoomType", "SLOW_ZOOM_IN")) }
                    .getOrDefault(ZoomType.SLOW_ZOOM_IN)
                val trans = runCatching { TransitionType.valueOf(s.optString("transitionIn", "NONE")) }
                    .getOrDefault(TransitionType.NONE)
                add(
                    EditSegment(
                        startMs = start,
                        endMs = end,
                        zoomType = if (toggles.dynamicZoomTransitions) zoom else ZoomType.NONE,
                        transitionIn = if (toggles.dynamicZoomTransitions) trans else TransitionType.NONE,
                        label = s.optString("label", "Clip ${i + 1}").take(18)
                    )
                )
            }
        }.sortedBy { it.startMs }
            .ifEmpty { listOf(EditSegment(0L, durationMs, ZoomType.SLOW_ZOOM_IN, TransitionType.FADE_DARK, "Full Clip")) }

        val editedTotal = segments.sumOf { it.durationMs }
        val rawCaps = obj.optJSONArray("captions") ?: JSONArray()
        val captions = buildList {
            for (i in 0 until rawCaps.length()) {
                val c = rawCaps.getJSONObject(i)
                val text = c.optString("text", "").trim()
                if (text.isBlank()) continue
                val start = c.optLong("startMs", 0L).coerceIn(0L, (editedTotal - 300L).coerceAtLeast(0L))
                val end = c.optLong("endMs", start + 2200L).coerceIn(start + 600L, editedTotal)
                add(
                    CaptionCue(
                        startMs = start,
                        endMs = end,
                        text = text.take(64),
                        isHook = c.optBoolean("isHook", i == 0)
                    )
                )
            }
        }

        val musicTrackId = if (toggles.backgroundMusicFade) {
            BuiltInMusic.fromId(obj.optString("musicTrackId", fallbackMusicId)).id
        } else {
            BuiltInMusic.NONE.id
        }

        return EditPlan(
            title = obj.optString("title", "AI 9:16 Edit").take(42),
            reasoning = obj.optString("reasoning", "Planned using Gemini vision analysis of your video frames."),
            source = "gemini_ai",
            framingMode = if (toggles.smartFraming) framing else FramingMode.BLURRED_BG_9_16,
            cropOffsetX = obj.optDouble("cropOffsetX", analysis.suggestedCropOffsetX.toDouble())
                .toFloat().coerceIn(-0.45f, 0.45f),
            segments = segments,
            captions = if (toggles.autoCaptions) captions else emptyList(),
            hookText = obj.optString("hookText", "").takeIf { it.isNotBlank() && toggles.autoCaptions },
            colorPreset = preset,
            brightnessOffset = preset.brightness,
            contrastMultiplier = preset.contrast,
            saturationMultiplier = preset.saturation,
            warmth = preset.warmth,
            vignette = preset.vignette,
            musicTrackId = musicTrackId,
            musicVolume = if (analysis.metadata.hasAudio) 0.25f else 0.72f,
            originalAudioVolume = if (analysis.metadata.hasAudio) 1.0f else 0.0f,
            fadeInMs = 500L,
            fadeOutMs = 1100L,
            enableDynamicEffects = toggles.dynamicZoomTransitions,
            enableCaptions = toggles.autoCaptions,
            enableColorGrade = toggles.colorGrading,
            enableMusic = toggles.backgroundMusicFade
        )
    }
}
