package com.muyeon.app.ui.bit.character

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.muyeon.app.ui.bit.character.BitMotionCurves.BLINK_CLOSED
import com.muyeon.app.ui.bit.character.BitMotionCurves.BLINK_MS
import com.muyeon.app.ui.bit.character.BitMotionCurves.Shape
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * 비트 하나의 움직임 값 — 그리기 단계(graphicsLayer 람다)에서만 읽는다. 그래서 매 프레임 다시 구성되는 것이 없다.
 *   [run] 이 도는 동안만 움직이고, 멈추면 [rest] 로 가만히 있는 그림이 된다.
 */
internal class BitCharacterState(private val small: Boolean, private val calm: Boolean, private val cue: BitCue?) {
    private val clock = mutableFloatStateOf(0f)
    private val blink = Animatable(1f)
    private val gazeX = Animatable(0f)
    private val gazeY = Animatable(0f)
    private val hop = Animatable(0f)
    private val pop = Animatable(0f)
    private val squash = Animatable(1f)
    private val fade = Animatable(1f)
    private val tilt = Animatable(0f)
    private var hopHeight by mutableStateOf(0f)
    private var moving by mutableStateOf(false)
    private var act by mutableStateOf(BitAct.NONE)
    private var actAt = 0f
    private var actFrom = BodyPose()
    private val actMix = Animatable(1f)
    private var shown: BitMood? = null
    private var enteredAt = 0f

    private fun hopShape(): Shape = BitMotionCurves.hop(hop.value % 1f, hopHeight)
    private fun popShape(): Shape = BitMotionCurves.pop(pop.value)
    private fun drive(): BodyDrive = cue?.drive?.invoke() ?: NO_DRIVE

    // MARK: - 그리기 단계에서 읽는 값

    val tiltDeg: Float get() = tilt.value + drive().pose.deg
    val hopY: Float get() = hopShape().y + popShape().y + drive().pose.y
    val shadowAlpha: Float get() = drive().shadow
    val lift: Float get() = BitMotionCurves.lift(hopShape(), hopHeight)
    fun hopScaleX(): Float = hopShape().sx * popShape().sx * drive().pose.sx
    fun hopScaleY(): Float = hopShape().sy * popShape().sy * drive().pose.sy

    /** 되풀이하는 몸짓 — 몸짓이 바뀌면 앞 자세에서 부드럽게 잇는다. */
    fun actPose(): BodyPose {
        if (!moving) return NO_DRIVE.pose
        val to = act.at(clock.floatValue - actAt)
        val f = actMix.value
        if (f >= 1f) return to
        fun mix(a: Float, b: Float) = a + (b - a) * f
        return BodyPose(mix(actFrom.y, to.y), mix(actFrom.deg, to.deg), mix(actFrom.sx, to.sx), mix(actFrom.sy, to.sy))
    }

    fun bodyScaleX(look: BitLook) = (if (moving) BitMotionCurves.breath(clock.floatValue, look.breathS).sx else 1f) * BitMotionCurves.squash(squash.value).sx
    fun bodyScaleY(look: BitLook) = (if (moving) BitMotionCurves.breath(clock.floatValue, look.breathS).sy else 1f) * BitMotionCurves.squash(squash.value).sy
    fun sway(look: BitLook) = if (moving && !small && !calm) BitMotionCurves.sway(clock.floatValue, look.swayDeg, look.swayS) else 0f

    val faceAlpha: Float get() = fade.value
    val eyeX: Float get() = gazeX.value + drive().eyeX
    val eyeY: Float get() = gazeY.value + drive().eyeY
    fun blinkScale(left: Boolean, look: BitLook) = if (look.blink == Blink.BOTH || look.blink == Blink.LEFT_ONLY && left) blink.value else 1f
    /** 눈의 되풀이(두근 · 읽기 · 들여다보기). */
    fun eyeFrame(left: Boolean, look: BitLook): Frame = if (!moving || small) STILL else (if (left) look.eyes.left else look.eyes.right)(sinceEnter())
    fun propFrame(prop: BitProp): Frame = if (!moving) STILL else prop.motion.at(sinceEnter() - prop.lateS)

    /** 이 표정이 된 뒤 흐른 초. */
    private fun sinceEnter(): Float = (clock.floatValue - enteredAt).coerceAtLeast(0f)

    // MARK: - 움직이기

