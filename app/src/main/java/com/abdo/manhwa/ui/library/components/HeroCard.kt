package com.abdo.manhwa.ui.library.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.abdo.manhwa.data.local.entity.MangaEntity
import com.abdo.manhwa.ui.common.KenBurnsCover
import com.abdo.manhwa.ui.theme.rememberCoverColors

/** غلاف كبير متحرك لآخر مانهوا قُرئت، مع توهج بلون الغلاف ولمعة تمر عليه */
@Composable
fun HeroCard(manga: MangaEntity, chapterTitle: String?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = rememberCoverColors(manga.coverPath)
    val transition = rememberInfiniteTransition(label = "shine")
    val shine = transition.animateFloat(
        initialValue = -0.6f,
        targetValue = 2.4f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing)),
        label = "x"
    )
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(340.dp)
            .shadow(22.dp, shape, ambientColor = colors.glow, spotColor = colors.glow)
            .clip(shape)
            .background(colors.container)
            .clickable(onClick = onClick)
    ) {
        manga.coverPath?.let { KenBurnsCover(it, Modifier.fillMaxSize()) }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    drawContent()
                    val x = size.width * shine.value
                    drawRect(
                        Brush.linearGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.16f), Color.Transparent),
                            start = Offset(x, 0f),
                            end = Offset(x + size.width * 0.35f, size.height * 0.3f)
                        )
                    )
                }
                .background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.92f)))
        )
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(18.dp)) {
            Text(
                manga.title,
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "▶ أكمل القراءة" + (if (chapterTitle.isNullOrBlank()) "" else " · $chapterTitle"),
                color = colors.accent,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1
            )
        }
    }
}
