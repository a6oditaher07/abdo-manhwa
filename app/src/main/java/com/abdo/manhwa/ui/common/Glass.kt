package com.abdo.manhwa.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val GlassViolet = Color(0xFF8B7CFF)
val GlassTeal = Color(0xFF34D3A6)
val GlassGradient = Brush.horizontalGradient(listOf(GlassViolet, Color(0xFF6C93EE), GlassTeal))

/** سطح زجاجي: تعبئة شبه شفافة ولمعة علوية وحد رفيع (الضبابية تأتي من توهجات الخلفية) */
fun Modifier.glass(radius: Dp = 22.dp, active: Boolean = false): Modifier {
    val shape = RoundedCornerShape(radius)
    return clip(shape)
        .background(Color(0x99182036))
        .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.02f))))
        .border(
            if (active) 2.dp else 1.dp,
            if (active) GlassGradient else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.08f))),
            shape
        )
}
