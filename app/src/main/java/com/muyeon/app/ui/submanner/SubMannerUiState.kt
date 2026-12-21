package com.muyeon.app.ui.submanner

import com.muyeon.domain.model.account.MySubManner

/** ★ 2026-12-21 MY 대타 매너 온도 화면 상태 — 4상태 중 하나(불러오는 중 · 내용 · 빈 화면 · 오류+다시 시도). */
sealed interface SubMannerUiState {
    data object Loading : SubMannerUiState
    /** 남길 평가나 받은 평가가 하나라도 있다. */
    data class Content(val data: MySubManner) : SubMannerUiState
    /** 남길 평가 · 받은 평가가 모두 없다(온도와 기준은 그대로 보인다). */
    data class Empty(val data: MySubManner) : SubMannerUiState
    data class Error(val message: String?) : SubMannerUiState
}

data class SubMannerScreenUi(
    val ui: SubMannerUiState = SubMannerUiState.Loading,
    /** 당겨서 새로 고치는 중. */
    val refreshing: Boolean = false,
)

/** 평가 화면이 저장하고 앞 화면(MY 대타 매너 온도)에 남기는 결과 키 — SavedStateHandle. */
object SubMannerResult {
    const val KEY_RATED = "subManner.rated"
}
