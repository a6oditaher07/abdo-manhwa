package com.abdo.manhwa.companion.core

/** خيارات التخصيص. كل الألوان بصيغة ARGB. الشخصية امرأة بالغة (25 سنة) بملابس محتشمة دائماً. */
object Options {
    val skin = listOf(0xFFFFE6DAL, 0xFFFBD5C2L, 0xFFEFC0A0L, 0xFFD39B76L, 0xFFAE7351L, 0xFF7F5038L)
    val hairColor = listOf(0xFF3B2430L, 0xFF17131CL, 0xFF6B3F2AL, 0xFF8E3B33L, 0xFFD9B06AL, 0xFFC9C9DCL, 0xFFD97FA6L, 0xFF8E7BCBL, 0xFF3D5A8AL)
    val eyeColor = listOf(0xFF7A4A3AL, 0xFF9A7B3FL, 0xFF4F8A62L, 0xFF4A7FC1L, 0xFF8A63C9L, 0xFF7B8499L, 0xFFC98A2EL)

    val hairStyle = listOf("طويل ناعم", "قصير (بوب)", "طويل مموج", "ذيلان بشرائط", "ضفيرة جانبية", "كعكة مرفوعة", "ذيل جانبي", "طبقات مموجة", "قصير جداً", "نصف مرفوع")
    val hairLength = listOf("قصير", "متوسط", "طويل")
    val faceShape = listOf("بيضوي", "مستدير", "قلبي", "مستطيل")
    val height = listOf("قصيرة", "متوسطة", "طويلة")
    val body = listOf("نحيف", "متوسط", "ممتلئ", "رياضي")
    val outfit = listOf("قميص أبيض وتنورة", "طقم أسود", "بلوزة وبنطال", "سترة جينز", "سترة بيضاء", "جاكيت أسود", "فستان طويل", "عباءة")
    val socks = listOf("بدون", "بيضاء", "شفافة فاتحة", "سوداء", "مخططة")
    val headpiece = listOf("بدون", "فيونكة", "زهرة", "تاج ذهبي", "تاج فضي", "أذنا قطة", "جناحان صغيران")
    val earrings = listOf("بدون", "قلوب", "حلقات", "أهلّة", "نجوم", "قطرات")
    val wings = listOf("بدون", "أجنحة ملائكية")
    val tone = listOf("ودودة", "مرحة", "هادئة", "رسمية", "حماسية")
}

data class CharacterConfig(
    val name: String = "ليان",
    val tone: Int = 0,
    val skin: Int = 1,
    val hairStyle: Int = 2,
    val hairLength: Int = 2,
    val hairColor: Int = 0,
    val eyeColor: Int = 0,
    val faceShape: Int = 0,
    val height: Int = 1,
    val body: Int = 1,
    val outfit: Int = 0,
    val socks: Int = 1,
    val headpiece: Int = 2,
    val earrings: Int = 5,
    val wings: Int = 0
) {
    /** يضمن أن كل قيمة ضمن الخيارات المتاحة (بيانات محفوظة من إصدار آخر مثلاً) */
    fun sanitized() = copy(
        name = name.replace("\n", " ").trim().take(24).ifEmpty { "ليان" },
        tone = tone.fit(Options.tone), skin = skin.fit(Options.skin),
        hairStyle = hairStyle.fit(Options.hairStyle), hairLength = hairLength.fit(Options.hairLength),
        hairColor = hairColor.fit(Options.hairColor), eyeColor = eyeColor.fit(Options.eyeColor),
        faceShape = faceShape.fit(Options.faceShape), height = height.fit(Options.height),
        body = body.fit(Options.body), outfit = outfit.fit(Options.outfit), socks = socks.fit(Options.socks),
        headpiece = headpiece.fit(Options.headpiece), earrings = earrings.fit(Options.earrings),
        wings = wings.fit(Options.wings)
    )

    private fun Int.fit(list: List<*>) = coerceIn(0, list.lastIndex)

    fun encode(): String = listOf(
        "name" to name.replace("\n", " "), "tone" to tone, "skin" to skin, "hairStyle" to hairStyle,
        "hairLength" to hairLength, "hairColor" to hairColor, "eyeColor" to eyeColor, "faceShape" to faceShape,
        "height" to height, "body" to body, "outfit" to outfit, "socks" to socks, "headpiece" to headpiece,
        "earrings" to earrings, "wings" to wings
    ).joinToString("\n") { "${it.first}=${it.second}" }

    companion object {
        fun decode(text: String?): CharacterConfig {
            val d = CharacterConfig()
            if (text.isNullOrBlank()) return d
            val m = text.lines().filter { '=' in it }.associate { it.substringBefore('=') to it.substringAfter('=') }
            fun i(key: String, fallback: Int) = m[key]?.toIntOrNull() ?: fallback
            return CharacterConfig(
                name = m["name"] ?: d.name, tone = i("tone", d.tone), skin = i("skin", d.skin),
                hairStyle = i("hairStyle", d.hairStyle), hairLength = i("hairLength", d.hairLength),
                hairColor = i("hairColor", d.hairColor), eyeColor = i("eyeColor", d.eyeColor),
                faceShape = i("faceShape", d.faceShape), height = i("height", d.height), body = i("body", d.body),
                outfit = i("outfit", d.outfit), socks = i("socks", d.socks), headpiece = i("headpiece", d.headpiece),
                earrings = i("earrings", d.earrings), wings = i("wings", d.wings)
            ).sanitized()
        }
    }
}
