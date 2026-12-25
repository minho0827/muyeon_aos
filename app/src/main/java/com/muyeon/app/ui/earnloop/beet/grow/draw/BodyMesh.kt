package com.muyeon.app.ui.earnloop.beet.grow.draw

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetAnatomy
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetHatch
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetPose
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetSolid
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetWarp
import kotlin.math.abs

/** 몸 그림에 씌운 그물 — 자세대로 휘어서 한 번에 그린다. 그물 배열은 다시 쓴다. */
internal class BodyMesh {
    private val verts = FloatArray((NX + 1) * (NY + 1) * 2)
    private val warp = BeetWarp()
    private val axis = Matrix()
    private val axisValues = FloatArray(9)
    private lateinit var a: BeetAnatomy
    private lateinit var p: BeetPose
    private lateinit var sheet: BeetSheet
    private var u = .0
    private var right = false
    private var solid: BeetSolid? = null

    /** 이번에 그릴 자세를 정한다. */
    fun pose(sheet: BeetSheet, p: BeetPose) {
        this.sheet = sheet; this.p = p; a = sheet.look.anatomy
        val turn = sheet.look.turn
        u = if (sheet.half != null && turn != null) turn.at(p.turn) else .0
        right = turn?.right(p.turn) == true
        solid = sheet.body.solid?.takeIf { abs(p.roll) > .004 }
    }

    /** 몸 그림. 옆을 볼 때는 앞모습과 반옆모습을 같은 윤곽으로 휘어 겹쳐 바꾼다. 한 겹(saveLayer) 안에서 부른다. */
    fun draw(c: Canvas, paint: Paint, add: Paint) {
        val turn = sheet.look.turn
        val m = if (u > 0 && turn != null) turn.mix(u, right) else .0
        if (m < .996) { fill(false); paint.alpha = Brushes.byte(1 - m); c.drawBitmapMesh(sheet.body.bitmap, NX, NY, verts, 0, null, 0, paint) }
        if (m > .004) { fill(true); add.alpha = Brushes.byte(m); c.drawBitmapMesh(sheet.half!!.bitmap, NX, NY, verts, 0, null, 0, if (m < .996) add else paint.apply { alpha = 255 }) }
        paint.alpha = 255
    }

    private fun fill(half: Boolean) {
        var n = 0
        val turn = sheet.look.turn; val front = sheet.body.ends; val side = if (right) sheet.halfRight else sheet.half?.ends
        val flip = half && right
        for (j in 0..NY) for (i in 0..NX) {
            var x = i * W / NX; val y = j * H / NY
            if (flip) x = W - x
            if (u > 0 && turn != null && front != null && side != null) x = turn.warp(front, side, half, right, u, x, y)
            put(x, y)
            verts[n++] = warp.x.toFloat(); verts[n++] = warp.y.toFloat()
        }
    }

    private fun put(x: Double, y: Double) {
        val s = solid ?: return warp.at(a, p, x, y)
        val z = s.depth(x, y); val cy = a.hy ?: 220.0
        warp.at(a, p, BeetSolid.turnX(x, z, a.cx, p.roll), BeetSolid.turnY(x, y, z, a.cx, cy, p.roll))
    }

    /** 그림 위의 한 점이 화면 어디인가. */
    fun x(px: Double, py: Double): Double { put(px, py); return warp.x }
    fun y(px: Double, py: Double): Double { put(px, py); return warp.y }

    /** 그 점 둘레의 기울기 · 늘어남을 캔버스에 그대로 옮긴다 — 뒤에 그리는 것은 (0, 0) 이 그 점이다. [rigid] 면 크기는 두고 자리와 기울기만. */
    fun stick(c: Canvas, px: Double, py: Double, reach: Double = 8.0, rigid: Boolean = false) {
        put(px, py); val ox = warp.x; val oy = warp.y
        put(px + reach, py); var ax = (warp.x - ox) / reach; var ay = (warp.y - oy) / reach
        put(px, py + reach); var bx = (warp.x - ox) / reach; var by = (warp.y - oy) / reach
        if (rigid) { val w = p.sx * BeetHatch.flatX(p.flat, py); ax /= w; ay /= w; bx /= p.sy; by /= p.sy }
        axisValues[0] = ax.toFloat(); axisValues[1] = bx.toFloat(); axisValues[2] = ox.toFloat()
        axisValues[3] = ay.toFloat(); axisValues[4] = by.toFloat(); axisValues[5] = oy.toFloat(); axisValues[8] = 1f
        axis.setValues(axisValues); c.concat(axis)
    }

    companion object {
        const val W = 380.0
        const val H = 420.0
        private const val NX = 38
        private const val NY = 42
    }
}
