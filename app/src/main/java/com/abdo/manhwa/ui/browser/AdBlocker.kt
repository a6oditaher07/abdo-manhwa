package com.abdo.manhwa.ui.browser

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * مانع إعلانات ونوافذ منبثقة للمتصفح الداخلي.
 *  - يحجب الطلبات إلى نطاقات الإعلانات المعروفة، وإلى أنماط الإعلانات الشائعة في النطاقات الخارجية.
 *  - يمنع النوافذ/الألسنة المنبثقة وإعادة التوجيه التلقائي إلى مواقع أخرى.
 *  - يسجّل النطاقات الخارجية التي تحمّلها الصفحة لتختار منها ما تحجبه يدوياً (يُحفظ).
 */
object AdBlocker {

    private const val PREFS = "abdo_browser"
    private const val KEY_ADS = "adblock"
    private const val KEY_POPUP = "popupblock"
    private const val KEY_CUSTOM = "adblock_custom"

    // تُقرأ من خيوط الشبكة في WebView
    @Volatile var enabled: Boolean = true
        private set
    @Volatile var popupEnabled: Boolean = true
        private set
    @Volatile var pageSettled: Boolean = false
        private set
    @Volatile private var settledAt: Long = 0L
    @Volatile private var lastTouch: Long = 0L
    @Volatile private var pageRoot: String = ""

    private val blockedCounter = AtomicInteger(0)
    val blockedCount: Int get() = blockedCounter.get()

    private val seen = ConcurrentHashMap<String, AtomicInteger>()
    private val custom: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** يقرأ الإعدادات المحفوظة (الافتراضي: الاثنان مفعّلان) ويعيد حالة مانع الإعلانات */
    fun load(context: Context): Boolean {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        enabled = p.getBoolean(KEY_ADS, true)
        popupEnabled = p.getBoolean(KEY_POPUP, true)
        custom.clear()
        p.getStringSet(KEY_CUSTOM, emptySet())?.let { custom.addAll(it) }
        return enabled
    }

