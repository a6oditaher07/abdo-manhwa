package com.abdo.manhwa.ui.library.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.abdo.manhwa.ui.glass.G
import com.abdo.manhwa.ui.library.LibraryItemUi
import com.abdo.manhwa.ui.theme.Appearance

/** بطاقة الغلاف: الصورة تملأ البطاقة، وعليها رقم الفصل ولوحة سفلية بالاسم والتقدم */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MangaCard(
    item: LibraryItemUi,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = if (item.totalChapters > 0) item.readChapters / item.totalChapters.toFloat() else 0f
    val shape = RoundedCornerShape((Appearance.cardCorner + 2).dp)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(dampingRatio = 0.55f, stiffness = 500f), label = "press")

    Box(
        modifier = modifier
            .scale(pressScale)
            .aspectRatio(0.77f)
            .shadow(12.dp, shape)
            .clip(shape)
            .background(G.Card)
            .border(1.dp, Color(0x2EFFFFFF), shape)
            .combinedClickable(interactionSource = source, indication = null, onClick = onClick, onLongClick = onLongPress)
    ) {
        if (item.manga.coverPath != null) {
            AsyncImage(model = item.manga.coverPath, contentDescription = item.manga.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(Icons.Rounded.AutoStories, contentDescription = null, tint = Color(0x40FFFFFF), modifier = Modifier.align(Alignment.Center).size(40.dp))
        }
        Text(
            "${item.totalChapters} فصل", color = Color.White, style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                .background(Color(0xCC2A3047), RoundedCornerShape(30.dp))
                .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(30.dp))
                .padding(horizontal = 10.dp, vertical = 2.dp)
        )
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .background(Brush.verticalGradient(listOf(Color(0xC03A4054), Color(0xF0262C40))))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text(item.manga.title, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(Modifier.height(20.dp), verticalAlignment = Alignment.CenterVertically) {
                if (item.manga.isFavorite) Icon(Icons.Rounded.Star, contentDescription = "مفضلة", tint = G.Star, modifier = Modifier.size(16.dp))
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.width(72.dp).height(4.dp).clip(RoundedCornerShape(2.dp)),
                color = Color(0xFFB1BDF6), trackColor = Color(0x26FFFFFF)
            )
        }
    }
}
