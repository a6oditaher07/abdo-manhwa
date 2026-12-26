package com.abdo.manhwa.ui.browser

import com.abdo.manhwa.ui.common.glass
import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Message
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.abdo.manhwa.download.DlRequest
import com.abdo.manhwa.download.DlStatus
import com.abdo.manhwa.download.DlTask
import com.abdo.manhwa.download.DownloadCenter
import com.abdo.manhwa.download.QuickResult
import com.abdo.manhwa.download.ScanChapter
import com.abdo.manhwa.download.ScanResult
import com.abdo.manhwa.download.SiteScripts
import com.abdo.manhwa.ui.theme.AccentPrimary
import com.abdo.manhwa.ui.theme.BackgroundDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun normalizeUrl(input: String): String {
    val t = input.trim()
    if (t.isEmpty()) return ""
    return if (t.contains("://")) t else "https://$t"
}

/** رابط الفصل بدون الجزء بعد # حتى يكون مفتاحاً ثابتاً للتحميل */
private fun chapterKey(url: String): String = url.substringBefore('#')

/** بيانات فصل مفتوح أمامك قبل بدء تحميله */
private data class ReaderDraft(
    val quick: QuickResult,
    val mangaName: String,
    val chapterName: String,
    val coverUrl: String?,
    val description: String
)

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(onBack: () -> Unit, initialUrl: String? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("abdo_browser", Context.MODE_PRIVATE) }

    var homeUrl by remember { mutableStateOf(prefs.getString("home", "") ?: "") }
    var urlText by remember { mutableStateOf(initialUrl ?: homeUrl) }
    var progress by remember { mutableStateOf(0) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var scan by remember { mutableStateOf<ScanResult?>(null) }
    // آخر صفحة مانهوا فُحصت فيها قائمة فصول (تبقى بعد الدخول إلى فصل لمعرفة اسم المانهوا والغلاف والنبذة)
    var remembered by remember { mutableStateOf<ScanResult?>(null) }
    // نتيجة قراءة صور الفصل المفتوح حالياً
    var quick by remember { mutableStateOf<QuickResult?>(null) }
    var draft by remember { mutableStateOf<ReaderDraft?>(null) }
    val snackbarHost = remember { SnackbarHostState() }
    var showSheet by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showHomeDialog by remember { mutableStateOf(homeUrl.isEmpty() && initialUrl == null) }
    var adBlock by remember { mutableStateOf(AdBlocker.load(context)) }
    var popupBlock by remember { mutableStateOf(AdBlocker.popupEnabled) }
    var showHosts by remember { mutableStateOf(false) }

    val tasks by DownloadCenter.tasks.collectAsState()
    val activeCount = tasks.count {
        it.status == DlStatus.QUEUED || it.status == DlStatus.EXTRACTING || it.status == DlStatus.DOWNLOADING
    }
    val collecting by DownloadCenter.collecting.collectAsState()

    // إذن الإشعارات (أندرويد 13+): مطلوب لإظهار تقدّم التحميل في شريط الإشعارات
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun load(raw: String) {
        val url = normalizeUrl(raw)
        if (url.isNotEmpty()) {
            urlText = url
            webView?.loadUrl(url)
        }
    }

    /** يفحص الصفحة الحالية بحثاً عن قائمة فصول (يُستدعى بعد التحميل وبعد تأخير لانتظار المحتوى الديناميكي) */
    fun scanPage(afterMs: Long = 0L) {
        scope.launch {
            if (afterMs > 0) delay(afterMs)
            webView?.evaluateJavascript(SiteScripts.SCAN) { raw ->
                val result = ScanResult.parse(raw)
                if (result != null) {
                    // إن فحصنا نفس صفحة المانهوا مرة أخرى (بعد التنقل بين صفحات الترقيم) نجمع الفصول معاً
                    val old = remembered
                    val merged = if (old != null && old.url == result.url && result.chapters.isNotEmpty()) {
                        result.copy(chapters = (old.chapters + result.chapters).distinctBy { it.url })
                    } else result
                    scan = merged
                    if (merged.chapters.isNotEmpty()) remembered = merged
                }
            }
        }
    }

    /** يقرأ صور الفصل المفتوح بالترتيب دون تمرير الصفحة (لا يعرض ولا يكشف أي صورة) */
    fun quickPage(afterMs: Long = 0L) {
        scope.launch {
            if (afterMs > 0) delay(afterMs)
            webView?.evaluateJavascript(SiteScripts.QUICK) { raw ->
                val result = QuickResult.parse(raw)
                if (result != null) quick = result
            }
        }
    }

    fun startDownload(d: ReaderDraft) {
        ensureNotificationPermission()
        d.quick.mangaUrl?.let { prefs.edit().putString("name:" + it, d.mangaName).apply() }
        DownloadCenter.enqueue(
            listOf(
                DlRequest(
                    mangaTitle = d.mangaName,
                    mangaDescription = d.description,
                    coverUrl = d.coverUrl,
                    chapterTitle = d.chapterName,
                    chapterUrl = chapterKey(d.quick.page),
                    mangaUrl = d.quick.mangaUrl,
                    // إن كانت قائمة الصور كاملة نعتمدها مباشرة، وإلا يفحص التطبيق الفصل في صفحة مخفية
                    imageUrls = if (d.quick.isComplete) d.quick.urls else null
                )
            )
        )
        Toast.makeText(context, "بدأ تحميل ${d.chapterName}", Toast.LENGTH_SHORT).show()
    }

    /** زر «تحميل هذا الفصل»: يقرأ الصور فوراً ثم يبدأ التحميل (يسأل عن الاسم فقط إن لم يعرفه) */
    fun beginDownloadHere() {
        webView?.evaluateJavascript(SiteScripts.QUICK) { raw ->
            val q = QuickResult.parse(raw)
            if (q == null || q.urls.isEmpty()) {
                Toast.makeText(context, "لم أجد صور الفصل في هذه الصفحة", Toast.LENGTH_SHORT).show()
            } else {
                quick = q
                val rem = remembered
                val known = rem?.chapters?.firstOrNull { chapterKey(it.url) == chapterKey(q.page) }
                val savedName = q.mangaUrl?.let { prefs.getString("name:" + it, null) }
                val mangaName = when {
                    known != null && rem != null -> rem.title
                    !savedName.isNullOrBlank() -> savedName
                    else -> q.name
                }
                val chapterName = known?.title ?: q.chapter.ifBlank { q.name.ifBlank { "فصل" } }
                val d = ReaderDraft(
                    quick = q,
                    mangaName = mangaName,
                    chapterName = chapterName,
                    coverUrl = if (known != null) rem?.cover else null,
                    description = if (known != null) rem?.description.orEmpty() else ""
                )
                val confident = (known != null || !savedName.isNullOrBlank()) && mangaName.isNotBlank()
                if (confident) startDownload(d) else draft = d
            }
        }
    }

    /** تحميل كل فصول المانهوا الظاهرة في الصفحة: يجمعها من كل صفحات الترقيم ثم يحمّلها بالترتيب */
    fun downloadAll(name: String) {
        val s = scan ?: return
        ensureNotificationPermission()
        DownloadCenter.downloadWholeManga(pageUrl = s.url, seed = s, nameOverride = name)
        showSheet = false
    }

    // رسائل مركز التحميل (مثل: بدأ تحميل 120 فصل)
    LaunchedEffect(Unit) {
        DownloadCenter.messages.collect { snackbarHost.showSnackbar(it) }
    }

    // إشعار عند اكتمال إضافة فصل إلى المكتبة (لا نكرر إشعار فصول اكتملت قبل فتح المتصفح)
    val announced = remember {
        mutableSetOf<String>().apply {
            addAll(DownloadCenter.tasks.value.filter { it.status == DlStatus.DONE }.map { it.key })
        }
    }
    LaunchedEffect(tasks) {
        tasks.filter { it.status == DlStatus.DONE && announced.add(it.key) }.forEach { t ->
            val result = snackbarHost.showSnackbar(
                message = "تمت إضافة ${t.chapterTitle} إلى المكتبة",
                actionLabel = "فتح المكتبة",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) onBack()
        }
    }

    BackHandler {
        val wv = webView
        if (wv != null && wv.canGoBack()) wv.goBack() else onBack()
    }

    DisposableEffect(Unit) {
        onDispose { webView?.destroy() }
    }

    Scaffold(
        containerColor = BackgroundDark,
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp).glass(28.dp).padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق المتصفح", tint = Color.White)
                    }
                    OutlinedTextField(
                        value = urlText,
                        onValueChange = { urlText = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = androidx.compose.foundation.shape.CircleShape,
                        textStyle = MaterialTheme.typography.bodySmall,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { load(urlText) })
                    )
                    IconButton(onClick = { webView?.reload() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "تحديث", tint = Color.White)
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "المزيد", tint = Color.White)
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("الصفحة الرئيسية") },
                                leadingIcon = { Icon(Icons.Rounded.Home, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    if (homeUrl.isEmpty()) showHomeDialog = true else load(homeUrl)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("تثبيت هذه الصفحة كرئيسية") },
                                leadingIcon = { Icon(Icons.Rounded.Bookmark, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    val current = webView?.url ?: urlText
                                    if (current.isNotBlank()) {
                                        homeUrl = current
                                        prefs.edit().putString("home", current).apply()
                                        Toast.makeText(context, "تم تثبيت الصفحة الرئيسية", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text((if (adBlock) "مانع الإعلانات: مفعّل" else "مانع الإعلانات: متوقف") + " (حُجب ${AdBlocker.blockedCount})") },
                                leadingIcon = { Icon(Icons.Rounded.Block, contentDescription = null) },
                                trailingIcon = {
                                    Switch(checked = adBlock, onCheckedChange = null)
                                },
                                onClick = {
                                    showMenu = false
                                    adBlock = !adBlock
                                    AdBlocker.set(context, adBlock)
                                    Toast.makeText(
                                        context,
                                        if (adBlock) "تم تفعيل مانع الإعلانات" else "تم إيقاف مانع الإعلانات",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    webView?.reload()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (popupBlock) "مانع النوافذ المنبثقة: مفعّل" else "مانع النوافذ المنبثقة: متوقف") },
                                leadingIcon = { Icon(Icons.Rounded.Close, contentDescription = null) },
                                trailingIcon = { Switch(checked = popupBlock, onCheckedChange = null) },
                                onClick = {
                                    showMenu = false
                                    popupBlock = !popupBlock
                                    AdBlocker.setPopup(context, popupBlock)
                                    Toast.makeText(
                                        context,
                                        if (popupBlock) "تم تفعيل مانع النوافذ المنبثقة" else "تم إيقاف مانع النوافذ المنبثقة",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("نطاقات الصفحة (حجب يدوي)") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    showHosts = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("إعادة فحص الصفحة") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    scanPage()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("نسخ تقرير الفحص") },
                                leadingIcon = { Icon(Icons.Rounded.BugReport, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    val report = listOfNotNull(
                                        scan?.diagnostics?.ifBlank { null },
                                        quick?.summary,
                                        DownloadCenter.report.value.ifBlank { null }
                                    ).joinToString("\n").ifBlank { "لا توجد نتيجة فحص لهذه الصفحة: ${webView?.url}" }
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("abdo-scan", report))
                                    Toast.makeText(context, "تم نسخ تقرير الفحص", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }
                if (progress in 1..99) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier.fillMaxWidth(),
                        color = AccentPrimary
                    )
                }
            }
        },
        floatingActionButton = {
            val chapters = scan?.chapters.orEmpty()
            val q = quick
            // صفحة قراءة: صور كثيرة وليست قائمة فصول
            val isReader = q != null && q.urls.size >= 3 && chapters.size < 8
            val hereTask = q?.let { qq -> tasks.firstOrNull { it.key == chapterKey(qq.page) } }

            val label: String? = when {
                collecting != null -> "جارٍ جمع الفصول…"
                hereTask != null -> when (hereTask.status) {
                    DlStatus.QUEUED -> "في الانتظار…"
                    DlStatus.EXTRACTING -> "جارٍ تجهيز الفصل…"
                    DlStatus.DOWNLOADING -> "جارٍ التحميل ${(hereTask.percent * 100).toInt()}%"
                    DlStatus.PAUSED -> "متوقف ${(hereTask.percent * 100).toInt()}%"
                    DlStatus.FAILED -> "فشل التحميل - اضغط للتفاصيل"
                    DlStatus.DONE -> "في المكتبة ✓"
                }
                isReader -> "تحميل هذا الفصل"
                chapters.isNotEmpty() -> if (activeCount > 0) "التحميلات ($activeCount)" else "تحميل الفصول (${chapters.size})"
                activeCount > 0 -> "التحميلات ($activeCount)"
                else -> null
            }
            if (label != null) {
                ExtendedFloatingActionButton(
                    onClick = {
                        when {
                            hereTask == null && isReader -> beginDownloadHere()
                            else -> {
                                if (chapters.isEmpty() && !isReader) scanPage()
                                showSheet = true
                            }
                        }
                    },
                    containerColor = AccentPrimary,
                    shape = androidx.compose.foundation.shape.CircleShape,
                    icon = {
                        Icon(
                            if (hereTask?.status == DlStatus.DONE) Icons.Rounded.CheckCircle else Icons.Rounded.Download,
                            contentDescription = null
                        )
                    },
                    text = { Text(label) }
                )
            }
        }
    ) { padding ->
        AndroidView(
            modifier = Modifier.fillMaxSize().padding(padding),
            factory = { ctx ->
                WebView(ctx).apply {
                    // لمسة المستخدم: التنقل القريب منها لا يُعدّ تحويلاً إعلانياً
                    setOnTouchListener { _, _ ->
                        AdBlocker.noteTouch()
                        false
                    }
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    settings.setSupportMultipleWindows(true)
                    settings.javaScriptCanOpenWindowsAutomatically = false
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                    webChromeClient = object : WebChromeClient() {
                        // نافذة جديدة (window.open / target=_blank): نفتح روابط نفس الموقع في الصفحة نفسها
                        // ونحجب ما عداها (إعلانات منبثقة) عند تفعيل مانع النوافذ
                        override fun onCreateWindow(
                            view: WebView,
                            isDialog: Boolean,
                            isUserGesture: Boolean,
                            resultMsg: Message
                        ): Boolean {
                            val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
                            val temp = WebView(view.context)
                            var handled = false
                            fun route(target: String?) {
                                if (handled || target.isNullOrBlank() || target == "about:blank") return
                                handled = true
                                val host = try { Uri.parse(target).host } catch (e: Exception) { null }
                                val block = AdBlocker.popupEnabled &&
                                    (!isUserGesture || !AdBlocker.sameSite(target) || AdBlocker.isHostBlocked(host))
                                if (block) {
                                    AdBlocker.countPopup()
                                    Toast.makeText(context, "تم حظر نافذة منبثقة", Toast.LENGTH_SHORT).show()
                                } else {
                                    view.loadUrl(target)
                                }
                                view.post {
                                    try {
                                        temp.stopLoading()
                                        temp.destroy()
                                    } catch (_: Exception) {
                                    }
                                }
                            }
                            temp.webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean {
                                    route(request.url.toString())
                                    return true
                                }

                                override fun onPageStarted(v: WebView, url: String?, favicon: Bitmap?) {
                                    route(url)
                                }
                            }
                            transport.webView = temp
                            resultMsg.sendToTarget()
                            return true
                        }

                        override fun onProgressChanged(view: WebView, newProgress: Int) {
                            progress = newProgress
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView,
                            request: WebResourceRequest
                        ): WebResourceResponse? {
                            // يُنفَّذ على خيط شبكة وليس الرئيسي: نقرأ AdBlocker.enabled فقط
                            return if (!request.isForMainFrame && AdBlocker.shouldBlockRequest(request.url)) {
                                AdBlocker.emptyResponse()
                            } else super.shouldInterceptRequest(view, request)
                        }

                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            if (!request.isForMainFrame) return false
                            // منع التحويل إلى نطاقات الإعلانات
                            if (AdBlocker.isBlocked(request.url)) {
                                AdBlocker.countPopup()
                                return true
                            }
                            // منع التحويل التلقائي (بلا لمس منك) إلى موقع آخر بعد اكتمال تحميل الصفحة
                            if (AdBlocker.popupEnabled && AdBlocker.isAutoRedirect() && !request.hasGesture() &&
                                !AdBlocker.sameSite(request.url.toString())
                            ) {
                                AdBlocker.countPopup()
                                return true
                            }
                            return false
                        }

                        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            AdBlocker.onPageStart(url)
                            if (AdBlocker.popupEnabled) view.evaluateJavascript(AdBlocker.EARLY_JS, null)
                            scan = null
                            quick = null
                            if (url != null) urlText = url
                        }

                        override fun onPageFinished(view: WebView, url: String?) {
                            super.onPageFinished(view, url)
                            AdBlocker.onPageDone()
                            if (url != null) urlText = url
                            canGoBack = view.canGoBack()
                            if (AdBlocker.popupEnabled) view.evaluateJavascript(AdBlocker.EARLY_JS, null)
                            if (AdBlocker.enabled) view.evaluateJavascript(AdBlocker.COSMETIC_JS, null)
                            CookieManager.getInstance().flush()
                            scanPage(900)
                            scanPage(3500)
                            quickPage(1200)
                            quickPage(4000)
                        }
                    }
                    webView = this
                    val start = initialUrl ?: homeUrl
                    if (start.isNotEmpty()) loadUrl(start)
                }
            }
        )
    }

    if (showHosts) {
        val hosts = remember { AdBlocker.seenHosts() }
        AlertDialog(
            onDismissRequest = { showHosts = false },
            title = { Text("نطاقات خارجية في هذه الصفحة") },
            text = {
                if (hosts.isEmpty()) {
                    Text("لا توجد نطاقات خارجية مسجّلة بعد. افتح صفحة أولاً ثم أعد المحاولة.")
                } else {
                    Column {
                        Text(
                            "فعّل المفتاح لحجب النطاق (اختر النطاقات التي تبدو إعلانات).",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                            items(hosts, key = { it.first }) { entry ->
                                val host = entry.first
                                val builtIn = AdBlocker.isBuiltIn(host)
                                var blocked by remember { mutableStateOf(AdBlocker.isHostBlocked(host)) }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(host, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${entry.second} طلب" + if (builtIn) " · محجوب دائماً" else "",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    Switch(
                                        checked = blocked,
                                        enabled = !builtIn,
                                        onCheckedChange = { on ->
                                            blocked = on
                                            AdBlocker.setCustomBlocked(context, host, on)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHosts = false; webView?.reload() }) { Text("تطبيق وإعادة تحميل") }
            },
            dismissButton = { TextButton(onClick = { showHosts = false }) { Text("إغلاق") } }
        )
    }

    if (showHomeDialog) {
        var input by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { if (homeUrl.isNotEmpty()) showHomeDialog = false },
            title = { Text("موقع المانهوا") },
            text = {
                Column {
                    Text("أدخل رابط الموقع الذي تقرأ منه ليُفتح تلقائياً في هذا المتصفح.")
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        singleLine = true,
                        placeholder = { Text("example.com") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = input.isNotBlank(),
                    onClick = {
                        val url = normalizeUrl(input)
                        homeUrl = url
                        prefs.edit().putString("home", url).apply()
                        showHomeDialog = false
                        load(url)
                    }
                ) { Text("فتح وتثبيت") }
            },
            dismissButton = {
                TextButton(onClick = { showHomeDialog = false; if (homeUrl.isEmpty()) onBack() }) { Text("إلغاء") }
            }
        )
    }

    draft?.let { d ->
        var mangaName by remember(d) { mutableStateOf(d.mangaName) }
        var chapterName by remember(d) { mutableStateOf(d.chapterName) }
        AlertDialog(
            onDismissRequest = { draft = null },
            title = { Text("تحميل هذا الفصل") },
            text = {
                Column {
                    Text("تأكد من الاسمين ثم اضغط تحميل. سيُحفظ الاسم وتُضاف الفصول القادمة لنفس المانهوا مباشرة.")
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = mangaName,
                        onValueChange = { mangaName = it },
                        singleLine = true,
                        label = { Text("اسم المانهوا") }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = chapterName,
                        onValueChange = { chapterName = it },
                        singleLine = true,
                        label = { Text("اسم الفصل") }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("عدد الصور المكتشفة: ${d.quick.urls.size}", style = MaterialTheme.typography.labelSmall)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = mangaName.isNotBlank() && chapterName.isNotBlank(),
                    onClick = {
                        startDownload(d.copy(mangaName = mangaName.trim(), chapterName = chapterName.trim()))
                        draft = null
                    }
                ) { Text("تحميل") }
            },
            dismissButton = { TextButton(onClick = { draft = null }) { Text("إلغاء") } }
        )
    }

    if (showSheet) {
        ChapterSheet(
            scan = scan,
            tasks = tasks,
            collecting = collecting,
            onRescan = { scanPage() },
            onBeforeDownload = { ensureNotificationPermission() },
            onDownloadAll = { name -> downloadAll(name) },
            onDismiss = { showSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChapterSheet(
    scan: ScanResult?,
    tasks: List<DlTask>,
    collecting: String?,
    onRescan: () -> Unit,
    onBeforeDownload: () -> Unit,
    onDownloadAll: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val chapters = scan?.chapters.orEmpty()
    val taskByKey = remember(tasks) { tasks.associateBy { it.key } }

    var mangaName by remember(scan?.url) { mutableStateOf(scan?.title.orEmpty()) }
    var selected by remember(scan?.url) { mutableStateOf(setOf<String>()) }
    var downloaded by remember { mutableStateOf(setOf<String>()) }
    val doneCount = tasks.count { it.status == DlStatus.DONE }

    // الفصول الموجودة فعلاً في المكتبة (تُحدَّث عند اكتمال أي تحميل)
    LaunchedEffect(mangaName, doneCount) {
        downloaded = DownloadCenter.downloadedChapterKeys(mangaName)
    }

    fun requestFor(ch: ScanChapter) = DlRequest(
        mangaTitle = mangaName.ifBlank { scan?.title.orEmpty() },
        mangaDescription = scan?.description.orEmpty(),
        coverUrl = scan?.cover,
        chapterTitle = ch.title,
        chapterUrl = ch.url.substringBefore('#'),
        mangaUrl = scan?.url
    )

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {

            if (chapters.isEmpty()) {
                Text("لا توجد فصول في هذه الصفحة بعد.", style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(onClick = onRescan) { Text("إعادة الفحص") }
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                if (scan?.cover != null) {
                    AsyncImage(
                        model = scan.cover,
                        contentDescription = "الغلاف",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.width(72.dp).height(104.dp).clip(RoundedCornerShape(8.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = mangaName,
                        onValueChange = { mangaName = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("اسم المانهوا في المكتبة") }
                    )
                    val desc = scan?.description.orEmpty()
                    Text(
                        text = if (desc.isNotBlank()) desc else "لم أعثر على نبذة في هذه الصفحة",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = { onDownloadAll(mangaName.ifBlank { scan?.title.orEmpty() }) },
                enabled = chapters.isNotEmpty() && collecting == null,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = AccentPrimary)
            ) {
                Text(
                    if (collecting != null) "جارٍ جمع الفصول من كل الصفحات…"
                    else "تحميل كل الفصول (من كل الصفحات)"
                )
            }
            Text(
                "يجمع كل فصول المانهوا ويتجاهل الأعمال المشابهة، ويحمّلها واحداً بعد الآخر، ثم تُضاف إلى مكتبتك مرتبة. يستمر التحميل في الخلفية مع إشعار بالتقدم.",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { selected = chapters.map { it.url }.toSet() }) { Text("تحديد الكل") }
                TextButton(onClick = {
                    selected = chapters
                        .filter { DownloadCenter.keyOf(it.title) !in downloaded && taskByKey[it.url]?.status != DlStatus.DONE }
                        .map { it.url }.toSet()
                }) { Text("غير المحمّلة") }
                TextButton(onClick = { selected = emptySet() }) { Text("مسح") }
                TextButton(onClick = onRescan) { Text("إعادة الفحص") }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = { DownloadCenter.pauseAll() }) {
                    Icon(Icons.Rounded.Pause, contentDescription = "إيقاف الكل")
                }
                IconButton(onClick = { DownloadCenter.resumeAll() }) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "استئناف الكل")
                }
            }

            val others = tasks.filter { t -> t.status != DlStatus.DONE && chapters.none { it.url == t.key } }

            LazyColumn(modifier = Modifier.weight(1f, fill = false).heightIn(max = 460.dp)) {
                items(others, key = { "other_" + it.key }) { t ->
                    ChapterRow(
                        chapter = ScanChapter(title = t.mangaTitle + " — " + t.chapterTitle, url = t.key),
                        task = t,
                        inLibrary = false,
                        checked = false,
                        onCheckedChange = {},
                        onDownload = {},
                        showCheckbox = false
                    )
                }
                items(chapters, key = { it.url }) { ch ->
                    ChapterRow(
                        chapter = ch,
                        task = taskByKey[ch.url],
                        inLibrary = DownloadCenter.keyOf(ch.title) in downloaded,
                        checked = ch.url in selected,
                        onCheckedChange = { on -> selected = if (on) selected + ch.url else selected - ch.url },
                        onDownload = { onBeforeDownload(); DownloadCenter.enqueue(listOf(requestFor(ch))) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    // الأقدم أولاً (القائمة في الموقع من الأحدث للأقدم) لتمتلئ المكتبة بالترتيب
                    val requests = chapters.reversed().filter { it.url in selected }.map { requestFor(it) }
                    onBeforeDownload()
                    DownloadCenter.enqueue(requests)
                    selected = emptySet()
                },
                enabled = selected.isNotEmpty() && mangaName.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = AccentPrimary)
            ) {
                Text("تحميل المحدد (${selected.size})")
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ChapterRow(
    chapter: ScanChapter,
    task: DlTask?,
    inLibrary: Boolean,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onDownload: () -> Unit,
    showCheckbox: Boolean = true
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            if (showCheckbox) {
                Checkbox(checked = checked, onCheckedChange = onCheckedChange)
            } else {
                Spacer(modifier = Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(chapter.title, style = MaterialTheme.typography.bodyLarge)
                val statusText: String? = if (task == null) {
                    if (inLibrary) "موجود في المكتبة" else null
                } else {
                    when (task.status) {
                        DlStatus.QUEUED -> "في الانتظار"
                        DlStatus.EXTRACTING -> "جارٍ فحص الفصل…"
                        DlStatus.DOWNLOADING -> "جارٍ التحميل ${(task.percent * 100).toInt()}% (${task.done}/${task.total})"
                        DlStatus.PAUSED -> "متوقف ${(task.percent * 100).toInt()}%"
                        DlStatus.FAILED -> task.error ?: "فشل التحميل"
                        DlStatus.DONE -> "تمت الإضافة إلى المكتبة"
                    }
                }
                if (statusText != null) {
                    Text(
                        statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (task?.status == DlStatus.FAILED) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (task == null) {
                if (inLibrary) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AccentPrimary)
                } else {
                    IconButton(onClick = onDownload) {
                        Icon(Icons.Rounded.Download, contentDescription = "تحميل الفصل", tint = AccentPrimary)
                    }
                }
            } else {
                when (task.status) {
                    DlStatus.QUEUED, DlStatus.EXTRACTING, DlStatus.DOWNLOADING -> {
                        IconButton(onClick = { DownloadCenter.pause(task.key) }) {
                            Icon(Icons.Rounded.Pause, contentDescription = "إيقاف مؤقت")
                        }
                        IconButton(onClick = { DownloadCenter.cancel(task.key) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "إلغاء")
                        }
                    }
                    DlStatus.PAUSED, DlStatus.FAILED -> {
                        IconButton(onClick = { DownloadCenter.resume(task.key) }) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "استئناف")
                        }
                        IconButton(onClick = { DownloadCenter.cancel(task.key) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "إلغاء")
                        }
                    }
                    DlStatus.DONE -> Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AccentPrimary)
                }
            }
        }
        if (task != null && (task.status == DlStatus.DOWNLOADING || task.status == DlStatus.PAUSED)) {
            LinearProgressIndicator(
                progress = { task.percent },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                color = AccentPrimary
            )
        }
    }
}
