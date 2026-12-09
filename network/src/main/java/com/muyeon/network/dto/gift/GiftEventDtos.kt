package com.muyeon.network.dto.gift

import com.muyeon.domain.model.gift.GiftEventBest
import com.muyeon.domain.model.gift.GiftEventCard
import com.muyeon.domain.model.gift.GiftEventCardState
import com.muyeon.domain.model.gift.GiftEventState
import com.muyeon.domain.model.gift.GiftEventStatus
import com.muyeon.domain.model.gift.GiftIneligibleReason
import com.squareup.moshi.JsonClass

/** ★ 2026-12-08 GET /gift-events/style-open — 모든 칸 `?`(서버가 빠뜨려도 앱이 죽지 않게). */
@JsonClass(generateAdapter = true)
data class GiftEventStatusDto(
    val code: String? = null,
    val title: String? = null,
    val goal: Int? = null,
    val startsAt: String? = null,
    val endsAt: String? = null,
    val open: Boolean? = null,
    val state: String? = null,
    val ineligibleReason: String? = null,
    val best: GiftEventBestDto? = null,
    val phoneMasked: String? = null,
    val popup: Boolean? = null,
) {
    fun toDomain(): GiftEventStatus {
        val st = GiftEventState.from(state)
        return GiftEventStatus(
            code = code.orEmpty(),
            title = title.orEmpty(),
            goal = (goal ?: GiftEventStatus.DEFAULT_GOAL).coerceAtLeast(1),
            startsAtIso = startsAt?.takeIf { it.isNotBlank() },
            endsAtIso = endsAt?.takeIf { it.isNotBlank() },
            open = open == true,
            state = st,
            ineligibleReason = if (st == GiftEventState.UNAVAILABLE) GiftIneligibleReason.from(ineligibleReason) ?: GiftIneligibleReason.EXCLUDED else null,
            best = best?.toDomain(),
            phoneMasked = phoneMasked?.takeIf { it.isNotBlank() },
            popup = popup == true,
        )
    }
}

@JsonClass(generateAdapter = true)
data class GiftEventBestDto(val postId: Long? = null, val likes: Int? = null) {
    fun toDomain(): GiftEventBest? {
        val id = postId?.takeIf { it > 0 } ?: return null
        return GiftEventBest(id, (likes ?: 0).coerceAtLeast(0))
    }
}

/** GET /gift-events/style-open/info(로그인 없이) — 비회원은 '진행 중 · 글 없음'으로 본다. */
@JsonClass(generateAdapter = true)
data class GiftEventInfoDto(
    val code: String? = null,
    val title: String? = null,
    val goal: Int? = null,
    val startsAt: String? = null,
    val endsAt: String? = null,
    val open: Boolean? = null,
) {
    fun toDomain(): GiftEventStatus = GiftEventStatus(
        code = code.orEmpty(),
        title = title.orEmpty(),
        goal = (goal ?: GiftEventStatus.DEFAULT_GOAL).coerceAtLeast(1),
        startsAtIso = startsAt?.takeIf { it.isNotBlank() },
        endsAtIso = endsAt?.takeIf { it.isNotBlank() },
        open = open == true,
        state = GiftEventState.PROGRESS,
        ineligibleReason = null,
        best = null,
        phoneMasked = null,
        popup = false,
    )
}

/** POST /gift-events/style-open/request → { state:'requested', requestedAt }. */
@JsonClass(generateAdapter = true)
data class GiftEventRequestDto(val state: String? = null, val requestedAt: String? = null)

/** POST /gift-events/style-open/popup-seen → { ok:true }. */
@JsonClass(generateAdapter = true)
data class GiftEventOkDto(val ok: Boolean? = null)

/** ★ 2026-12-09 GET /gift-events/list — 스타일 탭 '이벤트' 칩 카드. */
@JsonClass(generateAdapter = true)
data class GiftEventListDto(val items: List<GiftEventCardDto>? = null) {
    fun toDomain(): List<GiftEventCard> = items.orEmpty().mapNotNull { it.toDomain() }.distinctBy { it.code }
}

@JsonClass(generateAdapter = true)
data class GiftEventCardDto(
    val code: String? = null,
    val title: String? = null,
    val startsAt: String? = null,
    val endsAt: String? = null,
    val state: String? = null,
    val path: String? = null,
    val imageUrl: String? = null,
) {
    /** 제목 · 앱 안 주소('/' 로 시작, '//' 아님)가 없으면 버린다. 이미지는 사이트 안 주소나 https 만. */
    fun toDomain(): GiftEventCard? {
        val t = title?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val p = path?.trim()?.takeIf { it.startsWith("/") && !it.startsWith("//") } ?: return null
        val img = imageUrl?.trim()?.takeIf { (it.startsWith("/") && !it.startsWith("//")) || it.startsWith("https://") }
        return GiftEventCard(
            code = code?.trim()?.takeIf { it.isNotEmpty() } ?: p,
            title = t,
            startsAtIso = startsAt?.takeIf { it.isNotBlank() },
            endsAtIso = endsAt?.takeIf { it.isNotBlank() },
            state = GiftEventCardState.from(state),
            path = p,
            imageUrl = img,
        )
    }
}
