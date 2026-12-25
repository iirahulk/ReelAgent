package com.reelagent.app.editor

import android.content.Context
import com.reelagent.app.model.BuiltInMusic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates clean, copyright-free stereo WAV music beds completely offline on-device.
 * Cached inside app cacheDir/music so synthesis happens only once per track.
 */
class MusicSynthesizer(private val context: Context) {

    suspend fun getOrGenerateTrack(trackId: String): File? = withContext(Dispatchers.IO) {
        val track = BuiltInMusic.fromId(trackId)
        if (track == BuiltInMusic.NONE) return@withContext null

        val dir = File(context.cacheDir, "music").apply { mkdirs() }
        val file = File(dir, "${track.id}_v1.wav")
        if (file.exists() && file.length() > 1024L) {
            return@withContext file
        }

        val sampleRate = 44100
        val durationSec = 16
        val totalFrames = sampleRate * durationSec
        val pcm = ShortArray(totalFrames * 2)

        when (track) {
            BuiltInMusic.UPBEAT_PULSE -> synthUpbeat(pcm, sampleRate, totalFrames)
            BuiltInMusic.CHILL_LOFI -> synthChillLofi(pcm, sampleRate, totalFrames)
            BuiltInMusic.CINEMATIC_AMBIENT -> synthCinematic(pcm, sampleRate, totalFrames)
            BuiltInMusic.SOFT_ACOUSTIC -> synthSoftGroove(pcm, sampleRate, totalFrames)
            BuiltInMusic.NONE -> return@withContext null
        }

        writeWav(file, pcm, sampleRate, 2)
        file
    }

    private fun synthUpbeat(pcm: ShortArray, sr: Int, frames: Int) {
        val beatDur = 60.0 / 118.0
        val chords = arrayOf(
            doubleArrayOf(261.63, 329.63, 392.00), // C
            doubleArrayOf(220.00, 261.63, 329.63), // Am
            doubleArrayOf(174.61, 220.00, 261.63), // F
            doubleArrayOf(196.00, 246.94, 293.66)  // G
        )
        for (i in 0 until frames) {
            val t = i.toDouble() / sr
            val beatIdx = (t / beatDur).toInt()
            val beatPos = (t % beatDur) / beatDur
            val barIdx = (beatIdx / 4) % chords.size
            val chord = chords[barIdx]

            // Punchy soft kick on each beat
            val kickEnv = exp(-beatPos * 14.0)
            val kickFreq = 52.0 + 75.0 * exp(-beatPos * 28.0)
            val kick = sin(2.0 * PI * kickFreq * beatPos * beatDur) * kickEnv * 0.42

            // Light offbeat hat shimmer
            val hatPos = ((t + beatDur * 0.5) % beatDur) / beatDur
            val hatEnv = exp(-hatPos * 35.0)
            val pseudoNoise = sin(i * 12.9898) * sin(i * 78.233)
            val hat = pseudoNoise * hatEnv * 0.08

            // Warm pulsing chord pad
            val sidechain = 0.45 + 0.55 * (1.0 - exp(-beatPos * 7.0))
            var pad = 0.0
            for (f in chord) {
                pad += sin(2.0 * PI * f * t) * 0.09
            }
            // Bright bass note
            val bass = sin(2.0 * PI * (chord[0] * 0.5) * t) * 0.16 * sidechain

            val l = (kick + bass + pad * sidechain + hat * 0.9).coerceIn(-0.95, 0.95)
            val r = (kick + bass + pad * sidechain * 1.03 + hat * 1.1).coerceIn(-0.95, 0.95)
            pcm[i * 2] = (l * 24000).toInt().toShort()
            pcm[i * 2 + 1] = (r * 24000).toInt().toShort()
        }
    }