    fun set(context: Context, value: Boolean) {
        enabled = value
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ADS, value).apply()
    }

    fun setPopup(context: Context, value: Boolean) {
        popupEnabled = value
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_POPUP, value).apply()
    }

    // ───────── حالة الصفحة ─────────

    private fun rootOf(host: String): String {
        val parts = host.lowercase().split('.')
        return if (parts.size <= 2) host.lowercase() else parts.takeLast(2).joinToString(".")
    }

    fun onPageStart(url: String?) {
        pageSettled = false
        val host = try { Uri.parse(url).host } catch (e: Exception) { null }
        pageRoot = host?.let { rootOf(it) } ?: ""
        seen.clear()
    }

    fun onPageDone() {
        pageSettled = true
        settledAt = System.currentTimeMillis()
    }

    /** يُستدعى عند أي لمسة على الصفحة: التنقل بعد لمسة قريبة يُعدّ من المستخدم وليس إعلاناً */
    fun noteTouch() {
        lastTouch = System.currentTimeMillis()
    }

    /** تحويل تلقائي مشبوه: الصفحة اكتملت منذ أكثر من 1.5 ثانية ولم تلمس الشاشة منذ أكثر من 2.5 ثانية */
    fun isAutoRedirect(): Boolean {
        val now = System.currentTimeMillis()
        return pageSettled && now - settledAt > 1500 && now - lastTouch > 2500
    }

    /** هل الرابط على نفس موقع الصفحة الحالية؟ */
    fun sameSite(url: String): Boolean {
        val host = try { Uri.parse(url).host } catch (e: Exception) { null } ?: return false
        return pageRoot.isNotEmpty() && rootOf(host) == pageRoot
    }

    fun countPopup() {
        blockedCounter.incrementAndGet()
    }

    // ───────── القوائم ─────────

    private val builtIn = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "adservice.google.com",
        "2mdn.net", "adnxs.com", "adsrvr.org", "amazon-adsystem.com", "criteo.com", "criteo.net",
        "rubiconproject.com", "pubmatic.com", "openx.net", "casalemedia.com", "taboola.com", "outbrain.com",
        "revcontent.com", "mgid.com", "adform.net", "smartadserver.com", "moatads.com", "scorecardresearch.com",
        "quantserve.com", "yieldmo.com", "bidswitch.net", "popads.net", "popcash.net", "popunderjs.com",
        "propellerads.com", "propellerclick.com", "exoclick.com", "exosrv.com", "exdynsrv.com", "juicyads.com",
        "trafficjunky.net", "trafficstars.com", "adsterra.com", "adsterratools.com", "highperformanceformat.com",
        "highrevenuegate.com", "profitablegatecpm.com", "profitableratecpm.com", "effectivegatecpm.com",
        "effectiveratecpm.com", "onclickads.net", "clickadu.com", "hilltopads.net", "hilltopads.com",
        "adcash.com", "a-ads.com", "ad-maven.com", "admaven.com", "monetag.com", "richpartners.com",
        "adskeeper.com", "adskeeper.co.uk", "bidvertiser.com", "adk2.com", "adk2x.com", "ero-advertising.com",
        "tsyndicate.com", "mc.yandex.ru", "an.yandex.ru", "yandexadexchange.net", "ads.yahoo.com",
        "advertising.com", "zedo.com", "serving-sys.com", "adblade.com", "content.ad", "infolinks.com",
        "media.net", "histats.com", "clickaine.com", "pushails.com", "pushwhy.com", "notifpush.com",
        "wpushorg.com", "acscdn.com", "realsrv.com", "mondiad.com", "dtscout.com", "adsco.re", "pubadx.one",
        "go.oclasrv.com", "oclasrv.com", "syndication.exoclick.com", "joinpropeller.com",
        "onmarshtompor.com", "creative-serving.com", "adserverplus.com", "adspyglass.com", "ad.admitad.com",
        "clksite.com", "dolohen.com", "stripchat.com", "livejasmin.com", "bongacams.com", "chaturbate.com",
        "adsafeprotected.com", "tapad.com", "sharethrough.com", "gumgum.com", "33across.com", "lijit.com",
        "sovrn.com", "contextweb.com", "teads.tv", "inmobi.com", "mopub.com", "applovin.com", "adcolony.com",
        "vungle.com", "ironsrc.com", "supersonicads.com", "smaato.net", "adition.com", "improvedigital.com",
        "triplelift.com", "indexww.com", "richaudience.com", "adtelligent.com", "onetag-sys.com", "pubmine.com",
        "ezoic.net", "ezodn.com", "mediavine.com", "adthrive.com", "raptive.com", "snigelweb.com",
        "trafficfactory.biz", "clickcease.com", "adnium.com", "adxpansion.com", "bidr.io", "cpmstar.com"
    )

    private val adHostPattern = Regex(
        "(^|\\.)(ads?|adserver|adservice|adsystem|adtech|adnetwork|adx|banners?|popunder|popads|syndication)\\d*\\."
    )
    private val adPathPattern = Regex(
        "/(ads?|adserver|adframe|advert|adverts|advertisement|banners?|popunder|popads)(/|\\.|$)",
        RegexOption.IGNORE_CASE
    )

    fun isBuiltIn(host: String): Boolean {
        val h = host.lowercase()
        return builtIn.any { h == it || h.endsWith(".$it") }
    }

    fun isHostBlocked(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        val h = host.lowercase()
        return isBuiltIn(h) || custom.any { h == it || h.endsWith(".$it") }
    }

    /** للتوافق: هل الرابط (تنقّل رئيسي مثلاً) إلى نطاق محجوب؟ */
    fun isBlocked(uri: Uri?): Boolean = enabled && isHostBlocked(uri?.host)

    /**
     * يُستدعى لكل طلب فرعي (صورة/سكربت/إطار). يسجّل النطاقات الخارجية للعرض اليدوي،
     * ثم يقرّر الحجب. آمن للاستدعاء من خيوط الشبكة.
     */
    fun shouldBlockRequest(uri: Uri?): Boolean {
        if (uri == null) return false
        val host = uri.host?.lowercase() ?: return false
        val third = pageRoot.isNotEmpty() && rootOf(host) != pageRoot
        if (third) seen.getOrPut(host) { AtomicInteger(0) }.incrementAndGet()
        if (!enabled) return false
        val block = isHostBlocked(host) ||
            (third && (adHostPattern.containsMatchIn(host) || adPathPattern.containsMatchIn(uri.path.orEmpty())))
        if (block) blockedCounter.incrementAndGet()
        return block
    }

    /** النطاقات الخارجية التي حمّلتها الصفحة الحالية (الأكثر طلباً أولاً) */
    fun seenHosts(): List<Pair<String, Int>> =
        seen.entries.map { it.key to it.value.get() }.sortedByDescending { it.second }.take(60)

    fun setCustomBlocked(context: Context, host: String, blocked: Boolean) {
        val h = host.lowercase()
        if (blocked) custom.add(h) else custom.remove(h)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putStringSet(KEY_CUSTOM, HashSet(custom)).apply()
    }

    fun emptyResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

    /** يخفي عناصر الإعلانات الشائعة ويزيل الإطارات (iframe) الخارجية، ويراقب العناصر المضافة لاحقاً */
    const val COSMETIC_JS = """
(function () {
  try {
    if (window.__abdoAdGuard) return;
    window.__abdoAdGuard = true;
    var css = 'ins.adsbygoogle, iframe[src*="doubleclick"], iframe[src*="googlesyndication"], ' +
      'iframe[src*="/ads/"], iframe[id^="google_ads"], div[id^="google_ads"], div[id^="div-gpt-ad"], ' +
      'div[class*="adsbox"], div[class*="ad-banner"], div[class*="ads-banner"], div[id*="banner-ad"], ' +
      'a[href*="popads"], a[href*="exoclick"], a[href*="juicyads"], a[href*="adsterra"], ' +
      '.adsbygoogle, [data-ad-slot], [data-adsbygoogle-status] { display: none !important; }';
    var s = document.createElement('style');
    s.id = 'abdo-adblock-style';
    s.textContent = css;
    (document.head || document.documentElement).appendChild(s);

    function root(h) {
      var p = (h || '').toLowerCase().split('.');
      return p.length <= 2 ? p.join('.') : p.slice(-2).join('.');
    }
    var mine = root(location.hostname);
    var ok = /challenges\.cloudflare\.com|hcaptcha\.com|recaptcha|turnstile|cdn-cgi/i;
    function sweep() {
      var fs = document.querySelectorAll('iframe');
      for (var i = 0; i < fs.length; i++) {
        var f = fs[i], src = f.getAttribute('src') || '';
        if (!/^https?:/i.test(src)) continue;
        try {
          var h = new URL(src).hostname;
          if (root(h) !== mine && !ok.test(src)) f.remove();
        } catch (e) {}
      }
    }
    sweep();
    new MutationObserver(sweep).observe(document.documentElement, { childList: true, subtree: true });
  } catch (e) {}
})();
"""

    /** يمنع window.open إلى مواقع أخرى (النوافذ المنبثقة) على مستوى الصفحة نفسها */
    const val EARLY_JS = """
(function () {
  try {
    if (window.__abdoPopupGuard) return;
    window.__abdoPopupGuard = true;
    function root(h) {
      var p = (h || '').toLowerCase().split('.');
      return p.length <= 2 ? p.join('.') : p.slice(-2).join('.');
    }
    var mine = root(location.hostname);
    var orig = window.open;
    window.open = function (u) {
      try {
        if (!u) return orig.apply(window, arguments);
        var h = new URL(u, location.href).hostname;
        if (root(h) === mine) return orig.apply(window, arguments);
      } catch (e) {}
      return null;
    };
  } catch (e) {}
})();
"""
}
