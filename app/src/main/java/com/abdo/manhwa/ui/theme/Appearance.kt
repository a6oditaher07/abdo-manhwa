package com.abdo.manhwa.ui.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color

class Palette(val title: String, val bg: Color, val surface: Color, val variant: Color, val accent: Color, val second: Color)

val Palettes = listOf(
    Palette("حبر وختم أحمر", Color(0xFF121110), Color(0xFF1C1A18), Color(0xFF2A2724), Color(0xFFD9523F), Color(0xFFE8C39E)),
    Palette("ساكورا ليلية", Color(0xFF1A1218), Color(0xFF261A23), Color(0xFF372532), Color(0xFFE58FA8), Color(0xFFA9C5A0)),
    Palette("غابة وكهرمان", Color(0xFF0F1613), Color(0xFF17211D), Color(0xFF22302A), Color(0xFFD99A3D), Color(0xFF8FBFA8)),
    Palette("زجاج ليلي", Color(0xFF0A0F1E), Color(0xFF151D30), Color(0xFF1F2940), Color(0xFF8B7CFF), Color(0xFF34D3A6))
)

object Appearance {
    private var prefs: SharedPreferences? = null
    var palette by mutableIntStateOf(0); private set
    var background by mutableIntStateOf(0); private set // 0 مانغا 1 ساكورا 2 ليل 3 شفق 4 بدون
    var font by mutableIntStateOf(0); private set
    var motion by mutableIntStateOf(2); private set     // 0 متوقفة 1 هادئة 2 غنية
    var card by mutableIntStateOf(0); private set

    fun load(context: Context) {
        val p = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
        prefs = p
        palette = p.getInt("palette", 0); background = p.getInt("background", 0)
        // تطبيق المظهر الزجاجي مرة واحدة، ويبقى بإمكان المستخدم تغييره
        if (!p.getBoolean("glass_v1", false)) {
            palette = 3; background = 3
            p.edit().putBoolean("glass_v1", true).putInt("palette", 3).putInt("background", 3).apply()
        }
        font = p.getInt("font", 0); motion = p.getInt("motion", 2); card = p.getInt("card", 0)
    }

    fun set(key: String, v: Int) {
        when (key) { "palette" -> palette = v; "background" -> background = v; "font" -> font = v; "motion" -> motion = v; "card" -> card = v }
        prefs?.edit()?.putInt(key, v)?.apply()
    }

    val colors get() = Palettes[palette.coerceIn(Palettes.indices)]
    val cardCorner get() = listOf(18, 4, 30)[card.coerceIn(0, 2)]
}
