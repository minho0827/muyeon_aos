package com.muyeon.app.ui.earnloop.beet.grow.draw

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader

/** 반지름 1 짜리 둥근 빛 — 자리와 크기는 캔버스를 옮기고 늘려서 정한다(그라데이션을 매 순간 새로 만들지 않는다). */
internal class Glow(stops: FloatArray?, vararg colors: Long) {
    val shader = RadialGradient(0f, 0f, 1f, IntArray(colors.size) { colors[it].toInt() }, stops, Shader.TileMode.CLAMP)
}

/** 길마다 다른 물방울 빛깔. */
enum class BubbleTint(a: Long, b: Long, c: Long, pearl: Boolean = false) {
    PEARL(0xFFFFC2D8, 0xFF9FD8EE, 0xFFC9B2F0),
    PEACH(0xFFFFC2D8, 0xFFB9DDF0, 0xFFF0C6EC),
    SKY(0xFFBDEBF6, 0xFF74C3E4, 0xFFA8CDF6),
    LAVENDER(0xFFE9DCFA, 0xFFB9A0E2, 0xFFCDBBF2, true),
    MINT(0xFFF1EBA6, 0xFF8FD9B4, 0xFFCBEFB8),
    ;
    internal val ring = LinearGradient(-1f, -1f, 1f, 1f, intArrayOf(a.toInt(), b.toInt(), c.toInt()), floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
    internal val fill = if (pearl) Glow(floatArrayOf(0f, .6f, 1f), 0xFFFFFFFF, 0xD9DED0F8, 0xFFDED0F8) else Glow(floatArrayOf(.35f, .8f, 1f), 0x0DFFFFFF, 0x29FFFFFF, 0x66FFFFFF)
}

/** 그리기 도구 — 비트 하나가 한 벌씩 들고 다시 쓴다. */
internal class Brushes {
    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    val path = Path()

    fun plain(color: Int, alpha: Double = 1.0): Paint = fill.apply { shader = null; this.color = color; this.alpha = byte(alpha * ((color ushr 24) / 255.0)) }
    fun light(shader: Shader, alpha: Double): Paint = fill.apply { this.shader = shader; color = OPAQUE; this.alpha = byte(alpha) }

    /** 둥근 빛 하나. [cover] 는 반지름의 몇 배까지 칠하나(바깥 색이 있는 빛). */
    fun glow(c: Canvas, g: Glow, x: Double, y: Double, rx: Double, ry: Double, alpha: Double, turn: Double = .0, cover: Float = 1f) {
        if (alpha <= .003 || rx <= 0 || ry <= 0) return
        c.save(); c.translate(x.toFloat(), y.toFloat()); if (turn != .0) c.rotate(turn.toFloat()); c.scale(rx.toFloat(), ry.toFloat())
        c.drawRect(-cover, -cover, cover, cover, light(g.shader, alpha)); c.restore()
    }

    /** 투명한 유리막 물방울 — 가운데는 비치고 가장자리에 오로라 빛, 왼쪽 위 반짝점. */
    fun bubble(c: Canvas, x: Double, y: Double, r: Double, o: Double, tint: BubbleTint) {
        if (o <= .01 || r <= .1) return
        c.save(); c.translate(x.toFloat(), y.toFloat()); c.scale(r.toFloat(), r.toFloat())
        c.drawCircle(0f, 0f, 1f, light(tint.fill.shader, o))
        line.shader = tint.ring; line.color = OPAQUE; line.alpha = byte(o); line.strokeWidth = maxOf(1.0, r * .2).div(r).toFloat()
        c.drawCircle(0f, 0f, .92f, line)
        c.drawCircle(.4f, .42f, .1f, plain(WHITE, o * .6))
        c.translate(-.38f, -.42f); c.rotate(-40f); c.scale(.24f, .16f); c.drawCircle(0f, 0f, 1f, plain(WHITE, o)); c.restore()
    }

    companion object {
        const val WHITE = -1
        const val OPAQUE = 0xFF000000.toInt()
        fun byte(a: Double) = (a.coerceIn(.0, 1.0) * 255).toInt()
    }
}
