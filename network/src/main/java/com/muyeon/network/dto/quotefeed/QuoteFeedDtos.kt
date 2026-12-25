package com.muyeon.network.dto.quotefeed

import com.muyeon.domain.model.quotefeed.QuoteFeedItem
import com.muyeon.domain.model.quotefeed.QuoteFeedPage
import com.squareup.moshi.JsonClass

/** 문진 답 한 개(quote.entity answers) — 카드는 선택지 id 만 쓴다. */
@JsonClass(generateAdapter = true)
data class QuoteFeedAnswerDto(val questionId: String? = null, val optionIds: List<String>? = null, val text: String? = null)

/**
 * `GET /quotes/home` 한 칸(quotes.service listHome — 카드 칸만) 과 `GET /quotes/available` items 의 Quote 행(필요한 칸만 읽는다).
 *   available 행에는 isMine·canRespond 가 없다 — 서버가 내 요청·이미 응답한 요청을 빼고 주므로 canRespond=true 로 본다.
 */
@JsonClass(generateAdapter = true)
data class QuoteFeedItemDto(
    val id: Long? = null,
    val categoryId: String? = null,
    val region: String? = null,
    val answers: List<QuoteFeedAnswerDto>? = null,
    val createdAt: String? = null,
    val isMine: Boolean? = null,
    val canRespond: Boolean? = null,
    val guestRequest: Boolean? = null,
    // ★ 2026-12-18 새 카드 칸(req-list-api 2절 · 홈도 같은 이름).
    val requesterId: Long? = null,
    val categoryLabel: String? = null,
    val cardTitle: String? = null,
    val targetSummary: String? = null,
    val regionLabel: String? = null,
    val sidoCodes: List<String>? = null,
    val method: String? = null,
    val methodLabel: String? = null,
    @com.squareup.moshi.Json(name = "when") val whenCode: String? = null,
    val whenLabel: String? = null,
    @com.squareup.moshi.Json(name = "days") val dayCodes: List<String>? = null,
    val dayLabels: List<String>? = null,
    val timeLabels: List<String>? = null,
    val formatLabels: List<String>? = null,
    val requesterKind: String? = null,
    val requesterType: String? = null,
    val payLabel: String? = null,
    val employmentLabel: String? = null,
    val mySent: Boolean? = null,
    val sentState: String? = null,
    val expiresAt: String? = null,
    val targetTeacherId: Long? = null,
    val placeOwner: String? = null,
    // ★ 2026-12-19 카드 하나(GET /quotes/home/card/:id) — 지금 견적을 받는 중인지 · 상태.
    val open: Boolean? = null,
    val status: String? = null,
) {
    /** 새 카드 칸 — cardTitle 이 없으면(예전 서버) null. */
    fun toCard(dayCodes: List<String>): com.muyeon.domain.model.reqlist.ReqListItem? {
        val id = id ?: return null
        fun s(v: String?) = v?.trim()?.takeIf { it.isNotEmpty() }
        if (s(cardTitle) == null) return null
        return com.muyeon.domain.model.reqlist.ReqListItem(
            id = id, requesterId = requesterId, categoryId = s(categoryId), categoryLabel = s(categoryLabel), cardTitle = s(cardTitle),
            targetSummary = s(targetSummary), regionLabel = s(regionLabel) ?: s(region), sidoCodes = sidoCodes.orEmpty(),
            method = s(method), methodLabel = s(methodLabel), whenCode = s(whenCode), whenLabel = s(whenLabel),
            dayCodes = dayCodes, dayLabels = dayLabels.orEmpty(), timeLabels = timeLabels.orEmpty(), formatLabels = formatLabels.orEmpty(),
            requesterKind = s(requesterKind) ?: if (!requesterType.isNullOrBlank() && requesterType != "GENERAL") "ACADEMY" else "GENERAL",
            academyName = null, employmentLabel = s(employmentLabel), payLabel = s(payLabel),
            // 이미 보냄 — 새 칸 mySent, 없으면 canRespond=false(강사 · 학원)로 본다(웹 HomeQuoteRequests 와 같다).
            mySent = mySent == true, hiddenBy = null, expiresAt = s(expiresAt), createdAt = s(createdAt),
            guestRequest = guestRequest == true, memo = com.muyeon.network.dto.reqlist.ReqMemo.of(answers.orEmpty().map { it.questionId to it.text }),
            targetTeacherId = targetTeacherId, placeOwner = s(placeOwner), requesterType = s(requesterType), region = s(region),
            sentState = com.muyeon.domain.model.reqlist.ReqSentState.of(sentState),
        )
    }


    fun toDomain(fromAvailable: Boolean = false): QuoteFeedItem? {
        val id = id ?: return null
        fun opts(q: String) = answers.orEmpty().firstOrNull { it.questionId == q }?.optionIds.orEmpty()
        val days = opts("days").sortedBy { DAY_ORDER.indexOf(it).let { i -> if (i < 0) Int.MAX_VALUE else i } }
        return QuoteFeedItem(
            id = id,
            categoryId = categoryId?.takeIf { it.isNotBlank() },
            region = region?.takeIf { it.isNotBlank() },
            days = days,
            times = opts("time"),
            formats = opts("format"),
            createdAt = createdAt,
            isMine = isMine == true,
            canRespond = if (fromAvailable) true else canRespond == true,
            guestRequest = guestRequest == true,
            card = toCard(dayCodes ?: days),
        )
    }

    private companion object {
        val DAY_ORDER = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")
    }
}

/** `GET /quotes/available` → { items, page, hasMore, … }(quotes.service listAvailable). */
@JsonClass(generateAdapter = true)
data class QuoteFeedAvailableDto(
    val items: List<QuoteFeedItemDto>? = null,
    val page: Int? = null,
    val hasMore: Boolean? = null,
) {
    fun toDomain(requestedPage: Int): QuoteFeedPage {
        val more = hasMore == true
        return QuoteFeedPage(
            items = items.orEmpty().mapNotNull { it.toDomain(fromAvailable = true) },
            hasMore = more,
            next = if (more) ((page ?: requestedPage) + 1).toString() else null,
        )
    }
}

/** ★ 2026-11-09 `GET /quotes/home/page` → { items(홈 카드), hasMore, nextCursor }(quotes.service listHomePage). */
@JsonClass(generateAdapter = true)
data class QuoteFeedHomePageDto(
    val items: List<QuoteFeedItemDto>? = null,
    val hasMore: Boolean? = null,
    val nextCursor: String? = null,
) {
    fun toDomain(): QuoteFeedPage {
        val next = nextCursor?.takeIf { hasMore == true && it.isNotBlank() }
        return QuoteFeedPage(items.orEmpty().mapNotNull { it.toDomain() }, hasMore = next != null, next = next)
    }
}
