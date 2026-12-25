package com.abdo.manhwa.ui.library

import androidx.compose.material.icons.rounded.Palette
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Language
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
import com.abdo.manhwa.ui.common.AbdoMainBar
import com.abdo.manhwa.ui.common.ContinueReadingPopup
import com.abdo.manhwa.ui.common.riseIn
import com.abdo.manhwa.ui.library.components.HeroCard
import com.abdo.manhwa.ui.library.components.EmptyLibraryState
import com.abdo.manhwa.ui.library.components.MangaCard
import com.abdo.manhwa.ui.theme.BackgroundDark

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
    onOpenDownloads: () -> Unit = {}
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

    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            AbdoMainBar(
                homeSelected = true,
                onHome = {},
                onSearch = onOpenBrowser,
                onOrb = { showContinue = true },
                onDownloads = onOpenDownloads
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {

            TopAppBar(
                title = { Text("مكتبتي", color = Color.White) },
                actions = {
                    IconButton(onClick = onAppearance) { Icon(Icons.Rounded.Palette, contentDescription = "المظهر", tint = Color.White) }
                    IconButton(onClick = onAddManga) {
                        Icon(Icons.Rounded.PostAdd, contentDescription = "إضافة مانهوا", tint = Color.White)
                    }
                    IconButton(onClick = onOpenBrowser) {
                        Icon(Icons.Rounded.Language, contentDescription = "المتصفح وتحميل الفصول", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )

            OutlinedTextField(
                value = uiState.query,
                onValueChange = viewModel::onSearchQueryChange,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                placeholder = { Text("ابحث عن مانهوا...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            when {
                uiState.isEmpty -> EmptyLibraryState(onAddManga = onAddManga, modifier = Modifier.weight(1f))
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        // الغلاف الكبير لآخر مانهوا قُرئت (يختفي أثناء البحث)
                        val heroChapter = lastRead?.lastReadChapterId
                        if (lastRead != null && heroChapter != null && uiState.query.isBlank()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                HeroCard(
                                    manga = lastRead,
                                    chapterTitle = lastChapterTitle,
                                    onClick = { onContinueReading(lastRead.id, heroChapter) },
                                    modifier = Modifier.riseIn()
                                )
                            }
                        }
                        items(uiState.items, key = { it.manga.id }) { item ->
                            MangaCard(
                                item = item,
                                onClick = { onOpenDetail(item.manga.id) },
                                onContinueClick = {
                                    val chapterId = item.manga.lastReadChapterId
                                    if (chapterId != null) {
                                        onContinueReading(item.manga.id, chapterId)
                                    } else {
                                        onOpenDetail(item.manga.id)
                                    }
                                },
                                onLongPress = { longPressedItem = item }
                            )
                        }
                    }
                }
            }
        }
    }

    longPressedItem?.let { item ->
        ModalBottomSheet(onDismissRequest = { longPressedItem = null }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    item.manga.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(16.dp)
                )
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

private fun Modifier.clickableRow(onClick: () -> Unit): Modifier =
    this.clickable(onClick = onClick)
