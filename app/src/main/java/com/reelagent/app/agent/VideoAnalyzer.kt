package com.reelagent.app.agent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.reelagent.app.model.TimeRangeMs
import com.reelagent.app.model.VideoAnalysisResult
import com.reelagent.app.model.VideoMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

class VideoAnalyzer(private val context: Context) {

    suspend fun inspectMetadata(uri: Uri): VideoMetadata = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 1920
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 1080
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
                ?.equals("yes", ignoreCase = true) == true

            val (name, size) = queryDisplayNameAndSize(uri)
            VideoMetadata(
                uri = uri,
                displayName = name,
                width = width,
                height = height,
                rotationDegrees = rotation,
                durationMs = durationMs.coerceAtLeast(1000L),
                hasAudio = hasAudio,
                fileSizeBytes = size
            )
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun analyze(
        uri: Uri,
        includeGeminiFrames: Boolean,
        onProgress: (String) -> Unit
    ): VideoAnalysisResult = withContext(Dispatchers.IO) {
        val metadata = inspectMetadata(uri)
        onProgress("Sampling visual frames & checking framing...")

        val frameCount = if (includeGeminiFrames) 8 else 10
        val visualStats = analyzeVisuals(uri, metadata.durationMs, frameCount, includeGeminiFrames)

        onProgress(
            if (metadata.hasAudio) "Scanning audio track for pauses & energy peaks..."
            else "No audio track found — using visual motion pacing..."
        )
        val audioStats = if (metadata.hasAudio) {
            analyzeAudioEnergy(uri, metadata.durationMs)
        } else {
            AudioAnalysis(
                energyBuckets = emptyList(),
                speechRanges = listOf(TimeRangeMs(0L, metadata.durationMs)),
                silenceRanges = emptyList()
            )
        }

        VideoAnalysisResult(
            metadata = metadata,
            speechRanges = audioStats.speechRanges,
            silenceRanges = audioStats.silenceRanges,
            energyBuckets = audioStats.energyBuckets,
            averageLuma = visualStats.averageLuma,
            averageSaturation = visualStats.averageSaturation,
            suggestedCropOffsetX = visualStats.suggestedCropOffsetX,
            sceneChangeMs = visualStats.sceneChangeMs,
            sampleFrameJpegs = visualStats.sampleJpegs
        )
    }

