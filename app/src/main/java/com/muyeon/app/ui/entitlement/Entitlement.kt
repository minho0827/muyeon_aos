package com.muyeon.app.ui.entitlement

import org.json.JSONObject

/**
 * ★ 2026-12-16 무료 횟수·유료 판정 — 서버 GET /me/entitlements · 403 `entitlement` 묶음 모양(docs/entitlements-api.md).
 *  규칙은 서버 한 파일(entitlement.rules.ts decide())이 정한다 — 앱은 받은 값을 [EntitlementStore] 한곳에 두고 읽기만.
 */
object EntitlementMetric {
    /** 강사 1:1 레슨 요청. */
    const val LESSON_REQUEST = "LESSON_REQUEST"
    /** 여러 강사에게 보내는 레슨 요청. */
    const val LESSON_REQUEST_BROADCAST = "LESSON_REQUEST_BROADCAST"
    const val POSTING_JOB = "POSTING_JOB"
    const val POSTING_SUB = "POSTING_SUB"
    const val POSTING_CASTING = "POSTING_CASTING"
    /** 판매 중 레슨 수. */
    const val LESSON = "LESSON"
    /** 원장·공연팀이 먼저 채팅한 새 사람/월. */
    const val RECRUIT_CHAT = "RECRUIT_CHAT"
    /** 강사가 먼저 채팅한 새 사람/월. */
    const val TEACHER_CHAT = "TEACHER_CHAT"
}

object EntitlementReason {
    const val OK = "OK"
    /** 이번 기간 한도를 다 씀. */
    const val LIMIT_REACHED = "LIMIT_REACHED"
    /** 멤버십 전용. */
    const val MEMBERSHIP_ONLY = "MEMBERSHIP_ONLY"
    /** 비회원 불가(가입이 먼저). */
    const val SIGNUP_REQUIRED = "SIGNUP_REQUIRED"
}

/** 항목 하나의 판정. limit·remaining = -1 → 무제한. */
data class EntitlementItem(
    val metric: String,
    val allowed: Boolean,
    val reason: String,
    val period: String?,
    val limit: Int,
    val used: Int,
    val remaining: Int,
) {
    val unlimited: Boolean get() = limit < 0

    companion object {
        /** 칸이 빠진 묶음(서버가 아직 안 채운 항목 `{}`)은 null — 모르는 항목은 막지 않는다. */
        fun from(o: JSONObject?, fallbackMetric: String? = null): EntitlementItem? {
            if (o == null || !o.has("allowed")) return null
            val metric = o.optString("metric").ifEmpty { fallbackMetric.orEmpty() }.ifEmpty { return null }
            return EntitlementItem(
                metric = metric,
                allowed = o.optBoolean("allowed", true),
                reason = o.optString("reason").ifEmpty { EntitlementReason.OK },
                period = o.optString("period").ifEmpty { null },
                limit = o.optInt("limit", -1),
                used = o.optInt("used", 0),
                remaining = o.optInt("remaining", -1),
            )
        }
    }
}

/** GET /me/entitlements 한 벌. */
data class EntitlementSnapshot(
    /** FREE = null, BASIC | STANDARD | PRO. */
    val tier: String?,
    /** LIMITED(학원·공연팀) | GENERAL. */
    val audience: String?,
    val items: Map<String, EntitlementItem>,
    /** 앱이 여는 화면 — membership · teachers. */
    val paths: Map<String, String>,
) {
    fun item(metric: String): EntitlementItem? = items[metric]

    /** "이번 달 남은 n회" 줄 값 — 한도가 있는 항목만(무제한·모름이면 null). */
    fun remaining(metric: String): Int? = item(metric)?.takeIf { !it.unlimited && it.remaining >= 0 }?.remaining

    companion object {
        fun parse(text: String): EntitlementSnapshot = from(JSONObject(text.ifBlank { "{}" }))

        fun from(o: JSONObject): EntitlementSnapshot {
            val itemsObj = o.optJSONObject("items")
            val items = itemsObj?.keys()?.asSequence()
                ?.mapNotNull { k -> EntitlementItem.from(itemsObj.optJSONObject(k), k)?.let { k to it } }
                ?.toMap().orEmpty()
            val pathsObj = o.optJSONObject("paths")
            val paths = pathsObj?.keys()?.asSequence()
                ?.mapNotNull { k -> pathsObj.optString(k).ifEmpty { null }?.let { k to it } }
                ?.toMap().orEmpty()
            return EntitlementSnapshot(
                tier = o.optString("tier").takeIf { !o.isNull("tier") && it.isNotEmpty() },
                audience = o.optString("audience").takeIf { !o.isNull("audience") && it.isNotEmpty() },
                items = items,
                paths = paths,
            )
        }
    }
}
