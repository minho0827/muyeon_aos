package com.muyeon.app.ui.earnloop.beet.grow.card

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.BeetAnim
import com.muyeon.app.ui.benefits.BenefitsViewModel
import com.muyeon.app.ui.earnloop.beet.grow.BeetCare
import com.muyeon.app.ui.earnloop.beet.grow.BeetLook
import com.muyeon.app.ui.earnloop.beet.grow.BeetPet
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetMood
import com.muyeon.app.ui.earnloop.beet.grow.rememberBeetPetState
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.BeetGrowth
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.delay

/** 비트가 사는 판 — 톡 누르기 · 쓰다듬기 · 물 · 간식 반응. [active] 가 아니면 멈춘다. */
@Composable
internal fun BeetStage(growth: BeetGrowth, look: BeetLook, anim: BeetAnim?, active: Boolean, popMs: Int, onAnimDone: (Long) -> Unit) {
    val soft by animateColorAsState(look.soft, tween(500), label = "beet.soft")
    val pet = rememberBeetPetState(active)
    val shown by rememberUpdatedState(look)
    val learned by rememberUpdatedState(remember(growth) { BeetCare.learned(growth) })
    var effect by remember { mutableStateOf<BeetAnim?>(null) }
    BeetReaction(anim, onAnimDone) { a -> if (!pet.still) effect = a; if (a.kind == BenefitsViewModel.BEET_NUTRIENT && !pet.still) delay(BITE_MS.toLong()); a.act?.let { pet.play(shown, it) } }
    val stroke = { dir: Int -> pet.stroke(shown, BeetMood.pick(BeetMood.Cue.STROKE, learned), dir) }
    val say = stringResource(R.string.beet_grow_pet)
    Box(
        Modifier.fillMaxWidth().background(soft, RoundedCornerShape(18.dp))
            .pointerInput(pet) { petGestures(onTap = { x -> if (pet.touch(shown, x)) stroke(1) }, onStroke = stroke) }
            .semantics(mergeDescendants = true) { onClick(say) { stroke(1); true } }.testTag("beet.pet"),
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = Dimensions.spacingL, horizontal = Dimensions.spacingM), horizontalAlignment = Alignment.CenterHorizontally) {
            BeetPet(look, pet, Modifier.width(PET_W))
            Text(growth.form.name, style = AppTypography.Title18, color = AppColors.TextHead, textAlign = TextAlign.Center, modifier = Modifier.padding(top = Dimensions.spacingS).testTag("beet.name"))
            Text(BeetCare.sub(growth).text(), style = AppTypography.Body14, color = AppColors.TextSub, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp).testTag("beet.sub"))
            BeetWaters(growth.waters, growth.waterNeed, look.strong, popMs)
        }
        effect?.let { a -> key(a.id) { BeetEffect(a) } }
    }
}

/** 한 번 일어난 일마다 [play] 를 끝까지 돌리고 끝났다고 알린다. */
@Composable
private fun BeetReaction(anim: BeetAnim?, onDone: (Long) -> Unit, play: suspend (BeetAnim) -> Unit) {
    val run by rememberUpdatedState(play); val done by rememberUpdatedState(onDone)
    LaunchedEffect(anim?.id) { val a = anim ?: return@LaunchedEffect; run(a); done(a.id) }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.BeetEffect(a: BeetAnim) = when (a.kind) {
    BenefitsViewModel.BEET_WATER -> BeetRain()
    BenefitsViewModel.BEET_NUTRIENT -> BeetBite(a.snack)
    else -> Unit
}

/** 성장 칸 — 더 할 것이 없으면 자리만 둔다. */
@Composable
private fun BeetWaters(have: Int, need: Int, strong: Color, popMs: Int) {
    val say = stringResource(R.string.beet_grow_waters, need, have)
    Row(
        Modifier.padding(top = 10.dp).heightIn(min = 8.dp).then(if (need > 0) Modifier.testTag("beet.waters").semantics { contentDescription = say } else Modifier),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        repeat(need) { i -> Box(Modifier.beetPop(if (i < have) 1 else 0, popMs).width(24.dp).height(8.dp).background(if (i < have) strong else AppColors.Surface, RoundedCornerShape(4.dp))) }
    }
}

/** 옆으로 24dp 넘게 끌면 쓰다듬기 한 번, 그냥 떼면 톡. 위아래로 끌면 화면이 움직인다. */
private suspend fun PointerInputScope.petGestures(onTap: (Float) -> Unit, onStroke: (Int) -> Unit) = awaitEachGesture {
    val down = awaitFirstDown()
    val far = STROKE.toPx(); val slop = viewConfiguration.touchSlop
    var stroked = false; var moved = false
    while (true) {
        val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
        val d = c.position - down.position
        if (!stroked && c.isConsumed) return@awaitEachGesture
        if (abs(d.x) > slop && abs(d.x) > abs(d.y)) { moved = true; c.consume() } else if (abs(d.y) > slop) moved = true
        if (!stroked && abs(d.x) >= far && abs(d.x) > abs(d.y)) { stroked = true; onStroke(sign(d.x).toInt()) }
        if (!c.pressed) break
    }
    if (!moved) { val w = PET_W.toPx(); onTap((down.position.x - (size.width - w) / 2) / w) }
}

private val PET_W = 186.dp
private val STROKE = 24.dp
