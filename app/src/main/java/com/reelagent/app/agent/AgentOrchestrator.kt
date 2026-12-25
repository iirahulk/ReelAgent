package com.reelagent.app.agent

import android.content.Context
import android.net.Uri
import com.reelagent.app.model.AgentLogEntry
import com.reelagent.app.model.AppSettings
import com.reelagent.app.model.EditPlan
import com.reelagent.app.model.EditToggles
import com.reelagent.app.model.EditingStyle
import com.reelagent.app.model.FramingMode
import com.reelagent.app.model.VideoAnalysisResult

class AgentOrchestrator(context: Context) {
    private val analyzer = VideoAnalyzer(context)
    private val offlinePlanner = OfflineEditPlanner()
    private val geminiPlanner = GeminiEditPlanner()

    data class AgentPlanResult(
        val analysis: VideoAnalysisResult,
        val plan: EditPlan
    )

    suspend fun runPlanningAgent(
        videoUri: Uri,
        style: EditingStyle,
        preferredFraming: FramingMode,
        toggles: EditToggles,
        settings: AppSettings,
        onLog: (AgentLogEntry) -> Unit
    ): AgentPlanResult {
        val useGemini = settings.hybridGeminiEnabled && settings.geminiApiKey.isNotBlank()

        onLog(AgentLogEntry("Step 1 · Inspecting video", "Reading resolution, duration, audio & rotation..."))
        val analysis = analyzer.analyze(
            uri = videoUri,
            includeGeminiFrames = useGemini,
            onProgress = { msg -> onLog(AgentLogEntry("Step 2 · Analyzing media", msg)) }
        )
        val m = analysis.metadata
        onLog(
            AgentLogEntry(
                "Analysis complete",
                "${m.orientedWidth}×${m.orientedHeight} · ${"%.1f".format(m.durationMs / 1000f)}s · " +
                    "${analysis.speechRanges.size} active range(s), ${analysis.silenceRanges.size} pause(s)"
            )
        )

        val plan = if (useGemini) {
            onLog(
                AgentLogEntry(
                    "Step 3 · Gemini AI Planner",
                    "Sending ${analysis.sampleFrameJpegs.size} keyframes + audio map to ${settings.geminiModel}..."
                )
            )
            val aiResult = geminiPlanner.generatePlan(
                analysis = analysis,
                style = style,
                preferredFraming = preferredFraming,
                toggles = toggles,
                targetDuration = settings.targetDuration,
                apiKey = settings.geminiApiKey,
                model = settings.geminiModel,
                fallbackMusicId = settings.defaultMusicId
            )
            aiResult.getOrElse { err ->
                onLog(
                    AgentLogEntry(
                        "Gemini fallback",
                        "Could not reach Gemini (${err.message?.take(70)}). Switching to Offline Smart mode.",
                        isError = true
                    )
                )
                offlinePlanner.buildPlan(
                    analysis = analysis,
                    style = style,
                    preferredFraming = preferredFraming,
                    toggles = toggles,
                    targetDuration = settings.targetDuration,
                    defaultMusicId = settings.defaultMusicId
                )
            }
        } else {
            onLog(
                AgentLogEntry(
                    "Step 3 · Offline Smart Planner",
                    "Applying ${style.label} heuristics (add a Gemini API key in Settings for visual AI captions)."
                )
            )
            offlinePlanner.buildPlan(
                analysis = analysis,
                style = style,
                preferredFraming = preferredFraming,
                toggles = toggles,
                targetDuration = settings.targetDuration,
                defaultMusicId = settings.defaultMusicId
            )
        }

        onLog(
            AgentLogEntry(
                "Edit plan ready",
                "${plan.segments.size} clip(s) → ${"%.1f".format(plan.totalDurationMs / 1000f)}s 9:16 · ${plan.colorPreset.label}"
            )
        )
        return AgentPlanResult(analysis = analysis, plan = plan)
    }
}
