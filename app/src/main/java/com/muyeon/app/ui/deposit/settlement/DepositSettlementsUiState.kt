package com.muyeon.app.ui.deposit.settlement

import com.muyeon.domain.common.CursorState
import com.muyeon.domain.model.deposit.DepositSettlement
import com.muyeon.domain.model.deposit.DepositSettlementSummary
import com.muyeon.domain.model.deposit.PayoutAccount

/** ★ 2026-12-14 강사 예약금 정산 화면 상태 — 4상태 중 하나(불러오는 중 · 내용 · 빈 화면 · 오류+다시 시도). */
sealed interface DepositSettlementsUiState {
    data object Loading : DepositSettlementsUiState
    data class Content(
        val summary: DepositSettlementSummary,
        val items: List<DepositSettlement>,
        val cursor: CursorState,
        val loadingMore: Boolean = false,
        val moreError: String? = null,
    ) : DepositSettlementsUiState
    /** 정산 내역이 아직 없다(합계는 0). */
    data class Empty(val summary: DepositSettlementSummary) : DepositSettlementsUiState
    data class Error(val message: String?) : DepositSettlementsUiState
}

data class DepositSettlementsScreenUi(
    val list: DepositSettlementsUiState = DepositSettlementsUiState.Loading,
    /** 정산 계좌 줄 — 못 받았으면 null(줄은 '등록해 주세요'로 보인다). */
    val account: PayoutAccount? = null,
    /** 당겨서 새로 고치는 중. */
    val refreshing: Boolean = false,
)

/** 정산 계좌 화면이 저장하고 닫히며 앞 화면(정산 목록)에 남기는 결과 키 — SavedStateHandle. */
object DepositSettlementsResult {
    const val KEY_ACCOUNT_SAVED = "deposit.accountSaved"
}
