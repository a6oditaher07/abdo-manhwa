package com.abdo.manhwa.companion

import com.abdo.manhwa.companion.core.BookInfo
import com.abdo.manhwa.companion.core.CharacterConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** يتصل بالخادم الوسيط فقط. لا يوجد أي مفتاح ذكاء اصطناعي داخل التطبيق. */
object ChatClient {

    suspend fun chat(
        server: String, token: String, config: CharacterConfig,
        history: List<ChatMessage>, books: List<BookInfo>
    ): String {
        val messages = JSONArray()
        history.takeLast(20).forEach {
            messages.put(JSONObject().put("role", if (it.fromUser) "user" else "assistant").put("text", it.text))
        }
        val library = JSONArray()
        books.forEach {
            library.put(
                JSONObject().put("title", it.title).put("description", it.description.take(200))
                    .put("favorite", it.favorite).put("totalChapters", it.totalChapters)
                    .put("readChapters", it.readChapters).put("lastChapter", it.lastChapter ?: "")
            )
        }
        val body = JSONObject().put("name", config.name).put("tone", config.tone)
            .put("messages", messages).put("library", library)
        return post("$server/v1/chat", token, body).getString("reply")
    }

    suspend fun report(server: String, token: String, text: String) {
        post("$server/v1/report", token, JSONObject().put("text", text.take(2000)))
    }

    private suspend fun post(url: String, token: String, body: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://")) throw IOException("عنوان الخادم يجب أن يبدأ بـ https://")
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 60000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("X-App-Token", token)
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            if (code != 200) throw IOException(
                when (code) {
                    401 -> "رمز التطبيق غير صحيح"
                    429 -> "طلبات كثيرة، انتظر دقيقة"
                    502 -> "الخادم لم يستطع الوصول لنموذج الذكاء الاصطناعي"
                    else -> "خطأ من الخادم ($code)"
                }
            )
            JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }
}
