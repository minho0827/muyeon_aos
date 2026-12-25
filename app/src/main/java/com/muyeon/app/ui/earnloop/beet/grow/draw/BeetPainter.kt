package com.muyeon.app.ui.earnloop.beet.grow.draw

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetHatch
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetPose
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetShadow
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetWarp
import com.muyeon.app.ui.earnloop.beet.grow.motion.TAU
import com.muyeon.app.ui.earnloop.beet.grow.motion.clamp01
import com.muyeon.app.ui.earnloop.beet.grow.motion.rad
import com.muyeon.app.ui.earnloop.beet.grow.motion.step
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * 비트 하나 그리기(기획안 pet.js) — 그림자 → 빛 → 고리 뒤쪽 → 몸(그물) → 고리 앞쪽 → 물방울.
 *  캔버스는 그림 380×420 을 단위로 맞춰 온다. 비트맵이나 그라데이션을 매 순간 새로 만들지 않는다.
 */
internal class BeetPainter {
    private val b = Brushes()
    private val mesh = BodyMesh()
    private val eye = EyePainter(b)
    private val hatch = HatchPainter(b)
    private val warp = BeetWarp()
    private val still = BeetPose()
    private val body = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val blend = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }
    private val atop = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
    private val ring = RectF(-52f, -13f, 52f, 13f)

    /** [t] 이 비트의 시계(초), [ambient] 둘레 물방울을 그리나, [opened] 알 뚜껑이 열린 뒤 초(진화 장면에서만). */
    fun draw(c: Canvas, sheet: BeetSheet, p: BeetPose, t: Double, ambient: Boolean, opened: Double? = null, eggSheet: BeetSheet? = null) {
        val look = sheet.look; val a = look.anatomy
        val s = BeetShadow.size(p)
        b.glow(c, SHADOW, a.shadow[0] + p.x, a.shadow[1], a.shadow[2] * s, 10.5 * s, min(.75, BeetShadow.alpha(p)))
        if (a.stage == 1) hatch.leak(c, p.leak)
        if (a.hr != null && a.hx != null && a.hy != null) { val r = a.hr * 1.2 + 80; b.glow(c, AURA, a.hx + p.x, a.hy - a.hr * .5 + p.y, r, r, p.aura) }
        val shell = opened?.takeIf { it <= BeetHatch.SHELL_TO && eggSheet != null }
        shell?.let { val u = it / BeetHatch.LEAK_SEC; hatch.leak(c, 1 - step(.1, 1.3, u), 1 - step(.0, .9, u)); half(c, it, true, eggSheet!!, t) }
        if (a.halo > 0) halo(c, sheet, p, true)
        body(c, sheet, p, t, 1.0)
        if (a.halo > 0) halo(c, sheet, p, false)
        val o = 1 - clamp01(p.white * 1.2)
        if (ambient) look.ambient?.each(t) { x, y, r, e -> b.bubble(c, x + p.x * .4, y, r, e * o, look.bubble) }
        shell?.let { half(c, it, false, eggSheet!!, t) }
        opened?.let { hatch.motes(c, it) }
    }

    fun bubble(c: Canvas, x: Double, y: Double, r: Double, o: Double, tint: BubbleTint) = b.bubble(c, x, y, r, o, tint)

    private val lastEgg = BeetHatch.egg(BeetHatch.SWAP_AT)
    private fun half(c: Canvas, s: Double, lid: Boolean, egg: BeetSheet, t: Double) =
        hatch.shell(c, s, lid, lastEgg.scale) { cv, o -> body(cv, egg, lastEgg.copy(scale = 1.0), t, o) }

    /** 몸 한 겹 — 그림 위에만 빛 · 볼 · 눈을 얹는다. */
    private fun body(c: Canvas, sheet: BeetSheet, p: BeetPose, t: Double, alpha: Double) {
        val look = sheet.look; val a = look.anatomy; val r = a.hr ?: 95.0
        val layer = c.saveLayerAlpha(-70f, -90f, 450f, 470f, Brushes.byte(alpha))
        mesh.pose(sheet, p); mesh.draw(c, body, blend)
        b.fill.xfermode = atop; b.line.xfermode = atop
        c.save(); mesh.stick(c, a.hx ?: a.cx, a.hy ?: 210.0, r * .5); c.translate(-(a.hx ?: a.cx).toFloat(), -(a.hy ?: 210.0).toFloat())
        if (a.stage == 1) b.glow(c, EGG, 175.0, 230.0, 110.0, 110.0, .55 * p.glow)
        flow(c, t, (if (a.stage == 2) .05 else .09) + .11 * p.sheen)
        if (a.stage == 1 && p.crack > 0) hatch.cracks(c, p.crack, p.leak)
        val lean = p.lean.coerceIn(-8.0, 8.0)
        if (a.stage == 2) volume(c, lean)
        gloss(c, (a.hx ?: a.cx) - r * .22 - lean * r * .085, a.hy ?: 210.0, r * .42, .2 + .2 * min(1.0, abs(lean) / 6))
        c.restore()
        face(c, sheet, p)
        if (sheet.body.solid != null) round(c, sheet, p)
        if (p.white > 0) c.drawRect(-70f, -90f, 450f, 470f, b.plain(Brushes.WHITE, p.white))
        b.fill.xfermode = null; b.line.xfermode = null
        c.restoreToCount(layer)
    }

    /** 몸 안을 천천히 지나가는 오로라 빛 — 이음매 없이 되풀이된다. */
    private fun flow(c: Canvas, t: Double, alpha: Double) {
        val x = -((t * 34) % FLOW).toFloat()
        c.save(); c.translate(x, 0f); c.drawRect(-100f - x, -120f, 480f - x, 500f, b.light(AURORA, alpha)); c.restore()
    }

    private fun face(c: Canvas, sheet: BeetSheet, p: BeetPose) {
        val cx = sheet.look.anatomy.cx
        val eyes = sheet.look.eyes?.at(p.turn, cx) ?: return
        if (p.blush > .003) eyes.forEach { e ->
            c.save(); mesh.stick(c, e.x + (if (e.x < cx) -1 else 1) * e.ry * 1.1, e.y + e.ry * 1.7); b.glow(c, BLUSH, .0, .0, e.ry * 2.35, e.ry * 2.35, p.blush); c.restore()
        }
        // 몸이 눌리고 늘어도 눈은 제 모양 — 자리와 기울기만 따라간다.
        eyes.forEach { e -> c.save(); mesh.stick(c, e.x, e.y, rigid = true); eye.draw(c, e.rx, e.ry, p); c.restore() }
    }

    /** 유리 광택 한 겹 — 몸이 기울면 옅은 흰 빛이 반대쪽으로 흐른다. */
    private fun gloss(c: Canvas, x: Double, y: Double, w: Double, alpha: Double) {
        c.save(); c.translate(x.toFloat(), y.toFloat()); c.rotate(20f); c.scale(w.toFloat(), 1f); c.drawRect(-1f, -420f, 1f, 420f, b.light(GLOSS, alpha)); c.restore()
    }

    /** 유리구슬 입체감 — 옅고 평평한 방울에 얹는다. */
    private fun volume(c: Canvas, lean: Double) {
        val x = 190.0; val y = 231.0; val r = 67.0
        b.glow(c, V_PINK, x - r * .5, y + r * .3, r * 1.1, r, 1.0); b.glow(c, V_BLUE, x + r * .6, y - r * .1, r, r * 1.1, 1.0); b.glow(c, V_GOLD, x + r * .1, y - r * .7, r * .9, r * .7, 1.0)
        b.glow(c, V_RIM, x, y, r * 1.22, r * 1.22, 1.0, cover = 4f)
        b.glow(c, V_FLOOR, x + r * .22, y + r * .82, r * .72, r * .26, 1.0, -10.0)
        b.glow(c, V_WINDOW, x - r * .42 - lean * r * .03, y - r * .5, r * .36, r * .21, 1.0, -36.0); b.glow(c, V_DOT, x - r * .74 - lean * r * .03, y - r * .1, r * .1, r * .1, 1.0)
    }

    /** 몸을 트는 동안 왼쪽 위에서 받는 빛 — 많이 틀수록 진하다. */
    private fun round(c: Canvas, sheet: BeetSheet, p: BeetPose) {
        val lit = clamp01((1 - cos(p.roll)) * 5.5); if (lit < .01) return
        val a = sheet.look.anatomy; val r = a.hr ?: 95.0
        c.save(); mesh.stick(c, a.hx ?: a.cx, a.hy ?: 210.0, r * .5)
        b.glow(c, LIT, -r * .3, -r * .42, r * .7, r * .6, .5 * lit); b.glow(c, SHADE, -r * .2, -r * .2, r * 1.6, r * 1.6, .5 * lit, cover = 3f)
        c.restore()
    }

    /** 진주 고리(8초에 한 바퀴) — 뒤쪽 반은 머리 뒤에, 앞쪽 반은 머리 앞에. */
    private fun halo(c: Canvas, sheet: BeetSheet, p: BeetPose, back: Boolean) {
        val a = sheet.look.anatomy; val hx = a.hx ?: return; val neck = a.neck ?: return
        val o = p.haloIn * (1 - clamp01(p.white)); if (o <= .01) return
        still.apply { x = p.x; y = p.haloY; sx = p.sx; sy = p.sy; scale = p.scale; lookY = p.lookY; front = p.front }
        warp.at(a, still, hx, a.halo); val dx = warp.x - hx; val dy = warp.y - neck - p.haloY; val turn = rad(p.haloLean * .9)
        c.save(); c.translate((hx + dx * cos(turn) - dy * sin(turn) + p.haloLook * .6).toFloat(), (neck + p.haloY + dx * sin(turn) + dy * cos(turn) - (1 - p.haloIn) * 50).toFloat()); c.rotate((p.haloLean * .9).toFloat())
        b.line.shader = null; b.line.color = THREAD; b.line.alpha = Brushes.byte(o); b.line.strokeWidth = 1.8f
        c.drawArc(ring, if (back) 180f else 0f, 180f, false, b.line)
        for (i in 0 until 10) {
            val v = TAU * (i / 10.0 + p.haloTurn); if ((sin(v) < 0) != back) continue
            val r = (3.9 + .8 * sin(v) + i % 2 * .7).toFloat()
            c.save(); c.translate((52 * cos(v)).toFloat(), (13 * sin(v)).toFloat()); c.scale(r, r); c.drawCircle(0f, 0f, 1f, b.light(BEAD.shader, o)); c.restore()
        }
        c.restore()
    }

    private companion object {
        const val THREAD = 0xFFDDD0E6.toInt()
        const val FLOW = 552.727
        val AURORA = LinearGradient(0f, 0f, FLOW.toFloat(), 98.18f, intArrayOf(0xFFFFD9A8.toInt(), 0xFFFF9ECB.toInt(), 0xFFA9C8FF.toInt(), 0xFFB8F0E2.toInt(), 0xFFFFD9A8.toInt()), null, Shader.TileMode.REPEAT)
        val GLOSS = LinearGradient(-1f, 0f, 1f, 0f, intArrayOf(0x00FFFFFF, 0x29FFFFFF, 0x80FFFFFF.toInt(), 0xB8FFFFFF.toInt(), 0x80FFFFFF.toInt(), 0x29FFFFFF, 0x00FFFFFF), floatArrayOf(0f, .2f, .35f, .5f, .65f, .8f, 1f), Shader.TileMode.CLAMP)
        val SHADOW = Glow(null, 0x888A6F8C, 0x008A6F8C)
        val AURA = Glow(floatArrayOf(0f, .45f, .75f, 1f), 0xF2FFF6E0, 0x99FFE2E8, 0x40E2E2FF, 0x00E2E2FF)
        val EGG = Glow(floatArrayOf(0f, .5f, 1f), 0xFFFFF0CC, 0x66F9B7D2, 0x00F9B7D2)
        val BLUSH = Glow(floatArrayOf(0f, .5f, 1f), 0x80FF7A98, 0x42FF8CA5, 0x00FF96AA)
        val BEAD = Glow(floatArrayOf(.1f, .55f, 1f), 0xFFFFFFFF, 0xFFF1E8F4, 0xFFB9AACB)
        val V_PINK = Glow(null, 0x9EFFBCD0, 0x00FFC4D6)
        val V_BLUE = Glow(null, 0x9EACCCFA, 0x00B2CEFA)
        val V_GOLD = Glow(null, 0x66FFE8BE, 0x00FFE8BE)
        val V_RIM = Glow(floatArrayOf(.25f, .68f, .87f, .955f, 1f), 0x007E70A4, 0x0AA08CBE, 0x339E8CBE, 0x4D9686BC, 0x38C4BEDE)
        val V_FLOOR = Glow(floatArrayOf(0f, .5f, 1f), 0xD9FFFAF4, 0x73FFE2EC, 0x00FFE2EC)
        val V_WINDOW = Glow(floatArrayOf(0f, .55f, 1f), 0xFFFFFFFF, 0xD9FFFFFF, 0x00FFFFFF)
        val V_DOT = Glow(null, 0xF2FFFFFF, 0x00FFFFFF)
        val LIT = Glow(null, 0xFFFFFFFF, 0x00FFFFFF)
        val SHADE = Glow(floatArrayOf(.45f, 1f), 0x00A08CBE, 0x4DA08CBE)
    }
}
