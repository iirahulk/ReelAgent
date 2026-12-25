package com.reelagent.app.editor

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.reelagent.app.model.EditPlan
import com.reelagent.app.model.FramingMode
import com.reelagent.app.model.TransitionType
import com.reelagent.app.model.ZoomType
import java.io.IOException
import kotlin.math.exp

/**
 * Single-pass hardware GLSL shader delivering:
 * - 9:16 Smart Crop (with saliency X bias) OR 9:16 Blurred Background Fill
 * - Dynamic zoom (Slow In, Slow Out, Punch In)
 * - Segment transitions (Dip Fade, Flash Cut, Zoom Pulse)
 * - Color grading (brightness, contrast, saturation, warmth, vignette)
 */
@UnstableApi
class ReelVisualEffect(
    private val outputWidth: Int,
    private val outputHeight: Int,
    private val plan: EditPlan,
    private val segmentDurationMs: Long,
    private val zoomType: ZoomType,
    private val transitionIn: TransitionType,
    private val enableDynamicEffects: Boolean,
    private val enableColorGrade: Boolean
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return ReelVisualShaderProgram(
            useHdr = useHdr,
            outputWidth = outputWidth,
            outputHeight = outputHeight,
            framingMode = plan.framingMode,
            cropOffsetX = plan.cropOffsetX,
            segmentDurationMs = segmentDurationMs.coerceAtLeast(500L),
            zoomType = if (enableDynamicEffects) zoomType else ZoomType.NONE,
            transitionIn = if (enableDynamicEffects) transitionIn else TransitionType.NONE,
            brightness = if (enableColorGrade) plan.brightnessOffset else 0f,
            contrast = if (enableColorGrade) plan.contrastMultiplier else 1f,
            saturation = if (enableColorGrade) plan.saturationMultiplier else 1f,
            warmth = if (enableColorGrade) plan.warmth else 0f,
            vignette = if (enableColorGrade) plan.vignette else 0f
        )
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = false
}

