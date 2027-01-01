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

    Row(
        modifier = modifier
            .scale(pressScale)
            .height(150.dp)
            .clip(shape)
            .background(Color(0x26FFFFFF))
            .border(1.dp, Color(0x2EFFFFFF), shape)
            .combinedClickable(interactionSource = source, indication = null, onClick = onClick, onLongClick = onLongPress)
            .padding(10.dp)
    ) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.height(20.dp)) {
                if (item.manga.isFavorite) Icon(Icons.Rounded.Star, contentDescription = "مفضلة", tint = G.Violet)
            }
            Text(item.manga.title, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Column {
                Text("${item.totalChapters} فصل", color = G.Muted, style = MaterialTheme.typography.labelSmall)
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(3.dp),
                    color = G.Violet, trackColor = Color(0x26FFFFFF)
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(Modifier.width(80.dp).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(G.Card), contentAlignment = Alignment.Center) {
            if (item.manga.coverPath != null) {
                AsyncImage(model = item.manga.coverPath, contentDescription = item.manga.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Icon(Icons.Rounded.AutoStories, contentDescription = null, tint = Color(0x40FFFFFF))
            }
        }
    }
}
