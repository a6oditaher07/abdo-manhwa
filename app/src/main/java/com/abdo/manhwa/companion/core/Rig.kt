package com.abdo.manhwa.companion.core

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * يبني الشخصية كطبقات متجهة على لوحة افتراضية 400×900 من الإعدادات والحالة الحالية.
 * لا يعتمد على أندرويد، فيمكن معاينته واختباره على أي حاسوب.
 */
object Rig {
    const val WIDTH = 400f
    const val HEIGHT = 900f

    private const val LINE = 0xFF3A2440L
    private const val WHITE = 0xFFFFFFFFL
    private const val SHOE = 0xFF2A2036L

    private class Build(val s: Float, val c: Float, val w: Float, val h: Float)

    private val builds = listOf(
        Build(49f, 34f, 24f, 41f), // نحيف
        Build(53f, 39f, 29f, 48f), // متوسط
        Build(60f, 49f, 43f, 62f), // ممتلئ
        Build(61f, 42f, 29f, 46f)  // رياضي
    )

    private class Outfit(
        val top: Long, val bottom: Long, val jacket: Long? = null,
        val pants: Boolean = false, val hem: Float = 640f, val sleeve: Long = jacket ?: top
    )

    private val outfits = listOf(
        Outfit(0xFFF4F0F8L, 0xFF2F2748L),
        Outfit(0xFF25202EL, 0xFF1D1926L),
        Outfit(0xFFEDE7F7L, 0xFF34304AL, pants = true),
        Outfit(0xFFF4F0F8L, 0xFF2F2748L, jacket = 0xFF7092C6L),
        Outfit(0xFF2A2434L, 0xFF221E2CL, jacket = 0xFFF1EDF6L, pants = true),
        Outfit(0xFFF4F0F8L, 0xFF2B2838L, jacket = 0xFF2A2633L, pants = true),
        Outfit(0xFF9C87C9L, 0xFF9C87C9L, hem = 785f),
        Outfit(0xFF262A48L, 0xFF262A48L, hem = 828f)
    )

    fun build(config: CharacterConfig, pose: Pose): List<Shape> {
        val cfg = config.sanitized()
        val p = Painter()
        val scale = listOf(0.92f, 0.96f, 1f)[cfg.height]
        p.scaled(scale, 200f, 860f) {
            p.rotated(pose.sway * 0.5f, 200f, 855f, 0f, -pose.bounce) { figure(p, cfg, pose) }
        }
        return p.shapes
    }

    private fun figure(p: Painter, cfg: CharacterConfig, pose: Pose) {
        val body = builds[cfg.body]
        val outfit = outfits[cfg.outfit]
        val skin = Options.skin[cfg.skin]
        val hair = Options.hairColor[cfg.hairColor]
        val lift = -pose.breath * 1.6f

        if (cfg.wings == 1) wings(p, pose)
        headTransform(p, pose) { backHair(p, cfg, pose, hair) }
        legs(p, cfg, pose, outfit, body, skin)
        lower(p, cfg, pose, outfit, body)
        p.rotated(0f, 200f, 0f, 0f, lift) {
            neck(p, skin)
            torso(p, cfg, pose, outfit, body)
        }
        headTransform(p, pose) {
            p.rotated(0f, 200f, 0f, 0f, lift * 0.6f) {
                face(p, cfg, pose, skin, hair)
                frontHair(p, cfg, pose, hair)
                accessories(p, cfg, pose)
            }
        }
        p.rotated(0f, 200f, 0f, 0f, lift) { arms(p, pose, outfit, body, skin) }
        effects(p, pose)
    }

    private fun headTransform(p: Painter, pose: Pose, block: () -> Unit) {
        val tilt = pose.lookX * 3.5f + when (pose.expression) {
            Expression.THINKING -> 5f
            Expression.SAD -> -3f
            Expression.SLEEPY -> 9f
            Expression.WINK, Expression.SHY -> -5f
            else -> 0f
        }
        val nod = if (pose.expression == Expression.SAD) 4f else 0f
        p.rotated(tilt, 200f, 195f, pose.lookX * 3f, pose.lookY * 2.5f + nod, block)
    }

    // ───────────── الجسم ─────────────

    private fun neck(p: Painter, skin: Long) {
        p.path(skin, LINE) { m(188f, 175f); q(190f, 205f, 182f, 218f); l(218f, 218f); q(210f, 205f, 212f, 175f); z() }
        p.path(darken(skin, 0.14f)) { m(189f, 184f); q(200f, 201f, 211f, 184f); l(211f, 192f); q(200f, 208f, 189f, 192f); z() }
    }

