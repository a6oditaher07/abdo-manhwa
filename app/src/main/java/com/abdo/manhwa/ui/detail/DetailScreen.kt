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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.vector.ImageVector
import com.abdo.manhwa.ui.glass.*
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
    onOpenSource: (String) -> Unit,
    onLibrary: () -> Unit = {},
    onCompanion: () -> Unit = {}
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
    var multiMode by remember { mutableStateOf(false) }
    val selectionMode = multiMode || selected.isNotEmpty()
    var chapterQuery by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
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
    val lastChapter = state.chapters.find { it.id == manga?.lastReadChapterId }
    val startReading: () -> Unit = {
        val target = lastChapter?.id ?: state.chapters.firstOrNull()?.id
        if (target != null) onOpenChapter(target)
    }
    val openSource: () -> Unit = {
        val url = sourceUrl
        if (url != null) onOpenSource(url)
        else {
            sourceInput = ""
            askSource = true
        }
    }
    fun endSelection() { selected.clear(); multiMode = false }
    val visibleChapters = if (chapterQuery.isBlank()) state.chapters else state.chapters.filter { it.title.contains(chapterQuery.trim()) }
    var more by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(G.Bg)) {
        // الغلاف نفسه كبيراً خلف الصفحة بتدرج
        CoverBackdrop(coverPath = manga?.coverPath, surface = G.Bg, accent = cover.accent, modifier = Modifier.fillMaxWidth().height(460.dp))

        if (manga == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (!state.isLoading) Text("تعذر العثور على المانهوا", color = Color.White) else CircularProgressIndicator(color = AccentPrimary)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().statusBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = RailSpace, top = 8.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(
                        Modifier.fillMaxWidth().glass(RoundedCornerShape(22.dp), Color(0x99434853)).padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { if (selectionMode) endSelection() else onBack() }) {
                            Icon(if (selectionMode) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                        }
                        Text(
                            if (selectionMode) "${selected.size} محدد" else "تفاصيل المانهوا",
                            color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f), maxLines = 1
                        )
                        if (selectionMode) {
                            IconButton(onClick = { selected.clear(); selected.addAll(state.chapters.map { it.id }) }) {
                                Icon(Icons.Rounded.SelectAll, contentDescription = "تحديد الكل", tint = Color.White)
                            }
                        } else {
                            IconButton(onClick = { syncOpen = true }) { Icon(Icons.Rounded.Refresh, contentDescription = "تحميل الفصول", tint = Color.White) }
                            IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, contentDescription = "حذف المانهوا", tint = Color.White) }
                            Box {
                                IconButton(onClick = { more = true }) { Icon(Icons.Rounded.MoreVert, contentDescription = "المزيد", tint = Color.White) }
                                DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                                    DropdownMenuItem(text = { Text("تعديل") }, onClick = { more = false; onEdit() })
                                    DropdownMenuItem(text = { Text("صفحة المصدر") }, onClick = { more = false; openSource() })
                                    DropdownMenuItem(text = { Text("تحميل الفصول") }, onClick = { more = false; syncOpen = true })
                                    DropdownMenuItem(text = { Text("إضافة فصول جديدة") }, onClick = { more = false; onAddChapters() })
                                }
                            }
                        }
                    }
                }
                item {
                    // الغلاف على اليمين والاسم بجانبه
                    Row(Modifier.fillMaxWidth().padding(top = 70.dp), verticalAlignment = Alignment.Bottom) {
                        AsyncImage(
                            model = manga.coverPath, contentDescription = null, contentScale = ContentScale.Crop,
                            modifier = Modifier.riseIn(0, intro, fromY = 70.dp).size(width = 120.dp, height = 172.dp)
                                .shadow(20.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).background(G.Card)
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            manga.title, color = Color.White, style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold, maxLines = 4, modifier = Modifier.weight(1f).riseIn(120, intro)
                        )
                    }
                }
                item {
                    val read = state.chapters.count { it.isRead }
                    Row(Modifier.riseIn(180, intro), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatChip("المقروء:", "\u2066$read / ${state.chapters.size}\u2069", Modifier.weight(1f)) {
                            LinearProgressIndicator(
                                progress = { if (state.chapters.isEmpty()) 0f else read / state.chapters.size.toFloat() },
                                modifier = Modifier.padding(top = 4.dp).fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                                color = Color(0xFF6FC7D2), trackColor = Color(0xFF545D6E)
                            )
                        }
                        StatChip("الحجم:", "\u2066$storageLabel\u2069", Modifier.weight(1f))
                    }
                }
                item {
                    Row(
                        Modifier.riseIn(240, intro).fillMaxWidth().height(58.dp)
                            .shadow(18.dp, RoundedCornerShape(18.dp), ambientColor = Color(0xFF89C5E1), spotColor = Color(0xFF89C5E1))
                            .clip(RoundedCornerShape(18.dp)).background(G.Accent)
                            .clickable(enabled = state.chapters.isNotEmpty(), onClick = startReading),
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = G.Ink)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (lastChapter != null) "مواصلة – ${lastChapter.title}" else "بداية القراءة",
                            color = G.Ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, maxLines = 1
                        )
                    }
                }
                item {
                    // زرّا المصدر ظاهران دائماً: فحص وتحميل الفصول، وفتح صفحة المانهوا في الموقع
                    Row(Modifier.riseIn(270, intro).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SourceButton(Icons.Rounded.CloudDownload, "تحميل الفصول", G.Teal, Modifier.weight(1f)) { syncOpen = true }
                        SourceButton(Icons.Rounded.OpenInBrowser, "صفحة المصدر", G.Violet, Modifier.weight(1f)) { openSource() }
                    }
                }
                if (manga.description.isNotBlank()) {
                    item {
                        Column(Modifier.riseIn(300, intro).fillMaxWidth().glass(color = Color(0xE6242D3C)).padding(18.dp)) {
                            Text("النبذة", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(manga.description, color = Color(0xFFC3C9D9), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                item {
                    Column {
                        Text("الفصول (${state.chapters.size})", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 8.dp, bottom = 8.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ToolChip(Icons.Rounded.CheckBox, "تحديد متعدد", G.Teal) { if (selectionMode) endSelection() else multiMode = true }
                            ToolChip(Icons.Rounded.Refresh, "إعادة تحميل", G.Teal) {
                                if (selected.isEmpty()) { multiMode = true }
                                else { redownload(state.chapters.filter { it.id in selected }); endSelection() }
                            }
                            ToolChip(Icons.Rounded.Delete, "حذف", G.Red) { if (selected.isEmpty()) multiMode = true else confirmDeleteSelected = true }
                            ToolChip(Icons.Rounded.Search, "بحث", G.Muted) { searching = !searching; if (!searching) chapterQuery = "" }
                        }
                        if (searching) {
                            OutlinedTextField(
                                value = chapterQuery, onValueChange = { chapterQuery = it }, singleLine = true,
                                placeholder = { Text("ابحث في الفصول") }, shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                            )
                        }
                    }
                }
                itemsIndexed(visibleChapters, key = { _, c -> c.id }) { index, chapter ->
                    fun toggle() { if (chapter.id in selected) selected.remove(chapter.id) else selected.add(chapter.id) }
                    Box(Modifier.riseIn(360 + index.coerceAtMost(8) * 70, intro && index < 8, fromY = 0.dp, fromX = (-60).dp)) {
                        ChapterRow(
                            chapter = chapter,
                            starred = stars.contains(chapter.id),
                            selectionMode = selectionMode,
                            selected = chapter.id in selected,
                            current = chapter.id == manga.lastReadChapterId,
                            onClick = { if (selectionMode) toggle() else onOpenChapter(chapter.id) },
                            onLongClick = { if (selectionMode) toggle() else menuChapter = chapter }
                        )
                    }
                }
            }
        }

        SideRail(RailItem.Library) { target ->
            when (target) {
                RailItem.Home -> onBack()
                RailItem.Companion_ -> onCompanion()
                else -> onLibrary()
            }
        }

        GlassBottomBar(
            librarySelected = false,
            onLibrary = onLibrary,
            onContinue = startReading,
            onAdd = onAddChapters,
            addLabel = "إضافة فصول",
            modifier = Modifier.align(Alignment.BottomCenter)
        )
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
                    multiMode = false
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
private fun SourceButton(icon: ImageVector, label: String, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier.height(52.dp).glass(shape, Color(0xE6242D3C)).border(1.dp, tint.copy(alpha = 0.7f), shape).clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun StatChip(label: String, value: String, modifier: Modifier = Modifier, extra: @Composable () -> Unit = {}) {
    Column(modifier.glass(color = Color(0xD92C3544)).padding(horizontal = 14.dp, vertical = 10.dp)) {
        Text(label, color = G.Muted, style = MaterialTheme.typography.bodySmall)
        Text(value, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 2)
        extra()
    }
}

@Composable
private fun ToolChip(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Row(
        Modifier.glass(RoundedCornerShape(12.dp), Color(0xFF1A2334)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun ChapterRow(
    chapter: ChapterEntity,
    starred: Boolean,
    selectionMode: Boolean,
    selected: Boolean,
    current: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    val marked = selected || (!selectionMode && current)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (marked) Color(0xFF283A49) else G.Card)
            .then(if (marked) Modifier.border(1.5.dp, G.Accent, shape) else Modifier.border(1.dp, Color(0x1CFFFFFF), shape))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val filled = if (selectionMode) selected else chapter.isRead
        Icon(
            if (filled) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null, tint = if (filled) G.Teal else Color(0xFF7D869C)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(chapter.title, color = Color.White, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            val size = rememberChapterSizeText(chapter.filePath)
            val status = when {
                chapter.isRead -> "مقروء"
                chapter.scrollPercent > 0f -> "${(chapter.scrollPercent * 100).toInt()}%"
                else -> "غير مقروء"
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(status, color = if (chapter.isRead) G.Teal else Color(0xFF8F97AD), style = MaterialTheme.typography.bodySmall)
                if (size.isNotEmpty()) Text("\u2066$size\u2069", color = Color(0xFF8F97AD), style = MaterialTheme.typography.bodySmall)
            }
        }
        if (starred) Icon(Icons.Rounded.Star, contentDescription = "مميّز", tint = G.Star)
    }
}
