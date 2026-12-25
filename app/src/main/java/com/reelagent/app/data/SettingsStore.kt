package com.reelagent.app.data

import android.content.Context
import com.reelagent.app.model.AppSettings
import com.reelagent.app.model.BuiltInMusic
import com.reelagent.app.model.EditingStyle
import com.reelagent.app.model.ExportRecord
import com.reelagent.app.model.ExportResolution
import com.reelagent.app.model.FramingMode
import com.reelagent.app.model.TargetDuration
import org.json.JSONArray
import org.json.JSONObject

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("reel_agent_prefs", Context.MODE_PRIVATE)

    fun loadSettings(): AppSettings {
        return AppSettings(
            hybridGeminiEnabled = prefs.getBoolean("hybrid_gemini", true),
            geminiApiKey = prefs.getString("gemini_api_key", "") ?: "",
            geminiModel = prefs.getString("gemini_model", "gemini-2.5-flash")
                ?.takeIf { it.isNotBlank() } ?: "gemini-2.5-flash",
            exportResolution = runCatching {
                ExportResolution.valueOf(prefs.getString("export_res", ExportResolution.FULL_HD_9_16.name)!!)
            }.getOrDefault(ExportResolution.FULL_HD_9_16),
            targetDuration = runCatching {
                TargetDuration.valueOf(prefs.getString("target_dur", TargetDuration.AUTO.name)!!)
            }.getOrDefault(TargetDuration.AUTO),
            defaultStyle = runCatching {
                EditingStyle.valueOf(prefs.getString("default_style", EditingStyle.AUTO_VIRAL.name)!!)
            }.getOrDefault(EditingStyle.AUTO_VIRAL),
            defaultFraming = runCatching {
                FramingMode.valueOf(prefs.getString("default_framing", FramingMode.BLURRED_BG_9_16.name)!!)
            }.getOrDefault(FramingMode.BLURRED_BG_9_16),
            defaultMusicId = prefs.getString("default_music_id", BuiltInMusic.UPBEAT_PULSE.id)
                ?: BuiltInMusic.UPBEAT_PULSE.id
        )
    }

    fun saveSettings(settings: AppSettings) {
        prefs.edit()
            .putBoolean("hybrid_gemini", settings.hybridGeminiEnabled)
            .putString("gemini_api_key", settings.geminiApiKey.trim())
            .putString("gemini_model", settings.geminiModel.trim().ifBlank { "gemini-2.5-flash" })
            .putString("export_res", settings.exportResolution.name)
            .putString("target_dur", settings.targetDuration.name)
            .putString("default_style", settings.defaultStyle.name)
            .putString("default_framing", settings.defaultFraming.name)
            .putString("default_music_id", settings.defaultMusicId)
            .apply()
    }

    fun loadExports(): List<ExportRecord> {
        val raw = prefs.getString("exports_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ExportRecord(
                            id = obj.getString("id"),
                            title = obj.getString("title"),
                            uriString = obj.getString("uri"),
                            originalDurationMs = obj.optLong("origDur", 0L),
                            editedDurationMs = obj.optLong("editDur", 0L),
                            width = obj.optInt("width", 1080),
                            height = obj.optInt("height", 1920),
                            sizeBytes = obj.optLong("size", 0L),
                            styleLabel = obj.optString("style", "Auto Viral"),
                            createdAtMs = obj.optLong("createdAt", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun addExport(record: ExportRecord) {
        val updated = (listOf(record) + loadExports().filterNot { it.id == record.id }).take(20)
        val arr = JSONArray()
        updated.forEach { rec ->
            arr.put(
                JSONObject().apply {
                    put("id", rec.id)
                    put("title", rec.title)
                    put("uri", rec.uriString)
                    put("origDur", rec.originalDurationMs)
                    put("editDur", rec.editedDurationMs)
                    put("width", rec.width)
                    put("height", rec.height)
                    put("size", rec.sizeBytes)
                    put("style", rec.styleLabel)
                    put("createdAt", rec.createdAtMs)
                }
            )
        }
        prefs.edit().putString("exports_json", arr.toString()).apply()
    }
}
