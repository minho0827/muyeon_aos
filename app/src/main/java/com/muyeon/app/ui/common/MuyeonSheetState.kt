@file:OptIn(ExperimentalMaterial3Api::class)

package com.muyeon.app.ui.common

import android.os.SystemClock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity

/**
 * ★ 2026-12-05 바텀시트가 조금만 끌어도 닫히던 문제 — PACERA SheetDragRules.shouldDismiss 와 같은 기준.
 *
 * material3 1.3.1 의 ModalBottomSheet 는 56dp 만 내리거나 125dp/초로만 튕겨도 닫힌다(값을 바꿀 수 없다).
 * 손을 뗄 때 시트는 "닫혀도 되나"(confirmValueChange)를 묻는데, 여기서 PACERA 기준으로 다시 판단한다.
 *  - 닫는다: 시트 높이의 30% 넘게 내렸거나, 초당 700dp 넘게 아래로 튕겼을 때
 *  - 그 밖에는 원래 자리로 되돌아간다
 * X·뒤로 가기(hide())는 다 내려간 뒤에 같은 질문을 받으므로(이동량 = 시트 높이) 그대로 닫힌다.
 * 바깥 누르기는 시트가 제자리일 때 먼저 묻는다 — 이동량이 0(1dp 안)이면 닫는다([SheetDismissRules.isAtRest]).
 *
 * 쓰는 법: rememberModalBottomSheetState(...) 자리에 rememberMuyeonSheetState(...) — 매개변수 같음.
 */
object SheetDismissRules {
    const val FRACTION = 0.3f
    const val VELOCITY_DP = 700f

    /** moved·height 는 px, velocityDp 는 dp/초(아래가 +). */
    fun shouldDismiss(moved: Float, height: Float, velocityDp: Float): Boolean =
        moved > height * FRACTION || velocityDp > VELOCITY_DP

    /** 시트가 멈춘 자리 그대로인가(1dp 안) — 바깥 누르기·뒤로 가기 같은 닫기 요청. 끌다 놓은 것이 아니다. */
    fun isAtRest(movedPx: Float, density: Float): Boolean = kotlin.math.abs(movedPx) < 1f * density
}

/** 시트 위치를 지켜보며 "어디서 멈춰 있었나 · 얼마나 빨리 내려가나"를 기억한다. */
internal class SheetDragGuard {
    var state: SheetState? = null
    var density = 1f
    var minHiddenOffset = 0f

    private var restValue: SheetValue? = null
    private var restOffset = Float.NaN
    private var hiddenOffset = 0f
    private val times = LongArray(SAMPLES)
    private val offsets = FloatArray(SAMPLES)
    private var count = 0

    @OptIn(ExperimentalMaterial3Api::class)
    fun record(value: SheetValue, offset: Float) {
        if (offset > hiddenOffset) hiddenOffset = offset
        // 멈춤 자리 = 지금 값이 된 뒤로 가장 높이 올라갔던 자리(열리는 중에는 내려오다 멈춘 곳).
        if (value != restValue || restOffset.isNaN()) {
            restValue = value
            restOffset = offset
        } else if (offset < restOffset) {
            restOffset = offset
        }
        val i = count % SAMPLES
        times[i] = SystemClock.uptimeMillis()
        offsets[i] = offset
        count++
    }

    /** 최근 100ms 동안 아래로 움직인 속도(dp/초). */
    private fun velocityDp(): Float {
        if (count < 2) return 0f
        val last = (count - 1) % SAMPLES
        val now = times[last]
        var first = last
        var n = 1
        while (n < minOf(count, SAMPLES)) {
            val j = (last - n + SAMPLES) % SAMPLES
            if (now - times[j] > WINDOW_MS) break
            first = j
            n++
        }
        val dt = (now - times[first]).coerceAtLeast(1L)
        if (first == last) return 0f
        return (offsets[last] - offsets[first]) / dt * 1000f / density
    }

    @OptIn(ExperimentalMaterial3Api::class)
    fun allowHide(): Boolean {
        val s = state ?: return true
        val offset = runCatching { s.requireOffset() }.getOrNull() ?: return true
        if (restOffset.isNaN()) return true
        val bottom = maxOf(hiddenOffset, minHiddenOffset)
        val height = bottom - restOffset
        if (height <= 0f) return true
        // ★ 12-06 실기기: 바깥(어두운 곳) 누르기는 시트가 제자리에 있을 때 hide() 전에 먼저 묻는다(material3 animateToDismiss).
        //   그때 이동량 0 → "되돌아감"으로 판정돼 바깥을 눌러도 안 닫혔다. 손으로 끌지 않은(제자리) 요청은 닫기로 본다.
        if (SheetDismissRules.isAtRest(offset - restOffset, density)) return true
        return SheetDismissRules.shouldDismiss(offset - restOffset, height, velocityDp())
    }

    private companion object {
        const val SAMPLES = 8
        const val WINDOW_MS = 100L
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberMuyeonSheetState(
    skipPartiallyExpanded: Boolean = false,
    confirmValueChange: (SheetValue) -> Boolean = { true },
): SheetState {
    val density = LocalDensity.current
    val screenPx = with(density) { LocalConfiguration.current.screenHeightDp * this.density }
    val guard = remember { SheetDragGuard() }
    guard.density = density.density
    guard.minHiddenOffset = screenPx
    val outer = rememberUpdatedState(confirmValueChange)
    val confirm: (SheetValue) -> Boolean = remember(guard) {
        { v -> (v != SheetValue.Hidden || guard.allowHide()) && outer.value(v) }
    }
    val state = rememberSaveable(
        skipPartiallyExpanded,
        saver = SheetState.Saver(
            skipPartiallyExpanded = skipPartiallyExpanded,
            confirmValueChange = confirm,
            density = density,
            skipHiddenState = false,
        ),
    ) {
        SheetState(
            skipPartiallyExpanded = skipPartiallyExpanded,
            density = density,
            initialValue = SheetValue.Hidden,
            confirmValueChange = confirm,
            skipHiddenState = false,
        )
    }
    guard.state = state
    LaunchedEffect(state) {
        snapshotFlow { state.currentValue to runCatching { state.requireOffset() }.getOrNull() }
            .collect { (value, offset) -> if (offset != null && !offset.isNaN()) guard.record(value, offset) }
    }
    return state
}
