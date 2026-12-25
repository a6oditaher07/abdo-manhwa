package com.abdo.manhwa.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.abdo.manhwa.data.local.entity.MangaEntity

private val BarBg: Color get() = com.abdo.manhwa.ui.theme.SurfaceDark
private val Cyan: Color get() = com.abdo.manhwa.ui.theme.NeonCyan
private val Violet = Color(0xFFFF2E88)

/**
 * الشريط السفلي الرئيسي: «الرئيسية» و«بحث» وبينهما كرة في الوسط.
 * الكرة تفتح نافذة «تابع القراءة» لآخر مانهوا قرأتها.
 */
@Composable
fun AbdoMainBar(
    homeSelected: Boolean,
    onHome: () -> Unit,
    onSearch: () -> Unit,
    onOrb: () -> Unit,
    onDownloads: () -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .background(BarBg)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BarItem(Modifier.weight(1f), Icons.Rounded.Home, "الرئيسية", homeSelected, onHome)
            Spacer(modifier = Modifier.width(84.dp)) // مكان الكرة
            Row(modifier = Modifier.weight(1f)) {
                BarItem(Modifier.weight(1f), Icons.Rounded.Download, "التحميلات", false, onDownloads)
                BarItem(Modifier.weight(1f), Icons.Rounded.Search, "بحث", false, onSearch)
            }
        }

        // الكرة العائمة في المنتصف
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-24).dp)
                .size(68.dp)
                .shadow(14.dp, CircleShape, ambientColor = Cyan, spotColor = Cyan)
                .clip(CircleShape)
                .background(BarBg)
                .border(BorderStroke(2.dp, Brush.linearGradient(listOf(Cyan, Violet))), CircleShape)
                .clickable(onClick = onOrb),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.GridView, contentDescription = "تابع القراءة", tint = Cyan, modifier = Modifier.size(30.dp))
        }
    }
}

@Composable
private fun BarItem(
    modifier: Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tint = if (selected) Cyan else Color.White.copy(alpha = 0.6f)
    Column(
        modifier = modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = tint)
        Text(label, color = tint, style = MaterialTheme.typography.labelSmall)
    }
}

/** نافذة الكرة: متابعة القراءة من حيث توقفت في آخر مانهوا */
@Composable
fun ContinueReadingPopup(
    manga: MangaEntity?,
    chapterTitle: String?,
    progress: Float,
    onContinue: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(modifier = Modifier.fillMaxSize().clickable(onClick = onDismiss)) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF170B3B),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    modifier = Modifier.fillMaxWidth().clickable(enabled = false) {}
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        if (manga == null) {
                            Text(
                                "لم تبدأ قراءة أي مانهوا بعد",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                "افتح مانهوا من المكتبة وستظهر هنا لتتابعها بضغطة واحدة.",
                                color = Color.White.copy(alpha = 0.6f),
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable(onClick = onContinue),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(Cyan.copy(alpha = 0.15f))
                                        .border(1.5.dp, Cyan, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "متابعة", tint = Cyan)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("تابع القراءة", color = Cyan, style = MaterialTheme.typography.labelMedium)
                                    Text(
                                        manga.title,
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!chapterTitle.isNullOrBlank()) {
                                        Text(
                                            chapterTitle,
                                            color = Color.White.copy(alpha = 0.7f),
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Box(
                                    modifier = Modifier
                                        .size(width = 52.dp, height = 70.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White.copy(alpha = 0.08f))
                                ) {
                                    if (manga.coverPath != null) {
                                        AsyncImage(
                                            model = manga.coverPath,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            LinearProgressIndicator(
                                progress = { progress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                                color = Cyan,
                                trackColor = Color.White.copy(alpha = 0.12f)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(BarBg)
                        .border(BorderStroke(2.dp, Brush.linearGradient(listOf(Cyan, Violet))), CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = Color.White)
                }
            }
        }
    }
}
