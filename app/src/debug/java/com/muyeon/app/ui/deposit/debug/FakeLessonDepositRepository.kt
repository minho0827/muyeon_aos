package com.muyeon.app.ui.deposit.debug

import android.util.Log
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.deposit.DepositOptions
import com.muyeon.domain.model.deposit.DepositSettlement
import com.muyeon.domain.model.deposit.DepositSettlementPage
import com.muyeon.domain.model.deposit.DepositSettlementSummary
import com.muyeon.domain.model.deposit.PayoutAccount
import com.muyeon.domain.model.deposit.PayoutAccountInput
import com.muyeon.domain.model.deposit.SettlementStatus
import com.muyeon.domain.repository.LessonDepositRepository
import kotlinx.coroutines.delay

/** ★ 2026-12-14 디버그 빌드 전용 — 서버 없이 예약금 화면을 그리는 가짜 저장소. 요청은 logcat -s DepositStub. */
class FakeLessonDepositRepository(
    private val settle: String = "content",
    private val payout: String = "empty",
    private val sheet: String = "content",
) : LessonDepositRepository {
    private var account = when (payout) {
        "registered" -> PayoutAccount(true, "004", "KB국민은행", "******7890", "김무용", true, "김*용")
        // 본인인증 전 — 안내 띠 + [본인인증 하기], 저장 꺼짐.
        "noid" -> PayoutAccount(false, null, null, null, null, false, null)
        else -> PayoutAccount(false, null, null, null, null, true, "김*용")
    }

    private fun err(msg: String = "연결이 원활하지 않아요.", status: Int? = null, code: String? = null) =
        ApiResult.Error(RuntimeException(msg), msg, status, code)

    override suspend fun options(roomId: Int): ApiResult<DepositOptions> {
        Log.d(TAG, "options $roomId"); delay(400)
        return when (sheet) {
            "empty" -> ApiResult.Success(DepositOptions(emptyList(), 0.15, false, "depositSettlement"))
            "error" -> err()
            else -> ApiResult.Success(DepositOptions(listOf(10000, 20000, 30000), 0.15, true, "depositSettlement"))
        }
    }
    override suspend fun consent(): ApiResult<Unit> { Log.d(TAG, "consent"); return ApiResult.Success(Unit) }
    override suspend fun setDeposit(roomId: Int, amount: Int): ApiResult<Unit> { Log.d(TAG, "set $amount"); delay(800); return ApiResult.Success(Unit) }
    override suspend fun cancelRequest(depositId: Int): ApiResult<Unit> { Log.d(TAG, "cancel $depositId"); delay(500); return ApiResult.Success(Unit) }
    override suspend fun ask(roomId: Int): ApiResult<Unit> { Log.d(TAG, "ask"); delay(800); return ApiResult.Success(Unit) }
    override suspend fun studentCancel(depositId: Int): ApiResult<Unit> { Log.d(TAG, "studentCancel $depositId"); delay(500); return ApiResult.Success(Unit) }

    override suspend fun settlements(cursor: String?): ApiResult<DepositSettlementPage> {
        Log.d(TAG, "settlements cursor=$cursor"); delay(600)
        val sum = DepositSettlementSummary(pendingTotal = 51000, readyTotal = 17000, paidTotal = 340000, clawbackTotal = if (settle == "clawback") 8500 else 0, roundCutoff = "2026-12-15", roundAmount = 17000)
        return when (settle) {
            "empty" -> ApiResult.Success(DepositSettlementPage(emptyList(), null, sum.copy(pendingTotal = 0, readyTotal = 0, paidTotal = 0, roundAmount = 0)))
            "error" -> err()
            else -> {
                val page = cursor?.toIntOrNull() ?: 0
                val items = (0 until 20).map { i ->
                    val id = 1000L - page * 20 - i
                    val gross = listOf(10000, 20000, 30000)[(id % 3).toInt()]
                    DepositSettlement(
                        id = id, studentName = if (id % 7 == 0L) "" else "학생${id}", lessonStartAt = "2026-12-${(id % 28 + 1).toString().padStart(2, '0')}T10:00:00Z",
                        createdAt = "2026-12-14T00:00:00Z", grossAmount = gross, platformFee = gross * 15 / 100, netAmount = gross - gross * 15 / 100,
                        status = SettlementStatus.entries[(id % 4).toInt()], clawbackAmount = 0,
                    )
                }
                ApiResult.Success(DepositSettlementPage(items, if (page < 2) "${page + 1}" else null, sum))
            }
        }
    }

    override suspend fun payoutAccount(): ApiResult<PayoutAccount> {
        Log.d(TAG, "payoutAccount"); delay(400)
        return if (payout == "error") err() else ApiResult.Success(account)
    }

    override suspend fun savePayoutAccount(input: PayoutAccountInput): ApiResult<PayoutAccount> {
        Log.d(TAG, "save ${input.bankCode} ${input.accountNumber.length}자리"); delay(1200)
        if (payout == "keymissing") return err("서버 문구", 503, "PAYOUT_KEY_MISSING")
        if (!account.identityVerified) return err("정산 계좌를 등록하려면 본인인증을 먼저 해 주세요.", 409, "IDENTITY_REQUIRED")
        // 가짜 인증 이름은 김무용 — 다르면 422(서버 글 그대로 보이는지 보기).
        if (input.holderName != "김무용") return err("예금주 이름이 본인인증 이름(김*용)과 달라요.", 422, "HOLDER_NAME_MISMATCH")
        account = PayoutAccount(true, input.bankCode, input.bankName, "******" + input.accountNumber.takeLast(4), input.holderName, true, "김*용")
        return ApiResult.Success(account)
    }

    companion object { const val TAG = "DepositStub" }
}
