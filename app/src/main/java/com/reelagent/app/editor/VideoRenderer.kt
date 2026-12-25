package com.reelagent.app.editor

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.reelagent.app.model.BuiltInMusic
import com.reelagent.app.model.EditPlan
import com.reelagent.app.model.ExportResolution
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@UnstableApi
class VideoRenderer(private val context: Context) {
    private val musicSynthesizer = MusicSynthesizer(context)

    suspend fun renderToCache(
        sourceUri: Uri,
        plan: EditPlan,
        resolution: ExportResolution,
        hasSourceAudio: Boolean,
        onProgress: (Int) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val outDir = File(context.cacheDir, "renders").apply { mkdirs() }
        val outputFile = File(outDir, "reel_${System.currentTimeMillis()}.mp4")
        if (outputFile.exists()) outputFile.delete()

        val musicUri = resolveMusicUri(plan)
        val totalEditedMs = plan.totalDurationMs

        val videoItems = mutableListOf<EditedMediaItem>()
        var cumulativeOffsetMs = 0L

        plan.segments.forEach { segment ->
            val clipping = MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(segment.startMs)
                .setEndPositionMs(segment.endMs)
                .build()

            val mediaItem = MediaItem.Builder()
                .setUri(sourceUri)
                .setClippingConfiguration(clipping)
                .build()

            val videoEffects = mutableListOf<Effect>(
                ReelVisualEffect(
                    outputWidth = resolution.width,
                    outputHeight = resolution.height,
                    plan = plan,
                    segmentDurationMs = segment.durationMs,
                    zoomType = segment.zoomType,
                    transitionIn = segment.transitionIn,
                    enableDynamicEffects = plan.enableDynamicEffects,
                    enableColorGrade = plan.enableColorGrade
                )
            )

            if (plan.enableCaptions && (plan.captions.isNotEmpty() || !plan.hookText.isNullOrBlank())) {
                val overlay = DynamicCaptionOverlay(
                    width = resolution.width,
                    height = resolution.height,
                    cues = plan.captions,
                    hookText = plan.hookText,
                    clipOffsetMs = cumulativeOffsetMs
                )
                videoEffects.add(OverlayEffect(com.google.common.collect.ImmutableList.of<TextureOverlay>(overlay)))
            }

            val audioProcessors = mutableListOf<AudioProcessor>()
            if (hasSourceAudio) {
                audioProcessors.add(
                    FadeAndGainAudioProcessor(
                        gain = plan.originalAudioVolume,
                        totalDurationMs = segment.durationMs,
                        fadeInMs = 60L,
                        fadeOutMs = 80L
                    )
                )
            }

            val editedItem = EditedMediaItem.Builder(mediaItem)
                .setEffects(Effects(audioProcessors, videoEffects))
                .setRemoveAudio(!hasSourceAudio || plan.originalAudioVolume <= 0.01f)
                .build()

            videoItems.add(editedItem)
            cumulativeOffsetMs += segment.durationMs
        }

        val sequences = mutableListOf(EditedMediaItemSequence(videoItems))

        // Add looping background music sequence with fade-in/fade-out
        if (plan.enableMusic && musicUri != null && plan.musicVolume > 0.01f) {
            val musicDurMs = getAudioDurationMs(musicUri).coerceAtLeast(1000L)
            val musicItems = mutableListOf<EditedMediaItem>()
            var remainingMs = totalEditedMs
            var firstClip = true
            while (remainingMs > 200L) {
                val clipDur = remainingMs.coerceAtMost(musicDurMs)
                val isLastClip = remainingMs <= musicDurMs
                val mItem = MediaItem.Builder()
                    .setUri(musicUri)
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(0L)
                            .setEndPositionMs(clipDur)
                            .build()
                    )
                    .build()

                val processor = FadeAndGainAudioProcessor(
                    gain = plan.musicVolume,
                    totalDurationMs = clipDur,
                    fadeInMs = if (firstClip) plan.fadeInMs else 0L,
                    fadeOutMs = if (isLastClip) plan.fadeOutMs else 0L
                )

                musicItems.add(
                    EditedMediaItem.Builder(mItem)
                        .setRemoveVideo(true)
                        .setEffects(Effects(listOf(processor), emptyList()))
                        .build()
                )
                remainingMs -= clipDur
                firstClip = false
            }
            if (musicItems.isNotEmpty()) {
                sequences.add(EditedMediaItemSequence(musicItems))
            }
        }

        val composition = Composition.Builder(sequences).build()

        // Media3 Transformer must be created and driven on the main looper
        withContext(Dispatchers.Main) {
            runTransformer(composition, outputFile, onProgress)
        }
        outputFile
    }

    private suspend fun resolveMusicUri(plan: EditPlan): Uri? {
        if (!plan.enableMusic) return null
        if (!plan.customMusicUri.isNullOrBlank()) {
            return runCatching { Uri.parse(plan.customMusicUri) }.getOrNull()
        }
        if (plan.musicTrackId == BuiltInMusic.NONE.id) return null
        val file = musicSynthesizer.getOrGenerateTrack(plan.musicTrackId) ?: return null
        return Uri.fromFile(file)
    }

    private fun getAudioDurationMs(uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 16_000L
        } catch (_: Exception) {
            16_000L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private suspend fun runTransformer(
        composition: Composition,
        outputFile: File,
        onProgress: (Int) -> Unit
    ): Unit = suspendCancellableCoroutine { cont: CancellableContinuation<Unit> ->
        val mainHandler = Handler(Looper.getMainLooper())
        val progressHolder = ProgressHolder()
        var finished = false

        val transformer = Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    if (finished) return
                    finished = true
                    onProgress(100)
                    if (cont.isActive) cont.resume(Unit)
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    if (finished) return
                    finished = true
                    if (cont.isActive) {
                        cont.resumeWithException(exportException)
                    }
                }
            })
            .build()

        val progressRunnable = object : Runnable {
            override fun run() {
                if (finished || !cont.isActive) return
                val state = transformer.getProgress(progressHolder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onProgress(progressHolder.progress.coerceIn(0, 99))
                }
                mainHandler.postDelayed(this, 220L)
            }
        }

        cont.invokeOnCancellation {
            finished = true
            mainHandler.removeCallbacks(progressRunnable)
            mainHandler.post {
                runCatching { transformer.cancel() }
                runCatching { if (outputFile.exists()) outputFile.delete() }
            }
        }

        transformer.start(composition, outputFile.absolutePath)
        mainHandler.post(progressRunnable)
    }
}
