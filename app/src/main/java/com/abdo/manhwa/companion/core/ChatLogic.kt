package com.abdo.manhwa.companion.core

/** ما تعرفه المساعدة عن مانهوا واحدة. لا يُرسل محتوى الفصول أبداً. */
data class BookInfo(
    val title: String,
    val description: String,
    val favorite: Boolean,
    val totalChapters: Int,
    val readChapters: Int,
    val lastChapter: String?,
    val lastReadAt: Long
) {
    val unread: Int get() = (totalChapters - readChapters).coerceAtLeast(0)
}

data class Reply(val text: String, val expression: Expression, val gesture: Gesture)

object ChatLogic {

    private val emotionTag = Regex("""\[\s*(?:emotion|مشاعر)\s*:\s*([a-zA-Z_]+)\s*]""", RegexOption.IGNORE_CASE)
    private val gestureTag = Regex("""\[\s*gesture\s*:\s*([a-zA-Z_]+)\s*]""", RegexOption.IGNORE_CASE)

    /** يفصل وسوم المشاعر والإيماءة عن نص الرد، ويتجاهل أي قيمة غير معروفة */
    fun parseReply(raw: String): Reply {
        val e = emotionTag.find(raw)?.groupValues?.get(1)?.uppercase()
        val g = gestureTag.find(raw)?.groupValues?.get(1)?.uppercase()
        val text = raw.replace(emotionTag, "").replace(gestureTag, "").trim()
        val expression = Expression.values().firstOrNull { it.name == e } ?: guessExpression(text)
        val gesture = Gesture.values().firstOrNull { it.name == g } ?: Gesture.NONE
        return Reply(text, expression, gesture)
    }

    fun guessExpression(text: String): Expression {
        fun any(vararg words: String) = words.any { it in text }
        return when {
            any("حزين", "للأسف", "آسف", "مؤسف") -> Expression.SAD
            any("واو", "مذهل", "لا أصدق", "مفاجأة") -> Expression.SURPRISE
            any("رائع", "ممتاز", "جميل", "هههه", "سعيدة", "أهلا", "مرحبا") -> Expression.JOY
            any("أقترح", "دعني أفكر", "ربما", "أظن") -> Expression.THINKING
            else -> Expression.NEUTRAL
        }
    }

    /** يزيل «و» و«ال» من أول الكلمة حتى تتطابق «وأبراج» مع «الأبراج» */
    private fun stem(word: String): String {
        val w = if (word.length > 3 && word.startsWith("و")) word.drop(1) else word
        return if (w.length > 4 && w.startsWith("ال")) w.drop(2) else w
    }

    /** ترتيب الترشيحات من المكتبة حسب الذوق: كلمات مشتركة مع المفضلة وما قُرئ */
    fun recommend(books: List<BookInfo>, limit: Int = 3): List<BookInfo> {
        fun words(b: BookInfo) = (b.title + " " + b.description)
            .split(Regex("[^\\p{L}\\p{N}]+")).map { stem(it.lowercase()) }.filter { it.length >= 3 }.toSet()
        val liked = books.filter { it.favorite || it.readChapters >= 3 }
        val taste = HashMap<String, Int>()
        liked.forEach { b -> words(b).forEach { taste.merge(it, if (b.favorite) 2 else 1, Int::plus) } }
        fun score(b: BookInfo): Int =
            words(b).sumOf { taste[it] ?: 0 } + (if (b.favorite) 3 else 0) + (if (b.readChapters == 0) 2 else 0)
        return books.filter { it.unread > 0 }.sortedByDescending { score(it) }.take(limit)
    }

    /** ردود محلية بسيطة تعمل بدون خادم */
    fun offlineReply(message: String, books: List<BookInfo>): Reply {
        fun any(vararg words: String) = words.any { it in message }
        val last = books.filter { it.lastChapter != null }.maxByOrNull { it.lastReadAt }
        return when {
            any("رشح", "رشّح", "اقترح", "ماذا أقرأ", "وش أقرأ") -> {
                val picks = recommend(books)
                if (picks.isEmpty()) Reply("لا يوجد في مكتبتك شيء غير مقروء الآن. أضف مانهوا جديدة وأرشّح لك.", Expression.THINKING, Gesture.NONE)
                else Reply("من مكتبتك أقترح:\n" + picks.joinToString("\n") { "• ${it.title} (${it.unread} فصل غير مقروء)" }, Expression.JOY, Gesture.CLAP)
            }
            any("آخر فصل", "وين وصلت", "أين وصلت", "توقفت") ->
                if (last == null) Reply("لم تبدأ أي قراءة بعد.", Expression.NEUTRAL, Gesture.NONE)
                else Reply("آخر ما قرأت: «${last.title}»، ${last.lastChapter}.", Expression.JOY, Gesture.NONE)
            any("مرحبا", "أهلا", "السلام", "هلا") -> Reply("أهلاً بك! تحب أرشّح لك شيئاً؟", Expression.JOY, Gesture.WAVE)
            else -> Reply(
                "أنا الآن بدون اتصال بالخادم، فأقدر على الترشيح من مكتبتك وتذكيرك بآخر فصل. لمناقشة القصص أضف عنوان الخادم من الإعدادات.",
                Expression.THINKING, Gesture.NONE
            )
        }
    }

    /** سطر لكل مانهوا يُرسل للخادم، الأحدث قراءة أولاً */
    fun libraryForServer(books: List<BookInfo>, limit: Int = 40): List<BookInfo> =
        books.sortedWith(compareByDescending<BookInfo> { it.lastReadAt }.thenByDescending { it.favorite }).take(limit)
}
