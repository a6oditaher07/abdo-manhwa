package com.abdo.manhwa.ui.reader

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/** إعدادات القراءة داخل الفصل (تُحفظ في SharedPreferences وتُطبَّق مباشرة على الصفحة الظاهرة) */
data class ReaderSettings(
    /** لون الخلفية: 0 أسود، 1 داكن، 2 رمادي */
    val background: Int = 0,
    /** المسافة بين الصفحات: 0 بدون، 1 صغيرة، 2 متوسطة */
    val pageGap: Int = 0,
    /** عرض الصفحة: 0 كامل، 1 عريض، 2 ضيق */
    val pageWidth: Int = 0,
    val grayscale: Boolean = false,
    val invert: Boolean = false,
    /** إخفاء الأدوات تلقائياً بعد (ثوانٍ)، 0 = أبداً */
    val hideToolsSec: Int = 5,
    val showClockBattery: Boolean = true,
    /** سرعة التمرير التلقائي 0..4 */
    val autoScrollSpeed: Int = 2
)

object ReaderPrefs {
    private const val PREFS = "abdo_reader"
    private val _settings = MutableStateFlow(ReaderSettings())
    val settings: StateFlow<ReaderSettings> = _settings.asStateFlow()

    private var loaded = false
    private var appContext: Context? = null

    fun init(context: Context) {
        if (loaded) return
        loaded = true
        appContext = context.applicationContext
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val d = ReaderSettings()
        _settings.value = ReaderSettings(
            background = p.getInt("bg", d.background),
            pageGap = p.getInt("gap", d.pageGap),
            pageWidth = p.getInt("width", d.pageWidth),
            grayscale = p.getBoolean("gray", d.grayscale),
            invert = p.getBoolean("invert", d.invert),
            hideToolsSec = p.getInt("hide", d.hideToolsSec),
            showClockBattery = p.getBoolean("clock", d.showClockBattery),
            autoScrollSpeed = p.getInt("speed", d.autoScrollSpeed)
        )
    }

    fun update(transform: (ReaderSettings) -> ReaderSettings) {
        val n = transform(_settings.value)
        _settings.value = n
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()
            ?.putInt("bg", n.background)
            ?.putInt("gap", n.pageGap)
            ?.putInt("width", n.pageWidth)
            ?.putBoolean("gray", n.grayscale)
            ?.putBoolean("invert", n.invert)
            ?.putInt("hide", n.hideToolsSec)
            ?.putBoolean("clock", n.showClockBattery)
            ?.putInt("speed", n.autoScrollSpeed)
            ?.apply()
    }

    fun reset() = update { ReaderSettings() }
}

/** يحوّل الإعدادات إلى CSS/JS تُحقن في صفحة الفصل (تعمل على كل الفصول المدمجة المتصلة) */
object ReaderStyle {

    /** بكسل/ثانية لكل مستوى سرعة */
    val AUTO_SPEEDS = listOf(30, 60, 110, 180, 280)

    fun script(s: ReaderSettings): String {
        val bg = when (s.background) {
            1 -> "#14141C"
            2 -> "#4A4A4F"
            else -> "#000000"
        }
        val gap = when (s.pageGap) {
            1 -> 8
            2 -> 20
            else -> 0
        }
        val width = when (s.pageWidth) {
            1 -> 88
            2 -> 72
            else -> 100
        }
        val filters = buildList {
            if (s.grayscale) add("grayscale(1)")
            if (s.invert) add("invert(1)")
        }
        val css = buildString {
            append("html,body{background:").append(bg).append(" !important;}")
            append("body img{display:block !important;margin-left:auto !important;margin-right:auto !important;")
            append("margin-top:0 !important;margin-bottom:").append(gap).append("px !important;")
            append("max-width:100% !important;height:auto;")
            if (width < 100) append("width:").append(width).append("% !important;")
            if (filters.isNotEmpty()) append("filter:").append(filters.joinToString(" ")).append(";")
            append("}")
        }
        return "(function(){var s=document.getElementById('abdo-prefs');" +
            "if(!s){s=document.createElement('style');s.id='abdo-prefs';" +
            "(document.head||document.documentElement).appendChild(s);}" +
            "s.textContent=" + JSONObject.quote(css) + ";})();"
    }

    /** دوال مساعدة تُعرَّف مرة واحدة في الصفحة: تمرير تلقائي + رقم الصفحة الحالية */
    const val HELPERS = """
(function () {
  if (window.__abdoAuto) return;
  var raf = 0, last = 0, speed = 0, acc = 0;
  function step(t) {
    if (!speed) { raf = 0; return; }
    if (last) {
      acc += speed * (t - last) / 1000;
      var px = Math.floor(acc);
      if (px >= 1) { acc -= px; window.scrollBy(0, px); }
    }
    last = t;
    raf = requestAnimationFrame(step);
  }
  window.__abdoAuto = function (pxPerSec) {
    speed = pxPerSec > 0 ? pxPerSec : 0;
    last = 0; acc = 0;
    if (speed > 0 && !raf) raf = requestAnimationFrame(step);
    return true;
  };
  window.__abdoAutoOn = function () { return speed > 0 ? 1 : 0; };
  window.addEventListener('touchstart', function () { speed = 0; }, { passive: true });
  window.__abdoPage = function () {
    try {
      var d = document.scrollingElement || document.documentElement;
      var y = d.scrollTop, h = window.innerHeight, probe = y + h * 0.35;
      var ms = document.querySelectorAll('.abdo-ch-start');
      var start = 0, end = 1e12;
      for (var i = 0; i < ms.length; i++) {
        var top = ms[i].getBoundingClientRect().top + y;
        if (top <= probe) {
          start = top;
          end = (i + 1 < ms.length) ? ms[i + 1].getBoundingClientRect().top + y : 1e12;
        }
      }
      var imgs = document.images, total = 0, cur = 0;
      for (var k = 0; k < imgs.length; k++) {
        var r = imgs[k].getBoundingClientRect();
        if (r.height < 30) continue;
        var t = r.top + y;
        if (t >= start - 2 && t < end) {
          total++;
          if (t <= probe) cur++;
        }
      }
      if (total === 0) return '';
      return Math.max(1, cur) + '/' + total;
    } catch (e) { return ''; }
  };
})();
"""
}
