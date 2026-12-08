package com.muyeon.app.ui.benefits

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-08 스타일 상세 5초 보기 — 화면이 보이는 동안([start]) 5초를 재고, 다 채우면 [onDwell] 을 이 열림에 한 번만 부른다.
 *   다른 화면에 가려지거나 앱이 뒤로 가면([cancel]) 잰 시간을 버린다(다시 보이면 처음부터). 5초를 채운 뒤 보낸 요청은 [cancel] 로 끊지 않는다.
 *   타이머는 머문 시간을 재는 데만 쓴다(결과 전달에 쓰지 않는다).
 */
class StyleViewDwell(
    private val scope: CoroutineScope,
    private val dwellMs: Long = DWELL_MS,
    private val onDwell: suspend () -> Unit,
) {
    private var job: Job? = null

    /** 이 열림에서 5초를 이미 채웠나. */
    var fired: Boolean = false
        private set

    fun start() {
        if (fired || job?.isActive == true) return
        job = scope.launch {
            delay(dwellMs)
            fired = true
            // 잰 일과 보낸 일을 나눈다 — cancel() 이 와도 보낸 요청은 끝난다.
            scope.launch { onDwell() }
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
    }

    companion object {
        const val DWELL_MS = 5_000L
    }
}
