package com.abdo.manhwa.ui.detail

import android.os.Environment
import android.os.StatFs
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import com.abdo.manhwa.ui.theme.NeonCyan
import com.abdo.manhwa.ui.theme.rememberCoverColors
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import com.abdo.manhwa.download.SourceStore
import com.abdo.manhwa.ui.common.CoverBackdrop
import com.abdo.manhwa.ui.common.riseIn
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.abdo.manhwa.data.local.entity.ChapterEntity
import android.widget.Toast
import com.abdo.manhwa.data.repository.MangaRepository
import com.abdo.manhwa.download.DownloadCenter
import com.abdo.manhwa.ui.library.MangaSyncDialog
import com.abdo.manhwa.util.ChapterSize
import com.abdo.manhwa.util.ChapterStars
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    onAddChapters: () -> Unit,
    onOpenSource: (String) -> Unit
) {
    LaunchedEffect(mangaId) { viewModel.init(mangaId) }
    val state by viewModel.uiState.collectAsState()
    var confirmDelete by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo by remember { lazy { MangaRepository(context) } }
    val stars = remember {
        mutableStateListOf<Long>().apply { runCatching { addAll(ChapterStars.all(context)) } }
    }
    var syncOpen by remember { mutableStateOf(false) }
    var menuChapter by remember { mutableStateOf<ChapterEntity?>(null) }
    var deleteChapter by remember { mutableStateOf<ChapterEntity?>(null) }
    // التحديد المتعدد
    val selected = remember { mutableStateListOf<Long>() }
    val selectionMode = selected.isNotEmpty()
    var confirmDeleteSelected by remember { mutableStateOf(false) }
    var busyRedownload by remember { mutableStateOf(false) }

    fun redownload(chapters: List<ChapterEntity>) {
        val m = state.manga ?: return
        if (chapters.isEmpty() || busyRedownload) return
        busyRedownload = true
        Toast.makeText(context, "جارٍ فحص الموقع لإعادة تحميل ${chapters.size} فصل… قد يستغرق دقيقة", Toast.LENGTH_LONG).show()
        scope.launch {
            try {
                val n = DownloadCenter.redownloadByTitles(m.title, chapters.map { it.title })
                val msg = if (n == 0) "لم أجد هذه الفصول في موقع المصدر" else "بدأت إعادة تحميل $n فصل (يظهر التقدم في الإشعار)"
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "تعذّرت إعادة التحميل", Toast.LENGTH_LONG).show()
            } finally {
                busyRedownload = false
            }
        }
    }

    LaunchedEffect(state.isDeleted) {
        if (state.isDeleted) onBack()
    }

    // المساحة التي تشغلها فصول هذه المانهوا، ومساحة تخزين الجهاز الكلية لحساب النسبة
    val storage by produceState(initialValue = Pair(-1L, 0L), key1 = state.chapters.map { it.filePath }) {
        value = try {
            withContext(Dispatchers.IO) {
                val used = state.chapters.sumOf { ChapterSize.bytes(it.filePath) }
                val total = try { StatFs(Environment.getDataDirectory().path).totalBytes } catch (e: Exception) { 0L }
                Pair(used, total)
            }
        } catch (e: Exception) {
            Pair(0L, 0L)
        }
    }
    val storageLabel = when {
        storage.first < 0L -> "…"
        storage.first == 0L -> "0"
        else -> {
            val size = ChapterSize.format(storage.first)
            if (storage.second > 0L) {
                val pct = storage.first * 100.0 / storage.second
                size + " (" + (if (pct < 0.1) "أقل من 0.1" else String.format(Locale.US, "%.1f", pct)) + "% من مساحة الجهاز)"
            } else size
        }
    }

    val manga = state.manga
    val cover = rememberCoverColors(manga?.coverPath)

    // رابط الصفحة التي حُمّلت منها الفصول (يُعاد قراءته بعد إغلاق نافذة التحميل)
    val sourceUrl = remember(manga?.title, syncOpen) { manga?.let { SourceStore.get(context, it.title) } }
    var askSource by remember { mutableStateOf(false) }
    var sourceInput by remember { mutableStateOf("") }

    // حركات الدخول تعمل مرة واحدة عند فتح الصفحة، لا عند كل تمرير
    var intro by remember { mutableStateOf(true) }
    LaunchedEffect(manga?.id) {
        if (manga != null) {
            delay(1400)
            intro = false
        }
    }
    val sheet = cover.surface.copy(alpha = 0.88f)

    Box(modifier = Modifier.fillMaxSize().background(cover.surface)) {
    CoverBackdrop(
        coverPath = manga?.coverPath,
        surface = cover.surface,
        accent = cover.accent,
        modifier = Modifier.fillMaxWidth().height(560.dp)
    )
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(if (selectionMode) "${selected.size} محدد" else (manga?.title ?: "")) },
                navigationIcon = {
                    IconButton(onClick = { if (selectionMode) selected.clear() else onBack() }) {
                        if (selectionMode) Icon(Icons.Rounded.Close, contentDescription = "إلغاء التحديد")
                        else Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    if (selectionMode) {
                        IconButton(onClick = {
                            selected.clear()
                            selected.addAll(state.chapters.map { it.id })
                        }) { Icon(Icons.Rounded.SelectAll, contentDescription = "تحديد الكل") }
                        IconButton(onClick = {
                            redownload(state.chapters.filter { it.id in selected })
                            selected.clear()
                        }) { Icon(Icons.Rounded.Refresh, contentDescription = "إعادة تحميل المحدد") }
                        IconButton(onClick = { confirmDeleteSelected = true }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "حذف المحدد", tint = MaterialTheme.colorScheme.error)
                        }
                        return@TopAppBar
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "تعديل")
                    }
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (selectionMode) cover.surface else Color.Transparent,
                    navigationIconContentColor = Color.White,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White
                )
            )
        }
    ) { padding ->
        if (manga == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                if (!state.isLoading) Text("تعذر العثور على المانهوا", color = Color.White) else CircularProgressIndicator(color = AccentPrimary)
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .riseIn(0, intro, fromY = 70.dp)
                            .width(170.dp)
                            .height(240.dp)
                            .shadow(24.dp, RoundedCornerShape(20.dp), ambientColor = cover.glow, spotColor = cover.glow)
                            .clip(RoundedCornerShape(20.dp))
                            .background(SurfaceVariantDark)
                            .border(2.dp, cover.accent.copy(alpha = 0.8f), RoundedCornerShape(20.dp))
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
                    Spacer(modifier = Modifier.height(14.dp))
                    Column(
                        modifier = Modifier.riseIn(150, intro),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            manga.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val readCount = state.chapters.count { it.isRead }
                        Text(
                            "${state.chapters.size} فصل · تمت قراءة $readCount",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.75f)
                        )
                        Text(
                            "المساحة على الجهاز: \u2066$storageLabel\u2069",
                            style = MaterialTheme.typography.bodySmall,
                            color = cover.accent
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }

            // اللوحة الزجاجية التي تصعد من الأسفل
            item {
                Column(
                    modifier = Modifier
                        .riseIn(220, intro, fromY = 220.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                        .background(sheet)
                        .padding(start = 16.dp, end = 16.dp, top = 18.dp)
                ) {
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
                    colors = ButtonDefaults.buttonColors(containerColor = cover.accent, contentColor = cover.onAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .shadow(14.dp, RoundedCornerShape(14.dp), ambientColor = cover.glow, spotColor = cover.glow),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(if (lastChapter != null) "مواصلة – ${lastChapter.title}" else "بداية القراءة")
                }

                Spacer(modifier = Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = {
                        val url = sourceUrl
                        if (url != null) onOpenSource(url)
                        else {
                            sourceInput = ""
                            askSource = true
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = cover.container,
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("صفحة المصدر")
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { syncOpen = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, NeonCyan),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonCyan)
                ) {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تحميل الفصول")
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onAddChapters,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, cover.accent.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = cover.accent)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إضافة فصول جديدة")
                }

                Spacer(modifier = Modifier.height(20.dp))
                Text("الفصول", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(modifier = Modifier.height(8.dp))
                }
            }

            itemsIndexed(state.chapters, key = { _, c -> c.id }) { index, chapter ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(sheet)
                        .padding(horizontal = 16.dp)
                        .riseIn(420 + index.coerceAtMost(8) * 70, intro && index < 8, fromY = 0.dp, fromX = (-60).dp)
                ) {
                ChapterRow(
                    chapter = chapter,
                    accent = cover.accent,
                    container = cover.container,
                    starred = stars.contains(chapter.id),
                    selectionMode = selectionMode,
                    selected = chapter.id in selected,
                    onClick = {
                        if (selectionMode) {
                            if (chapter.id in selected) selected.remove(chapter.id) else selected.add(chapter.id)
                        } else onOpenChapter(chapter.id)
                    },
                    onLongClick = {
                        if (selectionMode) {
                            if (chapter.id in selected) selected.remove(chapter.id) else selected.add(chapter.id)
                        } else menuChapter = chapter
                    }
                )
                }
            }

            item { Box(modifier = Modifier.fillMaxWidth().height(24.dp).background(sheet)) }
        }
    }
    }

    if (askSource && manga != null) {
        AlertDialog(
            onDismissRequest = { askSource = false },
            title = { Text("رابط صفحة المصدر") },
            text = {
                Column {
                    Text("لا يوجد رابط محفوظ لهذه المانهوا. الصق رابط صفحتها مرة واحدة وسيُحفظ.")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = sourceInput,
                        onValueChange = { sourceInput = it },
                        singleLine = true,
                        placeholder = { Text("https://...") }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = sourceInput.isNotBlank(),
                    onClick = {
                        val raw = sourceInput.trim()
                        val url = if (raw.startsWith("http")) raw else "https://$raw"
                        SourceStore.put(context, manga.title, url)
                        askSource = false
                        onOpenSource(url)
                    }
                ) { Text("حفظ وفتح") }
            },
            dismissButton = { TextButton(onClick = { askSource = false }) { Text("إلغاء") } }
        )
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
                            if (isStarred) Icons.Rounded.StarBorder else Icons.Rounded.Star,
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
                    headlineContent = { Text("إعادة تحميل هذا الفصل") },
                    leadingContent = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                    modifier = Modifier.clickable {
                        redownload(listOf(chapter))
                        menuChapter = null
                    }
                )
                ListItem(
                    headlineContent = { Text("تحديد متعدد") },
                    leadingContent = { Icon(Icons.Rounded.CheckCircle, contentDescription = null) },
                    modifier = Modifier.clickable {
                        selected.clear()
                        selected.add(chapter.id)
                        menuChapter = null
                    }
                )
                ListItem(
                    headlineContent = { Text("حذف هذا الفصل", color = MaterialTheme.colorScheme.error) },
                    leadingContent = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                    modifier = Modifier.clickable {
                        deleteChapter = chapter
                        menuChapter = null
                    }
                )
            }
        }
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

    if (confirmDeleteSelected) {
        val toDelete = state.chapters.filter { it.id in selected }
        AlertDialog(
            onDismissRequest = { confirmDeleteSelected = false },
            title = { Text("حذف ${toDelete.size} فصل؟") },
            text = { Text("ستُحذف الفصول المحددة وملفاتها من الجهاز. يمكنك إعادة تحميلها لاحقاً من «تحميل الفصول».") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        toDelete.forEach {
                            repo.deleteChapterWithFiles(it)
                            ChapterStars.remove(context, it.id)
                            stars.remove(it.id)
                        }
                    }
                    selected.clear()
                    confirmDeleteSelected = false
                }) { Text("حذف", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteSelected = false }) { Text("إلغاء") } }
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
    accent: Color,
    container: Color,
    starred: Boolean,
    selectionMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(container)
            .border(1.dp, accent.copy(alpha = if (selected) 0.9f else 0.22f), RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectionMode) {
            Checkbox(checked = selected, onCheckedChange = { onClick() })
            Spacer(modifier = Modifier.width(4.dp))
        }
        if (starred) {
            Icon(Icons.Rounded.Star, contentDescription = "مميّز", tint = Color(0xFFFFC107))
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
            Icon(Icons.Rounded.CheckCircle, contentDescription = "مقروء", tint = accent)
        } else if (chapter.scrollPercent > 0f) {
            Text("${(chapter.scrollPercent * 100).toInt()}%", color = NeonCyan, style = MaterialTheme.typography.labelSmall)
        }
    }
}
