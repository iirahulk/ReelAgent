package com.reelagent.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.CropPortrait
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.reelagent.app.model.EditToggles
import com.reelagent.app.model.EditingStyle
import com.reelagent.app.model.ExportRecord
import com.reelagent.app.model.FramingMode
import com.reelagent.app.ui.ReelAgentUiState
import com.reelagent.app.ui.theme.AccentCyan
import com.reelagent.app.ui.theme.AccentEmerald
import com.reelagent.app.ui.theme.AccentViolet
import com.reelagent.app.ui.theme.BgObsidian
import com.reelagent.app.ui.theme.BorderSubtle
import com.reelagent.app.ui.theme.SurfaceCard
import com.reelagent.app.ui.theme.SurfaceElevated
import com.reelagent.app.ui.theme.TextPrimary
import com.reelagent.app.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    state: ReelAgentUiState,
    onPickFromGallery: () -> Unit,
    onPickFromDownloads: () -> Unit,
    onSelectStyle: (EditingStyle) -> Unit,
    onSelectFraming: (FramingMode) -> Unit,
    onUpdateToggles: ((EditToggles) -> EditToggles) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExport: (ExportRecord) -> Unit
) {
    val geminiReady = state.settings.hybridGeminiEnabled && state.settings.geminiApiKey.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgObsidian)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.linearGradient(listOf(AccentViolet, AccentCyan))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        "ReelAgent",
                        color = TextPrimary,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        "Samsung S24 · 9:16 AI Editor",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(
                            if (geminiReady) AccentEmerald.copy(alpha = 0.16f)
                            else SurfaceElevated
                        )
                        .border(
                            1.dp,
                            if (geminiReady) AccentEmerald.copy(alpha = 0.5f) else BorderSubtle,
                            RoundedCornerShape(99.dp)
                        )
                        .clickable { onOpenSettings() }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        if (geminiReady) "Hybrid AI" else "Offline Smart",
                        color = if (geminiReady) AccentEmerald else TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = TextPrimary)
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // Hero picker card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF1E1740), Color(0xFF111A2E))
                    )
                )
                .border(1.dp, AccentViolet.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                .padding(20.dp)
        ) {
            Column {
                Text(
                    "Turn any clip into a\npolished 9:16 Reel",
                    color = TextPrimary,
                    fontSize = 22.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Pick a video from your Gallery or Downloads folder. The agent analyzes pauses, framing, lighting & pacing, then edits it directly on your S24.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onPickFromGallery,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentViolet),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("Gallery", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onPickFromDownloads,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("Downloads", color = TextPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // Style presets
        Text("Editing Style", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            EditingStyle.entries.forEach { style ->
                val selected = state.selectedStyle == style
                Column(
                    modifier = Modifier
                        .width(142.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) AccentViolet.copy(alpha = 0.22f) else SurfaceCard)
                        .border(
                            1.dp,
                            if (selected) AccentViolet else BorderSubtle,
                            RoundedCornerShape(16.dp)
                        )
                        .clickable { onSelectStyle(style) }
                        .padding(12.dp)
                ) {
                    Text(
                        style.label,
                        color = if (selected) AccentCyan else TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        style.subtitle,
                        color = TextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        maxLines = 2
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // 9:16 Framing mode
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("9:16 Framing Mode", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FramingMode.entries.forEach { mode ->
                    val selected = state.preferredFraming == mode
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectFraming(mode) },
                        label = { Text(mode.label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentViolet.copy(alpha = 0.30f),
                            selectedLabelColor = AccentCyan
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // 6 edit toggles
        Text("AI Auto-Edit Features", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        val t = state.toggles
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FeatureToggleChip("9:16 Framing", Icons.Rounded.CropPortrait, t.smartFraming) {
                onUpdateToggles { it.copy(smartFraming = !it.smartFraming) }
            }
            FeatureToggleChip("Auto-Trim", Icons.Rounded.ContentCut, t.autoTrimSilence) {
                onUpdateToggles { it.copy(autoTrimSilence = !it.autoTrimSilence) }
            }
            FeatureToggleChip("Zoom & Cuts", Icons.Rounded.ZoomIn, t.dynamicZoomTransitions) {
                onUpdateToggles { it.copy(dynamicZoomTransitions = !it.dynamicZoomTransitions) }
            }
            FeatureToggleChip("Captions", Icons.Rounded.ClosedCaption, t.autoCaptions) {
                onUpdateToggles { it.copy(autoCaptions = !it.autoCaptions) }
            }
            FeatureToggleChip("Color Grade", Icons.Rounded.ColorLens, t.colorGrading) {
                onUpdateToggles { it.copy(colorGrading = !it.colorGrading) }
            }
            FeatureToggleChip("Music & Fade", Icons.Rounded.MusicNote, t.backgroundMusicFade) {
                onUpdateToggles { it.copy(backgroundMusicFade = !it.backgroundMusicFade) }
            }
        }

        Spacer(Modifier.height(22.dp))

        // Recent exports
        if (state.recentExports.isNotEmpty()) {
            Text("Recent 9:16 Exports", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            state.recentExports.take(5).forEach { rec ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceCard)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                        .clickable { onOpenExport(rec) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(AccentViolet.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = AccentCyan)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            rec.title,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${rec.width}×${rec.height} · ${"%.1f".format(rec.editedDurationMs / 1000f)}s · ${rec.styleLabel}",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Text("Open", color = AccentCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun FeatureToggleChip(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (enabled) AccentViolet.copy(alpha = 0.22f) else SurfaceCard)
            .border(1.dp, if (enabled) AccentViolet else BorderSubtle, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (enabled) AccentCyan else TextSecondary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            color = if (enabled) TextPrimary else TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
