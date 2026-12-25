package com.muyeon.app.ui.earnloop.beet.grow.motion

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.tanh

/** 몸짓 한 순간 — [u] 전체에서 지난 비율, [s] 지난 초, [h] 들고 나는 세기, [dir] 건드린 반대쪽(-1 · 1), [p] 평소 자세, [q] 고칠 자세. */
internal class ActFrame(val stage: Int, val u: Double, val s: Double, val dir: Int, val p: BeetPose) {
    val h = HOLD(u)
    val q = p.copy(turn = p.turn * (1 - h))

    fun jump(at: Double, height: Double, k: Double) {
        val t = s - at
        if (t <= 0 || t >= BeetHop.SEC) return
        q.y += BeetHop.y(t, height); q.sx *= 1 + BeetHop.x(t) * k; q.sy *= 1 + BeetHop.y(t) * k
    }
    fun calm(v: Double) { q.head = lerp(p.head, v, h); q.tilt = lerp(p.tilt, v * .18, h) }
    fun eyesOpen() { q.close = lerp(p.close, .0, h) }
    fun sheen(v: Double) { q.sheen = lerp(p.sheen, v, h) }

    private companion object { val HOLD = Keys(.0, .0, .12, 1.0, .86, 1.0, 1.0, .0) }
}

/** 바닥에서 통! 웅크림 .1 → 공중 .22 → 눌림 .09 → 반동 .12 → 안착 .14 (모두 .67초). */
internal object BeetHop {
    const val SEC = .67
    private val wide = Keys(.0, .0, .1, .08, .17, -.07, .27, -.07, .32, -.03, .41, .16, .53, -.04, .67, .0)
    private val tall = Keys(.0, .0, .1, -.08, .17, .08, .27, .08, .32, .04, .41, -.16, .53, .06, .67, .0)
    fun x(t: Double) = wide(t)
    fun y(t: Double) = tall(t)
    fun y(t: Double, height: Double): Double { val v = clamp01((t - .1) / .22); return -height * 4 * v * (1 - v) }
}

/**
 * 반응과 감정 여덟 가지의 몸짓. 기울기(고개 + 몸)는 어느 동작이든 ±8° 안이고, 처음과 끝은 평소 자세와 같다.
 *  [sec] 길이, [bubbles]·[speed] 함께 오르는 물방울 수와 빠르기.
 */
