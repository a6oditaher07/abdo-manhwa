package com.abdo.manhwa.ui.reader

import android.annotation.SuppressLint
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.WindowManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.ui.graphics.vector.ImageVector
import com.abdo.manhwa.ui.glass.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.abdo.manhwa.data.local.entity.ChapterEntity
import com.abdo.manhwa.ui.theme.AccentPrimary
import com.abdo.manhwa.util.findActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.util.Locale

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    mangaId: Long,
    chapterId: Long,
    onBack: () -> Unit,
    onNavigateToChapter: (Long) -> Unit,
    onOpenLibrary: () -> Unit = {},
    onOpenDetail: () -> Unit = {},
    onOpenDownloads: () -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    val state by viewModel.state.collectAsState()
    val brightness by viewModel.brightness.collectAsState(initial = -1f)
    val eyeComfort by viewModel.eyeComfort.collectAsState(initial = false)
    val keepScreenOn by viewModel.keepScreenOn.collectAsState(initial = true)
    val orientationLock by viewModel.orientationLock.collectAsState(initial = 0)

    var webViewRef by remember { mutableStateOf<ManhwaWebView?>(null) }
    var showChapterList by remember { mutableStateOf(false) }
    var chapterListData by remember { mutableStateOf<List<ChapterEntity>>(emptyList()) }
    var loadError by remember { mutableStateOf(false) }

    // ───── إعدادات القراءة (تُحفظ وتُطبَّق مباشرة على الصفحة) ─────
    remember { ReaderPrefs.init(context); true }
    val readerSettings by ReaderPrefs.settings.collectAsState()
    var showSettings by remember { mutableStateOf(false) }
    var autoOn by remember { mutableStateOf(false) }
    var pageText by remember { mutableStateOf("") }

    // ───── قفل أدوات التحكم: يخفي كل الأشرطة والأزرار ويمنع ظهورها باللمس العادي ─────
    var isLocked by remember { mutableStateOf(false) }
    var showUnlockHint by remember { mutableStateOf(false) }

    // ───── شريط تمرير الموضع داخل الفصل الظاهر (نسبة مئوية) ─────
    var sliderPercent by remember { mutableStateOf(0f) }
    var isDraggingSlider by remember { mutableStateOf(false) }

    val barsVisible = state.controlsVisible && !isLocked

    // لون التمييز يُمرَّر لصفحة الويب لتلوين الفاصل بين الفصول
    val accentHex = remember { String.format(Locale.US, "#%06X", 0xFFFFFF and AccentPrimary.toArgb()) }

    /** يحمّل الفصل التالي مسبقاً ويضيفه أسفل الفصل الأخير داخل نفس صفحة التمرير */
    fun appendNext(lastChapterId: Long) {
        val wv = webViewRef ?: return
        val next = viewModel.nextExistingChapter(lastChapterId)
        if (next == null) {
            wv.evaluateJavascript("window.__abdoNoMore && window.__abdoNoMore();", null)
        } else {
            val url = Uri.fromFile(File(next.filePath)).toString()
            wv.evaluateJavascript(
                "window.__abdoAppend && window.__abdoAppend(" +
                    "${next.id}, ${JSONObject.quote(next.title)}, ${JSONObject.quote(url)});",
                null
            )
        }
    }

    /**
     * الانتقال إلى فصل: إن كان موجوداً في السلسلة المتصلة نقفز إليه فوراً بلا إعادة تحميل،
     * وإلا نبدأ سلسلة جديدة من ذلك الفصل.
     */
    fun goToChapter(id: Long) {
        loadError = false
        val wv = webViewRef
        if (wv == null) {
            viewModel.loadChapter(mangaId, id)
            return
        }
        wv.evaluateJavascript("window.__abdoGoto ? window.__abdoGoto($id) : false") { result ->
            if (result != "true") viewModel.loadChapter(mangaId, id)
        }
    }

    fun handleCenterTap() {
        if (isLocked) {
            if (showUnlockHint) {
                isLocked = false
                showUnlockHint = false
            } else {
                showUnlockHint = true
                scope.launch {
                    delay(2200)
                    showUnlockHint = false
                }
            }
        } else {
            viewModel.toggleControls()
        }
    }

    val bridge = remember {
        ReaderJsBridge(
            onVisible = { id -> viewModel.onChapterVisible(id) },
            onProgress = { id, percent ->
                if (id == viewModel.state.value.chapter?.id && !isDraggingSlider) sliderPercent = percent
                viewModel.reportProgress(id, percent)
            },
            onFinished = { id -> viewModel.onChapterFinished(id) },
            onNeedNext = { lastId -> appendNext(lastId) },
            chapterPathProvider = { id -> viewModel.chapterPath(id) }
        )
    }

    LaunchedEffect(mangaId, chapterId) {
        viewModel.loadChapter(mangaId, chapterId)
    }

    // عند أي تحميل كامل جديد يرجع شريط الموضع للبداية
    LaunchedEffect(state.loadToken) {
        sliderPercent = 0f
    }

    // ───── الوضع الغامر (Immersive): إخفاء شريط الحالة وشريط التنقل ─────
    DisposableEffect(Unit) {
        val window = activity?.window
        if (window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val controller = WindowInsetsControllerCompat(window, view)
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        onDispose {
            if (window != null) {
                WindowCompat.setDecorFitsSystemWindows(window, true)
                WindowInsetsControllerCompat(window, view).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // ───── إبقاء الشاشة مضاءة حسب تفضيل المستخدم ─────
    DisposableEffect(keepScreenOn) {
        val window = activity?.window
        if (keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // ───── قفل اتجاه الشاشة ─────
    DisposableEffect(orientationLock) {
        activity?.requestedOrientation = when (orientationLock) {
            1 -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            2 -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // ───── السطوع الخاص بالتطبيق فقط (لا يغيّر سطوع النظام العام) ─────
    DisposableEffect(brightness) {
        val window = activity?.window
        val layoutParams = window?.attributes
        layoutParams?.screenBrightness = if (brightness < 0f) WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE else brightness
        if (layoutParams != null) window.attributes = layoutParams
        onDispose {
            val lp = window?.attributes
            lp?.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            if (lp != null) window?.attributes = lp
        }
    }

    // ───── تطبيق إعدادات القراءة فور تغييرها ─────
    LaunchedEffect(readerSettings) {
        webViewRef?.evaluateJavascript(ReaderStyle.script(readerSettings), null)
        if (autoOn) {
            webViewRef?.evaluateJavascript(
                "window.__abdoAuto && window.__abdoAuto(${ReaderStyle.AUTO_SPEEDS[readerSettings.autoScrollSpeed.coerceIn(0, 4)]});",
                null
            )
        }
    }

    // ───── رقم الصفحة الحالية وحالة التمرير التلقائي (يتوقف عند لمس الشاشة) ─────
    LaunchedEffect(webViewRef) {
        while (true) {
            webViewRef?.evaluateJavascript(
                "(window.__abdoPage ? window.__abdoPage() : '') + '|' + (window.__abdoAutoOn ? window.__abdoAutoOn() : 0)"
            ) { raw ->
                val value = raw?.trim('"') ?: ""
                val parts = value.split('|')
                pageText = parts.getOrNull(0) ?: ""
                autoOn = parts.getOrNull(1) == "1"
            }
            delay(700)
        }
    }

    // ───── إخفاء الأدوات تلقائياً بعد المدة المختارة ─────
    LaunchedEffect(state.controlsVisible, readerSettings.hideToolsSec, showSettings, isLocked) {
        if (state.controlsVisible && !showSettings && !isDraggingSlider && readerSettings.hideToolsSec > 0) {
            delay(readerSettings.hideToolsSec * 1000L)
            viewModel.setControlsVisible(false)
        }
    }

    fun toggleAutoScroll() {
        val on = !autoOn
        autoOn = on
        val speed = if (on) ReaderStyle.AUTO_SPEEDS[readerSettings.autoScrollSpeed.coerceIn(0, 4)] else 0
        webViewRef?.evaluateJavascript("window.__abdoAuto && window.__abdoAuto($speed);", null)
        if (on) viewModel.setControlsVisible(false)
    }

    // ───── حفظ دوري لآخر موضع قراءة (احتياط في حال توقّف التمرير قبل انقضاء مهلة الحفظ) ─────
    LaunchedEffect(Unit) {
        while (true) {
            delay(4000)
            viewModel.flushProgress()
        }
    }

    // ───── حفظ عند الخروج من الشاشة ─────
    DisposableEffect(Unit) {
        onDispose { viewModel.flushProgress() }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {

        when {
            state.fileMissing -> ReaderErrorContent(onBack = onBack)
            state.startChapter != null -> {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        ManhwaWebView(ctx, onCenterTap = { handleCenterTap() }).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = true
                            settings.allowContentAccess = true
                            @Suppress("DEPRECATION")
                            settings.allowFileAccessFromFileURLs = true
                            @Suppress("DEPRECATION")
                            settings.allowUniversalAccessFromFileURLs = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.setSupportZoom(true)
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            addJavascriptInterface(bridge, "AbdoReader")
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView, url: String?) {
                                    super.onPageFinished(view, url)
                                    val start = viewModel.state.value.startChapter ?: return
                                    // فصل أُنهي سابقاً يُفتح من بدايته بدل نهايته
                                    val restore = if (start.scrollPercent >= 0.97f) 0f else start.scrollPercent
                                    view.evaluateJavascript(ReaderRuntime.SCRIPT, null)
                                    view.evaluateJavascript(ReaderStyle.HELPERS, null)
                                    view.evaluateJavascript(ReaderStyle.script(ReaderPrefs.settings.value), null)
                                    view.evaluateJavascript(
                                        "window.__abdoInit(${start.id}, ${JSONObject.quote(start.title)}, " +
                                            "$restore, ${JSONObject.quote(accentHex)});",
                                        null
                                    )
                                }

                                override fun onReceivedError(
                                    view: WebView,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    super.onReceivedError(view, request, error)
                                    if (request?.isForMainFrame == true) loadError = true
                                }
                            }
                            webViewRef = this
                            tag = state.loadToken
                            loadUrl("file://" + File(state.startChapter!!.filePath).absolutePath)
                        }
                    },
                    update = { wv ->
                        // تحميل جديد كامل فقط عند قفزة إلى فصل خارج السلسلة المتصلة الحالية
                        val start = state.startChapter
                        if (start != null && wv.tag != state.loadToken) {
                            wv.tag = state.loadToken
                            loadError = false
                            wv.loadUrl("file://" + File(start.filePath).absolutePath)
                        }
                    }
                )

                if (loadError) {
                    ReaderErrorContent(onBack = onBack)
                }

                // طبقة وضع راحة العين: فلتر دافئ شفاف لا يعيق اللمس
                if (eyeComfort) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFFF8A00).copy(alpha = 0.12f))
                    )
                }
            }
            else -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AccentPrimary)
                }
            }
        }

        fun openChapterList() {
            scope.launch {
                chapterListData = viewModel.chaptersForQuickJump()
                showChapterList = true
            }
        }
        val panel = Color(0xE6343B48)
        val panelShape = RoundedCornerShape(24.dp)

        // ───── الشريط العلوي ─────
        AnimatedVisibility(
            visible = barsVisible,
            enter = slideInVertically { -it },
            exit = slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            val isFavorite = state.manga?.isFavorite == true
            Row(
                modifier = Modifier.statusBarsPadding().padding(12.dp).fillMaxWidth().glass(panelShape, panel).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "رجوع", onBack, size = 42.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(state.chapter?.title ?: "", color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(state.manga?.title ?: "", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                }
                if (readerSettings.showClockBattery) {
                    ReaderClockBattery()
                    Spacer(modifier = Modifier.width(6.dp))
                }
                ToolButton(Icons.Rounded.Visibility, "راحة العين", eyeComfort) { viewModel.setEyeComfort(!eyeComfort) }
                ToolButton(if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "المفضلة", false) { viewModel.toggleFavorite() }
            }
        }

        // ───── لسان الاختصارات على جانب الشاشة ─────
        AnimatedVisibility(
            visible = barsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            Column(
                Modifier.glass(RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp, topStart = 22.dp, bottomStart = 22.dp), panel).padding(vertical = 6.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ToolButton(Icons.Rounded.LibraryBooks, "المكتبة", false, onClick = onOpenLibrary)
                ToolButton(Icons.Rounded.MenuBook, "الفصول", false, onClick = onOpenDetail)
                ToolButton(Icons.Rounded.Download, "التحميلات", false, onClick = onOpenDownloads)
            }
        }

        // ───── البطاقتان السفليتان ─────
        AnimatedVisibility(
            visible = barsVisible,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier.navigationBarsPadding().padding(12.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(Modifier.fillMaxWidth().glass(panelShape, panel).padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ToolButton(Icons.Rounded.ChevronRight, "السابق", false, enabled = state.hasPrevious, onClick = {
                            viewModel.previousChapterId()?.let { goToChapter(it) }
                        })
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Slider(
                                value = sliderPercent,
                                onValueChange = {
                                    isDraggingSlider = true
                                    sliderPercent = it
                                },
                                onValueChangeFinished = {
                                    isDraggingSlider = false
                                    val visibleId = state.chapter?.id
                                    if (visibleId != null) {
                                        webViewRef?.evaluateJavascript(
                                            "window.__abdoSeek && window.__abdoSeek($visibleId, $sliderPercent);",
                                            null
                                        )
                                    }
                                },
                                colors = SliderDefaults.colors(thumbColor = Color(0xFFC8E1EB), activeTrackColor = Color(0xFFC8E1EB))
                            )
                            Text(
                                if (pageText.isNotEmpty()) "الصفحة \u2066$pageText\u2069" else "${(sliderPercent * 100).toInt()}%",
                                color = Color(0xFFBCC3D1), style = MaterialTheme.typography.labelMedium
                            )
                        }
                        ToolButton(Icons.Rounded.ChevronLeft, "التالي", false, enabled = state.hasNext, onClick = {
                            viewModel.nextChapterId()?.let { goToChapter(it) }
                        })
                    }
                    // شريط السطوع
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.BrightnessLow, contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
                        Slider(
                            value = if (brightness < 0f) 0.5f else brightness,
                            onValueChange = { viewModel.setBrightness(it) },
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                            colors = SliderDefaults.colors(thumbColor = AccentPrimary, activeTrackColor = AccentPrimary)
                        )
                        Icon(Icons.Rounded.BrightnessHigh, contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().glass(panelShape, panel).padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ToolButton(Icons.Rounded.Settings, "الإعدادات", false) { showSettings = true }
                    ToolButton(Icons.Rounded.Lock, "قفل الأدوات", false) {
                        isLocked = true
                        viewModel.setControlsVisible(false)
                    }
                    ToolButton(Icons.Rounded.FormatListBulleted, "قائمة الفصول", false) { openChapterList() }
                    ToolButton(if (autoOn) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "تمرير تلقائي", autoOn) { toggleAutoScroll() }
                }
            }
        }

        // ───── تلميح فتح القفل: يظهر عند الضغط على الشاشة وهي مقفلة ─────
        AnimatedVisibility(
            visible = isLocked && showUnlockHint,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                Spacer(modifier = Modifier.height(6.dp))
                Text("اضغط مرة أخرى لإلغاء القفل", color = Color.White, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    if (showSettings) {
        ReaderSettingsSheet(
            settings = readerSettings,
            orientationLock = orientationLock,
            keepScreenOn = keepScreenOn,
            onOrientation = { viewModel.setOrientationLock(it) },
            onKeepScreenOn = { viewModel.setKeepScreenOn(it) },
            onDismiss = { showSettings = false }
        )
    }

    if (showChapterList) {
        ModalBottomSheet(onDismissRequest = { showChapterList = false }) {
            LazyColumnChapters(
                chapters = chapterListData,
                currentChapterId = state.chapter?.id,
                onSelect = {
                    showChapterList = false
                    goToChapter(it)
                }
            )
        }
    }
}

/** زر مربع زجاجي تحته اسمه، ويتوهج كهرمانياً عند تفعيله */
@Composable
private fun ToolButton(icon: ImageVector, label: String, active: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val tint = when {
        active -> G.Amber
        enabled -> Color.White
        else -> Color.White.copy(alpha = 0.3f)
    }
    Column(
        Modifier.clip(RoundedCornerShape(14.dp)).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(42.dp).background(if (active) G.Amber.copy(alpha = 0.2f) else Color(0x1AFFFFFF), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, contentDescription = null, tint = tint) }
        Text(label, color = tint, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun LazyColumnChapters(
    chapters: List<ChapterEntity>,
    currentChapterId: Long?,
    onSelect: (Long) -> Unit
) {
    androidx.compose.foundation.lazy.LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
        items(chapters, key = { it.id }) { chapter ->
            ListItem(
                headlineContent = { Text(chapter.title, color = if (chapter.id == currentChapterId) AccentPrimary else Color.White) },
                trailingContent = {
                    if (chapter.isRead) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AccentPrimary)
                },
                modifier = Modifier.clickable { onSelect(chapter.id) }
            )
        }
    }
}

@Composable
private fun ReaderErrorContent(onBack: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(56.dp))
            Spacer(modifier = Modifier.height(12.dp))
            Text("تعذّر فتح هذا الفصل", color = Color.White, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text("الملف تالف أو مفقود", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = AccentPrimary)) {
                Text("رجوع")
            }
        }
    }
}
