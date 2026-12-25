package com.muyeon.app.ui.earnloop.beet.grow.scene

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.earnloop.beet.grow.BEET_RATIO
import com.muyeon.app.ui.earnloop.beet.grow.BeetLook
import com.muyeon.app.ui.earnloop.beet.grow.BeetSceneUi
import com.muyeon.app.ui.earnloop.beet.grow.draw.BeetPainter
import com.muyeon.app.ui.earnloop.beet.grow.draw.BeetSheet
import com.muyeon.app.ui.earnloop.beet.grow.draw.BubbleTint
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetEvolution
import com.muyeon.app.ui.earnloop.beet.grow.rememberBeetPetState
import com.muyeon.app.ui.earnloop.beet.grow.rememberBeetSheet

/** 장면의 때(초). 앱이 뒤로 가 있던 시간은 세지 않는다. 그리기 단계에서만 읽는다. */
@Stable
internal class BeetSceneClock(private val evolution: BeetEvolution, still: Boolean) {
    var time by mutableDoubleStateOf(if (still) STILL else .0)
        private set
    val grown by derivedStateOf { frame().grown }
    val done by derivedStateOf { frame().done }
    fun frame() = evolution.at(time)
    /** 알이 열린 뒤 초 — 다른 진화에서는 null. */
    fun opened() = if (evolution is BeetEvolution.Hatch) time - evolution.swapAt else null

    suspend fun run(onTouch: () -> Unit) {
        val start = withFrameNanos { it } / 1e9 - time
        while (true) {
            val was = time
            withFrameNanos { time = it / 1e9 - start }
            if (was < evolution.touchAt && time >= evolution.touchAt) onTouch()
        }
    }
    private companion object { const val STILL = 10.0 }
}

/** 알 깨우기 · 진화 — 두 모습의 그림을 다 읽은 뒤에 시작하고, 끝나면 인사나 이름 짓기. 동작 줄이기면 바로 자란 모습. */
@Composable
internal fun BeetEvolveScene(scene: BeetSceneUi.Evolve, onName: (String) -> Unit, onDone: () -> Unit) {
    val from = remember(scene.from) { BeetLook.of(scene.from) }; val to = remember(scene.form) { BeetLook.of(scene.form) }
    val before = rememberBeetSheet(from); val after = rememberBeetSheet(to)
    val pet = rememberBeetPetState()
    val clock = remember(scene.from, scene.form) { BeetSceneClock(BeetEvolution.of(scene.from.stage), pet.still) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(clock, before != null && after != null) {
        if (before != null && after != null && !pet.still) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { clock.run { pet.pop(to, 6, 1.3) } }
    }
    BeetSceneFrame(
        to.soft, "beet.evolve", onBack = { if (clock.done) onDone() },
        button = { if (clock.done) BeetSceneButton(stringResource(R.string.beet_grow_ok), onDone, loading = scene.naming?.saving == true) }, over = { BeetFlash(clock) },
    ) {
        val width by animateDpAsState(petWidth(), label = "beet.scene.pet")
        val painter = remember { BeetPainter() }
        Canvas(Modifier.width(width).aspectRatio(BEET_RATIO)) {
            if (before == null || after == null) return@Canvas
            drawIntoCanvas { c ->
                val n = c.nativeCanvas; val f = clock.frame(); val k = size.width / 380f
                n.save(); n.scale(k, k)
                if (f.grown) painter.draw(n, after, f.pose, clock.time, true, clock.opened(), before as BeetSheet) else painter.draw(n, before, f.pose, clock.time, true)
                pet.eachBubble { x, y, r, o -> painter.bubble(n, x, y, r, o, if (to.stage > 3) to.bubble else BubbleTint.PEARL) }
                n.restore()
            }
        }
        BeetWordsBox { if (clock.done) scene.naming?.let { BeetNameField(it, onName, onDone) } ?: BeetHello(scene) }
    }
}

/** 키보드가 떠 있는 동안은 비트를 줄여 이름 칸 자리를 낸다. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun petWidth() = if (WindowInsets.isImeVisible) 170.dp else 270.dp

/** 자라는 순간의 흰 빛. */
@Composable
private fun BeetFlash(clock: BeetSceneClock) = Canvas(Modifier.fillMaxSize()) {
    val f = clock.frame(); if (f.flash <= 0) return@Canvas
    val at = Offset(size.width / 2, size.height * GLOW_Y); val r = (f.flashR * size.width).toFloat()
    drawCircle(Brush.radialGradient(0f to Color.White, .55f to Color.White, 1f to Color.White.copy(alpha = 0f), center = at, radius = r), r, at, alpha = f.flash.toFloat())
}

/** 자란 뒤 비트의 첫인사. 이름을 모르면 '회원님'. */
@Composable
private fun BeetHello(scene: BeetSceneUi.Evolve) {
    val owner = scene.owner?.let { stringResource(R.string.beet_grow_owner, it) } ?: stringResource(R.string.beet_grow_owner_none)
    BeetSmallHead(scene.form.name)
    HELLO[scene.form.stage]?.let { BeetLineText(stringResource(it, owner), "beet.scene.line") }
}

private val HELLO = mapOf(2 to R.string.beet_grow_hello_drop, 4 to R.string.beet_grow_hello_mate, 5 to R.string.beet_grow_hello_master)
