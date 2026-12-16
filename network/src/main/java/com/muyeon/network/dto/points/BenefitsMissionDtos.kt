package com.muyeon.network.dto.points

import com.muyeon.domain.model.points.AttendanceResult
import com.muyeon.domain.model.points.BenefitAttendance
import com.muyeon.domain.model.points.BenefitDraw
import com.muyeon.domain.model.points.BenefitMission
import com.muyeon.domain.model.points.DrawResult
import com.muyeon.domain.model.points.MissionClaim
import com.muyeon.domain.model.points.MissionGo
import com.muyeon.domain.model.points.MissionGroup
import com.muyeon.domain.model.points.MissionProgress
import com.muyeon.domain.model.points.MissionState
import com.muyeon.domain.model.points.PointCosts
import com.muyeon.domain.model.points.PointShortage
import com.muyeon.domain.model.points.QuickMission
import com.muyeon.domain.model.points.SnsProofResult
import com.squareup.moshi.JsonClass

/** ★ 2026-12-16 포인트 2차 — GET /benefits 에 더해진 missions 한 줄. 모든 칸 `?`(서버가 늦게 붙여도 깨지지 않게). */
@JsonClass(generateAdapter = true)
data class BenefitMissionDto(
    val code: String? = null,
    val group: String? = null,
    val title: String? = null,
    val subtitle: String? = null,
    val amount: Long? = null,
    val amountText: String? = null,
    val state: String? = null,
    val progress: MissionProgressDto? = null,
    val claimable: Long? = null,
    val waitingUntil: String? = null,
    val go: MissionGoDto? = null,
    val note: String? = null,
) {
    /** 코드가 없는 줄은 버린다. */
    fun toDomain(): BenefitMission? {
        val c = code?.takeIf { it.isNotBlank() } ?: return null
        return BenefitMission(
            code = c,
            group = MissionGroup.from(group),
            title = title.orEmpty(),
            subtitle = subtitle?.takeIf { it.isNotBlank() },
            amount = (amount ?: 0).coerceAtLeast(0),
            amountText = amountText?.takeIf { it.isNotBlank() },
            state = MissionState.from(state),
            progress = progress?.let { p -> MissionProgress((p.cur ?: 0).coerceAtLeast(0), (p.max ?: 0).coerceAtLeast(0)) }?.takeIf { it.max > 0 },
            claimable = (claimable ?: 0).coerceAtLeast(0),
            waitingUntilIso = waitingUntil?.takeIf { it.isNotBlank() },
            go = go?.toDomain(),
            note = note?.takeIf { it.isNotBlank() },
        )
    }
}

@JsonClass(generateAdapter = true)
data class MissionProgressDto(val cur: Int? = null, val max: Int? = null)

@JsonClass(generateAdapter = true)
data class MissionGoDto(val native: String? = null, val params: Map<String, Any?>? = null, val webPath: String? = null) {
    fun toDomain(): MissionGo? {
        val n = native?.takeIf { it.isNotBlank() }
        val w = webPath?.takeIf { it.isNotBlank() }
        if (n == null && w == null) return null
        val p = params.orEmpty().mapNotNull { (k, v) -> v?.let { k to (if (it is Double && it % 1.0 == 0.0) it.toLong().toString() else it.toString()) } }.toMap()
        return MissionGo(n, p, w)
    }
}

@JsonClass(generateAdapter = true)
data class BenefitAttendanceDto(val checkedToday: Boolean? = null, val streak: Int? = null, val todayAmount: Long? = null) {
    fun toDomain() = BenefitAttendance(checkedToday == true, (streak ?: 0).coerceAtLeast(0), (todayAmount ?: 0).coerceAtLeast(0))
}

@JsonClass(generateAdapter = true)
data class BenefitDrawDto(val drawnToday: Boolean? = null, val amount: Long? = null, val multiplier: Int? = null) {
    fun toDomain() = BenefitDraw(drawnToday == true, amount?.coerceAtLeast(0), (multiplier ?: 1).coerceAtLeast(1))
}

@JsonClass(generateAdapter = true)
data class AttendanceResultDto(val amount: Long? = null, val streak: Int? = null, val balance: Long? = null) {
    fun toDomain() = AttendanceResult((amount ?: 0).coerceAtLeast(0), (streak ?: 0).coerceAtLeast(0), balance)
}

@JsonClass(generateAdapter = true)
data class DrawResultDto(val amount: Long? = null, val balance: Long? = null) {
    fun toDomain() = DrawResult((amount ?: 0).coerceAtLeast(0), balance)
}

@JsonClass(generateAdapter = true)
data class MissionClaimDto(val claimed: Long? = null, val balance: Long? = null) {
    fun toDomain() = MissionClaim((claimed ?: 0).coerceAtLeast(0), balance)
}

@JsonClass(generateAdapter = true)
data class SnsProofBody(val imageUrl: String)

@JsonClass(generateAdapter = true)
data class SnsProofDto(val state: String? = null, val waitingUntil: String? = null) {
    fun toDomain() = SnsProofResult(waitingUntil?.takeIf { it.isNotBlank() })
}

/** 서버는 items:[{ feature, label, cost }] (계획서 2절의 costs:{} 모양도 받는다). */
@JsonClass(generateAdapter = true)
data class PointCostsDto(
    val enabled: Boolean? = null,
    val costs: Map<String, Long>? = null,
    val items: List<PointCostItemDto>? = null,
) {
    fun toDomain() = PointCosts(
        enabled == true,
        costs.orEmpty().filterValues { it >= 0 } + items.orEmpty().mapNotNull { i -> i.feature?.takeIf { it.isNotBlank() }?.let { it to (i.cost ?: 0).coerceAtLeast(0) } },
    )
}

@JsonClass(generateAdapter = true)
data class PointCostItemDto(val feature: String? = null, val label: String? = null, val cost: Long? = null)

/** 402 POINT_INSUFFICIENT 본문을 읽는다 — Map(Moshi) · JSON 어디서 왔든 같은 규칙. 값이 이상하면 null. */
object PointShortageParser {
    fun from(body: Map<String, Any?>?): PointShortage? {
        if (body == null || body["code"] != PointShortage.CODE) return null
        val required = num(body["required"]) ?: return null
        val balance = num(body["balance"]) ?: 0
        val shortfall = num(body["shortfall"]) ?: (required - balance).coerceAtLeast(0)
        val quick = (body["quick"] as? List<*>).orEmpty().mapNotNull { q ->
            val m = q as? Map<*, *> ?: return@mapNotNull null
            val c = (m["code"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            QuickMission(c, (m["title"] as? String).orEmpty(), num(m["amount"])?.coerceAtLeast(0) ?: 0)
        }
        return PointShortage((body["feature"] as? String)?.takeIf { it.isNotBlank() }, required.coerceAtLeast(0), balance.coerceAtLeast(0), shortfall.coerceAtLeast(0), quick,
            (body["label"] as? String)?.takeIf { it.isNotBlank() })
    }

    private fun num(v: Any?): Long? = when (v) {
        is Number -> v.toLong()
        is String -> v.toLongOrNull()
        else -> null
    }
}
