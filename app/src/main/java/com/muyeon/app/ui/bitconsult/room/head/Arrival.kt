package com.muyeon.app.ui.bitconsult.room.head

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.muyeon.app.ui.bit.character.BitArrival
import com.muyeon.app.ui.bit.character.BitCharacter
import com.muyeon.app.ui.bit.character.BitCue
import com.muyeon.app.ui.bit.character.BitMood
import com.muyeon.app.ui.bit.character.BodyDrive
import com.muyeon.app.ui.bit.character.rememberReduceMotion
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/** 등장이 쓰는 자리 — 머리(앉을 곳)와 첫 화면 제목(뛰는 바닥)이 저마다 적는다. */
@Stable
class ArrivalStage {
    private var seat by mutableStateOf<Rect?>(null)
    private var title by mutableStateOf<Rect?>(null)
    private var width = 0

    fun placeSeat(at: LayoutCoordinates) { width = at.findRootCoordinates().size.width; seat = at.rect() }
    fun placeTitle(at: LayoutCoordinates) { title = at.rect() }

    /** 둘 다 놓였을 때만. [density] 로 나눠 dp 로. */
    internal fun spot(density: Float): Spot? {
        val s = seat ?: return null
        val t = title ?: return null
        return Spot(width / density, s.center.x / density, s.center.y / density, t.right / density, t.bottom / density)
    }

    internal data class Spot(val width: Float, val seatX: Float, val seatY: Float, val titleRight: Float, val titleBottom: Float)

    /** 화면 밖으로 잘린 부분까지. */
    private fun LayoutCoordinates.rect() = Rect(positionInRoot(), size.toSize())
}

/**
 * 방에 처음 들어올 때 한 번 — 오른쪽 끝에서 빼꼼 → 통통통 → 이름표 위로. 머리 자리와 가운데가 같은 칸에 놓고 그린다(누르는 것을 막지 않는다).
 *   자리가 없거나 동작 줄이기면 바로 [onDone](false).
 */
@Composable
fun ArrivingBit(stage: ArrivalStage, onDone: (landed: Boolean) -> Unit) {
    val density = LocalDensity.current.density
    val reduceMotion = rememberReduceMotion()
    val done by rememberUpdatedState(onDone)
    val time = remember { mutableFloatStateOf(0f) }
    var plan by remember { mutableStateOf<BitArrival?>(null) }
    val cue = remember { BitCue { plan?.at(time.floatValue)?.body ?: BodyDrive() } }
    LaunchedEffect(stage) {
        val spot = snapshotFlow { stage.spot(density) }.filterNotNull().first()
        val ready = if (reduceMotion) null else BitArrival.plan(spot.width, spot.seatX, spot.seatY, HEAD_BIT.value, spot.titleRight, spot.titleBottom)
        plan = ready
        if (ready != null) play(ready.endMs, cue) { time.floatValue = it }
        done(ready != null)
    }
    plan?.let { p ->
        BitCharacter(
            BitMood.IDLE, p.size.dp, cue = cue,
            modifier = Modifier.requiredSize(p.size.dp).graphicsLayer {
                val m = p.at(time.floatValue)
                translationX = m.x * density
                translationY = m.y * density
                scaleX = m.scale; scaleY = m.scale
            },
        )
    }
}

/** 프레임마다 지금 시각(밀리초)을 알린다 — 정해진 때에 눈을 감았다 뜬다. */
private suspend fun play(endMs: Float, cue: BitCue, onTime: (Float) -> Unit) {
    val start = withFrameNanos { it }
    val winks = ArrayDeque(BitArrival.WINKS_MS)
    var t = 0f
    while (t < endMs) {
        t = withFrameNanos { (it - start) / 1e6f } - BitArrival.START_DELAY_MS
        onTime(t.coerceIn(0f, endMs))
        if (winks.firstOrNull()?.let { t >= it } == true) { winks.removeFirst(); cue.wink() }
    }
}