    private fun torso(p: Painter, cfg: CharacterConfig, pose: Pose, o: Outfit, b: Build) {
        val c = b.c + pose.breath * 0.8f
        val long = cfg.outfit >= 6
        p.path(o.top, LINE, fillEnd = darken(o.top, 0.18f), y0 = 230f, y1 = 355f) {
            m(187f, 209f); c(172f, 215f, 200f - b.s, 214f, 200f - b.s, 240f)
            q(200f - c - 3f, 262f, 200f - c, 290f)
            q(200f - b.w, 318f, 200f - b.w - 1f, 350f)
            l(200f + b.w + 1f, 350f)
            q(200f + b.w, 318f, 200f + c, 290f)
            q(200f + c + 3f, 262f, 200f + b.s, 240f)
            c(200f + b.s, 214f, 228f, 215f, 213f, 209f)
            q(200f, 222f, 187f, 209f); z()
        }
        if (o.jacket != null) {
            for (d in listOf(-1f, 1f)) {
                p.path(o.jacket, LINE, fillEnd = darken(o.jacket, 0.2f), y0 = 230f, y1 = 370f) {
                    m(200f + d * 13f, 209f)
                    c(200f + d * 30f, 215f, 200f + d * (b.s + 3f), 214f, 200f + d * (b.s + 3f), 242f)
                    q(200f + d * (c + 6f), 290f, 200f + d * (b.w + 8f), 368f)
                    l(200f + d * 9f, 368f)
                    q(200f + d * 8f, 290f, 200f + d * 13f, 209f); z()
                }
                p.path(lighten(o.jacket, 0.18f), LINE, 1.2f) {
                    m(200f + d * 13f, 209f); l(200f + d * 29f, 222f); l(200f + d * 12f, 262f); z()
                }
            }
        } else if (!long) {
            p.line(darken(o.top, 0.3f), 1.3f) { m(200f, 221f); l(200f, 344f) }
            for (y in listOf(246f, 276f, 306f)) p.oval(204f, y, 2.2f, 2.2f, darken(o.top, 0.4f))
        }
        // ياقة
        if (cfg.outfit <= 2) {
            for (d in listOf(-1f, 1f)) p.path(lighten(o.top, 0.12f), LINE, 1.2f) {
                m(200f + d * 13f, 207f); l(200f + d * 22f, 224f); l(200f, 220f); z()
            }
        }
        if (cfg.outfit == 6) bow(p, 200f, 226f, 9f, 0xFFF2E9FFL)
        if (cfg.outfit == 7) p.line(0xFFD9C48FL, 2.5f) { m(187f, 210f); q(200f, 225f, 213f, 210f); m(200f, 219f); l(200f, 350f) }
    }

    private fun lower(p: Painter, cfg: CharacterConfig, pose: Pose, o: Outfit, b: Build) {
        val w = b.w + 1f
        val h = b.h
        val fill = o.bottom
        if (o.pants) {
            for (d in listOf(-1f, 1f)) p.path(fill, LINE, fillEnd = darken(fill, 0.25f), y0 = 350f, y1 = 800f) {
                m(200f, 346f); l(200f + d * w, 346f)
                c(200f + d * (h + 4f), 385f, 200f + d * (h + 2f), 450f, 200f + d * (22f + h * 0.45f), 610f)
                q(200f + d * (27f + h * 0.2f), 720f, 200f + d * 36f, 806f)
                l(200f + d * 10f, 806f)
                q(200f + d * 9f, 640f, 200f, 440f); z()
            }
        } else {
            val hem = o.hem
            val flare = h + if (hem > 700f) 22f else 14f
            val move = pose.cloth
            p.path(fill, LINE, fillEnd = darken(fill, 0.25f), y0 = 350f, y1 = hem) {
                m(200f - w, 346f); l(200f + w, 346f)
                c(200f + h + 6f, 382f, 200f + h + 4f, 470f, 200f + flare + move, hem)
                q(200f + flare * 0.5f + move, hem + 12f, 200f + move, hem + 2f)
                q(200f - flare * 0.5f + move, hem + 12f, 200f - flare + move, hem)
                c(200f - h - 4f, 470f, 200f - h - 6f, 382f, 200f - w, 346f); z()
            }
            for (k in listOf(-0.55f, 0f, 0.55f)) p.line(darken(fill, 0.35f), 1.2f) {
                m(200f + w * k, 362f); q(200f + h * k, 480f, 200f + flare * k + move, hem - 2f)
            }
            if (cfg.outfit == 7) p.line(0xFFD9C48FL, 2.5f) {
                m(200f, 346f); q(200f, 560f, 200f + move, hem)
                m(200f - flare + move, hem - 10f); q(200f, hem + 4f, 200f + flare + move, hem - 10f)
            }
        }
        if (cfg.outfit < 6) p.path(darken(fill, 0.4f), LINE, 1.2f) {
            m(200f - w, 343f); l(200f + w, 343f); l(200f + w + 1f, 356f); l(200f - w - 1f, 356f); z()
        }
    }

