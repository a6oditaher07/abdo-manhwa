package com.abdo.manhwa.ui.glass

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.abdo.manhwa.ui.theme.Appearance
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class RailItem(val label: String, val icon: ImageVector) {
    Home("الرئيسية", Icons.Outlined.Home),
    Library("المكتبة", Icons.Outlined.MenuBook),
    Favorites("المفضلة", Icons.Outlined.BookmarkBorder),
    Downloads("التحميلات", Icons.Outlined.Download),
    Browser("المتصفح", Icons.Outlined.Language),
    Appearance_("المظهر", Icons.Outlined.Settings),
    Companion_("رفيقتي", Icons.Outlined.Face)
}

/** المساحة التي تتركها الشاشات للشريط وهو مطوي (جهة اليسار = نهاية السطر بالعربية) */
val RailSpace = 68.dp

private val Collapsed = 52.dp
private val Expanded = 196.dp
private val ItemHeight = 48.dp
private val Pad = 10.dp

/**
 * شريط جانبي زجاجي: لمسة تنقلك، والضغط المطوّل أو السحب نحو اليمين يمدده.
 * المؤشر ينزلق بين العناصر، وعند التمدد يصبح أبيض ويلتحم بالحافة.
 */
@Composable
fun BoxScope.SideRail(selected: RailItem, onSelect: (RailItem) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var current by remember { mutableStateOf(selected) }
    var finger by remember { mutableStateOf<Float?>(null) }
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val still = Appearance.motion == 0
    val bouncy = spring<androidx.compose.ui.unit.Dp>(dampingRatio = if (still) 1f else 0.7f, stiffness = if (still) 10000f else 320f)

    val width by animateDpAsState(if (open) Expanded else Collapsed, bouncy, label = "width")
    val top by animateDpAsState(Pad + ItemHeight * current.ordinal, bouncy, label = "indicator")
    val edge by animateDpAsState(if (open) 26.dp else 0.dp, bouncy, label = "edge")

    if (open) {
        Box(Modifier.matchParentSize().background(Color(0x88000000)).pointerInput(Unit) {
            awaitEachGesture { awaitFirstDown().consume(); open = false }
        })
    }

    Box(
        Modifier.align(Alignment.CenterEnd).padding(end = 8.dp)
            .width(width).height(ItemHeight * RailItem.entries.size + Pad * 2)
            .glass(RoundedCornerShape(30.dp), G.Rail.copy(alpha = if (open) 0.97f else 0.86f))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    finger = down.position.y
                    var long = false
                    var dragged = false
                    val timer = scope.launch {
                        delay(420)
                        long = true
                        open = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    var last = down.position
                    var pressed = true
                    while (pressed) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        last = change.position
                        finger = last.y
                        if (abs(last.y - down.position.y) > viewConfiguration.touchSlop) dragged = true
                        // في الإحداثيات المطلقة: السحب لليمين يمدد الشريط
                        if (!long && last.x - down.position.x > 24.dp.toPx()) {
                            timer.cancel(); long = true; open = true
                        }
                        pressed = change.pressed
                        change.consume()
                    }
                    timer.cancel()
                    finger = null
                    if (!long || dragged) {
                        val index = ((last.y - Pad.toPx()) / ItemHeight.toPx()).toInt().coerceIn(0, RailItem.entries.lastIndex)
                        current = RailItem.entries[index]
                        scope.launch {
                            delay(if (still) 0L else 220L)
                            open = false
                            onSelect(RailItem.entries[index])
                        }
                    }
                }
            }
    ) {
        Canvas(Modifier.matchParentSize()) {
            val e = edge.toPx()
            val y = top.toPx()
            val h = ItemHeight.toPx()
            if (!open) {
                drawRoundRect(G.RailOn, Offset(5.dp.toPx(), y + 2.dp.toPx()), Size(size.width - 10.dp.toPx(), h - 4.dp.toPx()), CornerRadius(16.dp.toPx()))
            } else {
                val right = size.width - e
                val r = 14.dp.toPx()
                drawRect(Color.White, Offset(right, 0f), Size(e, size.height))
                drawRoundRect(Color.White, Offset(8.dp.toPx(), y), Size(right - 8.dp.toPx(), h), CornerRadius(h / 2))
                drawRect(Color.White, Offset(right - h / 2, y), Size(h / 2 + 1f, h))
                // انحناءتان مقعّرتان تلحمان المؤشر بالحافة
                drawPath(Path().apply {
                    moveTo(right, y - r); arcTo(Rect(right - 2 * r, y - 2 * r, right, y), 0f, 90f, false); lineTo(right, y); close()
                }, Color.White)
                drawPath(Path().apply {
                    moveTo(right - r, y + h); arcTo(Rect(right - 2 * r, y + h, right, y + h + 2 * r), 270f, 90f, false); lineTo(right, y + h); close()
                }, Color.White)
            }
        }
        RailItem.entries.forEachIndexed { i, item ->
            val center = with(density) { (Pad + ItemHeight * i + ItemHeight / 2).toPx() }
            val near = finger?.let { (1f - abs(it - center) / with(density) { 70.dp.toPx() }).coerceIn(0f, 1f) } ?: 0f
            val scale by animateFloatAsState(1f + near * (if (open) 0.05f else 0.28f), label = "mag")
            val show by animateFloatAsState(if (open) 1f else 0f, tween(if (still) 0 else 260, delayMillis = if (open && !still) 60 + i * 55 else 0), label = "label")
            val tint = if (open && current == item) G.Ink else Color(0xFFC3CAE2)
            Row(
                Modifier.padding(top = Pad + ItemHeight * i).fillMaxWidth().height(ItemHeight)
                    .padding(start = edge)
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .semantics { contentDescription = item.label; role = Role.Button; onClick { current = item; onSelect(item); true } },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (open) Arrangement.Start else Arrangement.Center
            ) {
                if (open) Spacer(Modifier.width(18.dp))
                Icon(item.icon, contentDescription = null, tint = tint)
                if (open) {
                    Spacer(Modifier.width(12.dp))
                    Text(
                        item.label, color = tint, style = MaterialTheme.typography.labelLarge, maxLines = 1,
                        modifier = Modifier.graphicsLayer { alpha = show; translationX = -(1f - show) * 24.dp.toPx() }
                    )
                }
            }
        }
    }
}
