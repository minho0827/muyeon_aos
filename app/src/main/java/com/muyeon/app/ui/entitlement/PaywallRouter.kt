package com.muyeon.app.ui.entitlement

import org.json.JSONObject

/** 안내 시트 모양 — 제목·기본 문구는 화면이 이 값으로 고른다(strings.xml). */
enum class PaywallKind {
    /** 학원 여러 강사 요청 = 멤버십 전용 → 강사 1:1 로. */
    DIRECT_ONLY,
    /** 레슨 요청 한도(1:1·일반 합산). */
    LESSON_LIMIT,
    /** 먼저 채팅 인원 다 씀(RECRUIT_CHAT · TEACHER_CHAT). */
    CHAT_LIMIT,
    /** 판매 중 레슨 개수 한도(LESSON). */
    LESSON_COUNT,
    /** 그 밖의 한도 다 씀. */
    LIMIT,
    /** 그 밖의 멤버십 전용. */
    MEMBERSHIP_ONLY,
    /** 비회원 불가. */
    SIGNUP,
}

enum class PaywallAction { TEACHERS, MEMBERSHIP, POST_JOB, POST_SUB, LESSON_MANAGE, SIGNUP }

/**
 * 한 가지 안내 시트 — 버튼 순서 = [actions] 순서(첫 버튼이 주요), [닫기]는 화면이 맨 아래에 붙인다.
 * @param message 서버 문구 그대로(없으면 null → 화면이 [kind] 기본 문구).
 * @param jobPath·subPath 채용·대타 공고 작성 경로(요청 내용 미리 채움 ?prefill= 포함 가능).
 */
data class PaywallSheet(
    val kind: PaywallKind,
    val metric: String,
    val reason: String,
    val message: String?,
    val actions: List<PaywallAction>,
    val jobPath: String = JOB_CREATE,
    val subPath: String = SUB_CREATE,
) {
    companion object {
        const val JOB_CREATE = "/jobs/create"
        const val SUB_CREATE = "/subs/create"
    }
}

/**
 * ★ 2026-12-16 막힘 → 안내 시트, 앱에서 이 판단은 여기 한곳뿐(docs/entitlements-api.md 표).
 *   | reason | 버튼 |
 *   | MEMBERSHIP_ONLY × LESSON_REQUEST_BROADCAST | [강사 골라 1:1 요청] [멤버십 보기] |
 *   | MEMBERSHIP_ONLY · LIMIT_REACHED × LESSON(레슨 개수) | [멤버십 보기] [레슨 관리] |
 *   | MEMBERSHIP_ONLY · LIMIT_REACHED × RECRUIT_CHAT · TEACHER_CHAT | [멤버십 보기] |
 *   | MEMBERSHIP_ONLY · LIMIT_REACHED (그 밖) | [멤버십 보기] (+ data.paths 있으면 [채용 공고] [대타공고]) |
 *   | SIGNUP_REQUIRED | [회원가입] |
 *  403 에 `entitlement` 가 없으면(예전 서버) 예전 code 로 같은 표에 맞춘다.
 */
object PaywallRouter {
    const val QUOTE_DIRECT_ONLY = "QUOTE_DIRECT_ONLY"
    const val LESSON_REQUEST_LIMIT = "LESSON_REQUEST_LIMIT"
    const val POSTING_MEMBERSHIP_REQUIRED = "POSTING_MEMBERSHIP_REQUIRED"
    const val RECRUIT_CHAT_LIMIT = "RECRUIT_CHAT_LIMIT"
    const val LESSON_MEMBERSHIP_REQUIRED = "LESSON_MEMBERSHIP_REQUIRED"

