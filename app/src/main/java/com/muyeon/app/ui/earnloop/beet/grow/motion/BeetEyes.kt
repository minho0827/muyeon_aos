package com.muyeon.app.ui.earnloop.beet.grow.motion

/** 눈 한 개 [x, y, 반폭, 반높이]. */
internal data class BeetEye(val x: Double, val y: Double, val rx: Double, val ry: Double) {
    fun mirror(cx: Double) = copy(x = 2 * cx - x)
    fun toward(o: BeetEye, u: Double) = BeetEye(lerp(x, o.x, u), lerp(y, o.y, u), lerp(rx, o.rx, u), lerp(ry, o.ry, u))
}

/** 앞모습과 반옆모습의 눈 자리(왼 · 오른). 그림은 겹쳐 바뀌어도 눈은 한 쌍이 머리를 따라 미끄러진다. 옆모습 · 뒷모습은 쓰지 않는다(45° 까지만 돈다). */
internal class BeetEyes(private val front: List<BeetEye>, private val half: List<BeetEye> = front) {
    fun at(turn: Double, cx: Double): List<BeetEye> {
        val a = fullTurn(turn); val flip = a > 180; val b = minOf(if (flip) 360 - a else a, 45.0)
        if (b == 0.0) return front
        return List(2) { i ->
            val from = if (flip) front[1 - i].mirror(cx) else front[i]
            val e = from.toward(half[i], b / 45)
            if (flip) e.mirror(cx) else e
        }
    }

    companion object {
        private fun e(x: Double, y: Double, rx: Double, ry: Double) = BeetEye(x, y, rx, ry)
        private fun views(f0: BeetEye, f1: BeetEye, q0: BeetEye, q1: BeetEye) = BeetEyes(listOf(f0, f1), listOf(q0, q1))
        private fun pair(l: Double, r: Double, y: Double, rx: Double, ry: Double) = BeetEyes(listOf(e(l, y, rx, ry), e(r, y, rx, ry)))

        val DROP = views(e(155.5, 245.7, 6.6, 9.5), e(224.5, 245.7, 6.6, 9.5), e(132.0, 243.1, 4.9, 9.2), e(194.0, 246.8, 7.2, 9.5))
        val PEACH = listOf(
            pair(104.5, 223.5, 242.3, 12.2, 16.6),
            views(e(135.0, 214.0, 11.0, 15.0), e(246.0, 214.0, 11.0, 15.0), e(99.0, 210.0, 8.0, 15.0), e(197.5, 212.0, 11.5, 15.0)),
            views(e(156.8, 163.9, 6.7, 9.7), e(223.6, 163.9, 7.1, 9.7), e(133.7, 163.1, 5.0, 9.7), e(194.2, 163.1, 7.6, 9.7)),
        )
        val SKY = listOf(
            pair(109.5, 220.5, 248.3, 11.2, 15.6),
            views(e(134.9, 214.0, 10.9, 15.2), e(245.5, 213.5, 11.4, 14.7), e(101.3, 209.2, 8.1, 14.2), e(200.0, 211.1, 11.9, 15.2)),
            views(e(157.2, 153.9, 6.7, 10.5), e(222.8, 153.9, 7.6, 10.5), e(132.9, 154.3, 5.0, 10.1), e(190.0, 154.3, 7.6, 10.1)),
        )
        val LAVENDER = listOf(
            pair(109.5, 220.0, 222.0, 11.4, 15.8),
            views(e(135.9, 215.6, 11.1, 14.5), e(244.6, 215.6, 10.6, 14.5), e(101.2, 209.8, 7.7, 14.5), e(199.7, 211.7, 11.6, 14.5)),
            views(e(155.6, 161.8, 7.1, 10.1), e(224.0, 161.8, 7.6, 10.1), e(134.1, 161.4, 5.5, 9.7), e(196.3, 161.8, 8.0, 10.1)),
        )
        val MINT = listOf(
            pair(107.0, 223.0, 251.2, 12.4, 15.6),
            views(e(136.8, 216.6, 10.7, 14.5), e(244.1, 216.6, 10.7, 14.5), e(103.7, 215.2, 7.9, 14.0), e(199.3, 217.5, 11.2, 14.5)),
            views(e(157.8, 150.3, 7.0, 10.7), e(222.2, 150.3, 7.0, 10.7), e(135.1, 150.7, 5.4, 10.3), e(194.1, 151.1, 7.4, 10.7)),
        )
    }
}
