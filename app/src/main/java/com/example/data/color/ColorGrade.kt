package com.example.data.color

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import android.media.ExifInterface
import kotlin.math.max

data class ColorGradeState(
    val presetId: String = "original",
    val brightness: Float = 0f,    // -100..100
    val contrast: Float = 1f,      // 0.5..1.8
    val saturation: Float = 1f,    // 0..2.0
    val warmth: Float = 0f,        // -100..100
    val tint: Float = 0f,          // -100..100
    val vignette: Float = 0f       // 0..1.0
)

data class ColorPreset(
    val id: String,
    val label: String,
    val accentColor: Color,
    val state: ColorGradeState
)

object ColorPresets {
    val all: List<ColorPreset> = listOf(
        ColorPreset(
            id = "original",
            label = "স্বাভাবিক",
            accentColor = Color(0xFF9DA7B8),
            state = ColorGradeState(presetId = "original")
        ),
        ColorPreset(
            id = "golden",
            label = "সোনালি",
            accentColor = Color(0xFFF6B93B),
            state = ColorGradeState(
                presetId = "golden",
                brightness = 10f,
                contrast = 1.12f,
                saturation = 1.24f,
                warmth = 36f,
                tint = -4f,
                vignette = 0.22f
            )
        ),
        ColorPreset(
            id = "cinema",
            label = "সিনেমা",
            accentColor = Color(0xFFFF6B35),
            state = ColorGradeState(
                presetId = "cinema",
                brightness = -6f,
                contrast = 1.28f,
                saturation = 0.92f,
                warmth = 18f,
                tint = 10f,
                vignette = 0.42f
            )
        ),
        ColorPreset(
            id = "teal_orange",
            label = "টিল-অরেঞ্জ",
            accentColor = Color(0xFF00C2A8),
            state = ColorGradeState(
                presetId = "teal_orange",
                brightness = 4f,
                contrast = 1.22f,
                saturation = 1.30f,
                warmth = -12f,
                tint = -18f,
                vignette = 0.28f
            )
        ),
        ColorPreset(
            id = "vintage",
            label = "ভিন্টেজ",
            accentColor = Color(0xFFC89D7C),
            state = ColorGradeState(
                presetId = "vintage",
                brightness = 6f,
                contrast = 0.94f,
                saturation = 0.68f,
                warmth = 42f,
                tint = 12f,
                vignette = 0.38f
            )
        ),
        ColorPreset(
            id = "bw",
            label = "সাদাকালো",
            accentColor = Color(0xFFDCE1EA),
            state = ColorGradeState(
                presetId = "bw",
                brightness = 4f,
                contrast = 1.32f,
                saturation = 0f,
                warmth = 0f,
                tint = 0f,
                vignette = 0.30f
            )
        ),
        ColorPreset(
            id = "vivid",
            label = "উজ্জ্বল",
            accentColor = Color(0xFFFF4F8B),
            state = ColorGradeState(
                presetId = "vivid",
                brightness = 14f,
                contrast = 1.18f,
                saturation = 1.48f,
                warmth = 10f,
                tint = -6f,
                vignette = 0.12f
            )
        ),
        ColorPreset(
            id = "moody",
            label = "মুডি ডার্ক",
            accentColor = Color(0xFF6B7CFF),
            state = ColorGradeState(
                presetId = "moody",
                brightness = -18f,
                contrast = 1.35f,
                saturation = 0.78f,
                warmth = -22f,
                tint = 8f,
                vignette = 0.55f
            )
        )
    )
}

object ColorMatrixEngine {

    fun buildAndroidColorMatrix(state: ColorGradeState): ColorMatrix {
        val result = ColorMatrix()

        // 1. Saturation
        val satMatrix = ColorMatrix()
        satMatrix.setSaturation(state.saturation.coerceIn(0f, 2f))
        result.postConcat(satMatrix)

        // 2. Contrast + Brightness
        val c = state.contrast.coerceIn(0.4f, 2f)
        val b = (state.brightness * 1.6f).coerceIn(-160f, 160f)
        val translate = (-0.5f * c + 0.5f) * 255f + b
        val cbMatrix = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, translate,
                0f, c, 0f, 0f, translate,
                0f, 0f, c, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        result.postConcat(cbMatrix)

        // 3. Warmth (red/blue balance) & Tint (green/magenta balance)
        val w = (state.warmth / 100f) * 28f
        val t = (state.tint / 100f) * 22f
        val wtMatrix = ColorMatrix(
            floatArrayOf(
                1f, 0f, 0f, 0f, w + t * 0.35f,
                0f, 1f, 0f, 0f, -t * 0.65f,
                0f, 0f, 1f, 0f, -w + t * 0.25f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        result.postConcat(wtMatrix)

        return result
    }

    fun buildComposeColorFilter(state: ColorGradeState): ColorFilter {
        val androidMatrix = buildAndroidColorMatrix(state)
        return ColorFilter.colorMatrix(
            androidx.compose.ui.graphics.ColorMatrix(androidMatrix.array)
        )
    }

    /**
     * Approximate translucent tint overlay color for live video preview filtering.
     */
    fun buildVideoOverlayColor(state: ColorGradeState): Color {
        if (state.saturation < 0.08f) {
            return Color(0x52151518)
        }
        val warmFactor = (state.warmth / 100f).coerceIn(-1f, 1f)
        val tintFactor = (state.tint / 100f).coerceIn(-1f, 1f)
        val brightFactor = (state.brightness / 100f).coerceIn(-1f, 1f)

        val r = (0.5f + warmFactor * 0.45f + tintFactor * 0.15f + brightFactor * 0.2f).coerceIn(0f, 1f)
        val g = (0.5f - tintFactor * 0.35f + brightFactor * 0.2f).coerceIn(0f, 1f)
        val b = (0.5f - warmFactor * 0.45f + brightFactor * 0.2f).coerceIn(0f, 1f)

        val strength = (
            kotlin.math.abs(warmFactor) * 0.22f +
                kotlin.math.abs(tintFactor) * 0.15f +
                kotlin.math.abs(brightFactor) * 0.22f +
                ((state.contrast - 1f).coerceAtLeast(0f)) * 0.12f
            ).coerceIn(0f, 0.38f)

        return Color(r, g, b, strength)
    }

    fun applyToBitmap(source: Bitmap, state: ColorGradeState): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(buildAndroidColorMatrix(state))
        }
        canvas.drawBitmap(source, 0f, 0f, paint)

        if (state.vignette > 0.01f) {
            val w = out.width.toFloat()
            val h = out.height.toFloat()
            val radius = max(w, h) * 0.72f
            val alpha = (state.vignette.coerceIn(0f, 1f) * 200).toInt()
            val vigColor = android.graphics.Color.argb(alpha, 8, 10, 14)
            val gradient = RadialGradient(
                w / 2f,
                h / 2f,
                radius,
                intArrayOf(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT,
                    vigColor
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = gradient }
            canvas.drawRect(0f, 0f, w, h, vigPaint)
        }
        return out
    }

    fun decodeSampledBitmap(context: Context, uri: Uri, maxDim: Int = 1920): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val raw = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return null

            val rotation = try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    when (ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f
            } catch (_: Exception) {
                0f
            }
            if (rotation == 0f) return raw
            val mat = Matrix().apply { postRotate(rotation) }
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, mat, true).also {
                if (it !== raw) raw.recycle()
            }
        }.getOrNull()
    }
}
