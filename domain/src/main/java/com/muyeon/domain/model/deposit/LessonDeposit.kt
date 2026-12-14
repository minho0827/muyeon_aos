package com.muyeon.domain.model.deposit

/**
 * ★ 2026-12-14 채팅 예약금 — 서버 계약 muyeon-backend docs/lesson-deposit-chat-plan.md,
 *   판정 코드 src/modules/lesson-deposits/lesson-deposit.rules.ts(문서와 다르면 코드가 맞다).
 *   서버 스위치(LESSON_DEPOSIT_CHAT_ENABLED)가 꺼져 있으면 방 상세 deposit 이 null — 화면은 예전과 같다.
 */

/** 방 상세 deposit.state. 모르는 값은 [UNAVAILABLE](새 UI 숨김). */
enum class RoomDepositState {
    NONE, REQUESTED, PAID, REFUNDED, UNAVAILABLE;

    companion object {
        fun of(raw: String?): RoomDepositState = entries.firstOrNull { it.name == raw } ?: UNAVAILABLE
    }
}

/** 이 방에서 나의 자리(서버 deposit.myRole). */
enum class DepositRole {
    TEACHER, STUDENT;

    companion object {
        fun of(raw: String?): DepositRole? = entries.firstOrNull { it.name == raw }
    }
}

/** 학생 결제 뒤 취소 때 예상 환불. */
data class DepositRefundPreview(val refundAmount: Int, val reason: String)

/** GET /chat/rooms/:id 의 deposit. */
data class RoomDeposit(
    val state: RoomDepositState,
    val depositId: Int?,
    val amount: Int?,
    val lessonFee: Int?,
    val remainingAmount: Int?,
    val myRole: DepositRole,
    val canSet: Boolean,
    val canPay: Boolean,
    val canRequest: Boolean,
    val canCancel: Boolean,
    val refundPreview: DepositRefundPreview?,
    val paidAt: String?,
    val scheduleId: Int?,
    val highlight: Boolean,
    val hint: String?,
    val choices: List<Int>,
) {
    val isTeacher: Boolean get() = myRole == DepositRole.TEACHER
}

/** 채팅 카드(DEPOSIT_REQUEST) 상태. 모르는 값은 [UNKNOWN](버튼 없음). */
enum class DepositCardStatus {
    REQUESTED, PAID, REFUNDED, PARTIAL_REFUNDED, CANCELED, EXPIRED, UNKNOWN;

    companion object {
        fun of(raw: String?): DepositCardStatus = entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}

/** DEPOSIT_REQUEST 메시지 content JSON { depositId, amount, lessonFee, remainingAmount, status }. */
data class DepositCard(
    val depositId: Int,
    val amount: Int,
    val lessonFee: Int?,
    val remainingAmount: Int?,
    val status: DepositCardStatus,
)

/** GET /lesson-deposits/options. */
data class DepositOptions(
    val choices: List<Int>,
    val feeRate: Double,
    val consentRequired: Boolean,
    val consentDocKey: String,
)

/** 정산 행 상태(서버 lesson_deposit_settlements.status). */
enum class SettlementStatus {
    HOLD, READY, PAID, CANCELED, UNKNOWN;

    companion object {
        fun of(raw: String?): SettlementStatus = entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}

/** 정산 한 줄 — 시각은 서버 ISO(UTC) 문자열 그대로. */
data class DepositSettlement(
    val id: Long,
    val studentName: String,
    val lessonStartAt: String?,
    val createdAt: String?,
    val grossAmount: Int,
    val platformFee: Int,
    val netAmount: Int,
    val status: SettlementStatus,
    val clawbackAmount: Int,
)

/** 맨 위 합계 — [roundCutoff] 'YYYY-MM-DD'(KST) 이번 지급 회차 마감일. */
data class DepositSettlementSummary(
    val pendingTotal: Int,
    val readyTotal: Int,
    val paidTotal: Int,
    val clawbackTotal: Int,
    val roundCutoff: String?,
    val roundAmount: Int,
)

data class DepositSettlementPage(
    val items: List<DepositSettlement>,
    val nextCursor: String?,
    val summary: DepositSettlementSummary,
)

/** GET /me/payout-account — 계좌번호는 끝 4자리만 보이게 가려서 온다. */
data class PayoutAccount(
    val registered: Boolean,
    val bankCode: String?,
    val bankName: String?,
    val accountNumberMasked: String?,
    val holderName: String?,
    /** ★ 12-14 본인인증 기록이 있는가 — 없으면 계좌 등록 불가(409 IDENTITY_REQUIRED). */
    val identityVerified: Boolean = false,
    /** 인증 이름을 가린 것(예: 김*수). 예금주는 이 이름과 같아야 한다(422 HOLDER_NAME_MISMATCH). */
    val verifiedNameMasked: String? = null,
)

/** PUT /me/payout-account 본문. */
data class PayoutAccountInput(
    val bankCode: String,
    val bankName: String,
    val accountNumber: String,
    val holderName: String,
)

/** 은행 한 줄 — 서버 검사(2~4자리 숫자 코드 + 이름)에 맞춘 금융결제원 표준 코드. */
data class PayoutBank(val code: String, val name: String)

/** 순수 계산·검사(서버 lesson-deposit.rules.ts 와 같은 식). 화면·VM·시험이 같이 쓴다. */
object DepositRules {
    /** 서버 DEPOSIT_REQUEST_TYPE. */
    const val CARD_TYPE = "DEPOSIT_REQUEST"

