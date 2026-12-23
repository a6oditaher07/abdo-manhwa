package com.abdo.manhwa.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

/** دخول متحرك: العنصر يصعد (أو ينزلق من الجانب) ويظهر بعد مهلة قصيرة */
fun Modifier.riseIn(
    delayMs: Int = 0,
    enabled: Boolean = true,
    fromY: Dp = 36.dp,
    fromX: Dp = 0.dp
): Modifier = composed {
    val progress = remember { Animatable(if (enabled) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (progress.value < 1f) {
            delay(delayMs.toLong())
            progress.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
        }
    }
    graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * fromY.toPx()
        translationX = (1f - p) * fromX.toPx()
    }
}

/** الغلاف يتحرك ببطء (تكبير وانزلاق) كأنه مشهد سينمائي */
@Composable
fun KenBurnsCover(coverPath: String, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "kenBurns")
    val t = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "t"
    )
    Box(modifier = modifier.clipToBounds()) {
        AsyncImage(
            model = coverPath,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = 1.04f + 0.14f * t.value
                    scaleX = s
                    scaleY = s
                    translationY = -14.dp.toPx() * t.value
                }
        )
    }
}

/** خلفية صفحة المانهوا: نفس الغلاف متحركاً، مع تعتيم متدرج وجزيئات مضيئة صاعدة */
@Composable
fun CoverBackdrop(coverPath: String?, surface: Color, accent: Color, modifier: Modifier = Modifier) {
    Box(modifier = modifier.background(surface)) {
        if (coverPath != null) {
            KenBurnsCover(coverPath, Modifier.fillMaxSize())
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to surface.copy(alpha = 0.55f),
                        0.45f to surface.copy(alpha = 0.72f),
                        0.85f to surface
                    )
                )
        )
        FloatingParticles(accent, Modifier.fillMaxSize())
    }
}

@Composable
private fun FloatingParticles(color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "particles")
    val t = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(11000, easing = LinearEasing)),
        label = "p"
    )
    Canvas(modifier = modifier.clipToBounds()) {
        for (i in 0 until 16) {
            val phase = (t.value + i * 0.137f) % 1f
            val x = size.width * ((i * 0.618f) % 1f)
            val y = size.height * (0.75f - 0.7f * phase)
            val fade = 1f - kotlin.math.abs(phase - 0.5f) * 2f
            val radius = (1.5f + (i % 3)).dp.toPx()
            val dot = if (i % 2 == 0) color else Color.White
            drawCircle(dot.copy(alpha = 0.6f * fade), radius, Offset(x, y))
        }
    }
}

/** شريط تقدم بخطوط مائلة متحركة (تتوقف الحركة عندما لا يكون التحميل جارياً) */
@Composable
fun StripedProgress(progress: Float, color: Color, moving: Boolean, modifier: Modifier = Modifier) {
    val shown by animateFloatAsState(progress.coerceIn(0f, 1f), tween(450), label = "progress")
    val transition = rememberInfiniteTransition(label = "stripes")
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800, easing = LinearEasing)),
        label = "phase"
    )
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(9.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(Color.White.copy(alpha = 0.12f))
    ) {
        val width = size.width * shown
        if (width <= 0f) return@Canvas
        // في الواجهة العربية يمتلئ الشريط من اليمين
        val start = if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl) size.width - width else 0f
        clipRect(left = start, right = start + width) {
            drawRect(color)
            val step = 16.dp.toPx()
            var x = -step * 2 + (if (moving) phase.value * step else 0f)
            while (x < size.width + step) {
                drawLine(
                    Color.White.copy(alpha = 0.28f),
                    start = Offset(x, size.height),
                    end = Offset(x + size.height, 0f),
                    strokeWidth = 5.dp.toPx()
                )
                x += step
            }
        }
    }
}
