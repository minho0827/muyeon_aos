package com.muyeon.network.dto.reqlist

import com.muyeon.domain.model.reqlist.ReqListItem
import com.muyeon.domain.model.reqlist.ReqListPage
import com.squareup.moshi.JsonClass

/** 문진 답 한 개 — 남긴 말(문의 · 추가 요청 글)만 읽는다. */
@JsonClass(generateAdapter = true)
data class ReqAnswerDto(val questionId: String? = null, val text: String? = null)

/**
 * `GET /quotes/available?v=2` items 한 칸 — 예전 Quote 행 칸 + 카드 칸(req-list-api.md 2절).
 *   모르는 칸은 버리고, 없는 칸은 null · 빈 목록으로 둔다(서버가 더 주거나 덜 줘도 깨지지 않게).
 */
@JsonClass(generateAdapter = true)
data class ReqListItemDto(
    val id: Long? = null,
    val requesterId: Long? = null,
    val categoryId: String? = null,
    val categoryLabel: String? = null,
    val region: String? = null,
    val answers: List<ReqAnswerDto>? = null,
    val createdAt: String? = null,
    val expiresAt: String? = null,
    val guestRequest: Boolean? = null,
    val requesterType: String? = null,
    val targetTeacherId: Long? = null,
    val placeOwner: String? = null,
    val mySent: Boolean? = null,
    val cardTitle: String? = null,
    val targetSummary: String? = null,
    val regionLabel: String? = null,
    val sidoCodes: List<String>? = null,
    val method: String? = null,
    val methodLabel: String? = null,
    @com.squareup.moshi.Json(name = "when") val whenCode: String? = null,
    val whenLabel: String? = null,
    val days: List<String>? = null,
    val dayLabels: List<String>? = null,
    val timeLabels: List<String>? = null,
    val formatLabels: List<String>? = null,
    val requesterKind: String? = null,
    val academyName: String? = null,
    val employmentLabel: String? = null,
    val payLabel: String? = null,
    val hiddenBy: String? = null,
    val sentState: String? = null,
) {
    fun toDomain(): ReqListItem? {
        val id = id ?: return null
        fun s(v: String?) = v?.trim()?.takeIf { it.isNotEmpty() }
        return ReqListItem(
            id = id,
            requesterId = requesterId,
            categoryId = s(categoryId),
            categoryLabel = s(categoryLabel),
            cardTitle = s(cardTitle),
            targetSummary = s(targetSummary),
            regionLabel = s(regionLabel) ?: s(region),
            sidoCodes = sidoCodes.orEmpty(),
            method = s(method),
            methodLabel = s(methodLabel),
            whenCode = s(whenCode),
            whenLabel = s(whenLabel),
            dayCodes = days.orEmpty(),
            dayLabels = dayLabels.orEmpty(),
            timeLabels = timeLabels.orEmpty(),
            formatLabels = formatLabels.orEmpty(),
            requesterKind = s(requesterKind) ?: if (!requesterType.isNullOrBlank() && requesterType != "GENERAL") "ACADEMY" else "GENERAL",
            academyName = s(academyName),
            employmentLabel = s(employmentLabel),
            payLabel = s(payLabel),
            mySent = mySent == true,
            hiddenBy = s(hiddenBy),
            expiresAt = s(expiresAt),
            createdAt = s(createdAt),
            guestRequest = guestRequest == true,
            // ★ 12-25 문의 글 + 추가 요청 글 둘 다. 둘 다 없으면 예전처럼 글로 쓴 답 중 첫 번째(학원 이름 · 지역 칸은 빼고).
            memo = ReqMemo.of(answers.orEmpty().map { it.questionId to it.text }) ?: answers.orEmpty().firstOrNull { it.questionId !in MEMO_SKIP && !it.text.isNullOrBlank() }?.text?.let(::s),
            targetTeacherId = targetTeacherId,
            placeOwner = s(placeOwner),
            requesterType = s(requesterType),
            region = s(region),
            sentState = com.muyeon.domain.model.reqlist.ReqSentState.of(sentState),
        )
    }
}

/** `GET /quotes/available?v=2` 응답. */
@JsonClass(generateAdapter = true)
data class ReqListPageDto(
    val items: List<ReqListItemDto>? = null,
    val total: Int? = null,
    val page: Int? = null,
    val hasMore: Boolean? = null,
    val needsGenre: Boolean? = null,
    val myCategoryIds: List<String>? = null,
    val hiddenCount: Int? = null,
    val sidoCounts: Map<String, Int>? = null,
    /** 직전 방문 뒤 아직 안 본 요청(신규 배지) — 서버 판정. */
    val newIds: List<Long>? = null,
) {
    fun toDomain(requestedPage: Int): ReqListPage {
        val list = items.orEmpty().mapNotNull { it.toDomain() }
        return ReqListPage(
            items = list,
            total = total ?: list.size,
            page = page ?: requestedPage,
            hasMore = hasMore == true,
            needsGenre = needsGenre == true,
            myCategoryIds = myCategoryIds.orEmpty(),
            hiddenCount = hiddenCount,
            sidoCounts = sidoCounts.orEmpty(),
            newIds = newIds.orEmpty().toSet(),
        )
    }
}

/** 숨기기 · 다시 보이기 → { ok, hidden }. */
@JsonClass(generateAdapter = true)
data class ReqHideResultDto(val ok: Boolean? = null, val hidden: Boolean? = null)

/** 남긴 말로 읽지 않는 글 칸. */
private val MEMO_SKIP = setOf("academyName", "region")
