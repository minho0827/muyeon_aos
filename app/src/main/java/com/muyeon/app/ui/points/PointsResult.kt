package com.muyeon.app.ui.points

/**
 * ★ 2026-12-08 포인트 화면이 닫히며 앞 화면(개인정보 수정)에 남기는 결과 키 — 앞 화면 SavedStateHandle 에 true.
 *   앞 화면은 이 값을 보면 잔액을 다시 받고 false 로 돌린다.
 */
object PointsResult {
    const val KEY_REFRESH = "points.refresh"
}
