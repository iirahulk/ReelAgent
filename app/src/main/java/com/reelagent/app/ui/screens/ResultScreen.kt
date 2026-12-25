package com.reelagent.app.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.reelagent.app.model.ExportRecord
import com.reelagent.app.ui.components.VideoPlayerCard
import com.reelagent.app.ui.theme.AccentCyan
import com.reelagent.app.ui.theme.AccentEmerald
import com.reelagent.app.ui.theme.AccentViolet
import com.reelagent.app.ui.theme.BgObsidian
import com.reelagent.app.ui.theme.BorderSubtle
import com.reelagent.app.ui.theme.SurfaceCard
import com.reelagent.app.ui.theme.TextPrimary
import com.reelagent.app.ui.theme.TextSecondary

@Composable
fun ResultScreen(
    record: ExportRecord?,
    onOpenInEditor: (Uri) -> Unit,
    onViewInGallery: (Uri) -> Unit,
    onDoneHome: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgObsidian)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(8.dp))
            Text("Saved to Samsung Gallery!", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(4.dp))
        Text("Movies/ReelAgent · Ready for Reels, Shorts & TikTok", color = TextSecondary, fontSize = 12.sp)

        Spacer(Modifier.height(16.dp))

        if (record != null) {
            val uri = Uri.parse(record.uriString)
            VideoPlayerCard(
                uri = uri,
                modifier = Modifier.width(248.dp),
                useCrop = false,
                autoPlay = true,
                loop = true
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatPill("Ratio", "9:16")
                StatPill("Resolution", "${record.width}×${record.height}")
                StatPill("Length", "${"%.1f".format(record.editedDurationMs / 1000f)}s")
                StatPill("Size", "${"%.1f".format(record.sizeBytes / (1024f * 1024f))} MB")
            }

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = { onOpenInEditor(uri) },
                colors = ButtonDefaults.buttonColors(containerColor = AccentViolet),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open in Editor / Share", color = Color.White, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(10.dp))

            OutlinedButton(
                onClick = { onViewInGallery(uri) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("View in Gallery", color = TextPrimary, fontWeight = FontWeight.SemiBold)
            }
        } else {
            Box(modifier = Modifier.height(200.dp), contentAlignment = Alignment.Center) {
                Text("No export selected.", color = TextSecondary)
            }
        }

        Spacer(Modifier.height(10.dp))

        OutlinedButton(
            onClick = onDoneHome,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Edit Another Video", color = TextPrimary)
        }
    }
}

@Composable
private fun StatPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = AccentCyan, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
        Text(label, color = TextSecondary, fontSize = 11.sp)
    }
}
