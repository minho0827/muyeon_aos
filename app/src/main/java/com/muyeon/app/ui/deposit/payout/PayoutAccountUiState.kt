package com.muyeon.app.ui.deposit.payout

import com.muyeon.domain.model.deposit.PayoutAccount

/** ★ 2026-12-14 정산 계좌 화면 4상태 — 불러오는 중 · 내용(등록된 계좌 있음) · 빈(아직 없음) · 오류+다시 시도. */
sealed interface PayoutAccountUiState {
    data object Loading : PayoutAccountUiState
    data class Content(val account: PayoutAccount) : PayoutAccountUiState
    data object Empty : PayoutAccountUiState
    data class Error(val message: String?) : PayoutAccountUiState
}

/** 입력 칸 값(쓰던 내용) — SavedStateHandle 에 칸마다 글자로 남는다. */
data class PayoutForm(val bankCode: String = "", val accountNumber: String = "", val holderName: String = "") {
    val isBlank: Boolean get() = bankCode.isBlank() && accountNumber.isBlank() && holderName.isBlank()
}

data class PayoutAccountScreenUi(
    val ui: PayoutAccountUiState = PayoutAccountUiState.Loading,
    val form: PayoutForm = PayoutForm(),
    /** 서버 값으로 채운 처음 모양 — 이것과 다르면 '작성 중'(나가기 팝업). */
    val baseline: PayoutForm = PayoutForm(),
    val saving: Boolean = false,
    val askExit: Boolean = false,
    val bankSheet: Boolean = false,
) {
    val dirty: Boolean get() = form != baseline
}

sealed interface PayoutEvent {
    data object Saved : PayoutEvent
    data class Message(val text: String?, val res: Int? = null) : PayoutEvent
}