    /** 403 본문(code·message·data·entitlement) → 시트. 판정 묶음이 아니면 null(화면이 원래 오류 처리). */
    fun fromError(code: String?, message: String?, data: JSONObject?, entitlement: JSONObject?): PaywallSheet? {
        val msg = message?.takeIf { it.isNotBlank() }
        EntitlementItem.from(entitlement)?.let { e ->
            return if (e.allowed) null else sheet(e.metric, e.reason, msg, data?.optJSONObject("paths"))
        }
        return when (code) {
            QUOTE_DIRECT_ONLY -> sheet(EntitlementMetric.LESSON_REQUEST_BROADCAST, EntitlementReason.MEMBERSHIP_ONLY, msg, null)
            // 예전 서버 — 일반 회원(audience GENERAL)이 아니면 paths 가 없어도 공고 버튼(기본 경로).
            LESSON_REQUEST_LIMIT -> sheet(
                EntitlementMetric.LESSON_REQUEST, EntitlementReason.LIMIT_REACHED, msg,
                data?.optJSONObject("paths") ?: JSONObject().takeIf { data?.optString("audience") != "GENERAL" },
            )
            POSTING_MEMBERSHIP_REQUIRED -> sheet(postingMetric(data?.optString("kind")), EntitlementReason.LIMIT_REACHED, msg, null)
            RECRUIT_CHAT_LIMIT -> sheet(EntitlementMetric.RECRUIT_CHAT, EntitlementReason.LIMIT_REACHED, msg, null)
            LESSON_MEMBERSHIP_REQUIRED -> sheet(EntitlementMetric.LESSON, EntitlementReason.LIMIT_REACHED, msg, null)
            else -> null
        }
    }

    /** 미리 본 판정(스토어 값) → 시트. 막히지 않았거나 모르면 null — 서버가 제출 때 다시 판정한다. */
    fun fromItem(item: EntitlementItem?): PaywallSheet? =
        item?.takeIf { !it.allowed }?.let { sheet(it.metric, it.reason, null, null) }

    private fun sheet(metric: String, reason: String, message: String?, postingPaths: JSONObject?): PaywallSheet? {
        val lesson = metric == EntitlementMetric.LESSON_REQUEST || metric == EntitlementMetric.LESSON_REQUEST_BROADCAST
        return when {
            reason == EntitlementReason.SIGNUP_REQUIRED ->
                PaywallSheet(PaywallKind.SIGNUP, metric, reason, message, listOf(PaywallAction.SIGNUP))
            reason == EntitlementReason.MEMBERSHIP_ONLY && metric == EntitlementMetric.LESSON_REQUEST_BROADCAST ->
                PaywallSheet(PaywallKind.DIRECT_ONLY, metric, reason, message, listOf(PaywallAction.TEACHERS, PaywallAction.MEMBERSHIP))
            reason == EntitlementReason.MEMBERSHIP_ONLY || reason == EntitlementReason.LIMIT_REACHED -> {
                val limitReached = reason == EntitlementReason.LIMIT_REACHED
                val kind = when {
                    lesson -> PaywallKind.LESSON_LIMIT
                    metric == EntitlementMetric.LESSON -> if (limitReached) PaywallKind.LESSON_COUNT else PaywallKind.MEMBERSHIP_ONLY
                    metric == EntitlementMetric.RECRUIT_CHAT || metric == EntitlementMetric.TEACHER_CHAT ->
                        if (limitReached) PaywallKind.CHAT_LIMIT else PaywallKind.MEMBERSHIP_ONLY
                    reason == EntitlementReason.LIMIT_REACHED -> PaywallKind.LIMIT
                    else -> PaywallKind.MEMBERSHIP_ONLY
                }
                val more = when {
                    metric == EntitlementMetric.LESSON -> listOf(PaywallAction.LESSON_MANAGE)
                    postingPaths != null -> listOf(PaywallAction.POST_JOB, PaywallAction.POST_SUB)
                    else -> emptyList()
                }
                PaywallSheet(
                    kind, metric, reason, message, listOf(PaywallAction.MEMBERSHIP) + more,
                    jobPath = safePath(postingPaths?.optString("JOB"), PaywallSheet.JOB_CREATE),
                    subPath = safePath(postingPaths?.optString("SUB"), PaywallSheet.SUB_CREATE),
                )
            }
            else -> null
        }
    }

    private fun postingMetric(kind: String?): String = when (kind) {
        "SUB" -> EntitlementMetric.POSTING_SUB
        "CASTING" -> EntitlementMetric.POSTING_CASTING
        else -> EntitlementMetric.POSTING_JOB
    }

    /**
     * 공고 작성 경로 — 서버 경로가 기대한 화면(fallback 으로 시작, 뒤는 ?쿼리만)이면 그대로, 아니면 고정 경로.
     *  따옴표·역슬래시·공백이 섞인 값은 받지 않는다(예전 QuoteWizardActivity.recruitPath 를 옮김).
     */
    internal fun safePath(path: String?, fallback: String): String {
        val p = path?.trim().orEmpty()
        val ok = (p == fallback || p.startsWith("$fallback?")) && p.none { it == '\'' || it == '\\' || it.isWhitespace() }
        return if (ok) p else fallback
    }
}