    private fun synthChillLofi(pcm: ShortArray, sr: Int, frames: Int) {
        val barDur = 2.666
        val chords = arrayOf(
            doubleArrayOf(220.00, 261.63, 329.63, 392.00), // Am7
            doubleArrayOf(174.61, 220.00, 261.63, 329.63), // Fmaj7
            doubleArrayOf(196.00, 246.94, 293.66, 349.23), // G7
            doubleArrayOf(164.81, 196.00, 246.94, 293.66)  // Em7
        )
        for (i in 0 until frames) {
            val t = i.toDouble() / sr
            val barIdx = (t / barDur).toInt() % chords.size
            val barPos = (t % barDur) / barDur
            val chord = chords[barIdx]
            val env = sin(PI * barPos).coerceIn(0.0, 1.0)
            var sL = 0.0
            var sR = 0.0
            chord.forEachIndexed { idx, freq ->
                val detune = 1.0 + (idx - 1.5) * 0.0018
                sL += sin(2.0 * PI * freq * t) * 0.11
                sR += sin(2.0 * PI * freq * detune * t) * 0.11
            }
            val sub = sin(2.0 * PI * chord[0] * 0.5 * t) * 0.14
            // Subtle warm vinyl pulse
            val beatPos = (t % 0.697) / 0.697
            val softKick = sin(2.0 * PI * (48.0 + 40.0 * exp(-beatPos * 20.0)) * beatPos * 0.697) *
                exp(-beatPos * 12.0) * 0.20

            val l = (sL * env + sub + softKick).coerceIn(-0.95, 0.95)
            val r = (sR * env + sub + softKick).coerceIn(-0.95, 0.95)
            pcm[i * 2] = (l * 22000).toInt().toShort()
            pcm[i * 2 + 1] = (r * 22000).toInt().toShort()
        }
    }

    private fun synthCinematic(pcm: ShortArray, sr: Int, frames: Int) {
        val notes = arrayOf(
            doubleArrayOf(130.81, 196.00, 261.63, 311.13), // Cm
            doubleArrayOf(103.83, 155.56, 207.65, 261.63), // Ab
            doubleArrayOf(116.54, 174.61, 233.08, 293.66), // Bb
            doubleArrayOf(98.00, 146.83, 196.00, 246.94)   // G
        )
        val barDur = 4.0
        for (i in 0 until frames) {
            val t = i.toDouble() / sr
            val barIdx = (t / barDur).toInt() % notes.size
            val barPos = (t % barDur) / barDur
            val chord = notes[barIdx]
            val swell = 0.35 + 0.65 * sin(PI * barPos)
            var left = 0.0
            var right = 0.0
            chord.forEachIndexed { idx, f ->
                left += sin(2.0 * PI * f * t + idx * 0.2) * 0.10
                right += sin(2.0 * PI * (f * 1.0025) * t + idx * 0.4) * 0.10
            }
            val shimmer = sin(2.0 * PI * chord[3] * 2.0 * t) * 0.03 * swell
            pcm[i * 2] = ((left * swell + shimmer).coerceIn(-0.95, 0.95) * 23000).toInt().toShort()
            pcm[i * 2 + 1] = ((right * swell + shimmer).coerceIn(-0.95, 0.95) * 23000).toInt().toShort()
        }
    }

    private fun synthSoftGroove(pcm: ShortArray, sr: Int, frames: Int) {
        val stepDur = 60.0 / 98.0 / 2.0 // Eighth note
        val scale = doubleArrayOf(261.63, 293.66, 329.63, 392.00, 440.00, 392.00, 329.63, 293.66)
        for (i in 0 until frames) {
            val t = i.toDouble() / sr
            val step = (t / stepDur).toInt()
            val pos = (t % stepDur) / stepDur
            val f = scale[step % scale.size]
            val pluckEnv = exp(-pos * 9.0)
            val pluck = (sin(2.0 * PI * f * t) + 0.35 * sin(4.0 * PI * f * t)) * pluckEnv * 0.18
            val bass = sin(2.0 * PI * (if ((step / 8) % 2 == 0) 130.81 else 146.83) * t) * 0.14
            val v = (pluck + bass).coerceIn(-0.95, 0.95)
            pcm[i * 2] = (v * 22000).toInt().toShort()
            pcm[i * 2 + 1] = ((v * 0.97 + pluck * 0.05).coerceIn(-0.95, 0.95) * 22000).toInt().toShort()
        }
    }

    private fun writeWav(file: File, pcm: ShortArray, sampleRate: Int, channels: Int) {
        val dataBytes = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataBytes)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(sampleRate * channels * 2)
            putShort((channels * 2).toShort())
            putShort(16) // bits per sample
            put("data".toByteArray())
            putInt(dataBytes)
        }
        val audioBytes = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        pcm.forEach { audioBytes.putShort(it) }

        FileOutputStream(file).use { out ->
            out.write(header.array())
            out.write(audioBytes.array())
        }
    }
}
