package com.abdo.manhwa.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.abdo.manhwa.data.local.entity.ChapterEntity
import com.abdo.manhwa.data.repository.MangaRepository
import com.abdo.manhwa.ui.library.MangaSyncDialog
import com.abdo.manhwa.util.ChapterStars
import kotlinx.coroutines.launch
import com.abdo.manhwa.ui.theme.AccentPrimary
import com.abdo.manhwa.ui.theme.BackgroundDark
import com.abdo.manhwa.ui.theme.SurfaceVariantDark
import com.abdo.manhwa.util.rememberChapterSizeText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    viewModel: DetailViewModel,
    mangaId: Long,
    onBack: () -> Unit,
    onOpenChapter: (Long) -> Unit,
    onEdit: () -> Unit,
    onAddChapters: () -> Unit
) {
    LaunchedEffect(mangaId) { viewModel.init(mangaId) }
    val state by viewModel.uiState.collectAsState()
    var confirmDelete by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { MangaRepository(context) }
    val stars = remember { mutableStateListOf<Long>().apply { addAll(ChapterStars.all(context)) } }
    var syncOpen by remember { mutableStateOf(false) }
    var menuChapter by remember { mutableStateOf<ChapterEntity?>(null) }
    var deleteChapter by remember { mutableStateOf<ChapterEntity?>(null) }

    // ───── تحديد متعدد لحذف عدة فصول دفعة واحدة ─────
    var selectionMode by remember { mutableStateOf(false) }
    val selectedChapterIds = remember { mutableStateListOf<Long>() }
    var confirmBulkDelete by remember { mutableStateOf(false) }

    fun exitSelection() {
        selectionMode = false
        selectedChapterIds.clear()
    }

    fun toggleSelected(id: Long) {
        if (selectedChapterIds.contains(id)) selectedChapterIds.remove(id) else selectedChapterIds.add(id)
        if (selectedChapterIds.isEmpty()) selectionMode = false
    }

    LaunchedEffect(state.isDeleted) {
        if (state.isDeleted) onBack()
    }

    val manga = state.manga

    Scaffold(
        containerColor = BackgroundDark,
        topBar = {
            TopAppBar(
                title = {
                    Text(if (selectionMode) "تم تحديد ${selectedChapterIds.size}" else (manga?.title ?: ""))
                },
                navigationIcon = {
                    IconButton(onClick = { if (selectionMode) exitSelection() else onBack() }) {
                        Icon(
                            if (selectionMode) Icons.Filled.Close else Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (selectionMode) "إلغاء التحديد" else "رجوع"
                        )
                    }
                },
                actions = {
                    if (selectionMode) {
                        IconButton(
                            onClick = { confirmBulkDelete = true },
                            enabled = selectedChapterIds.isNotEmpty()
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "حذف المحدد", tint = MaterialTheme.colorScheme.error)
                        }
                    } else {
                        IconButton(onClick = { selectionMode = true }) {
                            Icon(Icons.Filled.List, contentDescription = "تحديد عدة فصول للحذف")
                        }
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Filled.Edit, contentDescription = "تعديل")
                        }
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundDark)
            )
        }
    ) { padding ->
        if (manga == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                if (!state.isLoading) Text("تعذر العثور على المانهوا", color = Color.White) else CircularProgressIndicator(color = AccentPrimary)
            }
            return@Scaffold
        }

        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp)) {
            item {
                Row {
                    Box(
                        modifier = Modifier
                            .width(130.dp)
                            .height(180.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SurfaceVariantDark)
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
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(manga.title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "${state.chapters.size} فصل",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val readCount = state.chapters.count { it.isRead }
                        Text(
                            "تمت قراءة $readCount من ${state.chapters.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.45f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (manga.description.isNotBlank()) {
                    Text(manga.description, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
                    Spacer(modifier = Modifier.height(16.dp))
                }

                val lastChapter = state.chapters.find { it.id == manga.lastReadChapterId }
                Button(
                    onClick = {
                        val target = lastChapter?.id ?: state.chapters.firstOrNull()?.id
                        if (target != null) onOpenChapter(target)
                    },
                    enabled = state.chapters.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentPrimary),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(if (lastChapter != null) "مواصلة – ${lastChapter.title}" else "بداية القراءة")
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = { syncOpen = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.CloudDownload, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تحميل الفصول")
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = onAddChapters, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إضافة فصول جديدة")
                }

                Spacer(modifier = Modifier.height(20.dp))
                Text("الفصول", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(modifier = Modifier.height(8.dp))
            }

            items(state.chapters, key = { it.id }) { chapter ->
                ChapterRow(
                    chapter = chapter,
                    starred = stars.contains(chapter.id),
                    selectionMode = selectionMode,
                    isSelected = selectedChapterIds.contains(chapter.id),
                    onClick = {
                        if (selectionMode) toggleSelected(chapter.id) else onOpenChapter(chapter.id)
                    },
                    onLongClick = {
                        if (selectionMode) {
                            toggleSelected(chapter.id)
                        } else {
                            menuChapter = chapter
                        }
                    }
                )
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (syncOpen && manga != null) {
        MangaSyncDialog(manga = manga, onDismiss = { syncOpen = false })
    }

    menuChapter?.let { chapter ->
        val isStarred = stars.contains(chapter.id)
        ModalBottomSheet(onDismissRequest = { menuChapter = null }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(chapter.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(16.dp))
                ListItem(
                    headlineContent = { Text(if (isStarred) "إزالة النجمة" else "إضافة نجمة") },
                    leadingContent = {
                        Icon(
                            if (isStarred) Icons.Filled.StarBorder else Icons.Filled.Star,
                            contentDescription = null,
                            tint = Color(0xFFFFC107)
                        )
                    },
                    modifier = Modifier.clickable {
                        if (ChapterStars.toggle(context, chapter.id)) stars.add(chapter.id) else stars.remove(chapter.id)
                        menuChapter = null
                    }
                )
                ListItem(
                    headlineContent = { Text("تحديد عدة فصول للحذف") },
                    leadingContent = { Icon(Icons.Filled.List, contentDescription = null) },
                    modifier = Modifier.clickable {
                        selectionMode = true
                        if (!selectedChapterIds.contains(chapter.id)) selectedChapterIds.add(chapter.id)
                        menuChapter = null
                    }
                )
                ListItem(
                    headlineContent = { Text("حذف هذا الفصل", color = MaterialTheme.colorScheme.error) },
                    leadingContent = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                    modifier = Modifier.clickable {
                        deleteChapter = chapter
                        menuChapter = null
                    }
                )
            }
        }
    }

    if (confirmBulkDelete) {
        val count = selectedChapterIds.size
        AlertDialog(
            onDismissRequest = { confirmBulkDelete = false },
            title = { Text("حذف $count فصل محدد؟") },
            text = { Text("ستُحذف الفصول المحددة وملفاتها من الجهاز نهائياً. يمكنك إعادة تحميلها لاحقاً من «تحميل الفصول».") },
            confirmButton = {
                TextButton(onClick = {
                    val toDelete = state.chapters.filter { selectedChapterIds.contains(it.id) }
                    scope.launch {
                        toDelete.forEach { ch ->
                            repo.deleteChapterWithFiles(ch)
                            ChapterStars.remove(context, ch.id)
                        }
                        stars.removeAll(toDelete.map { it.id })
                    }
                    confirmBulkDelete = false
                    exitSelection()
                }) { Text("حذف", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmBulkDelete = false }) { Text("إلغاء") } }
        )
    }

    deleteChapter?.let { chapter ->
        AlertDialog(
            onDismissRequest = { deleteChapter = null },
            title = { Text("حذف \"${chapter.title}\"؟") },
            text = { Text("سيُحذف هذا الفصل وملفاته من الجهاز. يمكنك إعادة تحميله لاحقاً من «تحميل الفصول».") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        repo.deleteChapterWithFiles(chapter)
                        ChapterStars.remove(context, chapter.id)
                        stars.remove(chapter.id)
                    }
                    deleteChapter = null
                }) { Text("حذف", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteChapter = null }) { Text("إلغاء") } }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("حذف \"${manga?.title}\"؟") },
            text = { Text("سيتم حذف المانهوا وكل فصولها المحفوظة نهائياً.") },
            confirmButton = {
                TextButton(onClick = {
                    manga?.let { viewModel.deleteManga(it) }
                    confirmDelete = false
                }) { Text("حذف", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun ChapterRow(
    chapter: ChapterEntity,
    starred: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) AccentPrimary.copy(alpha = 0.18f) else SurfaceVariantDark)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectionMode) {
            Checkbox(checked = isSelected, onCheckedChange = { onClick() })
            Spacer(modifier = Modifier.width(4.dp))
        }
        if (starred) {
            Icon(Icons.Filled.Star, contentDescription = "مميّز", tint = Color(0xFFFFC107))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(chapter.title, color = Color.White, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        val sizeText = rememberChapterSizeText(chapter.filePath)
        if (sizeText.isNotEmpty()) {
            Text(
                "\u2066$sizeText\u2069",
                color = Color.White.copy(alpha = 0.5f),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 10.dp)
            )
        }
        if (chapter.isRead) {
            Icon(Icons.Filled.CheckCircle, contentDescription = "مقروء", tint = AccentPrimary)
        } else if (chapter.scrollPercent > 0f) {
            Text("${(chapter.scrollPercent * 100).toInt()}%", color = Color.White.copy(alpha = 0.5f), style = MaterialTheme.typography.labelSmall)
        }
    }
}
