package com.abdo.manhwa.ui.downloads

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import com.abdo.manhwa.ui.glass.*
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.abdo.manhwa.data.local.entity.MangaEntity
import com.abdo.manhwa.data.repository.MangaRepository
import com.abdo.manhwa.data.repository.normalizeTitleKey
import com.abdo.manhwa.download.DlStatus
import com.abdo.manhwa.download.DlTask
import com.abdo.manhwa.download.DownloadCenter
import com.abdo.manhwa.ui.common.StripedProgress
import com.abdo.manhwa.ui.common.riseIn
import com.abdo.manhwa.ui.theme.*
import com.abdo.manhwa.util.ChapterSize
import com.abdo.manhwa.util.ChapterStars
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** مانهوا واحدة في مركز التحميلات: مهام التحميل + ما هو محفوظ على الجهاز */
private data class Group(
    val key: String,
    val title: String,
    val manga: MangaEntity?,
    val tasks: List<DlTask>,
    val chapters: Int,
    val bytes: Long
)

private data class Stored(val chapters: Int, val bytes: Long)

private val Palette = listOf(NeonCyan, AccentPrimary, AccentPrimaryVariant, SuccessColor, Color(0xFFFFC107))

private fun DlTask.isRunning() = status == DlStatus.DOWNLOADING || status == DlStatus.EXTRACTING

private fun DlTask.fraction() = if (status == DlStatus.DONE) 1f else percent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(repository: MangaRepository, onBack: () -> Unit, onOpenDetail: (Long) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tasks by DownloadCenter.tasks.collectAsState()
    val collecting by DownloadCenter.collecting.collectAsState()
    val library by remember { repository.observeLibrary() }.collectAsState(initial = emptyList())
    var version by remember { mutableStateOf(0) }
    var expanded by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf<Group?>(null) }

    // حجم كل مانهوا على الجهاز (يُعاد حسابه بعد اكتمال فصل أو بعد الحذف)
    val doneCount = tasks.count { it.status == DlStatus.DONE }
    val stored by produceState(emptyMap<Long, Stored>(), library, doneCount, version) {
        value = withContext(Dispatchers.IO) {
            library.associate { manga ->
                val chapters = repository.getChapters(manga.id)
                manga.id to Stored(chapters.size, chapters.sumOf { ChapterSize.bytes(it.filePath) })
            }
        }
    }

    val byTitle = tasks.groupBy { normalizeTitleKey(it.mangaTitle) }
    val libraryKeys = library.map { normalizeTitleKey(it.title) }.toSet()
    val groups = (library.map { manga ->
        val key = normalizeTitleKey(manga.title)
        val s = stored[manga.id]
        Group(key, manga.title, manga, byTitle[key].orEmpty(), s?.chapters ?: 0, s?.bytes ?: 0L)
    } + byTitle.filterKeys { it !in libraryKeys }.map { (key, list) ->
        Group(key, list.first().mangaTitle, null, list, 0, 0L)
    })
        .filter { it.tasks.isNotEmpty() || it.chapters > 0 }
        .sortedWith(
            compareByDescending<Group> { g -> g.tasks.any { it.status != DlStatus.DONE } }
                .thenByDescending { it.bytes }
        )
    val totalBytes = groups.sumOf { it.bytes }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("التحميلات", fontWeight = FontWeight.Black) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Overview(tasks, collecting) }

            if (totalBytes > 0L) {
                item { StorageBar(groups, totalBytes) }
            }

            if (groups.isEmpty()) {
                item {
                    Text(
                        "لا توجد تحميلات بعد. حمّل فصولاً من المتصفح وستظهر هنا.",
                        color = OnSurfaceMuted,
                        modifier = Modifier.padding(top = 24.dp)
                    )
                }
            }

            if (groups.isNotEmpty()) {
                item { Text("المهام الجارية والمحفوظة (${groups.size})", color = Color.White, style = MaterialTheme.typography.titleMedium) }
            }

            itemsIndexed(groups, key = { _, g -> g.key }) { index, group ->
                GroupCard(
                    group = group,
                    color = Palette[index % Palette.size],
                    expanded = expanded == group.key,
                    onToggle = { expanded = if (expanded == group.key) null else group.key },
                    onOpen = { group.manga?.let { onOpenDetail(it.id) } },
                    onDelete = { confirmDelete = group },
                    modifier = Modifier.riseIn(120 + index.coerceAtMost(6) * 90)
                )
            }
        }
    }

    confirmDelete?.let { group ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("حذف فصول \"${group.title}\"؟") },
            text = { Text("ستُحذف كل الفصول المحفوظة وملفاتها (${ChapterSize.format(group.bytes)}). تبقى المانهوا في المكتبة ويمكنك تحميلها من جديد.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = null
                    val manga = group.manga ?: return@TextButton
                    group.tasks.forEach { DownloadCenter.cancel(it.key) }
                    scope.launch {
                        repository.getChapters(manga.id).forEach {
                            repository.deleteChapterWithFiles(it)
                            ChapterStars.remove(context, it.id)
                        }
                        repository.getManga(manga.id)?.let {
                            repository.updateMangaInfo(it.copy(lastReadChapterId = null, lastReadScrollPercent = 0f), null)
                        }
                        version++
                    }
                }) { Text("حذف", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("إلغاء") } }
        )
    }
}

