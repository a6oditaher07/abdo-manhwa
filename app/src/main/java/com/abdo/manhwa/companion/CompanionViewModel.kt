package com.abdo.manhwa.companion

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.abdo.manhwa.ManhwaApplication
import com.abdo.manhwa.companion.core.Animator
import com.abdo.manhwa.companion.core.BookInfo
import com.abdo.manhwa.companion.core.ChatLogic
import com.abdo.manhwa.companion.core.Expression
import com.abdo.manhwa.companion.core.Gesture
import com.abdo.manhwa.companion.core.Reply
import com.abdo.manhwa.download.DownloadCenter
import com.abdo.manhwa.download.SourceStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class CompanionViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = (app as ManhwaApplication).repository
    val store = CompanionStore(app)
    val animator = Animator()
    private val voice = Voice(app) { animator.speaking = it }

    var messages by mutableStateOf(store.loadHistory())
        private set
    var busy by mutableStateOf(false)
        private set
    var checking by mutableStateOf(false)
        private set
    var notice by mutableStateOf<String?>(null)

    private var talkJob: Job? = null

    init {
        if (messages.isEmpty()) {
            add(ChatMessage(false, "أهلاً! أنا ${store.config.name}، مساعدتك الرقمية (ذكاء اصطناعي). أرشّح لك من مكتبتك وأتذكر أين وصلت."))
        }
        animator.play(Gesture.WAVE)
    }

    /** عند فتح الدردشة: فحص تلقائي للفصول مرة كل 12 ساعة إن كان التذكير مفعلاً */
    fun onOpen() {
        if (store.reminders && System.currentTimeMillis() - store.lastChapterCheck > CHECK_EVERY) checkNewChapters(false)
    }

    private fun add(message: ChatMessage) {
        messages = (messages + message).takeLast(100)
        store.saveHistory(messages)
    }

    private suspend fun books(): List<BookInfo> = repository.observeLibrary().first().map { manga ->
        val (total, read) = repository.chapterCounts(manga.id)
        BookInfo(
            manga.title, manga.description, manga.isFavorite, total, read,
            manga.lastReadChapterId?.let { repository.getChapter(it)?.title }, manga.lastReadAt
        )
    }

    fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || busy) return
        voice.stop()
        add(ChatMessage(true, clean))
        busy = true
        animator.expression = Expression.THINKING
        viewModelScope.launch {
            try {
                val books = books()
                val reply = if (store.serverUrl.isBlank()) {
                    delay(400)
                    ChatLogic.offlineReply(clean, books)
                } else try {
                    ChatLogic.parseReply(
                        ChatClient.chat(store.serverUrl, store.appToken, store.config, messages, ChatLogic.libraryForServer(books))
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    notice = "تعذّر الاتصال: ${e.message}"
                    ChatLogic.offlineReply(clean, books)
                }
                say(reply)
            } finally {
                busy = false
            }
        }
    }

    private fun say(reply: Reply) {
        add(ChatMessage(false, reply.text))
        animator.expression = reply.expression
        if (reply.gesture != Gesture.NONE) animator.play(reply.gesture)
        talkJob?.cancel()
        val spoken = store.voice && voice.speak(reply.text, store.config.tone)
        talkJob = viewModelScope.launch {
            if (!spoken) {
                animator.speaking = true
                delay((reply.text.length * 45L).coerceIn(700L, 6000L))
                animator.speaking = false
            }
            delay(5000)
            animator.expression = Expression.NEUTRAL
        }
    }

    /**
     * يفحص مواقع آخر 5 مانهوا قرأتها ويخبرك بالفصول التي ظهرت منذ الفحص السابق.
     * يعمل والتطبيق مفتوح لأن فحص المواقع يحتاج صفحة ويب مخفية.
     */
    fun checkNewChapters(manual: Boolean) {
        if (checking) return
        checking = true
        viewModelScope.launch {
            val context = getApplication<Application>()
            val news = mutableListOf<String>()
            var checked = 0
            try {
                DownloadCenter.init(context)
                val candidates = repository.observeLibrary().first()
                    .sortedByDescending { it.lastReadAt }
                    .mapNotNull { m -> SourceStore.get(context, m.title)?.let { m to it } }
                    .take(5)
                for ((manga, url) in candidates) {
                    // المستخدم قد يوقف التذكير أثناء الفحص
                    if (!manual && !store.reminders) break
                    try {
                        val info = DownloadCenter.checkManga(manga.title, url)
                        val before = store.knownTotal(manga.id)
                        if (before >= 0 && info.total > before) news += "«${manga.title}»: ${info.total - before} فصل جديد"
                        store.setKnownTotal(manga.id, info.total)
                        checked++
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // موقع متعطل لا يمنع فحص الباقي
                    }
                }
                if (checked > 0) store.lastChapterCheck = System.currentTimeMillis()
                when {
                    news.isNotEmpty() && (manual || store.reminders) ->
                        say(Reply("عندي خبر! فصول جديدة:\n" + news.joinToString("\n"), Expression.SURPRISE, Gesture.CLAP))
                    manual -> notice = if (checked == 0) "لم أستطع فحص أي مانهوا (لا يوجد رابط مصدر أو لا اتصال)"
                    else "فحصت $checked ولا توجد فصول جديدة منذ آخر فحص"
                }
            } finally {
                checking = false
            }
        }
    }

    fun report(message: ChatMessage) {
        messages = messages - message
        store.saveHistory(messages)
        notice = "أُخفي الرد"
        if (store.serverUrl.isNotBlank()) viewModelScope.launch {
            try {
                ChatClient.report(store.serverUrl, store.appToken, message.text)
                notice = "وصل البلاغ وأُخفي الرد"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notice = "أُخفي الرد، لكن تعذّر إرسال البلاغ"
            }
        }
    }

    fun clearHistory() {
        voice.stop()
        messages = emptyList()
        store.saveHistory(messages)
    }

    fun stopVoice() = voice.stop()

    override fun onCleared() = voice.release()

    private companion object {
        const val CHECK_EVERY = 12L * 60 * 60 * 1000
    }
}
