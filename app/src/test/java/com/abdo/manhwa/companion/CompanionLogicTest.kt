package com.abdo.manhwa.companion

import com.abdo.manhwa.companion.core.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionLogicTest {

    private fun book(title: String, favorite: Boolean = false, read: Int = 0, total: Int = 10, about: String = "") =
        BookInfo(title, about, favorite, total, read, if (read > 0) "الفصل $read" else null, read.toLong())

    @Test
    fun configSurvivesEncodingAndRejectsBadValues() {
        val c = CharacterConfig(name = "نور", hairStyle = 7, outfit = 7, wings = 1)
        assertEquals(c, CharacterConfig.decode(c.encode()))
        assertEquals(Options.outfit.lastIndex, CharacterConfig.decode("outfit=99").outfit)
        assertEquals(CharacterConfig(), CharacterConfig.decode(null))
    }

    @Test
    fun replyTagsAreRemovedFromText() {
        val r = ChatLogic.parseReply("أهلاً\n[emotion:SURPRISE][gesture:WAVE]")
        assertEquals("أهلاً", r.text)
        assertEquals(Expression.SURPRISE, r.expression)
        assertEquals(Gesture.WAVE, r.gesture)
    }

    @Test
    fun recommendationsFollowTasteAndSkipFinished() {
        val books = listOf(
            book("مفضلة", favorite = true, read = 10, about = "سحر وأبراج"),
            book("مدرسية", about = "حياة مدرسة"),
            book("ساحرة", about = "سحر داخل أبراج")
        )
        assertEquals(listOf("ساحرة", "مدرسية"), ChatLogic.recommend(books).map { it.title })
    }

    @Test
    fun everyOptionDrawsFiniteShapes() {
        val configs = (0..9).map {
            CharacterConfig(hairStyle = it, outfit = it % 8, socks = it % 5, headpiece = it % 7, earrings = it % 6, body = it % 4, faceShape = it % 4, wings = it % 2)
        }
        for (cfg in configs) for (e in Expression.values()) for (g in Gesture.values()) {
            val shapes = Rig.build(cfg, Pose(expression = e, gesture = g, gestureAmount = 1f, gestureT = 0.4f, blink = 0.5f))
            assertTrue(shapes.size > 40)
            assertTrue(shapes.all { s -> s.pts.all { it.isFinite() } })
        }
    }

    @Test
    fun animatorBlinksAndRespectsReducedMotion() {
        val animator = Animator(kotlin.random.Random(1))
        var blinked = false
        repeat(600) { if (animator.step(1f / 60f).blink > 0.5f) blinked = true }
        assertTrue(blinked)
        animator.reduceMotion = true
        val pose = animator.step(1f / 60f)
        assertEquals(0f, pose.hair, 0f)
        assertEquals(0f, pose.breath, 0f)
    }
}
