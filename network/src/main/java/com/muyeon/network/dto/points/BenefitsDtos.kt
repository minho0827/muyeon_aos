package com.muyeon.network.dto.points

import com.muyeon.domain.model.points.BenefitClaim
import com.muyeon.domain.model.points.BenefitEvent
import com.muyeon.domain.model.points.BenefitIneligibleReason
import com.muyeon.domain.model.points.BenefitState
import com.muyeon.domain.model.points.BenefitsInfo
import com.muyeon.domain.model.points.StyleViewConfirm
import com.muyeon.domain.model.points.StyleViewConfirmStatus
import com.squareup.moshi.JsonClass

/** ★ 2026-12-08 GET /benefits — 꺼져 있으면 enabled 만 올 수 있다(나머지 칸은 전부 `?`). */
@JsonClass(generateAdapter = true)
data class BenefitsDto(
    val enabled: Boolean? = null,
    val earn: Boolean? = null,
    val spend: Boolean? = null,
    val balance: Long? = null,
    val events: List<BenefitEventDto>? = null,
    // ★ 2026-12-16 포인트 2차
    val missions: List<BenefitMissionDto>? = null,
    val attendance: BenefitAttendanceDto? = null,
    val draw: BenefitDrawDto? = null,
    // ★ 2026-12-17 포인트 계속 모으기 A안(스위치 꺼짐이면 칸 없음)
    val beet: BenefitBeetDto? = null,
    val pickup: BenefitPickupDto? = null,
    // ★ 2026-12-18 '포인트 쓰는 곳' 줄 스위치(없으면 숨김)
    val showSpend: Boolean? = null,
) {
    fun toDomain(): BenefitsInfo = BenefitsInfo(
        enabled = enabled == true,
        earn = earn == true,
        spend = spend == true,
        balance = balance ?: 0,
        events = events.orEmpty().mapNotNull { it.toDomain() },
        missions = missions.orEmpty().mapNotNull { it.toDomain() },
        attendance = attendance?.toDomain(),
        draw = draw?.toDomain(),
        beet = beet?.toDomain(),
        pickup = pickup?.toDomain(),
        showSpend = showSpend == true,
    )
}

@JsonClass(generateAdapter = true)
data class BenefitEventDto(
    val code: String? = null,
    val title: String? = null,
    val subtitle: String? = null,
    val amount: Long? = null,
    val state: String? = null,
    val ineligibleReason: String? = null,
    val claimable: Long? = null,
    val claimBy: String? = null,
    val todayTotal: Long? = null,
    val dailyCap: Long? = null,
    val total: Long? = null,
    val userCap: Long? = null,
    val endsAt: String? = null,
) {
    /** 코드가 없는 줄은 버린다. 받지 못하는 상태면 까닭이 없어도 '참여 대상 아님'. */
    fun toDomain(): BenefitEvent? {
        val c = code?.takeIf { it.isNotBlank() } ?: return null
        val st = BenefitState.from(state)
        return BenefitEvent(
            code = c,
            title = title.orEmpty(),
            subtitle = subtitle?.takeIf { it.isNotBlank() },
            amount = (amount ?: 0).coerceAtLeast(0),
            state = st,
            ineligibleReason = if (st == BenefitState.UNAVAILABLE) BenefitIneligibleReason.from(ineligibleReason) ?: BenefitIneligibleReason.EXCLUDED else null,
            claimable = (claimable ?: 0).coerceAtLeast(0),
            claimByIso = claimBy?.takeIf { it.isNotBlank() },
            todayTotal = (todayTotal ?: 0).coerceAtLeast(0),
            dailyCap = (dailyCap ?: 0).coerceAtLeast(0),
            total = (total ?: 0).coerceAtLeast(0),
            userCap = (userCap ?: 0).coerceAtLeast(0),
            endsAtIso = endsAt?.takeIf { it.isNotBlank() },
        )
    }
}

/** POST /benefits/:code/consent. */
@JsonClass(generateAdapter = true)
data class BenefitConsentDto(val agreed: Boolean? = null)

/** 400 본문 — { code: 'POINT_EVENT_INELIGIBLE', reason }. */
@JsonClass(generateAdapter = true)
data class BenefitIneligibleErrorDto(val code: String? = null, val reason: String? = null)

/** POST /benefits/:code/claim. */
@JsonClass(generateAdapter = true)
data class BenefitClaimDto(
    val claimed: Long? = null,
    val count: Int? = null,
    val budgetOut: Boolean? = null,
    val balance: Long? = null,
) {
    fun toDomain(): BenefitClaim = BenefitClaim((claimed ?: 0).coerceAtLeast(0), count ?: 0, budgetOut == true, balance)
}

/** POST /style/posts/:id/view-confirm. */
@JsonClass(generateAdapter = true)
data class StyleViewConfirmDto(val status: String? = null, val amount: Long? = null) {
    fun toDomain(): StyleViewConfirm = StyleViewConfirm(StyleViewConfirmStatus.from(status), amount)
}