    private fun legs(p: Painter, cfg: CharacterConfig, pose: Pose, o: Outfit, b: Build, skin: Long) {
        val thigh = 9f + b.h * 0.23f
        for (d in listOf(-1f, 1f)) {
            val cx = 200f + d * (7f + thigh)
            fun leg(fill: Long, top: Float, inset: Float, stroke: Long?) {
                val t = thigh - inset
                val upper = if (top < 620f) t * (0.82f + 0.18f * (620f - top) / 190f) else t * 0.8f
                p.path(fill, stroke, 1.4f) {
                    m(cx - upper, top); l(cx + upper, top)
                    q(cx + upper * 0.85f, maxOf(top, 560f), cx + 11f - inset, maxOf(top + 4f, 628f))
                    q(cx + 17f - inset + thigh * 0.1f, 690f, cx + 7f, 815f)
                    l(cx + d * 5f + 9f, 838f); l(cx + d * 5f - 9f, 838f); l(cx - 7f, 815f)
                    q(cx - 17f + inset - thigh * 0.1f, 690f, cx - 11f + inset, maxOf(top + 4f, 628f))
                    q(cx - upper * 0.85f, maxOf(top, 560f), cx - upper, top); z()
                }
            }
            if (!o.pants) {
                leg(skin, 430f, 0f, LINE)
                when (cfg.socks) {
                    1 -> leg(0xFFF7F4FCL, 505f, 0f, LINE)
                    2 -> leg(alpha(0xFFFFFFFFL, 0.55f), 505f, 0f, LINE)
                    3 -> leg(0xFF241F2EL, 505f, 0f, LINE)
                    4 -> {
                        leg(0xFFF7F4FCL, 505f, 0f, LINE)
                        var y = 650f
                        while (y < 805f) {
                            val half = 14f - (y - 650f) / 24f
                            p.path(0xFF8C84B8L) { m(cx - half, y); l(cx + half, y); l(cx + half - 0.6f, y + 10f); l(cx - half + 0.6f, y + 10f); z() }
                            y += 24f
                        }
                    }
                }
            } else if (cfg.socks > 0) {
                val sock = if (cfg.socks == 3) 0xFF241F2EL else 0xFFF7F4FCL
                p.path(sock, LINE, 1.2f) { m(cx - 8f, 798f); l(cx + 8f, 798f); l(cx + 9f, 838f); l(cx - 9f, 838f); z() }
                if (cfg.socks == 4) p.line(0xFF8C84B8L, 4f) { m(cx - 8f, 814f); l(cx + 8f, 814f) }
            } else {
                p.path(skin, LINE, 1.2f) { m(cx - 7f, 798f); l(cx + 7f, 798f); l(cx + 9f, 838f); l(cx - 9f, 838f); z() }
            }
            val sx = cx + d * 6f
            p.path(SHOE, LINE) {
                m(sx - 11f, 832f); q(sx, 826f, sx + 11f, 832f); q(sx + 17f, 856f, sx, 857f); q(sx - 17f, 856f, sx - 11f, 832f); z()
            }
        }
    }

    // ───────────── الذراعان والإيماءات ─────────────

    private fun arms(p: Painter, pose: Pose, o: Outfit, b: Build, skin: Long) {
        for (d in listOf(-1f, 1f)) {
            val sx = 200f + d * (b.s - 7f)
            val sy = 241f
            var ex = 200f + d * (b.s + 9f)
            var ey = 334f
            var hx = 200f + d * (maxOf(b.s + 14f, b.h + 17f)) + pose.sway * 2f
            var hy = 420f
            val a = pose.gestureAmount
            val t = pose.gestureT
            var fingers = 0
            fun to(x1: Float, y1: Float, x2: Float, y2: Float) {
                ex += (x1 - ex) * a; ey += (y1 - ey) * a; hx += (x2 - hx) * a; hy += (y2 - hy) * a
            }
            when (pose.gesture) {
                Gesture.WAVE -> if (d > 0) {
                    to(200f + b.s + 36f, 290f, 200f + b.s + 40f + sin(t * 9f) * 15f, 208f); fingers = 4
                }
                Gesture.CLAP -> {
                    val gap = 7f + 17f * abs(sin(t * 9f))
                    to(200f + d * (b.s + 16f), 322f, 200f + d * gap, 286f)
                }
                Gesture.PEACE -> if (d > 0) {
                    to(200f + b.s + 26f, 316f, 200f + b.s + 14f, 232f); fingers = 2
                }
                Gesture.GIGGLE -> if (d > 0) to(200f + b.s + 2f, 300f, 219f, 193f)
                Gesture.NONE -> {}
            }
            val sleeve = o.sleeve
            p.line(LINE, 23f) { m(sx, sy); q(ex - d * 2f, ey - 30f, ex, ey) }
            p.line(LINE, 19f) { m(ex, ey); l(hx, hy) }
            p.line(sleeve, 20f) { m(sx, sy); q(ex - d * 2f, ey - 30f, ex, ey) }
            p.line(sleeve, 16f) { m(ex, ey); l(hx, hy) }
            val dx = hx - ex
            val dy = hy - ey
            val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
            val ux = dx / len
            val uy = dy / len
            p.line(darken(sleeve, 0.3f), 17f) { m(hx - ux * 3f, hy - uy * 3f); l(hx + ux, hy + uy) }
            val px = hx + ux * 12f
            val py = hy + uy * 12f
            if (fingers > 0 && a > 0.5f) {
                val angles = if (fingers == 2) listOf(-112f, -72f) else listOf(-130f, -105f, -80f, -55f)
                for (deg in angles) {
                    val r = Math.toRadians(deg.toDouble())
                    val fx = px + cos(r).toFloat() * 19f
                    val fy = py + sin(r).toFloat() * 19f
                    p.line(LINE, 7.4f) { m(px, py); l(fx, fy) }
                    p.line(skin, 5f) { m(px, py); l(fx, fy) }
                }
                p.oval(px, py, 9f, 9f, skin, LINE, 1.3f)
            } else {
                p.line(LINE, 14f) { m(hx + ux * 7f, hy + uy * 7f); l(hx + ux * 17f, hy + uy * 17f) }
                p.line(skin, 11.5f) { m(hx + ux * 7f, hy + uy * 7f); l(hx + ux * 17f, hy + uy * 17f) }
            }
        }
    }

