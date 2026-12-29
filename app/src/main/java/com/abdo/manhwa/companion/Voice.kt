package com.abdo.manhwa.companion

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** صوت عربي اختياري من محرك النطق في الهاتف. onSpeaking يحرّك الشفاه مع الصوت. */
class Voice(context: Context, private val onSpeaking: (Boolean) -> Unit) {
    private var ready = false
    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            val result = if (status == TextToSpeech.SUCCESS) tts?.setLanguage(Locale("ar")) else null
            ready = result != null && result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = onSpeaking(true)
            override fun onDone(id: String?) = onSpeaking(false)
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) = onSpeaking(false)
            override fun onStop(id: String?, interrupted: Boolean) = onSpeaking(false)
        })
    }

    /** يعيد false إن لم يتوفر صوت عربي */
    fun speak(text: String, tone: Int): Boolean {
        val engine = tts ?: return false
        if (!ready) return false
        engine.setPitch(listOf(1.1f, 1.2f, 1.0f, 1.0f, 1.25f)[tone.coerceIn(0, 4)])
        engine.setSpeechRate(listOf(1.0f, 1.08f, 0.9f, 0.95f, 1.15f)[tone.coerceIn(0, 4)])
        return engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "companion") == TextToSpeech.SUCCESS
    }

    fun stop() { tts?.stop(); onSpeaking(false) }

    fun release() { tts?.shutdown(); tts = null }
}
