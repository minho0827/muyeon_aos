package com.muyeon.app.ui.earnloop.beet.grow

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.muyeon.app.R
import com.muyeon.app.ui.components.MdButton
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/** 자라는 장면(전체 화면) — 스핀 → 빛 → 뿅 · 뽀잉 → 비트가 이름을 부르며 인사 → [확인]. 동작 줄이기면 바로 자란 모습. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun BeetEvolveScene(scene: BeetScene, onDone: () -> Unit) {
    val pet = rememberBeetPetState()
    var time by remember(scene) { mutableFloatStateOf(0f) }
    val frame = remember(scene) { { BeetMotion.scene(scene.from.stage, scene.to.stage, if (pet.still) STILL else time) } }
    val grown by remember(scene) { derivedStateOf { frame().grown } }
    val done by remember(scene) { derivedStateOf { frame().done } }
    val from = BeetGrowRules.art(scene.from)
    val to = BeetGrowRules.art(scene.to)
    // 두 모습의 그림을 다 읽은 뒤에 시작한다 — 빛이 걷혔는데 비트가 없는 순간이 없게.
    val ready = listOf(from.body, from.eyes, from.dropA, from.dropB, to.body, to.eyes, to.dropA, to.dropB).map { it to rememberBeetBitmap(it) }.all { (res, bitmap) -> res == null || bitmap != null }
    LaunchedEffect(scene, ready) {
        if (!ready || pet.still) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (time < BeetMotion.TOUCH_AT) withFrameNanos { time = (it - start) / 1e9f }
        pet.pop(BeetMotion.EVOLVE_BUBBLES, rise = false)
        while (true) withFrameNanos { time = (it - start) / 1e9f }
    }
    Dialog(onDismissRequest = { if (done) onDone() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnClickOutside = false)) {
        Box(
            Modifier.fillMaxSize().background(AppColors.Surface).background(Brush.radialGradient(listOf(AppColors.Surface, to.soft)))
                .semantics { testTagsAsResourceId = true }.testTag("beet.evolve"),
        ) {
            Column(Modifier.align(Alignment.Center).padding(horizontal = Dimensions.gutter).padding(bottom = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                BeetPet(if (grown) scene.to else scene.from, pet, Modifier.width(PET_W)) { frame().pose }
                BeetHello(scene, done)
            }
            Canvas(Modifier.fillMaxSize()) {
                val f = frame()
                if (f.flash > 0f) {
                    val at = Offset(size.width / 2, size.height * .42f); val r = f.flashR * size.width
                    drawCircle(Brush.radialGradient(0f to Color.White, .55f to Color.White, 1f to Color.Transparent, center = at, radius = r), r, at, alpha = f.flash)
                }
            }
            if (done) MdButton(
                stringResource(R.string.beet_grow_ok), onDone, tag = "beet.evolve.ok",
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = Dimensions.gutter).padding(bottom = Dimensions.spacingL),
            )
        }
    }
}

/** 비트의 인사 — 이름을 모르면 '회원님'. 자리는 처음부터 비워 둬서 비트가 밀리지 않는다. */
@Composable
private fun BeetHello(scene: BeetScene, show: Boolean) {
    Column(
        Modifier.fillMaxWidth().heightIn(min = 96.dp).padding(top = Dimensions.spacingM).semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXS),
    ) {
        if (!show) return@Column
        val owner = scene.owner?.let { stringResource(R.string.beet_grow_owner, it) } ?: stringResource(R.string.beet_grow_owner_none)
        Text(scene.to.name, style = AppTypography.Body15Medium, color = AppColors.TextSub)
        Text(
            stringResource(HELLO[scene.to.stage] ?: R.string.beet_grow_hello_drop, owner, scene.to.name), style = AppTypography.Title18, color = AppColors.TextHead,
            textAlign = TextAlign.Center, modifier = Modifier.testTag("beet.evolve.hello"),
        )
    }
}

private val HELLO = mapOf(2 to R.string.beet_grow_hello_drop, 3 to R.string.beet_grow_hello_beat, 4 to R.string.beet_grow_hello_spirit, 5 to R.string.beet_grow_hello_guardian)
private val PET_W = 270.dp
/** 동작 줄이기 — 다 끝난 때의 모습. */
private const val STILL = 10f