    // ───────────── الوجه ─────────────

    private fun face(p: Painter, cfg: CharacterConfig, pose: Pose, skin: Long, hair: Long) {
        val shape = listOf(
            floatArrayOf(43f, 33f, 174f, 9f, 192f),
            floatArrayOf(46f, 41f, 174f, 17f, 189f),
            floatArrayOf(45f, 27f, 170f, 4f, 193f),
            floatArrayOf(41f, 33f, 179f, 10f, 198f)
        )[cfg.faceShape]
        val (w, jaw, jawY, chin, chinY) = shape
        for (d in listOf(-1f, 1f)) p.oval(200f + d * (w - 1f), 145f, 7f, 11f, skin, LINE, 1.3f)
        p.path(skin, LINE, 1.6f) {
            m(200f, 80f)
            c(228f, 80f, 200f + w, 100f, 200f + w, 134f)
            c(200f + w, 155f, 200f + jaw, jawY, 200f + chin, chinY - 3f)
            q(200f, chinY + 3f, 200f - chin, chinY - 3f)
            c(200f - jaw, jawY, 200f - w, 155f, 200f - w, 134f)
            c(200f - w, 100f, 172f, 80f, 200f, 80f); z()
        }
        val fx = pose.lookX * 4.5f
        val fy = pose.lookY * 2.5f
        val e = pose.expression

        val blush = if (e == Expression.SHY || e == Expression.LOVE) 0.55f else 0.28f
        for (d in listOf(-1f, 1f)) p.oval(200f + d * 27f + fx, 159f + fy, 10f, 5f, alpha(0xFFFF6F91L, blush))

        val iris = Options.eyeColor[cfg.eyeColor]
        for (d in listOf(-1f, 1f)) {
            val x = 200f + d * 20f + fx
            val y = 141f + fy
            var open = 1f - pose.blink
            if (e == Expression.SLEEPY) open = 0f
            if (e == Expression.SAD || e == Expression.POUT || e == Expression.SHY) open *= 0.8f
            if (e == Expression.SURPRISE) open *= 1.15f
            val happy = e == Expression.JOY || (e == Expression.WINK && d > 0)
            if (happy) {
                p.line(LINE, 3f) { m(x - 11f, y + 2f); q(x, y - 9f, x + 11f, y + 2f) }
            } else if (open < 0.22f) {
                p.line(LINE, 2.8f) { m(x - 11f, y); q(x, y + 7f, x + 11f, y) }
            } else {
                val h = 9.5f * open
                p.path(WHITE) { m(x - 12f, y); q(x, y - h * 1.7f, x + 12f, y); q(x, y + h * 1.5f, x - 12f, y); z() }
                val ix = x + pose.lookX * 2.6f + if (e == Expression.THINKING) 2.5f else 0f
                val iy = y + pose.lookY * 1.5f - if (e == Expression.THINKING) 2.5f else 0f
                val small = if (e == Expression.SURPRISE) 0.82f else 1f
                p.oval(ix, iy, 6.6f * small, minOf(h * 0.92f, 8.2f) * small, iris, darken(iris, 0.6f), 1.2f)
                p.oval(ix, iy + 0.5f, 3f * small, minOf(h * 0.5f, 4f) * small, darken(iris, 0.75f))
                p.oval(ix - 2.4f, iy - minOf(h * 0.4f, 3.4f), 2.2f, 2.2f, WHITE)
                p.oval(ix + 2.6f, iy + minOf(h * 0.35f, 3f), 1.1f, 1.1f, alpha(WHITE, 0.85f))
                p.line(LINE, 3.2f) { m(x - 12.5f, y); q(x, y - h * 1.75f, x + 12.5f, y - 0.5f) }
                p.line(LINE, 1.8f) { m(x + d * 11f, y - 2f); l(x + d * 15.5f, y - 5f) }
                p.line(alpha(LINE, 0.45f), 1f) { m(x - 7f, y + h * 0.75f); q(x, y + h * 0.95f, x + 7f, y + h * 0.75f) }
            }
            val (inner, outer) = when (e) {
                Expression.SAD -> -5f to 2f
                Expression.POUT -> 4f to -3f
                Expression.SURPRISE -> -6f to -5f
                Expression.THINKING -> if (d > 0) -6f to -3f else 1f to 0f
                Expression.JOY, Expression.LOVE -> -2f to -1f
                else -> 0f to 0f
            }
            p.line(darken(hair, 0.15f), 2.4f) {
                m(x - d * 9f, y - 17f + inner); q(x, y - 22f + (inner + outer) / 2f, x + d * 12f, y - 16f + outer)
            }
        }

        p.line(darken(skin, 0.35f), 1.5f) { m(201f + fx * 1.3f, 156f + fy); q(203f + fx * 1.3f, 160f + fy, 199f + fx * 1.3f, 161f + fy) }

        val mx = 200f + fx
        val my = 175f + fy
        val lip = 0xFFC4526CL
        val talk = pose.mouth
        when {
            talk > 0.08f -> {
                p.path(0xFF7A2842L, lip, 1.8f) {
                    m(mx - 8f, my - 1f); q(mx, my - 3f - talk * 2f, mx + 8f, my - 1f); q(mx, my + 2f + talk * 12f, mx - 8f, my - 1f); z()
                }
            }
            e == Expression.JOY || e == Expression.WINK -> p.path(0xFF7A2842L, lip, 1.8f) {
                m(mx - 11f, my - 3f); q(mx, my, mx + 11f, my - 3f); q(mx, my + 14f, mx - 11f, my - 3f); z()
            }
            e == Expression.SURPRISE -> p.oval(mx, my + 2f, 5f, 7f, 0xFF7A2842L, lip, 1.8f)
            e == Expression.SAD -> p.line(lip, 2.4f) { m(mx - 7f, my + 3f); q(mx, my - 4f, mx + 7f, my + 3f) }
            e == Expression.POUT -> p.line(lip, 2.6f) { m(mx - 5f, my + 1f); q(mx, my - 3f, mx + 5f, my + 1f) }
            e == Expression.THINKING -> p.line(lip, 2.4f) { m(mx - 4f, my + 1f); q(mx + 2f, my + 2f, mx + 7f, my - 2f) }
            else -> {
                p.line(lip, 2.4f) { m(mx - 8f, my - 1f); q(mx, my + 5f, mx + 8f, my - 1f) }
                p.oval(mx, my + 3.5f, 3.5f, 1.4f, alpha(lip, 0.5f))
            }
        }
    }