@UnstableApi
private class ReelVisualShaderProgram(
    useHdr: Boolean,
    private val outputWidth: Int,
    private val outputHeight: Int,
    private val framingMode: FramingMode,
    private val cropOffsetX: Float,
    private val segmentDurationMs: Long,
    private val zoomType: ZoomType,
    private val transitionIn: TransitionType,
    private val brightness: Float,
    private val contrast: Float,
    private val saturation: Float,
    private val warmth: Float,
    private val vignette: Float
) : BaseGlShaderProgram(useHdr, /* inputTexturePoolCapacity= */ 1) {

    private val glProgram: GlProgram
    private var inputAspect = 16f / 9f
    private val outputAspect = outputWidth.toFloat() / outputHeight.toFloat()
    private var firstFrameTimeUs: Long = Long.MIN_VALUE

    init {
        glProgram = try {
            GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        } catch (e: IOException) {
            throw VideoFrameProcessingException(e)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
        val quad = GlUtil.getNormalizedCoordinateBounds()
        glProgram.setBufferAttribute("aFramePosition", quad, GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE)
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        inputAspect = if (inputHeight > 0) inputWidth.toFloat() / inputHeight.toFloat() else 16f / 9f
        return Size(outputWidth, outputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        if (firstFrameTimeUs == Long.MIN_VALUE) {
            firstFrameTimeUs = presentationTimeUs
        }
        val localMs = ((presentationTimeUs - firstFrameTimeUs) / 1000L).coerceAtLeast(0L)
        val progress = (localMs.toFloat() / segmentDurationMs.toFloat()).coerceIn(0f, 1f)

        // Dynamic zoom calculation
        var zoom = when (zoomType) {
            ZoomType.NONE -> 1.0f
            ZoomType.SLOW_ZOOM_IN -> 1.0f + 0.09f * smoothStep(progress)
            ZoomType.SLOW_ZOOM_OUT -> 1.09f - 0.09f * smoothStep(progress)
            ZoomType.PUNCH_IN -> {
                val punch = if (localMs < 240L) {
                    1.14f - 0.05f * (localMs / 240f)
                } else {
                    1.09f + 0.02f * progress
                }
                punch
            }
        }

        // Transition calculations over first 380ms of segment
        var fadeToBlack = 0f
        var flashWhite = 0f
        if (localMs < 380L) {
            val t = localMs / 380f
            when (transitionIn) {
                TransitionType.NONE -> Unit
                TransitionType.FADE_DARK -> fadeToBlack = (1f - t) * (1f - t) * 0.85f
                TransitionType.FLASH_CUT -> flashWhite = exp(-t * 6.5f) * 0.55f
                TransitionType.ZOOM_PULSE -> zoom += exp(-t * 5.0f) * 0.14f
            }
        }

        // Subtle fade out near the very end of long videos isn't forced per clip to keep cuts crisp
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            glProgram.setFloatUniform("uInputAspect", inputAspect)
            glProgram.setFloatUniform("uOutputAspect", outputAspect)
            glProgram.setIntUniform("uBlurMode", if (framingMode == FramingMode.BLURRED_BG_9_16) 1 else 0)
            glProgram.setFloatUniform("uCropOffsetX", cropOffsetX.coerceIn(-0.45f, 0.45f))
            glProgram.setFloatUniform("uZoom", zoom.coerceIn(1.0f, 1.35f))
            glProgram.setFloatUniform("uBrightness", brightness)
            glProgram.setFloatUniform("uContrast", contrast)
            glProgram.setFloatUniform("uSaturation", saturation)
            glProgram.setFloatUniform("uWarmth", warmth)
            glProgram.setFloatUniform("uVignette", vignette)
            glProgram.setFloatUniform("uFadeBlack", fadeToBlack)
            glProgram.setFloatUniform("uFlashWhite", flashWhite)
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram.delete()
        } catch (_: GlUtil.GlException) {
        }
    }

    private fun smoothStep(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec4 aFramePosition;
            varying vec2 vUv;
            void main() {
                gl_Position = aFramePosition;
                vUv = aFramePosition.xy * 0.5 + 0.5;
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform float uInputAspect;
            uniform float uOutputAspect;
            uniform int uBlurMode;
            uniform float uCropOffsetX;
            uniform float uZoom;
            uniform float uBrightness;
            uniform float uContrast;
            uniform float uSaturation;
            uniform float uWarmth;
            uniform float uVignette;
            uniform float uFadeBlack;
            uniform float uFlashWhite;
            varying vec2 vUv;

            vec2 mapCover(vec2 uv, float zoom, float offsetX) {
                vec2 p = (uv - 0.5) / zoom;
                if (uInputAspect > uOutputAspect) {
                    float scale = uOutputAspect / uInputAspect;
                    p.x = p.x * scale + offsetX * (1.0 - scale) * 0.5;
                } else {
                    float scale = uInputAspect / uOutputAspect;
                    p.y = p.y * scale;
                }
                return p + 0.5;
            }

            vec2 mapContain(vec2 uv, float zoom) {
                vec2 p = (uv - 0.5) / zoom;
                if (uInputAspect > uOutputAspect) {
                    p.y = p.y * (uInputAspect / uOutputAspect);
                } else {
                    p.x = p.x * (uOutputAspect / uInputAspect);
                }
                return p + 0.5;
            }

            vec3 sampleBlurred(vec2 uv) {
                vec2 r = vec2(0.022, 0.014);
                vec3 sum = texture2D(uTexSampler, clamp(uv, 0.002, 0.998)).rgb * 0.22;
                sum += texture2D(uTexSampler, clamp(uv + vec2(r.x, 0.0), 0.002, 0.998)).rgb * 0.12;
                sum += texture2D(uTexSampler, clamp(uv - vec2(r.x, 0.0), 0.002, 0.998)).rgb * 0.12;
                sum += texture2D(uTexSampler, clamp(uv + vec2(0.0, r.y), 0.002, 0.998)).rgb * 0.12;
                sum += texture2D(uTexSampler, clamp(uv - vec2(0.0, r.y), 0.002, 0.998)).rgb * 0.12;
                sum += texture2D(uTexSampler, clamp(uv + vec2(r.x, r.y) * 1.4, 0.002, 0.998)).rgb * 0.075;
                sum += texture2D(uTexSampler, clamp(uv + vec2(-r.x, r.y) * 1.4, 0.002, 0.998)).rgb * 0.075;
                sum += texture2D(uTexSampler, clamp(uv + vec2(r.x, -r.y) * 1.4, 0.002, 0.998)).rgb * 0.075;
                sum += texture2D(uTexSampler, clamp(uv + vec2(-r.x, -r.y) * 1.4, 0.002, 0.998)).rgb * 0.075;
                return sum * 0.62;
            }

            vec3 applyColorGrade(vec3 c) {
                c += uBrightness;
                c = (c - 0.5) * uContrast + 0.5;
                float luma = dot(c, vec3(0.299, 0.587, 0.114));
                c = mix(vec3(luma), c, uSaturation);
                c.r += uWarmth * 0.12;
                c.b -= uWarmth * 0.10;
                if (uVignette > 0.001) {
                    vec2 d = vUv - 0.5;
                    float v = 1.0 - dot(d, d) * uVignette * 2.1;
                    c *= clamp(v, 0.55, 1.0);
                }
                c = mix(c, vec3(0.0), uFadeBlack);
                c = mix(c, vec3(1.0), uFlashWhite);
                return clamp(c, 0.0, 1.0);
            }

            void main() {
                vec3 color;
                if (uBlurMode == 1 && uInputAspect > uOutputAspect * 1.05) {
                    vec2 fgUv = mapContain(vUv, uZoom);
                    if (fgUv.x >= 0.0 && fgUv.x <= 1.0 && fgUv.y >= 0.0 && fgUv.y <= 1.0) {
                        color = texture2D(uTexSampler, fgUv).rgb;
                    } else {
                        vec2 bgUv = mapCover(vUv, 1.12, 0.0);
                        color = sampleBlurred(bgUv);
                    }
                } else {
                    vec2 cropUv = mapCover(vUv, uZoom, uCropOffsetX);
                    color = texture2D(uTexSampler, clamp(cropUv, 0.0, 1.0)).rgb;
                }
                gl_FragColor = vec4(applyColorGrade(color), 1.0);
            }
        """
    }
}
