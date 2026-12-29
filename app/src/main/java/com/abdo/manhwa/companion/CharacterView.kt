package com.abdo.manhwa.companion

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.abdo.manhwa.companion.core.Animator
import com.abdo.manhwa.companion.core.CharacterConfig
import com.abdo.manhwa.companion.core.Gesture
import com.abdo.manhwa.companion.core.Pose
import com.abdo.manhwa.companion.core.Rig
import com.abdo.manhwa.companion.core.Shape

/** يعرض الشخصية متحركة. fullBody=false يقرّبها إلى النصف العلوي للدردشة. */
@Composable
fun CharacterView(
    config: CharacterConfig,
    animator: Animator,
    fullBody: Boolean,
    modifier: Modifier = Modifier
) {
    var pose by remember { mutableStateOf(Pose()) }
    LaunchedEffect(animator) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.1f)
                last = now
                pose = animator.step(dt)
            }
        }
    }
    val viewHeight = if (fullBody) Rig.HEIGHT else 430f

    Canvas(
        modifier
            .clipToBounds()
            .semantics { contentDescription = "المساعدة ${config.name}" }
            .pointerInput(animator, fullBody) {
                awaitEachGesture {
                    fun follow(p: Offset) {
                        val scale = minOf(size.width / Rig.WIDTH, size.height / viewHeight)
                        val headX = size.width / 2f
                        val headY = 140f * scale
                        animator.look((p.x - headX) / (size.width / 2f), (p.y - headY) / (size.height / 2f))
                    }
                    val down = awaitFirstDown()
                    follow(down.position)
                    var moved = false
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                        follow(change.position)
                        if (!change.pressed) break
                    }
                    if (!moved) animator.play(Gesture.WAVE)
                    animator.look(0f, 0f)
                }
            }
    ) {
        val scale = minOf(size.width / Rig.WIDTH, size.height / viewHeight)
        val shapes = Rig.build(config, pose)
        withTransform({
            translate((size.width - Rig.WIDTH * scale) / 2f, 0f)
            scale(scale, scale, Offset.Zero)
        }) {
            shapes.forEach { shape ->
                val path = shape.toPath()
                shape.fill?.let { fill ->
                    val end = shape.fillEnd
                    if (end != null) drawPath(
                        path,
                        Brush.verticalGradient(listOf(color(fill), color(end)), startY = shape.gradientY0, endY = shape.gradientY1)
                    ) else drawPath(path, color(fill))
                }
                shape.stroke?.let {
                    drawPath(path, color(it), style = Stroke(shape.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
    }
}

private fun color(argb: Long) = Color(argb.toInt())

private fun Shape.toPath(): Path {
    val path = Path()
    var i = 0
    for (op in ops) when (op) {
        'M' -> { path.moveTo(pts[i], pts[i + 1]); i += 2 }
        'L' -> { path.lineTo(pts[i], pts[i + 1]); i += 2 }
        'Q' -> { path.quadraticBezierTo(pts[i], pts[i + 1], pts[i + 2], pts[i + 3]); i += 4 }
        'C' -> { path.cubicTo(pts[i], pts[i + 1], pts[i + 2], pts[i + 3], pts[i + 4], pts[i + 5]); i += 6 }
        'Z' -> path.close()
    }
    return path
}