    // ───────────── الشعر ─────────────

    private fun endY(cfg: CharacterConfig) = floatArrayOf(232f, 305f, 400f)[cfg.hairLength]

    /** كتلة شعر خلفية تنزل حتى end، مع تموج واختلاف في العرض وتمايل يزداد نحو الأطراف */
    private fun mass(p: Painter, hair: Long, end: Float, half: Float, wave: Float, sway: Float) {
        val steps = 4
        val top = 150f
        fun edge(d: Float, t: Float) = 200f + d * (57f + (half - 57f) * t) + sway * t
        p.path(hair, LINE, 1.6f, fillEnd = lighten(hair, 0.12f), y0 = 90f, y1 = end) {
            m(200f, 68f)
            c(242f, 68f, 259f, 105f, edge(1f, 0f), top)
            for (i in 1..steps) {
                val t = i / steps.toFloat()
                val mid = t - 0.5f / steps
                q(edge(1f, mid) + if (i % 2 == 0) -wave else wave, top + (end - top) * mid, edge(1f, t), top + (end - top) * t)
            }
            q(200f + half * 0.55f + sway, end + 22f, 200f + half * 0.35f + sway, end - 8f)
            q(200f + half * 0.15f + sway, end + 18f, 200f + sway, end - 4f)
            q(200f - half * 0.2f + sway, end + 20f, 200f - half * 0.38f + sway, end - 8f)
            q(200f - half * 0.6f + sway, end + 22f, edge(-1f, 1f), end)
            for (i in steps downTo 1) {
                val t = (i - 1) / steps.toFloat()
                val mid = t + 0.5f / steps
                q(edge(-1f, mid) + if (i % 2 == 0) wave else -wave, top + (end - top) * mid, edge(-1f, t), top + (end - top) * t)
            }
            c(141f, 105f, 158f, 68f, 200f, 68f); z()
        }
        for (d in listOf(-1f, 1f)) p.line(alpha(lighten(hair, 0.35f), 0.55f), 2f) {
            m(200f + d * 46f, 150f); q(200f + d * (half - 14f) + d * wave, (150f + end) / 2f, 200f + d * (half - 20f) + sway, end - 14f)
        }
    }

    private fun cap(p: Painter, hair: Long) {
        p.path(hair, LINE) {
            m(200f, 70f); c(250f, 70f, 258f, 115f, 250f, 172f); q(200f, 192f, 150f, 172f); c(142f, 115f, 150f, 70f, 200f, 70f); z()
        }
    }

