package com.abdo.manhwa.util

import android.content.Context

/**
 * الفصول المميّزة بنجمة. تُحفظ معرّفات الفصول في SharedPreferences
 * (بلا تغيير في قاعدة البيانات حتى لا تُمسح المكتبة).
 */
object ChapterStars {

    private const val PREFS = "abdo_stars"
    private const val KEY = "ids"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun all(context: Context): Set<Long> =
        prefs(context).getStringSet(KEY, emptySet())?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet()

    /** يبدّل حالة النجمة ويُعيد الحالة الجديدة (true = عليه نجمة) */
    fun toggle(context: Context, chapterId: Long): Boolean {
        val set = all(context).toMutableSet()
        val nowStarred = if (set.contains(chapterId)) { set.remove(chapterId); false } else { set.add(chapterId); true }
        prefs(context).edit().putStringSet(KEY, set.map { it.toString() }.toSet()).apply()
        return nowStarred
    }

    fun remove(context: Context, chapterId: Long) {
        val set = all(context).toMutableSet()
        if (set.remove(chapterId)) {
            prefs(context).edit().putStringSet(KEY, set.map { it.toString() }.toSet()).apply()
        }
    }
}
