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
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class RailItem(val label: String, val icon: ImageVector) {
    Home("الرئيسية", Icons.Outlined.Home),
    Library("المكتبة", Icons.Outlined.MenuBook),
    Favorites("المفضلة", Icons.Outlined.BookmarkBorder),
    Downloads("التحميلات", Icons.Outlined.Download),
    Browser("المتصفح", Icons.Outlined.Language),
    Appearance_("المظهر", Icons.Outlined.Settings)
}

val RailSpace = 16.dp

/** شريط تنقل زجاجي عائم أسفل الشاشة */
@Composable
fun BoxScope.SideRail(selected: RailItem, onSelect: (RailItem) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val pill = RoundedCornerShape(26.dp)
    Row(
        Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp).fillMaxWidth()
            .glass(RoundedCornerShape(36.dp), Color(0xCC1A1C24)).padding(6.dp)
    ) {
        RailItem.entries.forEach { item ->
            val on = item == selected
            val scale by animateFloatAsState(if (on) 1.08f else 1f, spring(dampingRatio = 0.5f), label = "nav")
            val tint = if (on) Color.White else G.Muted
            Column(
                Modifier.weight(1f).clip(pill)
                    .background(if (on) Color(0x30FFFFFF) else Color.Transparent)
                    .clickable(role = Role.Button) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(item)
                    }
                    .padding(vertical = 8.dp).graphicsLayer { scaleX = scale; scaleY = scale },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(item.icon, contentDescription = null, tint = tint)
                Text(item.label, color = tint, maxLines = 1, style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}
