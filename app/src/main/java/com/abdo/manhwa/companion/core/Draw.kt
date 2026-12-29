package com.abdo.manhwa.companion.core

import kotlin.math.cos
import kotlin.math.sin

/** أوامر رسم مستقلة عن أندرويد: يرسمها Compose في التطبيق، وأداة المعاينة على الحاسوب */
class Shape(
    /** 'M' نقطة (2)، 'L' خط (2)، 'Q' منحنى (4)، 'C' منحنى (6)، 'Z' إغلاق (0) */
    val ops: CharArray,
    val pts: FloatArray,
    val fill: Long?,
    val fillEnd: Long?,
    val gradientY0: Float,
    val gradientY1: Float,
    val stroke: Long?,
    val strokeWidth: Float
)

class PathBuilder(private val map: (Float, Float) -> Pair<Float, Float>) {
    private val ops = StringBuilder()
    private val pts = ArrayList<Float>(64)

    private fun add(x: Float, y: Float) {
        val (a, b) = map(x, y); pts.add(a); pts.add(b)
    }

    fun m(x: Float, y: Float) { ops.append('M'); add(x, y) }
    fun l(x: Float, y: Float) { ops.append('L'); add(x, y) }
    fun q(cx: Float, cy: Float, x: Float, y: Float) { ops.append('Q'); add(cx, cy); add(x, y) }
    fun c(ax: Float, ay: Float, bx: Float, by: Float, x: Float, y: Float) { ops.append('C'); add(ax, ay); add(bx, by); add(x, y) }
    fun z() { ops.append('Z') }

    fun oval(cx: Float, cy: Float, rx: Float, ry: Float) {
        val kx = rx * 0.5523f; val ky = ry * 0.5523f
        m(cx + rx, cy)
        c(cx + rx, cy + ky, cx + kx, cy + ry, cx, cy + ry)
        c(cx - kx, cy + ry, cx - rx, cy + ky, cx - rx, cy)
        c(cx - rx, cy - ky, cx - kx, cy - ry, cx, cy - ry)
        c(cx + kx, cy - ry, cx + rx, cy - ky, cx + rx, cy)
        z()
    }

    fun build(fill: Long?, stroke: Long?, width: Float, fillEnd: Long?, y0: Float, y1: Float) = Shape(
        ops.toString().toCharArray(), pts.toFloatArray(), fill, fillEnd,
        map(200f, y0).second, map(200f, y1).second, stroke, width
    )
}

/** لوحة تجمع الأشكال مع دعم التحويلات (إمالة الرأس، الطول، التنفس) */
class Painter {
    val shapes = ArrayList<Shape>(400)
    private var map: (Float, Float) -> Pair<Float, Float> = { x, y -> x to y }
    private var widthScale = 1f

    fun path(
        fill: Long? = null, stroke: Long? = null, width: Float = 1.6f,
        fillEnd: Long? = null, y0: Float = 0f, y1: Float = 0f, block: PathBuilder.() -> Unit
    ) {
        val builder = PathBuilder(map)
        builder.block()
        shapes.add(builder.build(fill, stroke, width * widthScale, fillEnd, y0, y1))
    }

    fun oval(cx: Float, cy: Float, rx: Float, ry: Float, fill: Long?, stroke: Long? = null, width: Float = 1.6f) =
        path(fill, stroke, width) { oval(cx, cy, rx, ry) }

    fun line(color: Long, width: Float, block: PathBuilder.() -> Unit) = path(null, color, width, block = block)

    /** دوران حول (px, py) بالدرجات ثم إزاحة */
    fun rotated(deg: Float, px: Float, py: Float, dx: Float = 0f, dy: Float = 0f, block: () -> Unit) {
        val outer = map
        val r = Math.toRadians(deg.toDouble())
        val cs = cos(r).toFloat(); val sn = sin(r).toFloat()
        map = { x, y ->
            val ox = x - px; val oy = y - py
            outer(px + ox * cs - oy * sn + dx, py + ox * sn + oy * cs + dy)
        }
        block()
        map = outer
    }

    fun scaled(s: Float, px: Float, py: Float, block: () -> Unit) {
        val outer = map; val old = widthScale
        map = { x, y -> outer(px + (x - px) * s, py + (y - py) * s) }
        widthScale = old * s
        block()
        map = outer; widthScale = old
    }
}

/** يمزج لونين (t من 0 إلى 1) */
fun mix(a: Long, b: Long, t: Float): Long {
    fun ch(shift: Int): Long {
        val x = (a shr shift) and 0xFF; val y = (b shr shift) and 0xFF
        return (x + ((y - x) * t).toLong()).coerceIn(0, 255) shl shift
    }
    return ch(24) or ch(16) or ch(8) or ch(0)
}

fun darken(c: Long, t: Float) = mix(c, (c and 0xFF000000L) or 0x1A0F24L, t)
fun lighten(c: Long, t: Float) = mix(c, (c and 0xFF000000L) or 0xFFFFFFL, t)
fun alpha(c: Long, a: Float) = (c and 0x00FFFFFFL) or ((a.coerceIn(0f, 1f) * 255).toLong() shl 24)
