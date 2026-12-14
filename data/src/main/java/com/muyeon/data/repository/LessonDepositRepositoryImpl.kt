package com.muyeon.data.repository

import com.muyeon.data.common.safeApiCall
import com.muyeon.data.common.safeUnitCall
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.deposit.DepositOptions
import com.muyeon.domain.model.deposit.DepositSettlementPage
import com.muyeon.domain.model.deposit.PayoutAccount
import com.muyeon.domain.model.deposit.PayoutAccountInput
import com.muyeon.domain.repository.LessonDepositRepository
import com.muyeon.network.api.LessonDepositApi
import com.muyeon.network.dto.deposit.AskDepositBody
import com.muyeon.network.dto.deposit.PayoutAccountBody
import com.muyeon.network.dto.deposit.SetDepositBody
import com.squareup.moshi.Moshi

/** ★ 2026-12-14 채팅 예약금 저장소 — DTO → 앱 모델만(캐시 없음). 오류 문구·코드는 safeApiCall 공통 규칙. */
class LessonDepositRepositoryImpl(
    private val api: LessonDepositApi,
    private val moshi: Moshi,
) : LessonDepositRepository {
    override suspend fun options(roomId: Int): ApiResult<DepositOptions> =
        safeApiCall(moshi) { api.options(roomId) }.map { it.toDomain() }

    override suspend fun consent(): ApiResult<Unit> = safeUnitCall(moshi) { api.consent() }

    override suspend fun setDeposit(roomId: Int, amount: Int): ApiResult<Unit> =
        safeUnitCall(moshi) { api.set(SetDepositBody(roomId, amount)) }

    override suspend fun cancelRequest(depositId: Int): ApiResult<Unit> = safeUnitCall(moshi) { api.cancelRequest(depositId) }

    override suspend fun ask(roomId: Int): ApiResult<Unit> = safeUnitCall(moshi) { api.ask(AskDepositBody(roomId)) }

    override suspend fun studentCancel(depositId: Int): ApiResult<Unit> = safeUnitCall(moshi) { api.studentCancel(depositId) }

    override suspend fun settlements(cursor: String?): ApiResult<DepositSettlementPage> =
        safeApiCall(moshi) { api.settlements(cursor) }.map { it.toDomain() }

    override suspend fun payoutAccount(): ApiResult<PayoutAccount> =
        safeApiCall(moshi) { api.payoutAccount() }.map { it.toDomain() }

    override suspend fun savePayoutAccount(input: PayoutAccountInput): ApiResult<PayoutAccount> =
        safeApiCall(moshi) {
            api.savePayoutAccount(PayoutAccountBody(input.bankCode, input.bankName, input.accountNumber, input.holderName))
        }.map { it.toDomain() }
}
