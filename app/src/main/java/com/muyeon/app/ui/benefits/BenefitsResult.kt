package com.muyeon.app.ui.benefits

/**
 * ★ 2026-12-08 혜택 화면이 닫히며 앞 화면에 남기는 결과 키 — 앞 화면 SavedStateHandle 에 true.
 *   앞 화면(포인트 화면)은 이 값을 보면 잔액을 다시 받고 false 로 돌린다. 탭 셸(MY·스타일 탭)은 다시 보일 때 스스로 다시 받는다.
 */
object BenefitsResult {
    const val KEY_REFRESH = "benefits.refresh"
}
