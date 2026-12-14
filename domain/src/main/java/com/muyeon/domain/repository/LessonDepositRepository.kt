package com.muyeon.domain.repository

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.deposit.DepositOptions
import com.muyeon.domain.model.deposit.DepositSettlementPage
import com.muyeon.domain.model.deposit.PayoutAccount
import com.muyeon.domain.model.deposit.PayoutAccountInput

/**
 * ★ 2026-12-14 채팅 예약금(muyeon-backend lesson-deposits.controller.ts). 로그인 필수.
 *   /lesson-deposits 아래 경로는 서버 스위치가 꺼져 있으면 404. 정산·계좌(/me 아래)는 스위치와 상관없이 열려 있다.
 */
interface LessonDepositRepository {
    suspend fun options(roomId: Int): ApiResult<DepositOptions>
    suspend fun consent(): ApiResult<Unit>
    /** 설정·바꾸기 — 동의 없으면 428 DEPOSIT_CONSENT_REQUIRED. */
    suspend fun setDeposit(roomId: Int, amount: Int): ApiResult<Unit>
    /** 강사 — 결제 전 요청 취소. */
    suspend fun cancelRequest(depositId: Int): ApiResult<Unit>
    /** 학생 — 강사에게 예약금 설정 요청(방마다 24시간 1번). */
    suspend fun ask(roomId: Int): ApiResult<Unit>
    /** 학생 — 결제 뒤 취소. */
    suspend fun studentCancel(depositId: Int): ApiResult<Unit>

    /** [cursor] null = 첫 쪽. */
    suspend fun settlements(cursor: String?): ApiResult<DepositSettlementPage>
    suspend fun payoutAccount(): ApiResult<PayoutAccount>
    suspend fun savePayoutAccount(input: PayoutAccountInput): ApiResult<PayoutAccount>
}
