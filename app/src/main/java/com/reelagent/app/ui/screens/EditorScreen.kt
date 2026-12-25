package com.reelagent.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.reelagent.app.model.BuiltInMusic
import com.reelagent.app.model.CaptionCue
import com.reelagent.app.model.ColorPreset
import com.reelagent.app.model.FramingMode
import com.reelagent.app.ui.ReelAgentUiState
import com.reelagent.app.ui.components.CaptionEditorSheet
import com.reelagent.app.ui.components.MusicPickerSheet
import com.reelagent.app.ui.components.VideoPlayerCard
import com.reelagent.app.ui.theme.AccentCyan
import com.reelagent.app.ui.theme.AccentEmerald
import com.reelagent.app.ui.theme.AccentRose
import com.reelagent.app.ui.theme.AccentViolet
import com.reelagent.app.ui.theme.BgObsidian
import com.reelagent.app.ui.theme.BorderSubtle
import com.reelagent.app.ui.theme.SurfaceCard
import com.reelagent.app.ui.theme.SurfaceElevated
import com.reelagent.app.ui.theme.TextPrimary
import com.reelagent.app.ui.theme.TextSecondary

@Composable
fun EditorScreen(
    state: ReelAgentUiState,
    onBack: () -> Unit,
    onRerun: () -> Unit,
    onCancel: () -> Unit,
    onRender: () -> Unit,
    onUpdateFraming: (FramingMode) -> Unit,
    onUpdateColorPreset: (ColorPreset) -> Unit,
    onUpdateMusicTrack: (String) -> Unit,
    onPickCustomAudio: () -> Unit,
    onUpdateMusicVolume: (Float) -> Unit,
    onUpdateCaptions: (List<CaptionCue>, String?, Boolean) -> Unit,
    onToggleDynamicEffects: (Boolean) -> Unit
) {
    var showCaptionSheet by remember { mutableStateOf(false) }
    var showMusicSheet by remember { mutableStateOf(false) }

    val plan = state.editPlan

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgObsidian)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Text(
                    plan?.title ?: "AI Edit Agent",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            if (!state.isPlanning && !state.isRendering && plan != null) {
                IconButton(onClick = onRerun) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Re-plan", tint = AccentCyan)
                }
            }
        }

        // Source Video 9:16 Preview Frame
        state.selectedVideoUri?.let { uri ->
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                VideoPlayerCard(
                    uri = uri,
                    modifier = Modifier.width(196.dp),
                    useCrop = plan?.framingMode == FramingMode.SMART_CROP_9_16,
                    autoPlay = false,
                    loop = true
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Progress bar when planning or rendering
        if (state.isPlanning || state.isRendering) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceCard)
                    .border(1.dp, AccentViolet.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (state.isRendering) "Rendering 9:16 Video… ${state.renderProgress}%"
                        else "Agent Analyzing & Planning…",
                        color = AccentCyan,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        "Cancel",
                        color = AccentRose,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onCancel() }
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (state.isRendering) {
                    LinearProgressIndicator(
                        progress = { state.renderProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = AccentViolet,
                        trackColor = SurfaceElevated
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = AccentCyan,
                        trackColor = SurfaceElevated
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        state.errorMessage?.let { err ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AccentRose.copy(alpha = 0.16f))
                    .border(1.dp, AccentRose, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Text(err, color = AccentRose, fontSize = 12.sp)
            }
            Spacer(Modifier.height(12.dp))
        }

        // Agent Reasoning + Plan Controls
        if (plan != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = if (plan.source == "gemini_ai") AccentEmerald else AccentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (plan.source == "gemini_ai") "Gemini AI Edit Plan" else "Offline Smart Edit Plan",
                        color = if (plan.source == "gemini_ai") AccentEmerald else AccentCyan,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(plan.reasoning, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                Spacer(Modifier.height(10.dp))

                // Segments summary bar
                val origDur = state.analysis?.metadata?.durationMs ?: plan.totalDurationMs
                Text(
                    "Timeline: ${"%.1f".format(origDur / 1000f)}s → ${"%.1f".format(plan.totalDurationMs / 1000f)}s (${plan.segments.size} clips)",
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    plan.segments.forEach { seg ->
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(SurfaceElevated)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(seg.label, color = AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "${"%.1f".format(seg.startMs / 1000f)}–${"%.1f".format(seg.endMs / 1000f)}s · ${seg.zoomType.label}",
                                color = TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Quick Tune Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
                    .padding(14.dp)
            ) {
                Text("Customize Before Export", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))

                // Framing
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("9:16 Framing", color = TextSecondary, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FramingMode.entries.forEach { mode ->
                            FilterChip(
                                selected = plan.framingMode == mode,
                                onClick = { onUpdateFraming(mode) },
                                label = { Text(mode.label, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AccentViolet.copy(alpha = 0.28f),
                                    selectedLabelColor = AccentCyan
                                )
                            )
                        }
                    }
                }

                // Color Preset
                Spacer(Modifier.height(6.dp))
                Text("Color Grade", color = TextSecondary, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ColorPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = plan.colorPreset == preset,
                            onClick = { onUpdateColorPreset(preset) },
                            label = { Text(preset.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentViolet.copy(alpha = 0.28f),
                                selectedLabelColor = AccentCyan
                            )
                        )
                    }
                }

                // Dynamic zooms & transitions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Dynamic Zooms & Transitions", color = TextSecondary, fontSize = 13.sp)
                    Switch(checked = plan.enableDynamicEffects, onCheckedChange = onToggleDynamicEffects)
                }

                Spacer(Modifier.height(8.dp))

                // Captions & Music buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showCaptionSheet = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.ClosedCaption, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Captions (${plan.captions.size})", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { showMusicSheet = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        val musicLabel = plan.customMusicName?.take(10)
                            ?: BuiltInMusic.fromId(plan.musicTrackId).label.take(12)
                        Text(musicLabel, fontSize = 12.sp)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Primary Export Action
            Button(
                onClick = onRender,
                enabled = !state.isRendering && !state.isPlanning,
                colors = ButtonDefaults.buttonColors(containerColor = AccentViolet),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Icon(Icons.Rounded.SaveAlt, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    "Render & Save 9:16 (${state.settings.exportResolution.width}×${state.settings.exportResolution.height})",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
            Spacer(Modifier.height(14.dp))
        }

        // Agent trace log
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceCard)
                .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                .padding(12.dp)
        ) {
            Text("Agent Log", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            state.logs.takeLast(8).forEach { entry ->
                Column(modifier = Modifier.padding(vertical = 3.dp)) {
                    Text(
                        entry.stepTitle,
                        color = if (entry.isError) AccentRose else AccentCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(entry.detail, color = TextSecondary, fontSize = 11.sp, lineHeight = 14.sp)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showCaptionSheet && plan != null) {
        CaptionEditorSheet(
            initialCaptions = plan.captions,
            initialHook = plan.hookText,
            initialEnabled = plan.enableCaptions,
            totalDurationMs = plan.totalDurationMs,
            onDismiss = { showCaptionSheet = false },
            onSave = onUpdateCaptions
        )
    }

    if (showMusicSheet && plan != null) {
        MusicPickerSheet(
            selectedTrackId = plan.musicTrackId,
            customMusicName = plan.customMusicName,
            musicVolume = plan.musicVolume,
            onSelectBuiltIn = { onUpdateMusicTrack(it) },
            onPickCustomFile = onPickCustomAudio,
            onVolumeChange = onUpdateMusicVolume,
            onDismiss = { showMusicSheet = false }
        )
    }
}
