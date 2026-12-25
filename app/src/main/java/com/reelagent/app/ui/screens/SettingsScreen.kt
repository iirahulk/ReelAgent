package com.reelagent.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.reelagent.app.model.AppSettings
import com.reelagent.app.model.BuiltInMusic
import com.reelagent.app.model.ExportResolution
import com.reelagent.app.model.TargetDuration
import com.reelagent.app.ui.theme.AccentCyan
import com.reelagent.app.ui.theme.AccentViolet
import com.reelagent.app.ui.theme.BgObsidian
import com.reelagent.app.ui.theme.BorderSubtle
import com.reelagent.app.ui.theme.SurfaceCard
import com.reelagent.app.ui.theme.TextPrimary
import com.reelagent.app.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    initial: AppSettings,
    onBack: () -> Unit,
    onSave: (AppSettings) -> Unit
) {
    var draft by remember(initial) { mutableStateOf(initial) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgObsidian)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
            Text("Agent Settings", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(12.dp))

        // Hybrid Gemini AI Brain Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(SurfaceCard)
                .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Hybrid AI (Gemini API)", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Optional. When blank or offline, ReelAgent automatically uses its smart local editor.",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Switch(
                    checked = draft.hybridGeminiEnabled,
                    onCheckedChange = { draft = draft.copy(hybridGeminiEnabled = it) }
                )
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = draft.geminiApiKey,
                onValueChange = { draft = draft.copy(geminiApiKey = it) },
                label = { Text("Gemini API Key (optional)") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = draft.geminiModel,
                onValueChange = { draft = draft.copy(geminiModel = it) },
                label = { Text("Gemini Model") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Privacy: Your key is stored only locally on your Samsung S24 and never shared anywhere else. In Gemini mode, up to 4 small keyframe thumbnails are sent for AI edit planning.",
                color = TextSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }

        Spacer(Modifier.height(14.dp))

        // Export Settings
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(SurfaceCard)
                .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
                .padding(16.dp)
        ) {
            Text("Export Quality (9:16)", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExportResolution.entries.forEach { res ->
                    FilterChip(
                        selected = draft.exportResolution == res,
                        onClick = { draft = draft.copy(exportResolution = res) },
                        label = { Text(res.label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentViolet.copy(alpha = 0.28f),
                            selectedLabelColor = AccentCyan
                        )
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text("Target Max Length", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TargetDuration.entries.forEach { dur ->
                    FilterChip(
                        selected = draft.targetDuration == dur,
                        onClick = { draft = draft.copy(targetDuration = dur) },
                        label = { Text(dur.label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentViolet.copy(alpha = 0.28f),
                            selectedLabelColor = AccentCyan
                        )
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text("Default Music Track", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BuiltInMusic.entries.forEach { track ->
                    FilterChip(
                        selected = draft.defaultMusicId == track.id,
                        onClick = { draft = draft.copy(defaultMusicId = track.id) },
                        label = { Text(track.label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentViolet.copy(alpha = 0.28f),
                            selectedLabelColor = AccentCyan
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        Button(
            onClick = { onSave(draft) },
            colors = ButtonDefaults.buttonColors(containerColor = AccentViolet),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text("Save Settings", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}