    /** 가만히 있는 그림 한 장 — 동작 줄이기 · 화면 밖. */
    suspend fun rest(mood: BitMood, tiltDeg: Float) {
        shown = mood
        tilt.snapTo(tiltDeg)
        moving = false
        blink.snapTo(1f); gazeX.snapTo(0f); gazeY.snapTo(0f)
        hop.snapTo(0f); pop.snapTo(0f); squash.snapTo(1f); fade.snapTo(1f)
    }

    /** 취소될 때까지 움직인다. */
    suspend fun run(mood: BitMood, look: BitLook): Unit = coroutineScope {
        val first = shown == null
        val changed = shown != mood
        rest(mood, if (first) look.tiltDeg else tilt.value)
        if (changed) enteredAt = clock.floatValue
        moving = true
        launch { tilt.animateTo(look.tiltDeg, tween(BitMotionCurves.TILT_MS, easing = TiltEasing)) }
        launch { tick() }
        if (changed) launch { enter(look, first) }
        if (look.blink != Blink.NONE) launch { blinking() }
        if (look.blink != Blink.NONE && !small && !calm && cue?.drive == null) launch { gazing() }
        if (look.keepsHopping && !small && !calm) launch { while (true) { delay(HOP_AGAIN_MS); jump(look.hopHeight, 1) } }
    }

    private suspend fun tick() {
        val start = withFrameNanos { it } - (clock.floatValue * 1e9f).toLong()
        while (true) withFrameNanos { clock.floatValue = (it - start) / 1e9f }
    }

    private suspend fun enter(look: BitLook, first: Boolean): Unit = coroutineScope {
        if (!first) {
            launch { fade.snapTo(0f); fade.animateTo(1f, tween(BitMotionCurves.FADE_MS)) }
            launch { squash.snapTo(0f); squash.animateTo(1f, tween(BitMotionCurves.SQUASH_MS, easing = LinearEasing)) }
        }
        if (look.hops > 0 && !small && !calm) launch { jump(look.hopHeight, look.hops) }
    }

    /** 몸짓을 바꾼다 — 시작할 때 눈을 한 번 감았다 뜬다. */
    suspend fun perform(next: BitAct) {
        if (next == act) return
        actFrom = actPose()
        act = next
        actAt = clock.floatValue
        if (next != BitAct.NONE) cue?.wink()
        actMix.snapTo(0f)
        actMix.animateTo(1f, tween(BitMotionCurves.FADE_MS))
    }

    suspend fun popOnce() {
        pop.snapTo(0f); pop.animateTo(1f, tween(BitMotionCurves.POP_MS, easing = LinearEasing)); pop.snapTo(0f)
    }

    suspend fun jump(height: Float, times: Int) {
        hopHeight = height
        repeat(times) { hop.snapTo(0f); hop.animateTo(1f, tween(BitMotionCurves.HOP_MS, easing = LinearEasing)) }
        hop.snapTo(0f)
    }

    private suspend fun blinking() {
        waitOrWink(Random.nextLong(900, 2_000))
        while (true) {
            blinkOnce()
            if (Random.nextInt(6) == 0) { delay(60); blinkOnce() }
            waitOrWink(Random.nextLong(2_400, 5_200))
        }
    }

    /** 다음 깜빡임까지 — 바깥에서 시키면 기다리지 않는다. */
    private suspend fun waitOrWink(ms: Long) {
        withTimeoutOrNull(ms) { cue?.winks?.receive() ?: awaitCancellation() }
    }

    private suspend fun blinkOnce() {
        blink.animateTo(1f, keyframes { durationMillis = BLINK_MS; 1f at 0; BLINK_CLOSED at 80; BLINK_CLOSED at 120; 1f at BLINK_MS })
    }

    private suspend fun gazing() {
        while (true) {
            delay(Random.nextLong(3_000, 6_000))
            look(Random.nextFloat() * .028f - .014f, Random.nextFloat() * .012f - .006f)
            delay(1_000)
            look(0f, 0f)
        }
    }

    private suspend fun look(x: Float, y: Float): Unit = coroutineScope {
        launch { gazeX.animateTo(x, tween(GAZE_MS)) }
        launch { gazeY.animateTo(y, tween(GAZE_MS)) }
    }

    private companion object {
        const val HOP_AGAIN_MS = 4_000L
        const val GAZE_MS = 200
        val STILL = Frame()
        val NO_DRIVE = BodyDrive()
        /** 살짝 지나쳤다 돌아온다. */
        val TiltEasing = CubicBezierEasing(.3f, 1.6f, .5f, 1f)
    }
}
