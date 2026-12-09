package com.muyeon.app.ui.gift

import com.muyeon.domain.model.gift.GiftEventState
import com.muyeon.domain.model.gift.GiftEventStatus
import com.muyeon.domain.model.points.BenefitState
import com.muyeon.domain.model.points.BenefitsInfo
import com.muyeon.domain.model.style.StyleCard

/** ★ 2026-12-08 이벤트 기간 글자 재료 — "12.9" · "3.8"(KST). 화면이 gift_card_period 로 잇는다. */
data class GiftPeriod(val start: String, val end: String)

/**
 * ★ 2026-12-08 피드 이벤트 카드(시안 A) — 상태마다 따로 된 부품(GiftEventCards.kt). null = 카드 숨김.
 *   진행 중(글 없음·글 있음·비회원)은 모두 [Intro] — 진행 막대는 넣지 않는다(사용자 결정 12-08).
 */
sealed interface GiftCardUiState {
    val goal: Int
    val period: GiftPeriod?

    data class Intro(override val goal: Int, override val period: GiftPeriod?) : GiftCardUiState
    data class Reached(override val goal: Int, override val period: GiftPeriod?) : GiftCardUiState
}

/** ★ 2026-12-08 달성 팝업 — 숨김 · 열림(요청 중이면 버튼 잠금). */
sealed interface GiftPopupUiState {
    data object Hidden : GiftPopupUiState
    data class Open(val goal: Int, val phoneMasked: String?, val requesting: Boolean = false) : GiftPopupUiState
}

/** ★ 2026-12-08 팝업 결과 알림(앱 공용 아래 알림). [seq] 는 띄울 때마다 새 값. */
data class GiftToast(val seq: Long, val kind: Kind, val message: String? = null) {
    enum class Kind { REQUESTED, PHONE_REQUIRED, CLOSED, FAILED }
}

/** ★ 2026-12-08 스타일 탭 칩 목록 칸 — 글 · 이벤트 카드(2번째) · 첫 스타일 500P 카드(4번째). */
sealed interface StyleGridEntry {
    val key: String

    data class Post(val card: StyleCard) : StyleGridEntry {
        override val key: String get() = "s${card.id}"
    }

    data object GiftEvent : StyleGridEntry {
        override val key: String = "gift_event"
    }

    data class FirstPost(val amount: Long) : StyleGridEntry {
        override val key: String = "first_post"
    }

    /** ★ 2026-12-09 [전체] 칸 글 사이 이벤트 카드(웹 eventCard 와 같다). */
    data class EventCard(val card: com.muyeon.domain.model.gift.GiftEventCard) : StyleGridEntry {
        override val key: String get() = "ev_${card.code}"
    }
}

/** 순수 규칙 — 단위 시험: GiftRulesTest. */
object GiftRules {
    /** 이벤트 카드 자리(0부터) — 첫 줄 오른쪽. */
    const val SLOT_EVENT = 1
    /** 첫 스타일 500P 카드 자리 — 둘째 줄 오른쪽. */
    const val SLOT_FIRST_POST = 3

    /** 카드 상태 — 켜짐·기간 안 + 진행·달성 때만. 요청을 보낸 뒤(요청·보냄)·대상 아님·종료·꺼짐은 숨김(2026-12-08 사용자 결정). */
    fun card(s: GiftEventStatus?): GiftCardUiState? {
        if (s == null || !s.open) return null
        val period = period(s.startsAtIso, s.endsAtIso)
        return when (s.state) {
            GiftEventState.PROGRESS -> GiftCardUiState.Intro(s.goal, period)
            GiftEventState.REACHED -> GiftCardUiState.Reached(s.goal, period)
            GiftEventState.REQUESTED, GiftEventState.SENT, GiftEventState.UNAVAILABLE, GiftEventState.ENDED, GiftEventState.OFF -> null
        }
    }

    /** 실시간 신호를 들을까 — 로그인 · 앱이 앞 · 진행 중일 때만. */
    fun listens(loggedIn: Boolean, foreground: Boolean, s: GiftEventStatus?): Boolean =
        loggedIn && foreground && s != null && s.open && s.state == GiftEventState.PROGRESS

