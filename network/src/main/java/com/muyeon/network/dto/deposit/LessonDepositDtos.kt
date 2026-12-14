package com.muyeon.network.dto.deposit

import com.muyeon.domain.model.deposit.DepositOptions
import com.muyeon.domain.model.deposit.DepositRules
import com.muyeon.domain.model.deposit.DepositSettlement
import com.muyeon.domain.model.deposit.DepositSettlementPage
import com.muyeon.domain.model.deposit.DepositSettlementSummary
import com.muyeon.domain.model.deposit.PayoutAccount
import com.muyeon.domain.model.deposit.SettlementStatus
import com.squareup.moshi.JsonClass

/** ★ 2026-12-14 GET /lesson-deposits/options. */
@JsonClass(generateAdapter = true)
data class DepositOptionsDto(
    val choices: List<Int>? = null,
    val feeRate: Double? = null,
    val consentRequired: Boolean? = null,
    val consentDocKey: String? = null,
) {
    fun toDomain() = DepositOptions(
        choices = choices.orEmpty().filter { it > 0 },
        feeRate = (feeRate ?: 0.15).coerceIn(0.0, 1.0),
        consentRequired = consentRequired != false,
        consentDocKey = consentDocKey?.takeIf { it.isNotBlank() } ?: DepositRules.CONSENT_DOC,
    )
}

@JsonClass(generateAdapter = true)
data class SetDepositBody(val roomId: Int, val amount: Int)

@JsonClass(generateAdapter = true)
data class AskDepositBody(val roomId: Int)

/** GET /me/deposit-settlements. */
@JsonClass(generateAdapter = true)
data class DepositSettlementPageDto(
    val items: List<DepositSettlementDto>? = null,
    val nextCursor: String? = null,
    val summary: DepositSettlementSummaryDto? = null,
) {
    fun toDomain() = DepositSettlementPage(
        items = items.orEmpty().mapNotNull { it.toDomain() },
        nextCursor = nextCursor?.takeIf { it.isNotBlank() },
        summary = (summary ?: DepositSettlementSummaryDto()).toDomain(),
    )
}

@JsonClass(generateAdapter = true)
data class DepositSettlementDto(
    val id: Long? = null,
    val studentName: String? = null,
    val lessonStartAt: String? = null,
    val createdAt: String? = null,
    val grossAmount: Int? = null,
    val platformFee: Int? = null,
    val netAmount: Int? = null,
    val status: String? = null,
    val clawbackAmount: Int? = null,
) {
    fun toDomain(): DepositSettlement? {
        val i = id ?: return null
        return DepositSettlement(
            id = i,
            studentName = studentName.orEmpty(),
            lessonStartAt = lessonStartAt,
            createdAt = createdAt,
            grossAmount = grossAmount ?: 0,
            platformFee = platformFee ?: 0,
            netAmount = netAmount ?: 0,
            status = SettlementStatus.of(status),
            clawbackAmount = clawbackAmount ?: 0,
        )
    }
}

@JsonClass(generateAdapter = true)
data class DepositSettlementSummaryDto(
    val pendingTotal: Int? = null,
    val readyTotal: Int? = null,
    val paidTotal: Int? = null,
    val clawbackTotal: Int? = null,
    val thisRound: DepositRoundDto? = null,
) {
    fun toDomain() = DepositSettlementSummary(
        pendingTotal = pendingTotal ?: 0,
        readyTotal = readyTotal ?: 0,
        paidTotal = paidTotal ?: 0,
        clawbackTotal = clawbackTotal ?: 0,
        roundCutoff = thisRound?.cutoffDate,
        roundAmount = thisRound?.amount ?: 0,
    )
}

@JsonClass(generateAdapter = true)
data class DepositRoundDto(val cutoffDate: String? = null, val amount: Int? = null)

/** GET·PUT /me/payout-account. */
@JsonClass(generateAdapter = true)
data class PayoutAccountDto(
    val registered: Boolean? = null,
    val bankCode: String? = null,
    val bankName: String? = null,
    val accountNumberMasked: String? = null,
    val holderName: String? = null,
    val identityVerified: Boolean? = null,
    val verifiedNameMasked: String? = null,
) {
    fun toDomain() = PayoutAccount(
        registered == true, bankCode, bankName, accountNumberMasked, holderName,
        identityVerified = identityVerified == true, verifiedNameMasked = verifiedNameMasked?.takeIf { it.isNotBlank() },
    )
}

@JsonClass(generateAdapter = true)
data class PayoutAccountBody(
    val bankCode: String,
    val bankName: String,
    val accountNumber: String,
    val holderName: String,
)
