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
    /** ★ 12-14 본인인증 기록 — false 면 안내 띠 + [본인인증 하기], 저장 버튼 꺼짐. */
    val identityVerified: Boolean = false,
    /** 인증 이름을 가린 것(예: 김*수) — 예금주 칸 아래 도움말. */
    val verifiedNameMasked: String? = null,
    /** 409 IDENTITY_REQUIRED — 안내 띠 아래 오류 글(서버 글 그대로). */
    val identityError: String? = null,
    /** 422 HOLDER_NAME_MISMATCH — 예금주 칸 아래 오류 글(서버 글 그대로). 예금주를 고치면 지운다. */
    val holderError: String? = null,
) {
    val dirty: Boolean get() = form != baseline
}

/** 본인인증 화면(개인정보 수정)에서 돌아왔다는 결과 키 — 정산 계좌 화면 자리에 남긴다. */
object PayoutAccountResult {
    const val KEY_IDENTITY_RETURN = "payout.identityReturn"
}

sealed interface PayoutEvent {
    data object Saved : PayoutEvent
    data class Message(val text: String?, val res: Int? = null) : PayoutEvent
}