    private fun queryDisplayNameAndSize(uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "video.mp4"
        var size = 0L
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        name = cursor.getString(nameIdx)
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        size = cursor.getLong(sizeIdx)
                    }
                }
            }
        }
        return name to size
    }

    private data class VisualAnalysis(
        val averageLuma: Float,
        val averageSaturation: Float,
        val suggestedCropOffsetX: Float,
        val sceneChangeMs: List<Long>,
        val sampleJpegs: List<ByteArray>
    )

    private fun analyzeVisuals(
        uri: Uri,
        durationMs: Long,
        frameCount: Int,
        encodeJpegs: Boolean
    ): VisualAnalysis {
        val retriever = MediaMetadataRetriever()
        var lumaSum = 0f
        var satSum = 0f
        var sampleTotal = 0
        var weightedXSum = 0f
        var weightTotal = 0f
        val sceneChanges = mutableListOf<Long>()
        val jpegs = mutableListOf<ByteArray>()
        var prevSignature: FloatArray? = null

        try {
            retriever.setDataSource(context, uri)
            val stepMs = (durationMs / (frameCount + 1)).coerceAtLeast(300L)
            for (i in 1..frameCount) {
                val timeMs = (i * stepMs).coerceAtMost((durationMs - 100L).coerceAtLeast(0L))
                val raw = runCatching {
                    retriever.getScaledFrameAtTime(
                        timeMs * 1000L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        256,
                        256
                    )
                }.getOrNull() ?: continue

                val w = raw.width
                val h = raw.height
                val cols = 16
                val rows = 12
                val currentSig = FloatArray(cols * rows)

                for (r in 0 until rows) {
                    val y = ((r + 0.5f) * h / rows).toInt().coerceIn(0, h - 1)
                    var prevLumaInRow = -1f
                    for (c in 0 until cols) {
                        val x = ((c + 0.5f) * w / cols).toInt().coerceIn(0, w - 1)
                        val pixel = raw.getPixel(x, y)
                        val red = Color.red(pixel) / 255f
                        val green = Color.green(pixel) / 255f
                        val blue = Color.blue(pixel) / 255f
                        val luma = 0.299f * red + 0.587f * green + 0.114f * blue
                        val maxC = maxOf(red, green, blue)
                        val minC = minOf(red, green, blue)
                        val sat = if (maxC > 0.001f) (maxC - minC) / maxC else 0f

                        lumaSum += luma
                        satSum += sat
                        sampleTotal++
                        currentSig[r * cols + c] = luma

                        // Simple horizontal edge-energy saliency to bias smart 9:16 crop toward action
                        if (prevLumaInRow >= 0f) {
                            val edge = abs(luma - prevLumaInRow) + sat * 0.25f
                            val normX = (c.toFloat() / (cols - 1)) * 2f - 1f
                            weightedXSum += normX * edge
                            weightTotal += edge
                        }
                        prevLumaInRow = luma
                    }
                }

                // Scene change detection via mean absolute luma signature diff
                prevSignature?.let { prev ->
                    var diffSum = 0f
                    for (k in currentSig.indices) {
                        diffSum += abs(currentSig[k] - prev[k])
                    }
                    val meanDiff = diffSum / currentSig.size
                    if (meanDiff > 0.17f) {
                        sceneChanges.add(timeMs)
                    }
                }
                prevSignature = currentSig

                if (encodeJpegs && jpegs.size < 6) {
                    val out = ByteArrayOutputStream()
                    raw.compress(Bitmap.CompressFormat.JPEG, 72, out)
                    jpegs.add(out.toByteArray())
                }
                raw.recycle()
            }
        } finally {
            runCatching { retriever.release() }
        }

        val avgLuma = if (sampleTotal > 0) lumaSum / sampleTotal else 0.5f
        val avgSat = if (sampleTotal > 0) satSum / sampleTotal else 0.35f
        val cropBias = if (weightTotal > 0.01f) (weightedXSum / weightTotal).coerceIn(-0.45f, 0.45f) else 0f

        return VisualAnalysis(
            averageLuma = avgLuma,
            averageSaturation = avgSat,
            suggestedCropOffsetX = cropBias,
            sceneChangeMs = sceneChanges,
            sampleJpegs = jpegs
        )
    }

    private data class AudioAnalysis(
        val energyBuckets: List<Float>,
        val speechRanges: List<TimeRangeMs>,
        val silenceRanges: List<TimeRangeMs>
    )

    private fun analyzeAudioEnergy(uri: Uri, durationMs: Long): AudioAnalysis {
        val bucketMs = 200L
        val bucketCount = ((durationMs + bucketMs - 1) / bucketMs).toInt().coerceIn(1, 3000)
        val bucketEnergySum = DoubleArray(bucketCount)
        val bucketSampleCount = IntArray(bucketCount)

        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) {
                return AudioAnalysis(
                    energyBuckets = emptyList(),
                    speechRanges = listOf(TimeRangeMs(0L, durationMs)),
                    silenceRanges = emptyList()
                )
            }

            val mime = audioFormat.getString(MediaFormat.KEY_MIME)!!
            extractor.selectTrack(audioTrackIndex)
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(audioFormat, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            val maxScanDurationUs = 180_000_000L // Cap audio scan at 3 minutes for snappy UX

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(5_000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx) ?: continue
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        val sampleTimeUs = extractor.sampleTime
                        if (sampleSize < 0 || sampleTimeUs > maxScanDurationUs) {
                            codec.queueInputBuffer(
                                inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, sampleTimeUs, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 5_000)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && bufferInfo.size > 0) {
                        val timeMs = (bufferInfo.presentationTimeUs / 1000L).coerceAtLeast(0L)
                        val bucketIdx = (timeMs / bucketMs).toInt().coerceIn(0, bucketCount - 1)
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        outBuf.order(ByteOrder.LITTLE_ENDIAN)
                        val shortCount = bufferInfo.size / 2
                        var sqSum = 0.0
                        var read = 0
                        val stride = (shortCount / 64).coerceAtLeast(1)
                        var idx = 0
                        while (idx < shortCount) {
                            val sample = outBuf.getShort(bufferInfo.offset + idx * 2) / 32768.0
                            sqSum += sample * sample
                            read++
                            idx += stride
                        }
                        if (read > 0) {
                            bucketEnergySum[bucketIdx] += sqSum
                            bucketSampleCount[bucketIdx] += read
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone) {
                    // Prevent stalling if decoder finishes slowly
                    break
                }
            }
        } catch (_: Exception) {
            return AudioAnalysis(
                energyBuckets = emptyList(),
                speechRanges = listOf(TimeRangeMs(0L, durationMs)),
                silenceRanges = emptyList()
            )
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }

        val rms = FloatArray(bucketCount) { i ->
            if (bucketSampleCount[i] > 0) {
                sqrt(bucketEnergySum[i] / bucketSampleCount[i]).toFloat()
            } else {
                0f
            }
        }
        val maxRms = rms.maxOrNull()?.takeIf { it > 0.005f } ?: return AudioAnalysis(
            energyBuckets = rms.toList(),
            speechRanges = listOf(TimeRangeMs(0L, durationMs)),
            silenceRanges = emptyList()
        )
        val normalized = rms.map { (it / maxRms).coerceIn(0f, 1f) }
        val sorted = normalized.sorted()
        val median = sorted[sorted.size / 2]
        // Adaptive threshold so quiet vlogs and loud outdoor clips both trim nicely
        val activeThreshold = (median * 0.42f).coerceIn(0.08f, 0.24f)

        val activeBuckets = BooleanArray(bucketCount) { i -> normalized[i] >= activeThreshold }
        // Bridge tiny pauses (< 600ms = 3 buckets) so sentences stay natural
        val minSilenceBuckets = 4
        var s = 0
        while (s < bucketCount) {
            if (!activeBuckets[s]) {
                var e = s
                while (e < bucketCount && !activeBuckets[e]) e++
                if (e - s < minSilenceBuckets && s > 0 && e < bucketCount) {
                    for (k in s until e) activeBuckets[k] = true
                }
                s = e
            } else {
                s++
            }
        }

        val speechRanges = mutableListOf<TimeRangeMs>()
        val silenceRanges = mutableListOf<TimeRangeMs>()
        var idx = 0
        while (idx < bucketCount) {
            val isActive = activeBuckets[idx]
            var endIdx = idx
            while (endIdx < bucketCount && activeBuckets[endIdx] == isActive) endIdx++
            val startMs = (idx * bucketMs).coerceAtLeast(0L)
            val endMs = (endIdx * bucketMs).coerceAtMost(durationMs)
            if (endMs - startMs >= 350L) {
                if (isActive) {
                    // Pad edges slightly to avoid clipping first/last consonant
                    val paddedStart = (startMs - 120L).coerceAtLeast(0L)
                    val paddedEnd = (endMs + 160L).coerceAtMost(durationMs)
                    speechRanges.add(TimeRangeMs(paddedStart, paddedEnd))
                } else {
                    silenceRanges.add(TimeRangeMs(startMs, endMs))
                }
            }
            idx = endIdx
        }

        val mergedSpeech = mergeRanges(speechRanges).ifEmpty { listOf(TimeRangeMs(0L, durationMs)) }
        return AudioAnalysis(
            energyBuckets = normalized,
            speechRanges = mergedSpeech,
            silenceRanges = silenceRanges
        )
    }

    private fun mergeRanges(ranges: List<TimeRangeMs>): List<TimeRangeMs> {
        if (ranges.isEmpty()) return emptyList()
        val sorted = ranges.sortedBy { it.startMs }
        val result = mutableListOf(sorted.first())
        for (i in 1 until sorted.size) {
            val last = result.last()
            val cur = sorted[i]
            if (cur.startMs <= last.endMs + 150L) {
                result[result.lastIndex] = TimeRangeMs(last.startMs, maxOf(last.endMs, cur.endMs))
            } else {
                result.add(cur)
            }
        }
        return result
    }
}
