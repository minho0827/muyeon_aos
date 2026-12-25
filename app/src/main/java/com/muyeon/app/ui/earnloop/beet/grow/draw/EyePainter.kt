package com.muyeon.app.ui.earnloop.beet.grow.draw

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Path
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetPose
import com.muyeon.app.ui.earnloop.beet.grow.motion.clamp01
import com.muyeon.app.ui.earnloop.beet.grow.motion.ease
import com.muyeon.app.ui.earnloop.beet.grow.motion.lerp
import kotlin.math.max
import kotlin.math.sqrt

/** 유리 안에 박힌 짙은 구슬 눈 하나. 웃는 ◠ 눈과 감은 ◡ 눈은 눈꺼풀이 곡선으로 덮어서 만든다(납작해지지 않는다). */
internal class EyePainter(private val b: Brushes) {
    private val body = Glow(floatArrayOf(0f, .55f, 1f), 0xFF26202E, 0xFF0F0C14, 0xFF2B2233)
    private val low = Glow(null, 0x9E9E96D6, 0x009E96D6)
    private val spot = Glow(floatArrayOf(0f, .55f, 1f), 0xFFFFFFFF, 0xE6FFFFFF, 0x00FFFFFF)
    private val pink = Glow(floatArrayOf(0f, .55f, 1f), 0xFFFF96BE, 0xE6FF96BE, 0x00FF96BE)
    private val lid = Path()
    private val m = Matrix()
    private val heart = Path().apply {
        moveTo(0f, .85f); cubicTo(-1.35f, -.1f, -.75f, -1f, 0f, -.35f); cubicTo(.75f, -1f, 1.35f, -.1f, 0f, .85f); close()
    }

    fun draw(c: Canvas, rx: Double, ry: Double, p: BeetPose) {
        val smile = clamp01(p.smile); val shut = clamp01(p.close) * (1 - smile); val a = max(smile, shut)
        val w = rx * lerp(1.0, 1.42, a); val h = ry * lerp(1.0, .8, a); val thick = ry * .56
        c.save(); c.translate(0f, (ry * (.3 * smile - .22 * shut)).toFloat()); c.scale(p.eyeS.toFloat(), p.eyeS.toFloat())
        outline(w, h, thick, ease(smile), ease(shut))
        RIM.forEach { (wide, o) -> b.line.shader = null; b.line.color = INK; b.line.alpha = Brushes.byte(o); b.line.strokeWidth = (wide * rx / 7 + a * .8).toFloat(); c.drawPath(lid, b.line) }
        c.drawPath(lid, b.light(body.shader.at(-rx * .1, -ry * .08, ry * 1.5), 1.0))
        c.drawPath(lid, b.light(low.shader.at(rx * .15, ry * .95, ry * .85), 1 - .5 * a))
        val open = 1 - clamp01(a * 1.6); val pupil = open * (1 - p.heart)
        dot(c, spot, -rx * .3, -ry * .42, rx * lerp(.42, .52, p.glint), .95 * pupil)
        dot(c, spot, rx * .34, ry * .34, rx * .3, .9 * pupil * p.glint)
        dot(c, spot, -w * .4, if (smile > shut) -h * .8 + thick * .32 else h * .8 - thick * .42, rx * .24, .85 * clamp01(a * 2 - 1))
        if (p.heart > .02) love(c, rx, ry, p.heart * open)
        c.restore()
    }

    private fun outline(w: Double, h: Double, th: Double, smile: Double, shut: Double) {
        lid.rewind()
        for (i in 0..N) { val v = -1 + 2.0 * i / N; val r = sqrt(max(.0, 1 - v * v)); val y = lerp(-h * r, h * r - th * (.35 + .65 * r), clamp01(shut * (1 + .55 * r))); if (i == 0) lid.moveTo((v * w).toFloat(), y.toFloat()) else lid.lineTo((v * w).toFloat(), y.toFloat()) }
        for (i in N downTo 0) { val v = -1 + 2.0 * i / N; val r = sqrt(max(.0, 1 - v * v)); lid.lineTo((v * w).toFloat(), lerp(h * r, -h * r + th * (.35 + .65 * r), clamp01(smile * (1 + .55 * r))).toFloat()) }
        lid.close()
    }

    private fun love(c: Canvas, rx: Double, ry: Double, o: Double) {
        val r = rx * .5; val x = -rx * .18; val y = -ry * .28
        dot(c, pink, x, y, r * 1.7, .5 * o)
        c.save(); c.translate(x.toFloat(), y.toFloat()); c.scale(r.toFloat(), r.toFloat()); c.drawPath(heart, b.plain(HEART, o)); c.restore()
        dot(c, spot, x - r * .35, y - r * .3, r * .26, .9 * o)
    }

    private fun dot(c: Canvas, g: Glow, x: Double, y: Double, r: Double, o: Double) { if (o > .02) b.glow(c, g, x, y, r, r, o) }
    private fun android.graphics.Shader.at(x: Double, y: Double, r: Double) = apply { m.setScale(r.toFloat(), r.toFloat()); m.postTranslate(x.toFloat(), y.toFloat()); setLocalMatrix(m) }

    private companion object {
        const val N = 22
        const val INK = 0xFF281830.toInt()
        const val HEART = 0xFFFF9CC4.toInt()
        val RIM = listOf(3.4 to .1, 2.1 to .2, 1.0 to .45)
    }
}
