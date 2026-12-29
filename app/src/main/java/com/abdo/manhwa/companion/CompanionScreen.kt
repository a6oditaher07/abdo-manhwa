package com.abdo.manhwa.companion

import android.app.Activity
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.abdo.manhwa.ui.glass.G
import com.abdo.manhwa.ui.glass.GlassIconButton
import com.abdo.manhwa.ui.glass.glass
import com.abdo.manhwa.ui.theme.Appearance

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CompanionScreen(viewModel: CompanionViewModel, onBack: () -> Unit, onCustomize: () -> Unit) {
    val store = viewModel.store
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var settings by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf<ChatMessage?>(null) }
    val list = rememberLazyListState()

    viewModel.animator.reduceMotion = store.reduceMotion || Appearance.motion == 0
    LaunchedEffect(Unit) { viewModel.onOpen() }

    // يرفع لوحة المفاتيح محتوى هذه الشاشة فقط، ويوقف الصوت عند مغادرة التطبيق
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val window = (context as? Activity)?.window
        val oldMode = window?.attributes?.softInputMode
        @Suppress("DEPRECATION")
        window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) viewModel.stopVoice() }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            viewModel.stopVoice()
            oldMode?.let { window.setSoftInputMode(it) }
        }
    }

    LaunchedEffect(viewModel.messages.size) {
        if (viewModel.messages.isNotEmpty()) list.animateScrollToItem(viewModel.messages.lastIndex)
    }
    LaunchedEffect(viewModel.notice) {
        viewModel.notice?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show(); viewModel.notice = null }
    }

    fun submit(text: String) {
        if (!viewModel.busy) { viewModel.send(text); input = "" }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "رجوع", onBack)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(store.config.name, style = MaterialTheme.typography.titleLarge, color = androidx.compose.ui.graphics.Color.White)
                Text(
                    if (viewModel.checking) "تفحص الفصول الجديدة…" else if (viewModel.busy) "تفكر…" else "مساعدة ذكاء اصطناعي",
                    style = MaterialTheme.typography.bodySmall, color = G.Muted
                )
            }
            GlassIconButton(Icons.Rounded.Face, "تخصيص", onCustomize)
            Spacer(Modifier.width(8.dp))
            GlassIconButton(Icons.Rounded.Settings, "إعدادات المساعدة", { settings = true })
        }

        CharacterView(store.config, viewModel.animator, fullBody = false, modifier = Modifier.fillMaxWidth().weight(1f))

        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxWidth().weight(0.9f).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            items(viewModel.messages) { message ->
                Box(Modifier.fillMaxWidth(), contentAlignment = if (message.fromUser) Alignment.CenterStart else Alignment.CenterEnd) {
                    Text(
                        message.text,
                        color = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier
                            .widthIn(max = 300.dp)
                            .glass(RoundedCornerShape(18.dp), if (message.fromUser) G.RailOn else G.Card)
                            .combinedClickable(onClick = {}, onLongClick = { if (!message.fromUser) reporting = message })
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }

        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("رشّح لي مانهوا", "أين وصلت؟", "لنناقش آخر ما قرأت بدون حرق").forEach {
                AssistChip(onClick = { submit(it) }, label = { Text(it) })
            }
        }
        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input, onValueChange = { input = it.take(2000) },
                placeholder = { Text("اكتب رسالة…") }, maxLines = 3,
                shape = RoundedCornerShape(24.dp), modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            GlassIconButton(Icons.AutoMirrored.Rounded.Send, "إرسال", { submit(input) })
        }
    }

    reporting?.let { message ->
        AlertDialog(
            onDismissRequest = { reporting = null },
            title = { Text("الإبلاغ عن هذا الرد؟") },
            text = { Text("سيُخفى من المحادثة، ويُرسل نصه إلى خادمك إن كان متصلاً.") },
            confirmButton = { TextButton(onClick = { viewModel.report(message); reporting = null }) { Text("إبلاغ") } },
            dismissButton = { TextButton(onClick = { reporting = null }) { Text("إلغاء") } }
        )
    }

    if (settings) SettingsDialog(viewModel) { settings = false }
}

@Composable
private fun SettingsDialog(viewModel: CompanionViewModel, onClose: () -> Unit) {
    val store = viewModel.store
    var url by remember { mutableStateOf(store.serverUrl) }
    var token by remember { mutableStateOf(store.appToken) }

    fun save() { store.serverUrl = url; store.appToken = token }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("إعدادات المساعدة") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Toggle("تقليل الحركة", store.reduceMotion) { store.setFlag("reduceMotion", it) }
                Toggle("تذكير بالفصول الجديدة", store.reminders) { store.setFlag("reminders", it) }
                Toggle("صوت (نطق الهاتف)", store.voice) { store.setFlag("voice", it); if (!it) viewModel.stopVoice() }
                TextButton(enabled = !viewModel.checking, onClick = { viewModel.checkNewChapters(true) }) {
                    Text(if (viewModel.checking) "جارٍ الفحص…" else "افحص الفصول الآن")
                }
                OutlinedTextField(url, { url = it }, label = { Text("عنوان الخادم https://") }, singleLine = true)
                OutlinedTextField(token, { token = it }, label = { Text("رمز التطبيق APP_TOKEN") }, singleLine = true)
                Text(
                    "عند وضع خادم، تُرسل إليه رسائلك وعناوين مكتبتك ووصفها وآخر فصل لتوليد الرد. بدونه يبقى كل شيء في الهاتف.",
                    style = MaterialTheme.typography.bodySmall, color = G.Muted
                )
                TextButton(onClick = { viewModel.clearHistory() }) { Text("مسح سجل المحادثة") }
            }
        },
        confirmButton = { TextButton(onClick = { save(); onClose() }) { Text("حفظ") } },
        dismissButton = { TextButton(onClick = onClose) { Text("إغلاق") } }
    )
}

@Composable
private fun Toggle(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = value, onCheckedChange = onChange)
    }
}