    private fun tail(p: Painter, hair: Long, x: Float, y: Float, out: Float, end: Float, sway: Float) {
        val tip = x + out * 0.7f + sway * 1.3f
        p.path(hair, LINE, 1.6f, fillEnd = lighten(hair, 0.14f), y0 = y, y1 = end) {
            m(x, y - 8f)
            c(x + out * 1.5f, y - 6f, x + out * 1.3f + sway, (y + end) / 2f, tip + out * 0.3f, end)
            q(tip - out * 0.1f, end - 14f, tip - out * 0.2f, end + 8f)
            c(x + out * 0.1f + sway, (y + end) / 2f + 30f, x + out * 0.8f, y + 40f, x, y + 8f); z()
        }
        p.line(alpha(lighten(hair, 0.35f), 0.55f), 2f) { m(x + out * 0.4f, y + 8f); q(x + out * 0.9f + sway, (y + end) / 2f, tip, end - 20f) }
    }

    private fun backHair(p: Painter, cfg: CharacterConfig, pose: Pose, hair: Long) {
        val end = endY(cfg)
        val s = pose.hair
        when (cfg.hairStyle) {
            0 -> mass(p, hair, end, 66f, 1f, s)
            1 -> mass(p, hair, minOf(end, 222f), 58f, 3f, s * 0.3f)
            2 -> mass(p, hair, end, 76f, 13f, s)
            3 -> {
                cap(p, hair)
                tail(p, hair, 156f, 112f, -46f, end, s)
                tail(p, hair, 244f, 112f, 46f, end, s)
            }
            4, 6 -> cap(p, hair)
            5 -> {
                cap(p, hair)
                p.oval(200f, 66f, 30f, 24f, hair, LINE)
                p.line(alpha(lighten(hair, 0.35f), 0.7f), 2f) { m(180f, 62f); q(200f, 46f, 221f, 64f); m(188f, 76f); q(205f, 66f, 216f, 74f) }
            }
            7 -> mass(p, hair, minOf(end, 330f), 70f, 17f, s)
            8 -> cap(p, hair)
            else -> {
                mass(p, hair, end, 70f, 9f, s)
                p.oval(200f, 70f, 20f, 16f, hair, LINE)
            }
        }
    }

    private fun frontHair(p: Painter, cfg: CharacterConfig, pose: Pose, hair: Long) {
        val s = pose.hair
        val style = cfg.hairStyle
        val fill = hair
        if (style == 1 || style == 3 || style == 8) {
            p.path(fill, LINE, 1.5f) {
                m(151f, 140f)
                c(146f, 85f, 170f, 68f, 200f, 68f)
                c(232f, 68f, 255f, 88f, 249f, 140f)
                q(244f, 118f, 235f, 110f); q(232f, 123f, 220f, 119f); q(222f, 112f, 214f, 108f)
                q(206f, 124f, 192f, 120f); q(196f, 112f, 188f, 107f); q(180f, 123f, 167f, 119f)
                q(169f, 111f, 163f, 108f); q(154f, 118f, 151f, 140f); z()
            }
        } else {
            p.path(fill, LINE, 1.5f) {
                m(196f, 74f)
                c(230f, 66f, 256f, 92f, 252f, 140f)
                q(252f, 172f, 243f + s * 0.3f, 190f)
                q(246f, 150f, 232f, 128f)
                c(214f, 120f, 200f, 100f, 196f, 74f); z()
            }
            p.path(fill, LINE, 1.5f) {
                m(196f, 74f)
                c(170f, 66f, 144f, 92f, 148f, 140f)
                q(148f, 172f, 157f + s * 0.3f, 190f)
                q(154f, 150f, 166f, 130f)
                c(186f, 122f, 196f, 100f, 196f, 74f); z()
            }
        }
        // خصلات جانبية تتمايل
        if (style != 1 && style != 8 && style != 3 && cfg.hairLength > 0) {
            for (d in listOf(-1f, 1f)) p.path(fill, LINE, 1.2f) {
                val x = 200f + d * 46f
                m(x, 125f)
                c(x + d * 12f, 165f, x - d * 8f + s * 0.6f, 200f, x + d * 5f + s, 245f)
                c(x - d * 2f + s * 0.6f, 215f, x - d * 13f, 185f, x - d * 4f, 140f); z()
            }
        }
        p.line(alpha(lighten(hair, 0.4f), 0.7f), 3f) { m(166f, 92f); q(184f, 77f, 205f, 80f); m(214f, 82f); q(226f, 85f, 234f, 94f) }

        if (style == 4) braid(p, hair, 240f, 170f, 1f, endY(cfg) + 20f, s)
        if (style == 6) {
            tail(p, hair, 156f, 172f, -26f, endY(cfg) + 10f, s)
            p.oval(155f, 174f, 7f, 9f, 0xFFE9DDFBL, LINE, 1.2f)
        }
        if (style == 3) {
            bow(p, 153f, 108f, 13f, 0xFFDCCFF7L)
            bow(p, 247f, 108f, 13f, 0xFFDCCFF7L)
        }
        if (style == 9) bow(p, 225f, 76f, 12f, 0xFFDCCFF7L)
    }