enum class BeetAct(val sec: Double, val bubbles: Int, val speed: Double, private val move: ActFrame.() -> Unit) {
    TAP(.8, 0, 1.0, {
        val k = K.squash(s)
        q.sx *= 1 + .08 * k; q.sy *= 1 - .08 * k
        q.push = dir * 4 * exp(-5 * s) * sin(TAU * 1.9 * s) * (1 - step(.7, 1.0, u)); q.look = dir * 2.5 * h
        if (stage > 1) q.close = K.tapBlink(s)
    }),
    FEED(2.0, 5, 1.4, {
        jump(.05, if (stage == 1) 8.0 else 24.0, if (stage == 1) .5 else .9)
        q.eyeS = 1 + .15 * K.feedEye(u); q.smile = K.feedSmile(u); q.blush = h; sheen(1.2)
    }),
    PET(1.7, 3, .9, {
        eyesOpen(); q.push = dir * 5 * h; q.smile = h; q.blush = .9 * h; q.look = dir * 2 * h; q.ear = .25 * h; sheen(1.1)
    }),
    JOY(2.0, 5, 1.7, { eyesOpen(); jump(.12, 14.0, .6); jump(.74, 12.0, .55); q.smile = h; q.blush = .8 * h; calm(3 * wave(u, .5)) }),
    GLAD(2.2, 3, 1.0, {
        eyesOpen(); jump(.08, 26.0, 1.0); q.eyeS = 1 + .15 * h; q.glint = h; q.blush = .55 * h
        q.head = lerp(p.head, .0, h) + 6.5 * K.gladHead(u); q.tilt = lerp(p.tilt, .0, h) + 1.2 * K.gladTilt(u)
    }),
    SHY(3.4, 2, .8, {
        val w = K.shyTwist(u)
        q.twist = 3 * w; calm(.0); q.eyeS = 1 - .05 * h; q.look = 2 * w; q.lookY = 4 * h
        q.close = max(.22 * h, BeetIdle.blink(s + 1)); q.ear = .6 * h; q.blush = K.shyBlush(u)
    }),
    PROUD(3.0, 3, 1.0, {
        val puff = h * (.8 + .2 * wave(s, 1.5))
        eyesOpen(); q.smile = h; q.sy *= 1 + .04 * puff; q.sx *= 1 + .035 * puff; q.head = lerp(p.head, .0, h)
        q.lookY = -3 * h; q.ear = -.35 * h; q.aura = h; sheen(1.5); q.blush = .4 * h
    }),
    FLUTTER(3.1, 6, 1.4, {
        val b = abs(wave(s, 1.55))
        eyesOpen(); q.eyeS = 1 + .15 * h; q.glint = h * (.75 + .25 * wave(s, .5)); q.look = 5 * K.flutterLook(u); q.head = lerp(p.head, q.look * .8, h)
        q.y -= 9 * b * h; q.sy *= 1 + (.03 * b - .02) * h; q.sx *= 1 - (.025 * b - .017) * h; q.blush = .7 * h; sheen(1.3)
    }),
    SLEEPY(5.7, 1, .4, {
        val nod = K.sleepyNod(u); val b = wave(s, 3.8, .75)
        q.close = .78 * nod + .22 * K.sleepyShut(u); q.sx = lerp(p.sx, 1 + .012 * b, nod); q.sy = lerp(p.sy, 1 - .018 * b, nod)
        q.head = lerp(p.head, 5 + 1.2 * b, nod); q.tilt = lerp(p.tilt, .8, nod); q.lookY = 5 * nod; q.ear = .35 * nod; q.y += 3 * nod
    }),
    EXCITED(2.8, 8, 2.1, {
        val w = wave(s, 1.24) * h; val up = abs(wave(s, 1.24)) * h; val eye = .5 + .5 * wave(s, 1.24, .1)
        eyesOpen(); q.x = 13 * w; q.y -= 11 * up; q.look = 3 * w
        // 기획안 식은 시작과 끝에서 고개가 바로 0 으로 간다. 처음과 끝이 평소 자세와 이어지게 평소 기울기를 서서히 뺀다.
        q.tilt = p.tilt * (1 - h) + 1.4 * w; q.head = p.head * (1 - h) + 4.4 * w
        q.sy *= 1 + .035 * up - .02 * h; q.sx *= 1 - .03 * up + .017 * h; q.smile = h * step(.35, .65, eye); q.eyeS = 1 + .1 * h * (1 - q.smile)
        q.blush = h; sheen(1.3); q.haloTurn += .4 * ease(u)
    }),
    LOVE(3.6, 4, .55, {
        val beat = max(.0, wave(s, .9)).let { it * it }
        eyesOpen(); q.eyeS = 1 + .08 * h; q.heart = h; q.blush = h; q.scale *= 1 + .015 * beat * h; q.x = 8 * wave(s, 2.4) * h
        q.y -= (3 + 3 * wave(s, 1.2)) * h; q.head = lerp(p.head, 3.5 * wave(s, 2.4), h); q.tilt = lerp(p.tilt, .8 * wave(s, 2.4), h); sheen(1.2)
    });

    /** 평소 자세 [p] 위에 얹는다. */
    internal fun pose(stage: Int, s: Double, dir: Int, p: BeetPose): BeetPose {
        val f = ActFrame(stage, s / sec, s, dir, p)
        f.move()
        val q = f.q
        // 기우는 쪽으로 몸도 입체로 살짝 튼다(17° 까지).
        q.roll = .3 * tanh((q.leaning() - p.leaning() + .5 * (q.look - p.look)) / 8) * BeetIdle.facing(q.turn)
        return q
    }

    companion object {
        /** 서버 감정 코드 → 몸짓. 모르는 코드는 null(화면에 보이지 않는다). */
        fun ofEmotion(code: String): BeetAct? = entries.firstOrNull { it.name == code && it.ordinal >= JOY.ordinal }
    }
}

/** 몸짓마다의 때 · 값 표(기획안 motion.js 의 key 목록 그대로). */
private object K {
    val squash = Keys(.0, .0, .07, 1.0, .2, -.4, .3, .0)
    val tapBlink = Keys(.1, .0, .18, 1.0, .21, 1.0, .37, .0)
    val feedEye = Keys(.0, .0, .08, 1.0, .34, 1.0, .44, .0)
    val feedSmile = Keys(.38, .0, .48, 1.0, .88, 1.0, 1.0, .0)
    val gladHead = Keys(.08, .0, .32, 1.0, .74, 1.0, .94, .0)
    val gladTilt = Keys(.12, .0, .36, 1.0, .74, 1.0, .96, .0)
    val shyTwist = Keys(.0, .0, .18, -1.0, .4, 1.0, .62, -1.0, .84, .0)
    val shyBlush = Keys(.0, .0, .6, 1.0, .86, 1.0, 1.0, .0)
    val flutterLook = Keys(.1, .0, .24, -1.0, .42, -1.0, .54, 1.0, .74, 1.0, .88, .0)
    val sleepyNod = Keys(.0, .0, .22, 1.0, .84, 1.0, 1.0, .0)
    val sleepyShut = Keys(.4, .0, .5, 1.0, .62, 1.0, .7, .0)
}
