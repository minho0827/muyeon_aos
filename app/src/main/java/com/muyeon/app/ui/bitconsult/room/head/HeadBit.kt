package com.muyeon.app.ui.bitconsult.room.head

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bit.character.BitCharacter
import com.muyeon.app.ui.bit.character.BitCue
import com.muyeon.app.ui.bit.character.BitMood
import com.muyeon.app.ui.bit.character.BitMoods
import com.muyeon.app.ui.bitconsult.common.ConsultTags
import kotlinx.coroutines.delay

/** 머리 가운데 — 이름표 뒤에 앉은 비트. 누르면 기억 창. [arriving] 동안은 자리를 비우고 등장을 그린다. */
@Composable
fun HeadBit(name: String, head: HeadState, arriving: Boolean, stage: ArrivalStage, onArrived: () -> Unit, onClick: () -> Unit, modifier: Modifier) {
    val label = stringResource(R.string.bitc_a11y_memory)
    val landing = remember { Landing() }
    LaunchedEffect(landing.count) { if (landing.count > 0) landing.play() }
    Column(
        modifier.clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClickLabel = label, onClick = onClick)
            .testTag(ConsultTags.MEMORY),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.offset(y = SEAT_DROP).size(60.dp), contentAlignment = Alignment.Center) {
            Seat(
                head, landing.joyful,
                Modifier.onGloballyPositioned(stage::placeSeat).graphicsLayer {
                    alpha = if (arriving) 0f else 1f
                    translationY = landing.bitY() * density
                    scaleX = landing.bitScaleX(); scaleY = landing.bitScaleY()
                },
            )
            if (arriving) ArrivingBit(stage) { landed -> if (landed) landing.count++; onArrived() }
        }
        NameTag(name, head.label, Modifier.offset(y = (-2).dp).graphicsLayer {
            translationY = landing.tagY() * density
            scaleX = landing.tagScaleX(); scaleY = landing.tagScaleY()
        })
    }
}

/** 앉은 비트 — 물건을 앞에 둔 표정이면 조금 작아진다. */
@Composable
private fun Seat(head: HeadState, joyful: Boolean, modifier: Modifier) {
    val cue = remember { BitCue() }
    LaunchedEffect(head.pops) { if (head.pops > 0) cue.pop() }
    val mood = if (joyful && head.mood == BitMood.IDLE) BitMood.JOY else head.mood
    val scale by animateFloatAsState(BitMoods.look.getValue(mood).headScale, tween(300, easing = ScaleEasing), label = "headScale")
    BitCharacter(
        mood, HEAD_BIT, act = head.act, calm = true, cue = cue,
        modifier = modifier.requiredSize(HEAD_BIT).graphicsLayer { transformOrigin = TransformOrigin(.5f, 0f); scaleX = scale; scaleY = scale },
    )
}

/** 앉는 순간 — 비트와 이름표가 함께 출렁이고 잠깐 웃는다. */
@Stable
private class Landing {
    var count by mutableIntStateOf(0)
    var joyful by mutableStateOf(false)
        private set
    private val p = Animatable(1f)

    suspend fun play() {
        joyful = true
        p.snapTo(0f)
        p.animateTo(1f, tween(420, easing = LinearOutSlowInEasing))
        delay(1_080)
        joyful = false
    }

    fun bitY() = steps(0f, 5f, -3f, 0f)
    fun bitScaleX() = steps(1f, 1.08f, .97f, 1f)
    fun bitScaleY() = steps(1f, .9f, 1.04f, 1f)
    fun tagY() = steps(0f, 4f, -1f, 0f)
    fun tagScaleX() = steps(1f, 1.03f, 1f, 1f)
    fun tagScaleY() = steps(1f, .96f, 1f, 1f)

    private fun steps(vararg v: Float): Float {
        val at = p.value * (v.size - 1)
        val i = at.toInt().coerceIn(0, v.size - 2)
        return v[i] + (v[i + 1] - v[i]) * (at - i)
    }
}

/** 머리 비트 크기 — 몸 바닥이 이름표와 4dp 만 겹친다. */
internal val HEAD_BIT = 72.dp
private val SEAT_DROP = 2.dp
private val ScaleEasing = CubicBezierEasing(.3f, 1.35f, .5f, 1f)