    private fun braid(p: Painter, hair: Long, x0: Float, y0: Float, d: Float, end: Float, sway: Float) {
        var y = y0
        var i = 0
        var x = x0
        while (y < end) {
            val t = ((y - y0) / (end - y0)).coerceIn(0f, 1f)
            x = x0 + d * 4f * sin(t * 3f) + sway * t
            val r = 14f - 6f * t
            p.rotated(if (i % 2 == 0) 32f else -32f, x, y) { p.oval(x, y, r, r * 0.72f, hair, LINE, 1.3f) }
            y += r * 0.95f
            i++
        }
        p.oval(x, y - 2f, 6f, 5f, 0xFFDCCFF7L, LINE, 1.2f)
        p.path(hair, LINE, 1.2f) { m(x - 5f, y); q(x - 6f, y + 18f, x + sway * 0.2f, y + 26f); q(x + 8f, y + 14f, x + 5f, y); z() }
    }

    // ───────────── الإكسسوارات ─────────────

    private fun bow(p: Painter, x: Float, y: Float, r: Float, color: Long) {
        for (d in listOf(-1f, 1f)) {
            p.path(color, LINE, 1.2f) { m(x, y); c(x + d * r * 0.6f, y - r, x + d * r * 1.5f, y - r * 0.8f, x + d * r * 1.3f, y); c(x + d * r * 1.5f, y + r * 0.8f, x + d * r * 0.6f, y + r * 0.6f, x, y); z() }
            p.path(color, LINE, 1.2f) { m(x, y); q(x + d * r * 0.9f, y + r, x + d * r * 0.7f, y + r * 1.8f); l(x + d * r * 0.2f, y + r * 1.4f); z() }
        }
        p.oval(x, y, r * 0.3f, r * 0.34f, darken(color, 0.15f), LINE, 1.1f)
    }

    private fun heart(p: Painter, x: Float, y: Float, r: Float, color: Long) {
        p.path(color, darken(color, 0.4f), 1.1f) {
            m(x, y + r); c(x - r * 1.8f, y - r * 0.2f, x - r * 0.8f, y - r * 1.5f, x, y - r * 0.45f)
            c(x + r * 0.8f, y - r * 1.5f, x + r * 1.8f, y - r * 0.2f, x, y + r); z()
        }
    }

    private fun star(p: Painter, x: Float, y: Float, r: Float, color: Long) {
        p.path(color, darken(color, 0.4f), 1f) {
            for (i in 0 until 10) {
                val a = Math.toRadians(-90.0 + i * 36.0)
                val k = if (i % 2 == 0) r else r * 0.45f
                val px = x + cos(a).toFloat() * k
                val py = y + sin(a).toFloat() * k
                if (i == 0) m(px, py) else l(px, py)
            }
            z()
        }
    }

    private fun accessories(p: Painter, cfg: CharacterConfig, pose: Pose) {
        val gold = 0xFFE9C46AL
        if (cfg.earrings > 0) for (d in listOf(-1f, 1f)) {
            val x = 200f + d * 44f
            val y = 156f
            p.rotated(pose.dangle, x, y) {
                when (cfg.earrings) {
                    1 -> { p.line(gold, 1.4f) { m(x, y); l(x, y + 8f) }; heart(p, x, y + 13f, 5f, 0xFFF08DB0L) }
                    2 -> { p.oval(x, y + 8f, 7f, 8f, null, gold, 2.2f) }
                    3 -> p.path(gold, darken(gold, 0.4f), 1f) { m(x, y + 2f); c(x + 11f, y + 6f, x + 9f, y + 20f, x - 3f, y + 18f); c(x + 4f, y + 15f, x + 5f, y + 8f, x, y + 2f); z() }
                    4 -> { p.line(gold, 1.4f) { m(x, y); l(x, y + 9f) }; star(p, x, y + 15f, 7f, gold) }
                    else -> {
                        p.line(0xFFD8D4EAL, 1.4f) { m(x, y); l(x, y + 13f) }
                        p.path(0xFFBFD6FFL, LINE, 1f) { m(x, y + 11f); q(x + 8f, y + 24f, x, y + 26f); q(x - 8f, y + 24f, x, y + 11f); z() }
                    }
                }
            }
        }
        val swing = pose.dangle * 0.25f
        when (cfg.headpiece) {
            1 -> p.rotated(14f + swing, 236f, 86f) { bow(p, 236f, 86f, 15f, 0xFFF1EAFFL) }
            2 -> p.rotated(swing, 238f, 98f) {
                p.path(0xFF7FA58BL, LINE, 1f) { m(238f, 98f); q(258f, 100f, 262f, 114f); q(244f, 113f, 238f, 98f); z() }
                for (i in 0 until 5) {
                    val a = Math.toRadians(i * 72.0 - 90.0)
                    p.oval(238f + cos(a).toFloat() * 8f, 98f + sin(a).toFloat() * 8f, 6.5f, 6.5f, 0xFFFFF2F7L, 0xFFB56A8AL, 1f)
                }
                p.oval(238f, 98f, 4.5f, 4.5f, gold)
            }
            3, 4 -> {
                val metal = if (cfg.headpiece == 3) gold else 0xFFD6DAEBL
                p.path(metal, darken(metal, 0.45f), 1.4f) {
                    m(174f, 80f); l(170f, 56f); l(186f, 68f); l(200f, 46f); l(214f, 68f); l(230f, 56f); l(226f, 80f); q(200f, 68f, 174f, 80f); z()
                }
                p.oval(200f, 64f, 3.5f, 4.5f, if (cfg.headpiece == 3) 0xFFE0566FL else 0xFF5D9BE8L)
            }
            5 -> for (d in listOf(-1f, 1f)) {
                val x = 200f + d * 34f
                p.rotated(d * swing, x, 84f) {
                    p.path(0xFF2A2033L, LINE) { m(x - 17f, 86f); q(x + d * 2f, 62f, x + d * 17f, 45f); q(x + d * 20f, 70f, x + 17f, 92f); z() }
                    p.path(0xFFF2A7C0L) { m(x - 7f, 80f); q(x + d * 3f, 66f, x + d * 12f, 57f); q(x + d * 13f, 72f, x + 9f, 84f); z() }
                }
            }
            6 -> for (d in listOf(-1f, 1f)) {
                val x = 200f + d * 50f
                p.rotated(d * (swing + pose.breath * 2f), x, 100f) {
                    p.path(WHITE, 0xFF8E83C4L, 1.3f) {
                        m(x, 104f); q(x + d * 12f, 66f, x + d * 42f, 70f); q(x + d * 30f, 80f, x + d * 36f, 86f)
                        q(x + d * 24f, 90f, x + d * 28f, 98f); q(x + d * 14f, 98f, x, 104f); z()
                    }
                }
            }
        }
    }

