package com.reelagent.app.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import com.reelagent.app.model.CaptionCue

/**
 * Renders crisp Reels/Shorts-style captions and opening hooks directly onto the 9:16 frame.
 * Caches the rendered Bitmap per active cue so there is virtually zero GC overhead during export.
 */
@UnstableApi
class DynamicCaptionOverlay(
    private val width: Int,
    private val height: Int,
    private val cues: List<CaptionCue>,
    private val hookText: String?,
    private val clipOffsetMs: Long = 0L
) : BitmapOverlay() {

    private var lastCueKey: String = "__INIT__"
    private var cachedBitmap: Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        val globalMs = clipOffsetMs + (presentationTimeUs / 1000L)
        val activeCue = cues.firstOrNull { globalMs in it.startMs..it.endMs }
        val activeHook = if (activeCue == null && !hookText.isNullOrBlank() && globalMs in 100L..2500L) {
            hookText
        } else {
            null
        }

        val key = when {
            activeCue != null -> "C:${activeCue.text}:${activeCue.isHook}"
            activeHook != null -> "H:$activeHook"
            else -> "EMPTY"
        }

        if (key != lastCueKey) {
            lastCueKey = key
            cachedBitmap.eraseColor(Color.TRANSPARENT)
            when {
                activeCue != null -> drawCaption(cachedBitmap, activeCue.text, activeCue.isHook)
                activeHook != null -> drawCaption(cachedBitmap, activeHook, true)
            }
        }
        return cachedBitmap
    }

    private fun drawCaption(bitmap: Bitmap, text: String, isHook: Boolean) {
        val canvas = Canvas(bitmap)
        val scale = width / 1080f
        val maxTextWidth = (width * 0.80f).toInt()

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (if (isHook) 62f else 52f) * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(8f * scale, 0f, 3f * scale, Color.argb(170, 0, 0, 0))
        }

        val displayText = if (isHook) text.uppercase() else text
        val layout = StaticLayout.Builder
            .obtain(displayText, 0, displayText.length, textPaint, maxTextWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(6f * scale, 1.08f)
            .build()

        var actualMaxLineWidth = 0f
        for (i in 0 until layout.lineCount) {
            actualMaxLineWidth = maxOf(actualMaxLineWidth, layout.getLineWidth(i))
        }

        val padH = 34f * scale
        val padV = 22f * scale
        val boxW = actualMaxLineWidth + padH * 2f
        val boxH = layout.height + padV * 2f
        val left = (width - boxW) / 2f
        // Place hook in upper-middle third; regular captions in lower Reels/Shorts safe zone
        val top = if (isHook) height * 0.16f else height * 0.72f - boxH / 2f
        val rect = RectF(left, top, left + boxW, top + boxH)
        val corner = 26f * scale

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            if (isHook) {
                shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    Color.argb(232, 124, 92, 255),
                    Color.argb(232, 34, 211, 238),
                    Shader.TileMode.CLAMP
                )
            } else {
                color = Color.argb(205, 11, 13, 22)
            }
        }
        canvas.drawRoundRect(rect, corner, corner, bgPaint)

        if (!isHook) {
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f * scale
                color = Color.argb(115, 255, 255, 255)
            }
            canvas.drawRoundRect(rect, corner, corner, borderPaint)
        }

        canvas.save()
        canvas.translate((width - maxTextWidth) / 2f, top + padV)
        layout.draw(canvas)
        canvas.restore()
    }
}