/** الحلقة الإجمالية وأزرار التحكم بالطابور */
@Composable
private fun Overview(tasks: List<DlTask>, collecting: String?) {
    val total = if (tasks.isEmpty()) 0f else tasks.map { it.fraction() }.sum() / tasks.size
    val shown by animateFloatAsState(total, tween(700), label = "total")
    val done = tasks.count { it.status == DlStatus.DONE }
    val running = tasks.any { it.isRunning() || it.status == DlStatus.QUEUED }
    val resumable = tasks.any { it.status == DlStatus.PAUSED || it.status == DlStatus.FAILED }

    Row(
        modifier = Modifier
            .riseIn()
            .fillMaxWidth()
            .glass(RoundedCornerShape(24.dp), G.Card.copy(alpha = 0.92f))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(104.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 10.dp.toPx()
                val inset = Offset(stroke / 2, stroke / 2)
                val arc = Size(size.width - stroke, size.height - stroke)
                drawArc(Color.White.copy(alpha = 0.1f), 0f, 360f, false, inset, arc, style = Stroke(stroke))
                drawArc(AccentPrimary, -90f, 360f * shown, false, inset, arc, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            Text("${(shown * 100).toInt()}%", color = Color.White, style = MaterialTheme.typography.titleLarge)
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                when {
                    collecting != null -> "جارٍ جمع فصول $collecting"
                    running -> "يتم التحميل"
                    resumable -> "متوقف"
                    else -> "لا يوجد تحميل جارٍ"
                },
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2
            )
            Text("$done مكتمل من ${tasks.size}", color = OnSurfaceMuted, style = MaterialTheme.typography.bodySmall)
            Row {
                if (running) TextButton(onClick = { DownloadCenter.pauseAll() }) { Text("إيقاف الكل", color = NeonCyan) }
                if (resumable) TextButton(onClick = { DownloadCenter.resumeAll() }) { Text("استئناف الكل", color = NeonCyan) }
                if (done > 0) TextButton(onClick = { DownloadCenter.clearFinished() }) { Text("مسح المكتمل", color = OnSurfaceMuted) }
            }
        }
    }
}

@Composable
private fun StorageBar(groups: List<Group>, totalBytes: Long) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val grow by animateFloatAsState(if (started) 1f else 0f, tween(1200), label = "grow")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(20.dp), G.Card.copy(alpha = 0.92f))
            .padding(16.dp)
    ) {
        Text(
            "المساحة المستخدمة: \u2066${ChapterSize.format(totalBytes)}\u2069",
            color = Color.White,
            style = MaterialTheme.typography.titleSmall
        )
        Spacer(modifier = Modifier.height(8.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(9.dp))) {
            var x = 0f
            groups.forEachIndexed { index, g ->
                val w = size.width * (g.bytes.toFloat() / totalBytes) * grow
                drawRect(Palette[index % Palette.size], Offset(x, 0f), Size(w, size.height))
                x += w
            }
        }
    }
}

