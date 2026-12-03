package com.abdo.manhwa.ui.library

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.abdo.manhwa.data.local.entity.MangaEntity
import com.abdo.manhwa.data.repository.normalizeTitleKey
import com.abdo.manhwa.download.DlStatus
import com.abdo.manhwa.download.DownloadCenter
import com.abdo.manhwa.download.SourceStore
import com.abdo.manhwa.download.SyncInfo
import kotlinx.coroutines.CancellationException

private enum class SyncPhase { AskUrl, Checking, Result, Error }

/**
 * نافذة «تحميل الفصول» للمانهوا: تتتبّع رابط الموقع المحفوظ، تفحص صفحة المانهوا،
 * وتعرض عدد الفصول (الكلي / المحمّلة / المتبقية) مع تحميل فردي لكل فصل متبقٍ أو تحميل الكل،
 * وتكشف الفصول الناقصة (صورها قليلة) وتعيد تحميلها.
 */
@Composable
fun MangaSyncDialog(manga: MangaEntity, onDismiss: () -> Unit) {
    val context = LocalContext.current

    var source by remember { mutableStateOf(SourceStore.get(context, manga.title)) }
    var input by remember { mutableStateOf(source.orEmpty()) }
    var phase by remember { mutableStateOf(if (source == null) SyncPhase.AskUrl else SyncPhase.Checking) }
    var info by remember { mutableStateOf<SyncInfo?>(null) }
    var error by remember { mutableStateOf("") }
    var attempt by remember { mutableIntStateOf(0) }
    // Selected chapters for multi-download
    var selectedChapters by remember { mutableStateSetOf<String>() }

    val tasks by DownloadCenter.tasks.collectAsState()
    val key = normalizeTitleKey(manga.title)
    val mine = tasks.filter { normalizeTitleKey(it.mangaTitle) == key }
    val activeNow = mine.count {
        it.status == DlStatus.QUEUED || it.status == DlStatus.EXTRACTING || it.status == DlStatus.DOWNLOADING
    }
    val doneNow = mine.count { it.status == DlStatus.DONE }
    val failedNow = mine.count { it.status == DlStatus.FAILED }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    fun copyReport() {
        val text = DownloadCenter.report.value.ifBlank { "لا يوجد تقرير بعد" } +
            "\nالمصدر: ${source.orEmpty()}\nالخطأ: $error"
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("abdo-sync", text))
        Toast.makeText(context, "تم نسخ التقرير", Toast.LENGTH_SHORT).show()
    }

    // الفحص يُلغى تلقائياً عند إغلاق النافذة (الصفحة المخفية تُنظَّف)
    LaunchedEffect(source, attempt) {
        val url = source ?: return@LaunchedEffect
        phase = SyncPhase.Checking
        try {
            val result = DownloadCenter.checkManga(manga.title, url)
            SourceStore.put(context, manga.title, url)
            info = result
            phase = SyncPhase.Result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "تعذّر فحص الموقع"
            phase = SyncPhase.Error
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(manga.title, maxLines = 2) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                when (phase) {
                    SyncPhase.AskUrl -> {
                        Text("لم أعثر على موقع هذه المانهوا. الصق رابط صفحة المانهوا نفسها (التي فيها قائمة الفصول) وسأتذكره.")
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = input,
                            onValueChange = { input = it },
                            singleLine = true,
                            placeholder = { Text("https://…") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    SyncPhase.Checking -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                            Spacer(Modifier.width(14.dp))
                            Text("جارٍ فحص الموقع وجمع الفصول… قد يستغرق دقيقة")
                        }
                        source?.let {
                            Spacer(Modifier.height(10.dp))
                            Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                        }
                    }

                    SyncPhase.Error -> {
                        Text(error, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(8.dp))
                        source?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2) }
                        Spacer(Modifier.height(8.dp))
                        Row {
                            TextButton(onClick = { phase = SyncPhase.AskUrl }) { Text("تغيير الرابط") }
                            TextButton(onClick = { copyReport() }) { Text("نسخ التقرير") }
                        }
                    }

                    SyncPhase.Result -> {
                        val r = info
                        if (r != null) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                StatBox("الكلي", r.total)
                                StatBox("المحمّلة", r.downloaded)
                                StatBox("المتبقية", r.missing.size)
                            }

                            if (activeNow > 0 || doneNow > 0 || failedNow > 0) {
                                Spacer(Modifier.height(12.dp))
                                LinearProgressIndicator(
                                    progress = { doneNow.toFloat() / mine.size.coerceAtLeast(1) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "اكتمل $doneNow من ${mine.size}" +
                                        (if (activeNow > 0) " · جارٍ التحميل" else "") +
                                        (if (failedNow > 0) " · فشل $failedNow" else ""),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (failedNow > 0 && activeNow == 0) {
                                    TextButton(onClick = {
                                        mine.filter { it.status == DlStatus.FAILED }.forEach { DownloadCenter.resume(it.key) }
                                    }) { Text("إعادة محاولة الفاشلة ($failedNow)") }
                                }
                            } else if (r.missing.isEmpty() && r.suspicious.isEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                Text("كل الفصول محمّلة ✓", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                            }

                            if (r.missing.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Text("الفصول المتبقية (اضغط للتحميل الفردي):", style = MaterialTheme.typography.labelMedium)
                                LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                                    items(r.missing, key = { it.url }) { ch ->
                                        val t = mine.firstOrNull { it.key == ch.url.substringBefore('#') }
                                        // Track selection for multi-download
                                        val isSelected = selectedChapters.contains(ch.url)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                ch.title,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            // Selection checkbox
                                            val checkbox = Checkbox(
                                                checked = isSelected,
                                                onClick = {
                                                    if (isSelected) {
                                                        selectedChapters.remove(ch.url)
                                                    } else {
                                                        selectedChapters.add(ch.url)
                                                    }
                                                }
                                            )
                                            when {
                                                t == null -> IconButton(onClick = {
                                                    ensureNotificationPermission()
                                                    // If not selecting, download individually
                                                    if (!isSelected) {
                                                        DownloadCenter.downloadChapters(manga.title, r, listOf(ch))
                                                    }
                                                }) { Icon(Icons.Filled.Download, contentDescription = "تحميل") }

                                                t.status == DlStatus.DONE ->
                                                    Icon(Icons.Filled.CheckCircle, contentDescription = "تم", tint = MaterialTheme.colorScheme.primary)

                                                t.status == DlStatus.FAILED -> IconButton(onClick = {
                                                    DownloadCenter.resume(t.key)
                                                }) { Icon(Icons.Filled.Refresh, contentDescription = "إعادة", tint = MaterialTheme.colorScheme.error) }

                                                t.status == DlStatus.PAUSED ->
                                                    Text("متوقف", style = MaterialTheme.typography.labelSmall)

                                                else -> Text(
                                                    if (t.status == DlStatus.DOWNLOADING) "${(t.percent * 100).toInt()}%" else "…",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Multi-download button for selected chapters
                            if (selectedChapters.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                TextButton(onClick = {
                                    ensureNotificationPermission()
                                    val selectedList = r.missing.filter { m -> selectedChapters.contains(m.url) }
                                    if (selectedList.isNotEmpty()) {
                                        DownloadCenter.downloadChapters(manga.title, r, selectedList)
                                        selectedChapters.clear()
                                        Toast.makeText(context, "بدأ تحميل ${selectedList.size} فصل محدد", Toast.LENGTH_SHORT).show()
                                    }
                                }) { Text("تحميل ${selectedChapters.size} فصل محدد") }
                            }

                            if (r.suspicious.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    "فصول يبدو أنها ناقصة (صورها قليلة جداً): ${r.suspicious.size}",
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    r.suspicious.take(6).joinToString("، ") { it.title } +
                                        if (r.suspicious.size > 6) "…" else "",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (activeNow == 0) {
                                    TextButton(onClick = {
                                        ensureNotificationPermission()
                                        DownloadCenter.redownloadSuspicious(manga.title, r)
                                        Toast.makeText(context, "بدأت إعادة تحميل ${r.suspicious.size} فصل", Toast.LENGTH_SHORT).show()
                                    }) { Text("إعادة تحميل الفصول الناقصة") }
                                }
                            }

                            Spacer(Modifier.height(6.dp))
                            Row {
                                TextButton(onClick = { phase = SyncPhase.AskUrl }) { Text("تغيير رابط المصدر") }
                                TextButton(onClick = { copyReport() }) { Text("نسخ التقرير") }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            when (phase) {
                SyncPhase.AskUrl -> TextButton(
                    enabled = input.isNotBlank(),
                    onClick = {
                        val t = input.trim()
                        source = if (t.contains("://")) t else "https://$t"
                        attempt++
                    }
                ) { Text("فحص") }

                SyncPhase.Error -> TextButton(onClick = { attempt++ }) { Text("إعادة المحاولة") }

                SyncPhase.Result -> {
                    val r = info
                    val pending = r?.missing?.filter { m -> mine.none { it.key == m.url.substringBefore('#') } }.orEmpty()
                    if (r != null && pending.isNotEmpty()) {
                        TextButton(onClick = {
                            ensureNotificationPermission()
                            DownloadCenter.downloadChapters(manga.title, r, pending)
                            Toast.makeText(context, "بدأ تحميل ${pending.size} فصل بالترتيب", Toast.LENGTH_SHORT).show()
                        }) { Text("تحميل الكل (${pending.size})") }
                    }
                }

                SyncPhase.Checking -> {}
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } }
    )
}

@Composable
private fun StatBox(label: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), style = MaterialTheme.typography.headlineMedium)
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}