    /** 서버 오류 코드. */
    const val ERR_CONSENT_REQUIRED = "DEPOSIT_CONSENT_REQUIRED"
    const val ERR_IDENTITY_REQUIRED = "IDENTITY_REQUIRED"
    const val ERR_HOLDER_NAME_MISMATCH = "HOLDER_NAME_MISMATCH"
    const val ERR_PAYOUT_KEY_MISSING = "PAYOUT_KEY_MISSING"

    /** 강사 정산 약관 문서(서버 DEPOSIT_CONSENT_DOC). */
    const val CONSENT_DOC = "depositSettlement"

    /** 수수료 — 원 단위 버림(서버 splitFee 와 같게 1만분율 정수로 계산). */
    fun platformFee(amount: Int, feeRate: Double): Int {
        val g = amount.coerceAtLeast(0).toLong()
        val bp = Math.round(feeRate.coerceIn(0.0, 1.0) * 10000)
        return ((g * bp) / 10000).toInt()
    }

    /** 정산 예정 = amount − floor(amount × feeRate). */
    fun netAmount(amount: Int, feeRate: Double): Int = amount.coerceAtLeast(0) - platformFee(amount, feeRate)

    /** 레슨 날 받을 금액(1회 레슨비가 있을 때). */
    fun remaining(lessonFee: Int?, amount: Int): Int? = lessonFee?.let { (it - amount).coerceAtLeast(0) }

    /** 계좌번호 입력값 → 숫자만(하이픈·띄어쓰기 허용, 서버와 같다). */
    fun accountDigits(raw: String): String = raw.filter { it.isDigit() }

    /** 저장 버튼을 켤지 — 서버 validatePayoutAccount 와 같은 조건(문구는 서버가 준다). */
    fun payoutInputValid(bank: PayoutBank?, accountNumber: String, holderName: String): Boolean {
        if (bank == null || !Regex("^\\d{2,4}$").matches(bank.code)) return false
        val digits = accountDigits(accountNumber)
        if (accountNumber.any { !it.isDigit() && it != '-' && it != ' ' }) return false
        if (digits.length !in 8..20) return false
        val holder = holderName.trim()
        return holder.isNotEmpty() && holder.length <= 40
    }

    /** 고를 수 있는 은행(코드 순서는 자주 쓰는 순). */
    val BANKS: List<PayoutBank> = listOf(
        PayoutBank("004", "KB국민은행"),
        PayoutBank("088", "신한은행"),
        PayoutBank("020", "우리은행"),
        PayoutBank("081", "하나은행"),
        PayoutBank("011", "NH농협은행"),
        PayoutBank("003", "IBK기업은행"),
        PayoutBank("090", "카카오뱅크"),
        PayoutBank("092", "토스뱅크"),
        PayoutBank("089", "케이뱅크"),
        PayoutBank("023", "SC제일은행"),
        PayoutBank("027", "한국씨티은행"),
        PayoutBank("031", "iM뱅크"),
        PayoutBank("032", "부산은행"),
        PayoutBank("039", "경남은행"),
        PayoutBank("034", "광주은행"),
        PayoutBank("037", "전북은행"),
        PayoutBank("035", "제주은행"),
        PayoutBank("002", "KDB산업은행"),
        PayoutBank("007", "수협은행"),
        PayoutBank("045", "새마을금고"),
        PayoutBank("048", "신협"),
        PayoutBank("071", "우체국"),
    )

    fun bankOf(code: String?): PayoutBank? = BANKS.firstOrNull { it.code == code }
}