    private fun wings(p: Painter, pose: Pose) {
        for (d in listOf(-1f, 1f)) {
            val x = 200f + d * 30f
            p.rotated(d * (pose.breath * 2.5f + pose.cloth * 0.4f), x, 270f) {
                p.path(0xFFF6F3FFL, 0xFF8E83C4L, 1.8f, fillEnd = 0xFFCFC4F2L, y0 = 150f, y1 = 400f) {
                    m(x, 262f)
                    c(x + d * 40f, 170f, x + d * 110f, 150f, x + d * 162f, 172f)
                    q(x + d * 130f, 215f, x + d * 152f, 232f); q(x + d * 112f, 260f, x + d * 134f, 284f)
                    q(x + d * 92f, 296f, x + d * 108f, 328f); q(x + d * 68f, 320f, x + d * 74f, 362f)
                    q(x + d * 30f, 334f, x, 290f); z()
                }
                p.line(0xFFB9AEE3L, 1.5f) { m(x + d * 8f, 264f); q(x + d * 70f, 196f, x + d * 140f, 182f); m(x + d * 14f, 276f); q(x + d * 66f, 250f, x + d * 116f, 248f) }
            }
        }
    }

    private fun effects(p: Painter, pose: Pose) {
        val bob = pose.breath * 3f
        when (pose.expression) {
            Expression.SURPRISE -> for (x in listOf(276f, 292f)) {
                p.line(0xFFF2EEFFL, 5f) { m(x + 4f, 62f + bob); l(x, 86f + bob) }
                p.oval(x - 1.5f, 97f + bob, 3f, 3f, 0xFFF2EEFFL)
            }
            Expression.SLEEPY -> {
                p.line(0xFFCFC8FFL, 4f) { m(272f, 78f + bob); l(292f, 78f + bob); l(272f, 98f + bob); l(292f, 98f + bob) }
                p.line(0xFFCFC8FFL, 3f) { m(300f, 54f + bob); l(313f, 54f + bob); l(300f, 67f + bob); l(313f, 67f + bob) }
            }
            Expression.THINKING -> {
                p.line(0xFFF2EEFFL, 5f) { m(276f, 70f + bob); c(276f, 52f + bob, 306f, 56f + bob, 298f, 76f + bob); q(288f, 84f + bob, 288f, 94f + bob) }
                p.oval(288f, 106f + bob, 3.2f, 3.2f, 0xFFF2EEFFL)
            }
            Expression.LOVE, Expression.JOY -> {
                heart(p, 280f, 88f + bob, 11f, 0xFFFF7FA8L)
                heart(p, 122f, 104f - bob, 8f, 0xFFFF9DBCL)
            }
            Expression.POUT -> p.line(0xFFFF6B7EL, 4f) {
                m(270f, 82f); q(280f, 82f, 280f, 72f); m(290f, 72f); q(290f, 82f, 300f, 82f)
                m(300f, 92f); q(290f, 92f, 290f, 102f); m(280f, 102f); q(280f, 92f, 270f, 92f)
            }
            else -> {}
        }
    }
}