    /** 받은 상태로 팝업을 띄울까 — 달성 + 아직 안 봄 + 이 계정에서 아직 안 띄움. */
    fun showsPopup(s: GiftEventStatus?, alreadyShown: Boolean): Boolean =
        !alreadyShown && s != null && s.popup && s.state == GiftEventState.REACHED

    /** "M.d" 두 개(KST). 읽지 못하면 null(기간 줄을 숨긴다). */
    fun period(startsIso: String?, endsIso: String?): GiftPeriod? {
        val a = monthDay(startsIso) ?: return null
        val b = monthDay(endsIso) ?: return null
        return GiftPeriod(a, b)
    }

    private fun monthDay(iso: String?): String? {
        if (iso.isNullOrBlank()) return null
        return runCatching {
            val d = java.time.OffsetDateTime.parse(iso).atZoneSameInstant(java.time.ZoneId.of("Asia/Seoul"))
            "${d.monthValue}.${d.dayOfMonth}"
        }.getOrNull()
    }

    /**
     * 첫 스타일 500P 카드를 보일까 — 서버가 금액을 줬고(이벤트 진행 중), 혜택 줄(style_first_post)이 이미 받기·받음·대상 아님이 아닐 때.
     *   혜택 값을 아직 모르면(비회원 포함) 금액만 본다.
     */
    fun firstPostAmount(reward: Long?, benefits: BenefitsInfo?): Long? {
        val a = reward?.takeIf { it > 0 } ?: return null
        val row = benefits?.events?.firstOrNull { it.code == FIRST_POST_EVENT } ?: return a
        return if (row.state == BenefitState.CLAIM || row.state == BenefitState.DONE || row.state == BenefitState.UNAVAILABLE) null else a
    }

    /**
     * 칸 목록 — 글 사이 [SLOT_EVENT]·[SLOT_FIRST_POST] 자리에 카드를 끼운다. 글이 모자라면 글 뒤에 붙인다.
     *   이어 받은 쪽은 뒤에 붙으므로 카드 자리는 그대로, 열쇠가 고정이라 두 번 들어가지 않는다.
     */
    fun entries(
        items: List<StyleCard>,
        event: Boolean,
        firstPostAmount: Long?,
        eventCards: List<com.muyeon.domain.model.gift.GiftEventCard> = emptyList(),
    ): List<StyleGridEntry> {
        val out = ArrayList<StyleGridEntry>(items.size + 2 + eventCards.size)
        items.mapTo(out) { StyleGridEntry.Post(it) }
        if (event) out.add(SLOT_EVENT.coerceAtMost(out.size), StyleGridEntry.GiftEvent)
        if (firstPostAmount != null) out.add(SLOT_FIRST_POST.coerceAtMost(out.size), StyleGridEntry.FirstPost(firstPostAmount))
        eventCards.take(SLOTS_EVENT_CARD.size).forEachIndexed { i, c ->
            out.add(SLOTS_EVENT_CARD[i].coerceAtMost(out.size), StyleGridEntry.EventCard(c))
        }
        return out
    }

    /** ★ 2026-12-09 [전체] 칸 이벤트 카드 자리(0부터) — 최대 2장. */
    val SLOTS_EVENT_CARD = listOf(2, 5)

    /**
     * ★ 2026-12-09 [전체] 칸에 섞을 이벤트 카드 — 종료는 빼고, 스타일 오픈 이벤트는 진행 카드([gift])가 이미 보이면 뺀다.
     */
    fun feedEventCards(cards: List<com.muyeon.domain.model.gift.GiftEventCard>, gift: GiftCardUiState?): List<com.muyeon.domain.model.gift.GiftEventCard> =
        cards.filter { it.state != com.muyeon.domain.model.gift.GiftEventCardState.ENDED }
            .filterNot { gift != null && it.code == STYLE_OPEN_EVENT }
            .take(SLOTS_EVENT_CARD.size)

    const val STYLE_OPEN_EVENT = "style_open"

    const val FIRST_POST_EVENT = "style_first_post"
}
