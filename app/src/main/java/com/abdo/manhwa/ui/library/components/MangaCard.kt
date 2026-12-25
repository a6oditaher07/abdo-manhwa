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
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.abdo.manhwa.ui.library.LibraryItemUi
import com.abdo.manhwa.ui.theme.NeonCyan
import com.abdo.manhwa.ui.theme.rememberCoverColors

/** بطاقة مانهوا نيون: حدّ وتوهّج بلون الغلاف، وضغطة تصغّرها قليلاً بحركة نابضة */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MangaCard(
    item: LibraryItemUi,
    onClick: () -> Unit,
    onContinueClick: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = if (item.totalChapters > 0) item.readChapters / item.totalChapters.toFloat() else 0f
    val colors = rememberCoverColors(item.manga.coverPath)
    val shape = RoundedCornerShape(com.abdo.manhwa.ui.theme.Appearance.cardCorner.dp)

    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "press"
    )

    Column(
        modifier = modifier
            .scale(pressScale)
            .shadow(12.dp, shape, ambientColor = colors.glow, spotColor = colors.glow)
            .clip(shape)
            .background(colors.container)
            .border(1.5.dp, colors.accent.copy(alpha = 0.75f), shape)
            .combinedClickable(
                interactionSource = source,
                indication = null,
                onClick = onClick,
                onLongClick = onLongPress
            )
            .padding(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surface)
        ) {
            if (item.manga.coverPath != null) {
                AsyncImage(
                    model = item.manga.coverPath,
                    contentDescription = item.manga.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.AutoStories,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.25f),
                    modifier = Modifier.align(Alignment.Center).size(40.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = item.manga.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = Color.White
        )

        Spacer(modifier = Modifier.height(6.dp))

        val statusText = if (item.hasStartedReading) {
            "مواصلة" + (item.continueChapterTitle?.let { " – $it" } ?: "")
        } else {
            "بداية القراءة"
        }

        Button(
            onClick = onContinueClick,
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
            contentPadding = PaddingValues(vertical = 6.dp),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(statusText, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        Spacer(modifier = Modifier.height(6.dp))

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = NeonCyan,
            trackColor = Color.White.copy(alpha = 0.14f)
        )
    }
}
