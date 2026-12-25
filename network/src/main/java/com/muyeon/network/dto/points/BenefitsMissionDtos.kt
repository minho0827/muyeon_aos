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
import com.muyeon.domain.model.points.BeetEmotion
import com.muyeon.domain.model.points.BeetEmotions
import com.muyeon.domain.model.points.BeetGrowth
import com.muyeon.domain.model.points.BeetHarvestBlock
import com.muyeon.domain.model.points.BeetSnack
import com.muyeon.domain.model.points.BeetSnacks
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
    /** ★ 12-18 SNS 인증 반려 — true · "true" · 1 모두 받는다(옛 서버는 없음). */
    val rejected: Any? = null,
    val rejectedNote: Any? = null,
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
            rejected = lenientBool(rejected),
            rejectedNote = (rejectedNote as? String)?.trim()?.takeIf { it.isNotBlank() },
        )
    }

    private fun lenientBool(v: Any?): Boolean = when (v) {
        is Boolean -> v
        is Number -> v.toInt() != 0
        is String -> v.equals("true", ignoreCase = true) || v == "1" || v.equals("y", ignoreCase = true)
        else -> false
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
    fun from(raw: Map<String, Any?>?): PointShortage? {
        // ★ 12-18 파워 공고 기획은 POINTS_SHORT(필요 · 보유가 data 안에 올 수 있음)라 같이 받는다.
        if (raw == null || (raw["code"] != PointShortage.CODE && raw["code"] != "POINTS_SHORT")) return null
        @Suppress("UNCHECKED_CAST")
        val body = if (raw["required"] == null) (raw["data"] as? Map<String, Any?>)?.let { raw + it } ?: raw else raw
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

/** ★ 2026-12-17 비트 키우기 — enabled:false 면 null. */
@JsonClass(generateAdapter = true)
data class BenefitBeetDto(
    val enabled: Boolean? = null,
    val cells: Int? = null,
    val goal: Int? = null,
    val stage: Int? = null,
    val harvestCount: Int? = null,
    val wateredToday: Boolean? = null,
    val nutrientToday: Boolean? = null,
    val nutrientAvailable: Boolean? = null,
    val canHarvest: Boolean? = null,
    val harvestAmount: Long? = null,
    val weekHarvests: Int? = null,
    val weekMax: Int? = null,
    val week: List<BeetDayDto>? = null,
    val note: String? = null,
    val growth: BeetGrowthDto? = null,
) {
    fun toDomain(): com.muyeon.domain.model.points.BenefitBeet? {
        if (enabled == false) return null
        val g = (goal ?: 7).coerceAtLeast(1)
        return com.muyeon.domain.model.points.BenefitBeet(
            cells = (cells ?: 0).coerceIn(0, g), goal = g, stage = (stage ?: 0).coerceAtLeast(0), harvestCount = (harvestCount ?: 0).coerceAtLeast(0),
            wateredToday = wateredToday == true, nutrientToday = nutrientToday == true, nutrientAvailable = nutrientAvailable == true,
            canHarvest = canHarvest == true, harvestAmount = (harvestAmount ?: 0).coerceAtLeast(0),
            weekHarvests = (weekHarvests ?: 0).coerceAtLeast(0), weekMax = (weekMax ?: 0).coerceAtLeast(0),
            week = week.orEmpty().mapNotNull { it.toDomain() }, note = note?.takeIf { it.isNotBlank() },
            growth = growth?.toDomain(),
        )
    }
}

@JsonClass(generateAdapter = true)
data class BeetDayDto(val day: String? = null, val watered: Boolean? = null, val nutrient: Boolean? = null, val harvested: Boolean? = null) {
    fun toDomain() = day?.takeIf { it.isNotBlank() }?.let { com.muyeon.domain.model.points.BeetDay(it, watered == true, nutrient == true, harvested == true) }
}

/** ★ 2026-12-25 자라는 비트. 모습이 없거나 단계가 이상하면 null(예전 카드). */
@JsonClass(generateAdapter = true)
data class BeetGrowthDto(
    val form: BeetFormDto? = null,
    val petName: String? = null,
    val waters: Int? = null,
    val waterNeed: Int? = null,
    val canEvolve: Boolean? = null,
    val choices: List<BeetChoiceDto>? = null,
    val emotions: BeetEmotionsDto? = null,
    val owner: String? = null,
    val dex: BeetDexCountDto? = null,
    val snacks: BeetSnacksDto? = null,
    val harvestBlock: String? = null,
) {
    fun toDomain(): BeetGrowth? {
        val f = form?.toDomain() ?: return null
        val need = (waterNeed ?: 0).coerceAtLeast(0)
        return BeetGrowth(
            form = f, petName = petName?.takeIf { it.isNotBlank() }, waters = (waters ?: 0).coerceIn(0, need), waterNeed = need,
            canEvolve = canEvolve == true, choices = choices.orEmpty().mapNotNull { it.toDomain() }, emotions = emotions?.toDomain(),
            owner = owner?.takeIf { it.isNotBlank() }, dexHave = dex?.have ?: 0, dexTotal = dex?.total ?: 0, snacks = snacks?.toDomain(),
            harvestBlock = when (harvestBlock) { null -> null; "month_cap" -> BeetHarvestBlock.MONTH; else -> BeetHarvestBlock.WEEK },
        )
    }
}

@JsonClass(generateAdapter = true)
data class BeetEmotionsDto(val have: Int? = null, val total: Int? = null, val learned: List<BeetEmotionDto>? = null, val canLearn: Boolean? = null) {
    fun toDomain() = BeetEmotions(have ?: 0, total ?: 0, learned.orEmpty().mapNotNull { it.toDomain() }, canLearn == true)
}

@JsonClass(generateAdapter = true)
data class BeetEmotionDto(val code: String? = null, val name: String? = null, val hint: String? = null) {
    fun toDomain() = code?.takeIf { it.isNotBlank() }?.let { BeetEmotion(it, name.orEmpty(), hint.orEmpty()) }
}

@JsonClass(generateAdapter = true)
data class BeetSnacksDto(val total: Int? = null, val items: List<BeetSnackDto>? = null) {
    fun toDomain() = items.orEmpty().mapNotNull { it.toDomain() }.let { BeetSnacks(total ?: it.sumOf { s -> s.count }, it) }
}

@JsonClass(generateAdapter = true)
data class BeetSnackDto(val code: String? = null, val name: String? = null, val count: Int? = null, val power: Int? = null) {
    fun toDomain() = code?.takeIf { it.isNotBlank() && (count ?: 0) > 0 }?.let { BeetSnack(it, name.orEmpty(), count ?: 0, (power ?: 1).coerceAtLeast(1)) }
}

@JsonClass(generateAdapter = true)
data class BeetDexCountDto(val have: Int? = null, val total: Int? = null)

@JsonClass(generateAdapter = true)
data class BeetFormDto(val code: String? = null, val stage: Int? = null, val path: String? = null, val name: String? = null) {
    fun toDomain(): com.muyeon.domain.model.points.BeetForm? {
        val c = code?.takeIf { it.isNotBlank() } ?: return null
        val s = stage?.takeIf { it in 1..5 } ?: return null
        return com.muyeon.domain.model.points.BeetForm(c, s, path?.takeIf { it.isNotBlank() }, name.orEmpty())
    }
}

@JsonClass(generateAdapter = true)
data class BeetChoiceDto(val to: String? = null, val name: String? = null, val description: String? = null, val form: BeetFormDto? = null) {
    fun toDomain(): com.muyeon.domain.model.points.BeetChoice? {
        val target = to?.takeIf { it.isNotBlank() } ?: return null
        val look = form?.toDomain() ?: return null
        return com.muyeon.domain.model.points.BeetChoice(target, name.orEmpty(), description?.takeIf { it.isNotBlank() }, look)
    }
}

/** ★ 2026-12-17 떨어진 포인트 줍기. */
@JsonClass(generateAdapter = true)
data class BenefitPickupDto(
    val pickedToday: Boolean? = null,
    val todayAmount: Long? = null,
    val bonus: Long? = null,
    val bonusReady: Boolean? = null,
    val tomorrowAmount: Long? = null,
    val maxAmount: Long? = null,
    val streak: Int? = null,
    val reminder: Boolean? = null,
    val reminderConsent: Boolean? = null,
    val settingsPath: String? = null,
) {
    fun toDomain() = com.muyeon.domain.model.points.BenefitPickup(
        pickedToday = pickedToday == true, todayAmount = (todayAmount ?: 0).coerceAtLeast(0), bonus = (bonus ?: 0).coerceAtLeast(0),
        bonusReady = bonusReady == true, tomorrowAmount = (tomorrowAmount ?: 0).coerceAtLeast(0), maxAmount = (maxAmount ?: 0).coerceAtLeast(0),
        streak = (streak ?: 0).coerceAtLeast(0), reminder = reminder == true,
        reminderConsent = reminderConsent != false, settingsPath = settingsPath?.trim()?.ifBlank { null } ?: "/notificationSettings",
    )
}
