package com.muyeon.app.ui.style

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * ★ 2026-12-09 주소(/style)로 스타일 탭을 열 때 기본 칩([전체])으로 — 이벤트 상세 [스타일 둘러보기]가
 *  마지막에 보던 [이벤트] 칩으로 돌아가던 문제. 웹 창은 경로(pathname)만 알려 주므로 쿼리 대신 이 신호를 쓴다.
 *  숫자가 바뀔 때마다 한 번 — 스타일 화면이 아직 없을 때 온 요청도 처음 볼 때 한 번 적용된다.
 */
object StyleChipRequest {
    private val _tick = MutableStateFlow(0)
    val tick: StateFlow<Int> = _tick.asStateFlow()
    fun goDefault() { _tick.value += 1 }
}
