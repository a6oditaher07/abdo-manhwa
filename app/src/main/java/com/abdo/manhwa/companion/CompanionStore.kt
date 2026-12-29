package com.abdo.manhwa.companion

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.abdo.manhwa.companion.core.CharacterConfig
import org.json.JSONArray
import org.json.JSONObject

data class ChatMessage(val fromUser: Boolean, val text: String, val time: Long = System.currentTimeMillis())

/** يحفظ شخصية المساعدة وإعداداتها وسجل المحادثة على الهاتف */
class CompanionStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("companion", Context.MODE_PRIVATE)

    var config by mutableStateOf(CharacterConfig.decode(prefs.getString("config", null)))
        private set

    fun saveConfig(value: CharacterConfig) {
        config = value
        prefs.edit().putString("config", value.encode()).apply()
    }

    var serverUrl: String
        get() = prefs.getString("serverUrl", "").orEmpty()
        set(v) = prefs.edit().putString("serverUrl", v.trim().trimEnd('/')).apply()

    var appToken: String
        get() = prefs.getString("appToken", "").orEmpty()
        set(v) = prefs.edit().putString("appToken", v.trim()).apply()

    var reduceMotion by mutableStateOf(prefs.getBoolean("reduceMotion", false))
        private set
    var reminders by mutableStateOf(prefs.getBoolean("reminders", true))
        private set
    var voice by mutableStateOf(prefs.getBoolean("voice", false))
        private set

    fun setFlag(key: String, value: Boolean) {
        when (key) {
            "reduceMotion" -> reduceMotion = value
            "reminders" -> reminders = value
            "voice" -> voice = value
        }
        prefs.edit().putBoolean(key, value).apply()
    }

    fun loadHistory(): List<ChatMessage> = try {
        val array = JSONArray(prefs.getString("history", "[]"))
        (0 until array.length()).map {
            val o = array.getJSONObject(it)
            ChatMessage(o.getBoolean("u"), o.getString("t"), o.optLong("at"))
        }
    } catch (e: org.json.JSONException) {
        emptyList()
    }

    fun saveHistory(messages: List<ChatMessage>) {
        val array = JSONArray()
        messages.takeLast(100).forEach { array.put(JSONObject().put("u", it.fromUser).put("t", it.text).put("at", it.time)) }
        prefs.edit().putString("history", array.toString()).apply()
    }

    var lastChapterCheck: Long
        get() = prefs.getLong("lastCheck", 0L)
        set(v) = prefs.edit().putLong("lastCheck", v).apply()

    /** عدد فصول الموقع عند آخر فحص، لمعرفة الجديد فعلاً (-1 إن لم يُفحص من قبل) */
    fun knownTotal(mangaId: Long) = prefs.getInt("total:$mangaId", -1)
    fun setKnownTotal(mangaId: Long, total: Int) = prefs.edit().putInt("total:$mangaId", total).apply()
}
