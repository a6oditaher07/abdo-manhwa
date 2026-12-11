package com.abdo.manhwa.ui.theme

import android.graphics.BitmapFactory
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** ألوان شاشة مشتقة من غلاف المانهوا. القيم الافتراضية = ألوان التطبيق الحالية. */
@Immutable
data class CoverColors(
    val accent: Color,
    val onAccent: Color,
    val surface: Color,
    val container: Color,
    val glow: Color
) {
    companion object {
        val Default = CoverColors(
            accent = AccentPrimary,
            onAccent = Color(0xFF111111),
            surface = BackgroundDark,
            container = Color(0xFF1A1730),
            glow = AccentPrimary
        )
    }
}

private fun fromSeed(rgb: Int): CoverColors {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(rgb, hsl)
    val h = hsl[0]
    val accentInt = ColorUtils.HSLToColor(floatArrayOf(h, hsl[1].coerceIn(0.55f, 0.9f), hsl[2].coerceIn(0.55f, 0.68f)))
    val surfaceInt = ColorUtils.HSLToColor(floatArrayOf(h, 0.35f, 0.06f))
    val containerInt = ColorUtils.HSLToColor(floatArrayOf(h, 0.32f, 0.13f))
    val onAccent = if (ColorUtils.calculateLuminance(accentInt) > 0.35) Color(0xFF111111) else Color.White
    return CoverColors(Color(accentInt), onAccent, Color(surfaceInt), Color(containerInt), Color(accentInt))
}

/** يقرأ صورة الغلاف من القرص (مصغّرة) ويستخرج لونها المميز. آمن: أي خطأ يعيد الألوان الافتراضية. */
suspend fun extractCoverColors(coverPath: String?): CoverColors = withContext(Dispatchers.Default) {
    if (coverPath.isNullOrBlank()) return@withContext CoverColors.Default
    runCatching {
        if (!File(coverPath).exists()) return@runCatching CoverColors.Default
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(coverPath, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 200) sample *= 2
        val bmp = BitmapFactory.decodeFile(coverPath, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return@runCatching CoverColors.Default
        val palette = Palette.from(bmp).maximumColorCount(16).generate()
        bmp.recycle()
        val swatch = palette.vibrantSwatch ?: palette.lightVibrantSwatch
            ?: palette.mutedSwatch ?: palette.dominantSwatch
            ?: return@runCatching CoverColors.Default
        fromSeed(swatch.rgb)
    }.getOrDefault(CoverColors.Default)
}

/** استعمله في أي شاشة: val colors = rememberCoverColors(manga.coverPath) — ينتقل اللون بسلاسة عند تغيّر الغلاف. */
@Composable
fun rememberCoverColors(coverPath: String?): CoverColors {
    var target by remember { mutableStateOf(CoverColors.Default) }
    LaunchedEffect(coverPath) { target = extractCoverColors(coverPath) }
    val spec = tween<Color>(durationMillis = 600)
    val accent by animateColorAsState(target.accent, spec, label = "accent")
    val onAccent by animateColorAsState(target.onAccent, spec, label = "onAccent")
    val surface by animateColorAsState(target.surface, spec, label = "surface")
    val container by animateColorAsState(target.container, spec, label = "container")
    val glow by animateColorAsState(target.glow, spec, label = "glow")
    return CoverColors(accent, onAccent, surface, container, glow)
}
