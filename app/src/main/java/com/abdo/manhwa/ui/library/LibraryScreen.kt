package com.abdo.manhwa.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PostAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.abdo.manhwa.data.local.entity.MangaEntity
import com.abdo.manhwa.data.repository.MangaRepository
import com.abdo.manhwa.ui.glass.*
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import com.abdo.manhwa.ui.common.ContinueReadingPopup
import com.abdo.manhwa.ui.common.riseIn
import com.abdo.manhwa.ui.library.components.EmptyLibraryState
import com.abdo.manhwa.ui.library.components.MangaCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onAppearance: () -> Unit = {},
    viewModel: LibraryViewModel,
    onOpenDetail: (Long) -> Unit,
    onContinueReading: (Long, Long) -> Unit,
    onAddManga: () -> Unit,
    onEditManga: (Long) -> Unit,
    onOpenBrowser: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onHome: () -> Unit = {},
    startFavorites: Boolean = false
) {
    val uiState by viewModel.uiState.collectAsState()
    var longPressedItem by remember { mutableStateOf<LibraryItemUi?>(null) }
    var confirmDeleteItem by remember { mutableStateOf<MangaEntity?>(null) }
    var syncItem by remember { mutableStateOf<MangaEntity?>(null) }
    var showContinue by remember { mutableStateOf(false) }

    // آخر مانهوا قُرئت (الأحدث وقتاً)
    val lastRead = uiState.items.map { it.manga }
        .filter { it.lastReadChapterId != null }
        .maxByOrNull { it.lastReadAt }
    val context = LocalContext.current
    val repo = remember { MangaRepository(context) }
    val lastChapterTitle by produceState<String?>(null, lastRead?.lastReadChapterId) {
        value = lastRead?.lastReadChapterId?.let { repo.getChapter(it)?.title }
    }

    val continueReading: () -> Unit = {
        val id = lastRead?.lastReadChapterId
        if (lastRead != null && id != null) onContinueReading(lastRead.id, id) else showContinue = true
    }
    var sortByTitle by remember { mutableStateOf(false) }
    var favoritesOnly by remember { mutableStateOf(startFavorites) }
    val shown = uiState.items
        .filter { !favoritesOnly || it.manga.isFavorite }
        .let { list -> if (sortByTitle) list.sortedBy { it.manga.title } else list }

    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = RailSpace, top = 12.dp, bottom = 200.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Text("مكتبتي", color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
                            Text(
                                "${uiState.items.size} عمل", color = G.Muted, style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.glass(RoundedCornerShape(30.dp), Color(0x12FFFFFF)).padding(horizontal = 14.dp, vertical = 2.dp)
                            )
                        }
                        var sortMenu by remember { mutableStateOf(false) }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            GlassIconButton(Icons.Outlined.Tune, "ترتيب وتصفية", { sortMenu = true }, size = 54.dp)
                            Text("ترتيب وتصفية", color = G.Muted, style = MaterialTheme.typography.labelSmall)
                            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                DropdownMenuItem(text = { Text("ترتيب حسب الأحدث") }, onClick = { sortByTitle = false; sortMenu = false })
                                DropdownMenuItem(text = { Text("ترتيب حسب الاسم") }, onClick = { sortByTitle = true; sortMenu = false })
                                DropdownMenuItem(text = { Text("عرض الكل") }, onClick = { favoritesOnly = false; sortMenu = false })
                                DropdownMenuItem(text = { Text("المفضلة فقط") }, onClick = { favoritesOnly = true; sortMenu = false })
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            GlassIconButton(Icons.Outlined.Palette, "المظهر", onAppearance, size = 54.dp)
                            Text("المظهر", color = G.Muted, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = uiState.query,
                        onValueChange = viewModel::onSearchQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("ابحث عن مانهوا...", color = G.Muted) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = Color(0xD9202737), focusedContainerColor = Color(0xF2202737),
                            unfocusedBorderColor = G.Line, focusedBorderColor = G.Violet
                        )
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassChip("الأحدث", !sortByTitle) { sortByTitle = false }
                        GlassChip("الاسم", sortByTitle) { sortByTitle = true }
                        GlassChip("عرض الكل", !favoritesOnly) { favoritesOnly = false }
                        GlassChip("المفضلة فقط", favoritesOnly) { favoritesOnly = true }
                    }
                    if (lastRead != null) {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            Modifier.fillMaxWidth().glass(RoundedCornerShape(24.dp), Color(0x22FFFFFF))
                                .clickable(onClick = continueReading).padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = lastRead.coverPath, contentDescription = null, contentScale = ContentScale.Crop,
                                modifier = Modifier.size(60.dp, 84.dp).clip(RoundedCornerShape(12.dp))
                            )
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text("أكمل القراءة", color = Color.White, fontWeight = FontWeight.ExtraBold)
                                Text(lastRead.title, color = Color.White, maxLines = 1)
                                Text(lastChapterTitle ?: "", color = G.Muted, maxLines = 1)
                            }
                            Button(onClick = continueReading) { Text("متابعة") }
                        }
                    }
                }
            }
            if (uiState.isEmpty) {
                item(span = { GridItemSpan(maxLineSpan) }) { EmptyLibraryState(onAddManga = onAddManga, modifier = Modifier.fillMaxWidth().height(380.dp)) }
            }
            itemsIndexed(shown, key = { _, it -> it.manga.id }) { index, item ->
                MangaCard(
                    item = item,
                    onClick = { onOpenDetail(item.manga.id) },
                    onLongPress = { longPressedItem = item },
                    modifier = Modifier.riseIn(index.coerceAtMost(6) * 70)
                )
            }
        }

        SideRail(if (startFavorites) RailItem.Favorites else RailItem.Library) { target ->
            when (target) {
                RailItem.Home -> onHome()
                RailItem.Library -> favoritesOnly = false
                RailItem.Favorites -> favoritesOnly = true
                RailItem.Downloads -> onOpenDownloads()
                RailItem.Browser -> onOpenBrowser()
                RailItem.Appearance_ -> onAppearance()
            }
        }

        GlassBottomBar(true, { favoritesOnly = false }, continueReading, onAddManga, Modifier.align(Alignment.BottomCenter))
    }

    longPressedItem?.let { item ->
        ModalBottomSheet(onDismissRequest = { longPressedItem = null }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    item.manga.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(16.dp)
                )
                val resumeId = item.manga.lastReadChapterId
                if (resumeId != null) {
                    ListItem(
                        headlineContent = { Text("مواصلة القراءة" + (item.continueChapterTitle?.let { " – $it" } ?: "")) },
                        leadingContent = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                        modifier = Modifier.clickableRow {
                            longPressedItem = null
                            onContinueReading(item.manga.id, resumeId)
                        }
                    )
                }
                ListItem(
                    headlineContent = { Text("تعديل") },
                    leadingContent = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                    modifier = Modifier.clickableRow {
                        onEditManga(item.manga.id)
                        longPressedItem = null
                    }
                )
                ListItem(
                    headlineContent = { Text("إضافة فصول") },
                    leadingContent = { Icon(Icons.Rounded.PostAdd, contentDescription = null) },
                    modifier = Modifier.clickableRow {
                        onEditManga(item.manga.id)
                        longPressedItem = null
                    }
                )
                ListItem(
                    headlineContent = { Text("تنزيل الفصول") },
                    leadingContent = { Icon(Icons.Rounded.CloudDownload, contentDescription = null) },
                    modifier = Modifier.clickableRow {
                        syncItem = item.manga
                        longPressedItem = null
                    }
                )
                ListItem(
                    headlineContent = { Text("حذف المانهوا", color = MaterialTheme.colorScheme.error) },
                    leadingContent = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                    modifier = Modifier.clickableRow {
                        confirmDeleteItem = item.manga
                        longPressedItem = null
                    }
                )
            }
        }
    }

    if (showContinue) {
        ContinueReadingPopup(
            manga = lastRead,
            chapterTitle = lastChapterTitle,
            progress = lastRead?.lastReadScrollPercent ?: 0f,
            onContinue = {
                showContinue = false
                val id = lastRead?.lastReadChapterId
                if (lastRead != null && id != null) onContinueReading(lastRead.id, id)
            },
            onDismiss = { showContinue = false }
        )
    }

    syncItem?.let { manga ->
        MangaSyncDialog(manga = manga, onDismiss = { syncItem = null })
    }

    confirmDeleteItem?.let { manga ->
        AlertDialog(
            onDismissRequest = { confirmDeleteItem = null },
            title = { Text("حذف \"${manga.title}\"؟") },
            text = { Text("سيتم حذف المانهوا وكل فصولها المحفوظة نهائياً.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteManga(manga)
                    confirmDeleteItem = null
                }) { Text("حذف", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteItem = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun GlassChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label, color = Color.White, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        modifier = Modifier.glass(RoundedCornerShape(30.dp), if (selected) Color(0x669A95F5) else Color(0x18FFFFFF))
            .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 12.dp)
    )
}

private fun Modifier.clickableRow(onClick: () -> Unit): Modifier =
    this.clickable(onClick = onClick)
