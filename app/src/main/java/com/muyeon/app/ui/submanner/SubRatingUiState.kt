package com.muyeon.app.ui.submanner

import com.muyeon.domain.model.account.SubRatingForm

/**
 * ★ 2026-12-21 대타 평가 화면 상태 — 불러오는 중 · 내용 · 오류+다시 시도.
 *   평가 화면에는 '빈 화면'이 없다(지원 하나에 화면 하나 — 못 받으면 오류).
 */
sealed interface SubRatingUiState {
    data object Loading : SubRatingUiState
    data class Content(val form: SubRatingForm) : SubRatingUiState
    data class Error(val message: String?) : SubRatingUiState
}

/** 고른 값 — SavedStateHandle 에 두어 회전·프로세스 종료 뒤에도 그대로. */
data class SubRatingDraft(
    val mood: String? = null,
    val good: List<String> = emptyList(),
    val bad: List<String> = emptyList(),
    val paid: String? = null,
)

data class SubRatingScreenUi(
    val ui: SubRatingUiState = SubRatingUiState.Loading,
    val draft: SubRatingDraft = SubRatingDraft(),
    /** 서버에 보내는 중 — 버튼을 모두 막는다. */
    val busy: Boolean = false,
)

/** 한 번만 쓰는 알림 — 아래 알림 글(서버 문구 우선) · 저장됨(앞 화면에 결과 남기기). */
sealed interface SubRatingEvent {
    data class Toast(val res: Int, val text: String? = null) : SubRatingEvent
    data object Saved : SubRatingEvent
}

/** 상대 평가 자리 — 공개됐으면 상자, 아니면 자물쇠 한 줄. */
sealed interface PartnerRatingView {
    data class Revealed(val partnerName: String, val mood: String, val labels: List<String>) : PartnerRatingView
    data class Hidden(val partnerRated: Boolean) : PartnerRatingView

    companion object {
        fun of(f: SubRatingForm): PartnerRatingView =
            f.theirs?.let { Revealed(f.partnerName.orEmpty(), it.mood, it.labels) } ?: Hidden(f.partnerRated)
    }
}
