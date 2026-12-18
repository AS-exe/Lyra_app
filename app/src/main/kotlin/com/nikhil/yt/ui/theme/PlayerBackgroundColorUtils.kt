/*
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */



package com.nikhil.yt.ui.theme

import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb

object PlayerBackgroundColorUtils {

    private const val DARK_MIN_BRIGHTNESS = 0.15f
    private const val DARK_MAX_BRIGHTNESS = 0.58f
    private const val DARK_MIN_SATURATION = 0.32f

    private const val LIGHT_MIN_BRIGHTNESS = 0.85f
    private const val LIGHT_MAX_BRIGHTNESS = 0.96f
    private const val LIGHT_MIN_SATURATION = 0.15f

    fun ensureComfortableColor(
        color: Color,
        isDark: Boolean = true
    ): Color {
        val minBrightness = if (isDark) DARK_MIN_BRIGHTNESS else LIGHT_MIN_BRIGHTNESS
        val maxBrightness = if (isDark) DARK_MAX_BRIGHTNESS else LIGHT_MAX_BRIGHTNESS
        val minSaturation = if (isDark) DARK_MIN_SATURATION else LIGHT_MIN_SATURATION

        val hsv = color.toHsv()
        hsv[1] = hsv[1].coerceAtLeast(minSaturation)
        hsv[2] = hsv[2].coerceIn(minBrightness, maxBrightness)
        return hsv.toColor()
    }

    fun darkenColor(color: Color, factor: Float): Color {
        val hsv = color.toHsv()
        hsv[2] = (hsv[2] * factor).coerceAtLeast(0f)
        return hsv.toColor()
    }

    fun lightenColor(color: Color, factor: Float): Color {
        val hsv = color.toHsv()
        hsv[2] = (hsv[2] * factor).coerceAtMost(1f)
        return hsv.toColor()
    }

    fun buildColoringStops(baseColor: Color, isDark: Boolean = true): Array<Pair<Float, Color>> {
        val comfortable = ensureComfortableColor(baseColor, isDark)
        if (isDark) {
            val mid = darkenColor(comfortable, 0.82f)
            val deep = darkenColor(comfortable, 0.6f)
            return arrayOf(
                0f to comfortable.copy(alpha = 0.97f),
                0.4f to mid.copy(alpha = 0.94f),
                0.75f to deep.copy(alpha = 0.92f),
                1f to Color.Black.copy(alpha = 0.88f)
            )
        } else {
            val lighter = lightenColor(comfortable, 1.08f)
            return arrayOf(
                0f to comfortable.copy(alpha = 0.95f),
                0.5f to lighter.copy(alpha = 0.90f),
                1f to Color.White.copy(alpha = 0.92f)
            )
        }
    }

    fun buildBlurOverlayStops(colors: List<Color>, isDark: Boolean = true): Array<Pair<Float, Color>> {
        if (colors.isEmpty()) {
            return defaultBlurOverlayStops(isDark)
        }
        val comfortable = colors.map { ensureComfortableColor(it, isDark) }
        val first = comfortable[0]
        val second = comfortable.getOrNull(1) ?: first
        val third = comfortable.getOrNull(2) ?: second
        val overlayAlpha = if (isDark) 0.45f else 0.70f
        return arrayOf(
            0f to first.copy(alpha = overlayAlpha),
            0.4f to lerp(first, second, 0.5f).copy(alpha = overlayAlpha - 0.07f),
            0.75f to lerp(second, third, 0.55f).copy(alpha = overlayAlpha - 0.10f),
            1f to third.copy(alpha = overlayAlpha + 0.05f)
        )
    }

    fun buildBlurGradientStops(colors: List<Color>, isDark: Boolean = true): Array<Pair<Float, Color>> {
        if (colors.isEmpty()) {
            return arrayOf(
                0f to Color.Transparent,
                1f to Color.Transparent
            )
        }
        val comfortable = colors.map { ensureComfortableColor(it, isDark) }
        val first = comfortable[0]
        val second = comfortable.getOrNull(1) ?: first
        val third = comfortable.getOrNull(2) ?: second
        val alphaBase = if (isDark) 0.55f else 0.80f
        return arrayOf(
            0f to first.copy(alpha = alphaBase),
            0.2f to lerp(first, second, 0.3f).copy(alpha = alphaBase - 0.07f),
            0.5f to second.copy(alpha = alphaBase - 0.13f),
            0.8f to lerp(second, third, 0.6f).copy(alpha = alphaBase - 0.17f),
            1f to third.copy(alpha = alphaBase - 0.20f)
        )
    }

    private fun defaultBlurOverlayStops(isDark: Boolean): Array<Pair<Float, Color>> = if (isDark) {
        arrayOf(
            0f to Color.Black.copy(alpha = 0.35f),
            1f to Color.Black.copy(alpha = 0.45f)
        )
    } else {
        arrayOf(
            0f to Color.White.copy(alpha = 0.65f),
            1f to Color.White.copy(alpha = 0.80f)
        )
    }

    private fun Color.toHsv(): FloatArray {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(this.toArgb(), hsv)
        return hsv
    }

    private fun FloatArray.toColor(): Color = Color(AndroidColor.HSVToColor(this))
}