@Composable
private fun GroupCard(
    group: Group,
    color: Color,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pending = group.tasks.filter { it.status != DlStatus.DONE }
    val failed = pending.count { it.status == DlStatus.FAILED }
    val current = pending.firstOrNull { it.isRunning() }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(if (current != null) Color(0xFF283449) else G.Card)
            .border(
                if (current != null) 2.dp else 1.dp,
                if (current != null) Brush.horizontalGradient(listOf(Color(0xFF54A9BD), Color(0xFF8A6FD0))) else SolidColor(G.Line),
                RoundedCornerShape(22.dp)
            )
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(width = 46.dp, height = 64.dp).clip(RoundedCornerShape(10.dp)).background(color)
            ) {
                group.manga?.coverPath?.let {
                    AsyncImage(model = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(group.title, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${group.chapters} فصل محفوظ · \u2066${ChapterSize.format(group.bytes)}\u2069",
                    color = OnSurfaceMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                if (current != null) {
                    Text(
                        if (current.status == DlStatus.EXTRACTING) "${current.chapterTitle} · جارٍ التجهيز…"
                        else "${current.chapterTitle} · ${current.done}/${current.total} صورة",
                        color = color,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1
                    )
                } else if (pending.isNotEmpty()) {
                    Text(
                        if (failed > 0) "$failed فشل من ${pending.size}" else "${pending.size} في الانتظار أو متوقف",
                        color = if (failed > 0) ErrorColor else color,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            if (pending.any { it.isRunning() || it.status == DlStatus.QUEUED }) {
                IconButton(onClick = { pending.forEach { DownloadCenter.pause(it.key) } }) {
                    Icon(Icons.Rounded.Pause, contentDescription = "إيقاف", tint = Color.White)
                }
            } else if (pending.isNotEmpty()) {
                IconButton(onClick = { pending.forEach { DownloadCenter.resume(it.key) } }) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "استئناف", tint = Color.White)
                }
            }
            Icon(
                if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "طيّ" else "توسيع",
                tint = Color.White
            )
        }

        if (group.tasks.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            StripedProgress(
                progress = group.tasks.map { it.fraction() }.sum() / group.tasks.size,
                color = color,
                moving = current != null
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 8.dp)) {
                pending.take(30).forEach { TaskRow(it) }
                if (pending.size > 30) {
                    Text("و${pending.size - 30} فصل آخر في الطابور", color = OnSurfaceMuted, style = MaterialTheme.typography.bodySmall)
                }
                if (group.manga != null) {
                    Row {
                        TextButton(onClick = onOpen) { Text("فتح المانهوا", color = NeonCyan) }
                        if (group.chapters > 0) {
                            TextButton(onClick = onDelete) { Text("حذف الفصول", color = ErrorColor) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskRow(task: DlTask) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(task.chapterTitle, color = Color.White, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            Text(
                when (task.status) {
                    DlStatus.QUEUED -> "في الانتظار"
                    DlStatus.EXTRACTING -> "جارٍ التجهيز…"
                    DlStatus.DOWNLOADING -> "${task.done}/${task.total} صورة"
                    DlStatus.PAUSED -> "متوقف"
                    DlStatus.FAILED -> task.error ?: "فشل التحميل"
                    DlStatus.DONE -> "مكتمل"
                },
                color = if (task.status == DlStatus.FAILED) ErrorColor else OnSurfaceMuted,
                style = MaterialTheme.typography.labelSmall
            )
            if (task.status == DlStatus.FAILED && task.canForce) {
                TextButton(onClick = { DownloadCenter.forceDownload(task.key) }) { Text("تحميل على أي حال", color = NeonCyan) }
            }
        }
        if (task.status == DlStatus.PAUSED || task.status == DlStatus.FAILED) {
            IconButton(onClick = { DownloadCenter.resume(task.key) }) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "استئناف", tint = NeonCyan)
            }
        } else {
            IconButton(onClick = { DownloadCenter.pause(task.key) }) {
                Icon(Icons.Rounded.Pause, contentDescription = "إيقاف", tint = Color.White)
            }
        }
        IconButton(onClick = { DownloadCenter.cancel(task.key) }) {
            Icon(Icons.Rounded.Close, contentDescription = "إلغاء", tint = OnSurfaceMuted)
        }
    }
}
