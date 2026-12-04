package com.muyeon.app.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/**
 * 지금 탭 다시 누르기 신호(웹 hooks/useTabReselect · 'muyeon:tab-reselect').
 *   듣는 탭은 다음 칩으로 넘기고 맨 위로(강사·커뮤니티·공연), 듣지 않는 탭은 [onReselect] 에서 맨 위로만.
 */
val LocalTabReselect = compositionLocalOf<SharedFlow<String>> { MutableSharedFlow() }

@Composable
fun TabReselectEffect(tab: MainTab, onReselect: suspend () -> Unit) {
    val flow = LocalTabReselect.current
    val latest = rememberUpdatedState(onReselect)
    LaunchedEffect(flow, tab) {
        flow.collect { key -> if (key == tab.key) latest.value() }
    }
}

/** ★ 12-04 지금 탭과 탭 옮김 횟수(MainUiState.selectedKey · selectEpoch). 셸 밖(단독 화면)은 기본값 — 신호가 오지 않는다. */
data class TabSelection(val key: String?, val epoch: Int)
val LocalTabSelection = compositionLocalOf { TabSelection(null, 0) }

/**
 * ★ 12-04 다른 탭에서 이 탭으로 옮겨 왔을 때만 [onSelected] — 목록을 비우지 않고 다시 받는다.
 *  - 처음 그릴 때는 부르지 않는다(화면이 처음 불러온다).
 *  - 상세에서 돌아와 다시 그려질 때도 부르지 않는다 — 본 횟수를 rememberSaveable 로 쥐어 같은 값이면 넘긴다(위치 유지).
 */
@Composable
fun TabSelectedEffect(tab: MainTab, onSelected: () -> Unit) {
    val sel = LocalTabSelection.current
    val latest = rememberUpdatedState(onSelected)
    var seen by rememberSaveable { mutableIntStateOf(-1) }
    LaunchedEffect(sel.key, sel.epoch) {
        if (sel.key != tab.key) return@LaunchedEffect
        if (seen != -1 && seen != sel.epoch) latest.value()
        seen = sel.epoch
    }
}
