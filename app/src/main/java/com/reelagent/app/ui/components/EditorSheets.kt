package com.reelagent.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.reelagent.app.ui.theme.AccentCyan
import com.reelagent.app.ui.theme.AccentViolet
import com.reelagent.app.ui.theme.SurfaceCard
import com.reelagent.app.ui.theme.SurfaceElevated
import com.reelagent.app.ui.theme.TextPrimary
import com.reelagent.app.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptionEditorSheet(
    initialCaptions: List<CaptionCue>,
    initialHook: String?,
    initialEnabled: Boolean,
    totalDurationMs: Long,
    onDismiss: () -> Unit,
    onSave: (List<CaptionCue>, String?, Boolean) -> Unit
) {
    val cues = remember { mutableStateListOf<CaptionCue>().apply { addAll(initialCaptions) } }
    var hookText by remember { mutableStateOf(initialHook ?: "") }
    var enabled by remember { mutableStateOf(initialEnabled) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Edit Auto-Captions", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Switch(checked = enabled, onCheckedChange = { enabled = it })
            }

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = hookText,
                onValueChange = { hookText = it },
                label = { Text("Opening Hook Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(cues) { index, cue ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceElevated)
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${"%.1f".format(cue.startMs / 1000f)}s – ${"%.1f".format(cue.endMs / 1000f)}s",
                                color = AccentCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            OutlinedTextField(
                                value = cue.text,
                                onValueChange = { cues[index] = cue.copy(text = it) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        IconButton(onClick = { cues.removeAt(index) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = TextSecondary)
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val lastEnd = cues.maxOfOrNull { it.endMs } ?: 400L
                        val start = lastEnd.coerceAtMost((totalDurationMs - 1000L).coerceAtLeast(0L))
                        val end = (start + 2200L).coerceAtMost(totalDurationMs.coerceAtLeast(start + 600L))
                        cues.add(CaptionCue(start, end, "New caption"))
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Line")
                }
                Button(
                    onClick = {
                        onSave(cues.toList(), hookText, enabled)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentViolet),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Apply")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicPickerSheet(
    selectedTrackId: String,
    customMusicName: String?,
    musicVolume: Float,
    onSelectBuiltIn: (String) -> Unit,
    onPickCustomFile: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text("Background Music & Fade", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                "Built-in beats are generated offline & copyright-free. Fade-in & fade-out are applied automatically.",
                color = TextSecondary,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(14.dp))

            BuiltInMusic.entries.forEach { track ->
                val active = customMusicName == null && selectedTrackId == track.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) AccentViolet.copy(alpha = 0.22f) else SurfaceElevated)
                        .clickable { onSelectBuiltIn(track.id) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = if (active) AccentCyan else TextSecondary
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.label, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(track.vibe, color = TextSecondary, fontSize = 12.sp)
                    }
                    if (active) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AccentCyan)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onPickCustomFile,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(customMusicName ?: "Pick Custom Audio from Phone")
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Music Volume", color = TextPrimary, fontSize = 13.sp)
                Text("${(musicVolume * 100).toInt()}%", color = AccentCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Slider(
                value = musicVolume,
                onValueChange = onVolumeChange,
                valueRange = 0f..0.9f
            )

            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = AccentViolet),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Done", color = Color.White)
            }
        }
    }
}
