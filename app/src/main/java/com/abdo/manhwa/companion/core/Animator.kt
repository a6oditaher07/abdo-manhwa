package com.abdo.manhwa.companion.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class Expression { NEUTRAL, JOY, SURPRISE, SAD, THINKING, WINK, LOVE, SLEEPY, SHY, POUT }

enum class Gesture(val seconds: Float) { NONE(0f), WAVE(2.6f), CLAP(2.2f), PEACE(2.0f), GIGGLE(2.0f) }

/** حالة الشخصية في لحظة واحدة */
data class Pose(
    val breath: Float = 0f,       // -1..1
    val blink: Float = 0f,        // 0 مفتوحة، 1 مغمضة
    val lookX: Float = 0f,        // -1..1
    val lookY: Float = 0f,
    val mouth: Float = 0f,        // فتحة الفم عند الكلام 0..1
    val hair: Float = 0f,         // إزاحة أطراف الشعر
    val dangle: Float = 0f,       // تأرجح الأقراط والإكسسوارات (درجات)
    val cloth: Float = 0f,        // تأرجح أطراف الملابس
    val sway: Float = 0f,         // انتقال وزن الجسم
    val bounce: Float = 0f,       // ارتداد عمودي مع الإيماءات
    val expression: Expression = Expression.NEUTRAL,
    val gesture: Gesture = Gesture.NONE,
    val gestureT: Float = 0f,     // الزمن منذ بدء الإيماءة
    val gestureAmount: Float = 0f // 0..1 دخول وخروج ناعم
)

/** نابض مخمّد بسيط للحركة الفيزيائية */
class Spring(private val stiffness: Float, private val damping: Float) {
    var value = 0f; private set
    private var velocity = 0f

    fun step(target: Float, dt: Float): Float {
        var left = min(dt, 0.1f)
        while (left > 0f) {
            val h = min(left, 1f / 120f)
            velocity += ((target - value) * stiffness - velocity * damping) * h
            value += velocity * h
            left -= h
        }
        return value
    }

    fun reset() { value = 0f; velocity = 0f }
}

/** يحوّل الزمن واللمس والمحادثة إلى حركة: رمش، تنفس، تتبّع، شفاه، فيزياء، إيماءات */
class Animator(private val random: Random = Random.Default) {
    var reduceMotion = false
    var speaking = false
    var expression = Expression.NEUTRAL

    private var targetX = 0f
    private var targetY = 0f
    private var time = 0f
    private var nextBlink = 2f
    private var blinkStart = -1f
    private var gesture = Gesture.NONE
    private var gestureStart = 0f

    private val headX = Spring(60f, 12f)
    private val headY = Spring(60f, 12f)
    private val hair = Spring(38f, 4.5f)
    private val dangle = Spring(55f, 3.2f)
    private val cloth = Spring(30f, 5f)
    private val body = Spring(12f, 5f)
    private val lips = Spring(420f, 32f)

    fun look(x: Float, y: Float) {
        targetX = x.coerceIn(-1f, 1f); targetY = y.coerceIn(-1f, 1f)
    }

    fun play(g: Gesture) {
        gesture = g; gestureStart = time
    }

    fun step(dt: Float): Pose {
        time += dt

        if (time >= nextBlink && blinkStart < 0f) blinkStart = time
        var blink = 0f
        if (blinkStart >= 0f) {
            val p = (time - blinkStart) / 0.18f
            if (p >= 1f) {
                blinkStart = -1f
                nextBlink = time + 2f + random.nextFloat() * 3.5f
            } else blink = 1f - abs(p * 2f - 1f)
        }

        val calm = reduceMotion
        val hx = headX.step(if (calm) targetX * 0.3f else targetX, dt)
        val hy = headY.step(if (calm) targetY * 0.3f else targetY, dt)

        val wind = sin(time * 1.1f) * 0.6f + sin(time * 2.3f) * 0.25f
        val talkTarget = if (speaking) {
            max(0f, 0.45f + 0.4f * sin(time * 17f) + 0.25f * sin(time * 7.3f))
        } else 0f
        val mouth = lips.step(talkTarget, dt).coerceIn(0f, 1f)

        var t = time - gestureStart
        if (gesture != Gesture.NONE && t > gesture.seconds) gesture = Gesture.NONE
        if (gesture == Gesture.NONE) t = 0f
        val amount = if (gesture == Gesture.NONE) 0f else
            (min(t / 0.3f, (gesture.seconds - t) / 0.3f)).coerceIn(0f, 1f)

        if (calm) {
            hair.reset(); dangle.reset(); cloth.reset(); body.reset()
            return Pose(
                blink = blink, lookX = hx, lookY = hy, mouth = mouth, expression = expression,
                gesture = gesture, gestureT = 0.4f, gestureAmount = if (gesture == Gesture.NONE) 0f else 1f
            )
        }

        val bounce = if (gesture == Gesture.CLAP || gesture == Gesture.GIGGLE) abs(sin(t * 9f)) * 3f * amount else 0f
        val sway = body.step(sin(time * 0.55f) * 0.8f + hx * 0.5f, dt)
        // أطراف الشعر والملابس تتأخر عن حركة الرأس والجسم
        return Pose(
            breath = sin(time * 1.7f),
            blink = blink,
            lookX = hx,
            lookY = hy,
            mouth = mouth,
            hair = hair.step(wind * 3f - hx * 9f + bounce, dt),
            dangle = dangle.step(wind * 5f - hx * 18f + bounce * 3f, dt),
            cloth = cloth.step(wind * 2f - sway * 4f, dt),
            sway = sway,
            bounce = bounce,
            expression = expression,
            gesture = gesture,
            gestureT = t,
            gestureAmount = amount
        )
    }
}
