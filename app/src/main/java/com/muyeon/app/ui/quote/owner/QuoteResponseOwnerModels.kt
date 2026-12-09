package com.muyeon.app.ui.quote.owner

import com.muyeon.app.ui.common.jInt
import com.muyeon.app.ui.common.jStr
import com.muyeon.app.ui.format.KstDates
import org.json.JSONObject
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 보낸 제안 고치기·철회 — 화면이 같이 쓰는 값(서버 PATCH·withdraw /quotes/:id/responses/:responseId).
 *  iOS 도 같은 이름으로 옮긴다.
 */

/** 제안 칸 — 보낼 때와 같은 칸. depositAmount null = 예약금 없음. */
data class QuoteResponseDraft(
    val priceAmount: Int?,
    val priceUnit: String?,
    val depositAmount: Int?,
    val message: String,
    /** ★ 2026-11-27 회당 수업 길이 · 장소(장소 주인이 강사일 때만 고친다). null = 없음(PATCH 에선 지움). */
    val durationMin: Int? = null,
    val place: String? = null,
    /** ★ 2026-12-09 금액 메모(서버 price — 강사가 쓴 글만) · 홀비(INCLUDED|SEPARATE|NONE). null = 없음(PATCH 에선 지움). */
    val priceMemo: String? = null,
    val hallFee: String? = null,
) {
    /** 바뀐 칸만 담은 PATCH 본문 — 바뀐 게 없으면 null(서버도 400 '바뀐 내용이 없어요.'). */
    fun patchFrom(before: QuoteResponseDraft): JSONObject? {
        val o = JSONObject()
        // ★ 12-09 금액이 같아도 단위(회당·한 달·전체)를 바꾸면 보낸다.
        if (priceAmount != before.priceAmount || (priceAmount != null && priceUnit != null && priceUnit != before.priceUnit)) {
            o.put("priceAmount", priceAmount ?: JSONObject.NULL)
            o.put("priceUnit", if (priceAmount == null) JSONObject.NULL else priceUnit ?: before.priceUnit ?: "PER_SESSION")
        }
        // 메모를 지우면 빈 글자 — 서버가 금액 표시 글자로 되돌린다.
        val memo = priceMemo?.trim().orEmpty()
        if (memo != before.priceMemo?.trim().orEmpty()) o.put("price", memo)
        if (hallFee != before.hallFee) o.put("hallFee", hallFee ?: JSONObject.NULL)
        if (depositAmount != before.depositAmount) {
            o.put("paymentMode", if (depositAmount == null) "NONE" else "DEPOSIT")
            o.put("depositAmount", depositAmount ?: 0)
        }
        if (message.trim() != before.message.trim()) o.put("message", message.trim())
        if (durationMin != before.durationMin) o.put("durationMin", durationMin ?: JSONObject.NULL)
        val p = place?.trim()?.ifEmpty { null }
        if (p != before.place?.trim()?.ifEmpty { null }) o.put("place", p ?: JSONObject.NULL)
        return o.takeIf { it.length() > 0 }
    }

    companion object {
        fun of(
            priceAmount: Int?, priceUnit: String?, paymentMode: String?, depositAmount: Int?, message: String?,
            terms: com.muyeon.app.ui.chat.proposal.LessonTerms? = null,
            price: String? = null,
            hallFee: String? = null,
        ) = QuoteResponseDraft(
            priceAmount, priceUnit,
            depositAmount?.takeIf { paymentMode == "DEPOSIT" && it > 0 },
            message.orEmpty(),
            durationMin = terms?.durationMin?.takeIf { it > 0 },
            place = terms?.place,
            priceMemo = com.muyeon.app.ui.quote.price.QuotePriceMemo.of(price, priceAmount, priceUnit),
            hallFee = com.muyeon.app.ui.quote.price.HallFee.of(hallFee)?.code,
        )
    }
}

/** 고친·철회한 뒤 서버가 돌려준 제안 한 줄. */
data class QuoteResponseUpdate(
    val id: Int,
    val status: String?,
    val priceAmount: Int?,
    val priceUnit: String?,
    val price: String?,
    val paymentMode: String?,
    val depositAmount: Int?,
    val message: String?,
    val editedAt: String?,
    val withdrawnAt: String?,
    val withdrawReason: String?,
    /** ★ 2026-11-27 고친 뒤 수업 길이·장소. 서버가 칸을 안 주면 null(화면 값 유지). */
    val terms: com.muyeon.app.ui.chat.proposal.LessonTerms? = null,
    /** ★ 2026-12-09 홀비 — 서버가 칸을 안 주면(구서버) 화면 값 유지. */
    val hallFee: String? = null,
    val hasHallFee: Boolean = false,
) {
    companion object {
        fun from(o: JSONObject) = QuoteResponseUpdate(
            id = o.jInt("id") ?: 0,
            status = o.jStr("status"),
            priceAmount = o.jInt("priceAmount"),
            priceUnit = o.jStr("priceUnit"),
            price = o.jStr("price"),
            paymentMode = o.jStr("paymentMode"),
            depositAmount = o.jInt("depositAmount"),
            message = o.jStr("message"),
            editedAt = o.jStr("editedAt"),
            withdrawnAt = o.jStr("withdrawnAt"),
            withdrawReason = o.jStr("withdrawReason"),
            terms = o.takeIf { it.has("durationMin") || it.has("place") }?.let { com.muyeon.app.ui.chat.proposal.LessonTerms.from(it) },
            hallFee = o.jStr("hallFee"),
            hasHallFee = o.has("hallFee"),
        )
    }
}

/** 제안 표시 — 철회됨 > 수정됨 > 없음. 화면은 이것으로 부품을 고른다. */
sealed interface QuoteResponseMark {
    data class Withdrawn(val at: String?, val reason: String?) : QuoteResponseMark
    data class Edited(val at: String) : QuoteResponseMark
    data object None : QuoteResponseMark

    companion object {
        fun of(status: String?, editedAt: String?, withdrawnAt: String?, withdrawReason: String? = null): QuoteResponseMark = when {
            status == WITHDRAWN -> Withdrawn(withdrawnAt, withdrawReason?.takeIf { it.isNotBlank() })
            !editedAt.isNullOrBlank() -> Edited(editedAt)
            else -> None
        }

        /** 'M.d HH:mm'(한국 시간) — 못 읽으면 빈칸. */
        fun timeText(iso: String?): String = KstDates.parse(iso)?.atZone(ZoneId.of("Asia/Seoul"))?.format(TIME).orEmpty()

        private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("M.d HH:mm")
    }
}

const val WITHDRAWN = "WITHDRAWN"

/** 고치기·철회는 보낸 상태(SENT)이고 요청이 아직 열려 있을 때만 — 나머지는 서버도 409. */
fun canChangeResponse(status: String?, quoteOpen: Boolean): Boolean = status == "SENT" && quoteOpen
