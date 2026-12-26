package com.abdo.manhwa.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.abdo.manhwa.ui.theme.Appearance
import kotlin.math.*

@Composable
fun AnimatedBackdrop(modifier: Modifier = Modifier) {
    var time by remember { mutableFloatStateOf(0f) }
    val motion = Appearance.motion
    LaunchedEffect(motion) {
        var last = withFrameNanos { it }
        while (motion > 0) withFrameNanos { now ->
            time += (now - last) / 1e9f * (if (motion == 1) 0.4f else 1f)
            last = now
        }
    }
    val c = Appearance.colors
    Canvas(modifier) {
        drawRect(c.bg)
        val t = time
        val w = size.width
        val h = size.height
        fun r(i: Int, k: Float) = (i * k) % 1f
        when (Appearance.background) {
            0 -> { // نقاط الطباعة وخطوط السرعة
                val step = 22.dp.toPx()
                var y = 0f
                while (y < h * 0.4f) {
                    var x = (y / step % 2) * step / 2
                    while (x < w) {
                        drawCircle(c.second.copy(alpha = 0.12f), (1f - y / (h * 0.4f)) * 3.dp.toPx(), Offset(x, y))
                        x += step
                    }
                    y += step
                }
                for (i in 0 until 14) {
                    val x = w * 1.6f - ((t * (0.25f + r(i, 0.37f)) + r(i, 0.618f)) % 1f) * w * 2.2f
                    val ly = h * r(i + 1, 0.427f)
                    drawLine(c.accent.copy(alpha = 0.22f), Offset(x, ly), Offset(x + w * 0.3f, ly - w * 0.08f), 2.dp.toPx())
                }
            }
            1 -> for (i in 0 until 26) { // بتلات
                val p = (t * (0.04f + r(i, 0.31f) * 0.05f) + r(i, 0.618f)) % 1f
                val x = w * r(i + 1, 0.377f) + sin(t + i) * 30.dp.toPx()
                val at = Offset(x, p * (h + 80f) - 40f)
                val s = (7 + i % 4 * 2).dp.toPx()
                rotate(t * 40f + i * 47f, at) {
                    drawOval(Color(0xFFF4A9BC).copy(alpha = 0.45f), at, Size(s, s * 0.6f))
                }
            }
            2 -> { // نجوم وشهب
                for (i in 0 until 90) {
                    val a = 0.2f + 0.5f * abs(sin(t * 0.8f + i))
                    drawCircle(Color.White.copy(alpha = a), (1 + i % 3) * 0.6.dp.toPx(), Offset(w * r(i, 0.618f), h * r(i, 0.7549f)))
                }
                val p = (t % 6f) / 1.2f
                if (p < 1f) {
                    val head = Offset(w * (1f - p), h * (0.08f + 0.3f * p))
                    drawLine(Color.White.copy(alpha = 1f - p), head, head + Offset(w * 0.18f, -h * 0.054f), 2.dp.toPx())
                }
            }
            5 -> { // ليل زجاجي كما في صور التصميم: توهجان هادئان ونجوم صغيرة
                listOf(Triple(Color(0xFF13314A), Offset(w * 0.55f, h * 0.27f), w * 0.8f), Triple(Color(0xFF262A5C), Offset(w * 0.92f, h * 0.06f), w * 0.85f))
                    .forEach { (col, at, rad) -> drawCircle(Brush.radialGradient(listOf(col, Color.Transparent), at, rad), rad, at) }
                for (i in 1..34) {
                    val a = 0.15f + 0.3f * abs(sin(t * 0.6f + i))
                    drawCircle(Color.White.copy(alpha = a), (1 + i % 2) * 0.6.dp.toPx(), Offset(w * r(i, 0.618f), h * r(i, 0.7549f)))
                }
            }
            3 -> listOf(c.accent, c.second, Color(0xFF4E8C86)).forEachIndexed { i, col -> // شفق
                val o = Offset(w * (0.5f + 0.45f * sin(t * 0.17f + i * 2.1f)), h * (0.35f + 0.3f * cos(t * 0.13f + i * 1.7f)))
                drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.28f), Color.Transparent), o, w * 0.9f), w * 0.9f, o)
            }
        }
    }
}
