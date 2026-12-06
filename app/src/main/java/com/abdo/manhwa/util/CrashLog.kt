package com.abdo.manhwa.util

import android.content.Context
import android.util.Log
import java.io.File
import java.util.Date

/**
 * يحفظ نص آخر انهيار للتطبيق في ملف، فيظهر في المرة التالية لفتح التطبيق مع زر نسخ،
 * ليسهل معرفة سبب الانهيار بدون أدوات المطوّرين.
 */
object CrashLog {
    private const val FILE = "last_crash.txt"

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        if (previous is Recorder) return
        Thread.setDefaultUncaughtExceptionHandler(Recorder(app, previous))
    }

    fun read(context: Context): String? = try {
        val f = File(context.applicationContext.filesDir, FILE)
        if (f.exists()) f.readText().takeIf { it.isNotBlank() } else null
    } catch (e: Throwable) {
        null
    }

    fun clear(context: Context) {
        try {
            File(context.applicationContext.filesDir, FILE).delete()
        } catch (_: Throwable) {
        }
    }

    private class Recorder(
        private val app: Context,
        private val previous: Thread.UncaughtExceptionHandler?
    ) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(t: Thread, e: Throwable) {
            try {
                File(app.filesDir, FILE).writeText(
                    "الوقت: ${Date()}\nالخيط: ${t.name}\n" + Log.getStackTraceString(e).take(6000)
                )
            } catch (_: Throwable) {
            }
            previous?.uncaughtException(t, e)
        }
    }
}
