package com.abdo.manhwa.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.abdo.manhwa.ui.common.riseIn
import com.abdo.manhwa.ui.glass.*
import com.abdo.manhwa.ui.library.LibraryItemUi
import com.abdo.manhwa.ui.library.LibraryViewModel

private const val FORGOTTEN_AFTER = 14L * 24 * 60 * 60 * 1000

/** الرئيسية: البارزة، ثم متابعة القراءة، ثم اقتراحات تشمل المنسية، ثم المستمرة */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    viewModel: LibraryViewModel,
    onOpenDetail: (Long) -> Unit,
    onContinueReading: (Long, Long) -> Unit,
    onLibrary: (Boolean) -> Unit,
    onAddManga: () -> Unit,
    onDownloads: () -> Unit,
    onBrowser: () -> Unit,
    onAppearance: () -> Unit,
    onCompanion: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val items = state.items
    val started = items.filter { it.hasStartedReading }.sortedByDescending { it.manga.lastReadAt }
    val featured = items.sortedWith(compareByDescending<LibraryItemUi> { it.manga.isFavorite }.thenByDescending { it.manga.createdAt }).take(5)
    val now = remember { System.currentTimeMillis() }
    val suggestions = items.filter { !it.hasStartedReading || now - it.manga.lastReadAt > FORGOTTEN_AFTER }
        .sortedBy { it.manga.lastReadAt }.take(10)
    val ongoing = started.filter { it.readChapters < it.totalChapters }

    fun resume(item: LibraryItemUi) {
        val chapter = item.manga.lastReadChapterId
        if (chapter != null) onContinueReading(item.manga.id, chapter) else onOpenDetail(item.manga.id)
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = RailSpace, top = 12.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Text("الرئيسية", color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold) }
            if (state.isEmpty) {
                item { Text("مكتبتك فارغة. أضف أول مانهوا من الزر في الأسفل.", color = G.Muted) }
            }
            if (featured.isNotEmpty()) {
                item { SectionTitle("الأعمال البارزة") }
                item {
                    val pager = rememberPagerState { featured.size }
                    HorizontalPager(pager, Modifier.riseIn(), pageSpacing = 10.dp) { page ->
                        val item = featured[page]
                        Cover(item, Modifier.fillMaxWidth().height(210.dp)) { onOpenDetail(item.manga.id) }
                    }
                }
            }
            if (started.isNotEmpty()) {
                item { SectionTitle("متابعة القراءة") }
                items(started.take(3), key = { "c${it.manga.id}" }) { item ->
                    Row(
                        Modifier.riseIn(120).fillMaxWidth().glass(color = G.Card.copy(alpha = 0.92f)).clickable { resume(item) }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = item.manga.coverPath, contentDescription = null, contentScale = ContentScale.Crop,
                            modifier = Modifier.size(width = 48.dp, height = 66.dp).clip(RoundedCornerShape(10.dp)).background(G.Panel)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.manga.title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.continueChapterTitle ?: "", color = G.Muted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                            LinearProgressIndicator(
                                progress = { if (item.totalChapters > 0) item.readChapters / item.totalChapters.toFloat() else 0f },
                                modifier = Modifier.padding(top = 6.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                                color = G.Teal, trackColor = Color(0x26FFFFFF)
                            )
                        }
                        Icon(Icons.Outlined.PlayArrow, contentDescription = "متابعة", tint = Color.White)
                    }
                }
            }
            listOf("اقتراحات، ومنها المنسية" to suggestions, "المستمرة" to ongoing).forEach { (title, list) ->
                if (list.isNotEmpty()) {
                    item { SectionTitle(title) }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(list, key = { it.manga.id }) { item ->
                                Cover(item, Modifier.size(width = 122.dp, height = 178.dp)) { onOpenDetail(item.manga.id) }
                            }
                        }
                    }
                }
            }
        }

        SideRail(RailItem.Home) { target ->
            when (target) {
                RailItem.Home -> {}
                RailItem.Library -> onLibrary(false)
                RailItem.Favorites -> onLibrary(true)
                RailItem.Downloads -> onDownloads()
                RailItem.Browser -> onBrowser()
                RailItem.Appearance_ -> onAppearance()
                RailItem.Companion_ -> onCompanion()
            }
        }

        GlassBottomBar(
            librarySelected = false,
            onLibrary = { onLibrary(false) },
            onContinue = { started.firstOrNull()?.let { resume(it) } ?: onLibrary(false) },
            onAdd = onAddManga,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun Cover(item: LibraryItemUi, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.glass(RoundedCornerShape(20.dp), G.Card).clickable(onClick = onClick)) {
        AsyncImage(model = item.manga.coverPath, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color(0xE60F1626))))
        Text(
            item.manga.title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)
        )
    }
}
