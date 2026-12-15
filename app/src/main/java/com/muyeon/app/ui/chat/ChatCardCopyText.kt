package com.muyeon.app.ui.chat

import com.muyeon.app.ui.chat.deposit.DepositJson
import com.muyeon.app.ui.quote.QuoteUi
import com.muyeon.app.ui.quote.price.QuotePriceMemo
import com.muyeon.app.ui.quote.price.components.QuoteCardTerms
import com.muyeon.app.ui.resume.ResumeOptions
import com.muyeon.app.util.optStringOrNull
import com.muyeon.domain.model.deposit.DepositCardStatus
import com.muyeon.domain.model.deposit.DepositRules
import org.json.JSONObject
import java.util.Locale

/**
 * ★ 2026-12-15 길게 누르기 [복사] — 메시지 → 복사할 글(순수 함수, 단위 시험 ChatCardCopyTextTest). iOS 와 같은 규칙.
 *  · 글 말풍선: 본문 그대로.
 *  · 회색 안내 줄(SYSTEM · QUOTE_REQUEST · SURVEY_UPDATE): 화면에 보이는 글.
 *  · 카드(견적 · 설문 · 레슨 일정 · 약속 제안 · 예약금): 카드에 보이는 순서대로 한 줄에 하나(제목 · 상태 · 금액 · 날짜/시간 · 장소 …).
 *    버튼 글자와 안내 문장(“결제하면 레슨 확정” 등)은 넣지 않는다.
 *  카드 글자는 카드 화면(ChatCardBubbles · ChatLessonCards · DepositRequestCard)과 같아야 한다 — 바꾸면 같이 바꾼다.
 */
object ChatCardCopyText {
    /** 복사만 되는 메시지(답장 · 반응 · 수정 · 삭제 · 신고 없음). */
    val COPY_ONLY_TYPES: Set<String> = setOf(
        "SYSTEM", "QUOTE_REQUEST", "SURVEY_UPDATE",
        "QUOTE_CARD", "SURVEY_CARD", "LESSON_CARD", "LESSON_PROPOSAL", DepositRules.CARD_TYPE,
    )

    /** 그중 회색 안내 줄(카드가 아닌 것). */
    val NOTICE_TYPES: Set<String> = setOf("SYSTEM", "QUOTE_REQUEST", "SURVEY_UPDATE")

    fun isCopyOnly(type: String): Boolean = type in COPY_ONLY_TYPES

    /** 복사만 되는 카드(안내 줄 제외) — 길게 누르면 링크 카드처럼 화면 위쪽에 띄운다. */
    fun isCopyOnlyCard(type: String): Boolean = type in COPY_ONLY_TYPES && type !in NOTICE_TYPES

    /** 복사할 글 — 복사할 것이 없으면(사진 · 지운 메시지 · 모양이 틀린 카드) null. */
    fun of(m: ChatMessage, quoteContext: ChatQuoteContext? = null): String? {
        if (m.isDeleted) return null
        val text = when (m.type) {
            "TEXT" -> m.content
            "SYSTEM" -> m.content
            "QUOTE_REQUEST" -> quoteRequestText(m.content)
            "SURVEY_UPDATE" -> json(m.content)?.let(::surveyUpdateLabel)
            "QUOTE_CARD" -> json(m.content)?.let { quoteCard(it, quoteContext) }
            "SURVEY_CARD" -> json(m.content)?.let { surveyCard(it, m) }
            "LESSON_CARD" -> json(m.content)?.let(::lessonCard)
            "LESSON_PROPOSAL" -> LessonProposalCard.parse(m.content)?.let(::proposalCard)
            DepositRules.CARD_TYPE -> depositCard(m.content)
            else -> null
        }
        return text?.trim()?.takeIf { it.isNotEmpty() }
    }

    // ── 카드별 ──

    private fun quoteCard(d: JSONObject, fallback: ChatQuoteContext?): String {
        val extras = QuoteCardExtras.from(d, fallback)
        val attachment = d.optJSONObject("attachment")
        val isAcademy = attachment?.optString("type") == "ACADEMY" || d.optString("profileType") == "ACADEMY"
        val sub = listOf(
            ResumeOptions.careerLabel(d.optStringOrNull("career").orEmpty()),
            d.optStringOrNull("region").orEmpty(),
        ).filter { it.isNotEmpty() }.joinToString(" · ")
        val amount = d.optInt("priceAmount").takeIf { it > 0 }
        val unit = d.optStringOrNull("priceUnit")
        val memo = QuotePriceMemo.of(d.optStringOrNull("price"), amount, unit)
        val deposit = d.optInt("depositAmount").takeIf { d.optString("paymentMode") == "DEPOSIT" && it > 0 }
        val terms = QuoteCardTerms.lines(
            "수업" to listOfNotNull(extras.durationMin?.let { "${it}분" }, extras.place).joinToString(" · "),
            "예약금" to deposit?.let { "${won(it)}원" },
            "메모" to QuoteCardTerms.memoLine(amount, memo),
        )
        return lines {
            add("서비스 견적")
            add(d.optString("name").ifEmpty { "강사" })
            add(sub)
            add("서비스 ${d.optString("service")} 레슨")
            add(QuoteUi.priceText(amount, unit, memo?.trim()))
            add(hallFeePill(extras.hallFee))
            terms.forEach { add("${it.label} ${it.value}") }
            attachment?.let { att ->
                add("${if (isAcademy) "학원 정보" else "이력서"} · ${att.optString("title")}")
                add(att.optString("intro"))
                if (isAcademy) {
                    add((strings(att, "genres") + strings(att, "fields")).joinToString(" · "))
                } else {
                    add(att.optStringOrNull("oneLiner"))
                    add(
                        listOf(
                            ResumeOptions.careerLabel(att.optStringOrNull("career").orEmpty()),
                            att.optStringOrNull("school").orEmpty(),
                        ).filter { it.isNotEmpty() }.joinToString(" · "),
                    )
                    strings(att, "highlights").forEach { add("· $it") }
                }
            }
        }
    }

    private fun surveyCard(d: JSONObject, m: ChatMessage): String {
        val done = m.surveyDone == true
        val revision = m.surveyRevision ?: 0
        return lines {
            add(surveyHeader(m.surveySeq ?: 0, m.surveySentAt))
            if (done) add("응답 완료")
            add(d.optString("title").ifEmpty { "레슨 전 설문" })
            if (done && revision > 1) add(surveyRevisionLine(revision))
        }
    }

    private fun lessonCard(d: JSONObject): String = lines {
        add(lessonCardHeader(d))
        add(d.optString("when").ifEmpty { "레슨 일정" })
        add(d.optString("place"))
    }

    private fun proposalCard(c: LessonProposalCard): String = lines {
        add("레슨 약속 제안")
        add(proposalStatusLabel(c.status))
        add(proposalDateTime(c.startAt) + " · ${c.durationMin ?: 60}분")
        add(c.place)
        add(c.memo)
        if (c.status == "AWAITING_PAYMENT") add("총 레슨비 ${won(c.totalPrice ?: 0)}원 · 예약금 ${won(c.depositAmount ?: 0)}원")
    }

    /** 예약금 카드(strings_deposit.xml deposit_card_* 와 같은 글자). 모양이 틀리면 화면처럼 "예약금" 한 줄. */
    private fun depositCard(content: String): String {
        val card = DepositJson.card(content) ?: return "예약금"
        val fee = card.lessonFee
        val rest = card.remainingAmount
        return lines {
            add("예약금")
            add(depositStatusLabel(card.status))
            add("${won(card.amount)}원")
            if (fee != null && rest != null) add("1회 레슨비 ${won(fee)}원 · 레슨 날 ${won(rest)}원")
        }
    }

    // ── 카드 화면과 함께 쓰는 글자 ──

    /** 설문 카드 머리 — "N차 · M월 D일 발송", 둘 다 없으면 "레슨 전 설문". */
    fun surveyHeader(seq: Int, sentAt: String?): String = buildList {
        if (seq > 0) add("${seq}차")
        surveySentDateLabel(sentAt)?.let { add("$it 발송") }
    }.ifEmpty { listOf("레슨 전 설문") }.joinToString(" · ")

    fun surveyRevisionLine(revision: Int): String = "${revision}번째 응답본이에요"

    /** 설문 응답 · 수정 알림 줄. */
    fun surveyUpdateLabel(d: JSONObject): String =
        if (d.optString("action").ifEmpty { "RESPOND" } == "EDIT") {
            "회원이 레슨 전 설문을 수정했어요 (${d.optInt("revision").takeIf { it > 0 } ?: 2}번째)"
        } else {
            "회원이 레슨 전 설문에 응답했어요"
        }

    /** 레슨 일정 카드 머리 — "jay님이 등록한 레슨 일정" / "레슨 일정 등록". */
    fun lessonCardHeader(d: JSONObject): String {
        val verb = d.optString("verb").ifEmpty { "등록" }
        return d.optStringOrNull("by")?.let { "${it}님이 ${verb}한 레슨 일정" } ?: "레슨 일정 $verb"
    }

    fun depositStatusLabel(s: DepositCardStatus): String? = when (s) {
        DepositCardStatus.REQUESTED -> "결제 대기"
        DepositCardStatus.PAID -> "결제 완료"
        DepositCardStatus.REFUNDED -> "환불됨"
        DepositCardStatus.PARTIAL_REFUNDED -> "일부 환불"
        DepositCardStatus.CANCELED -> "취소됨"
        DepositCardStatus.EXPIRED -> "마감"
        DepositCardStatus.UNKNOWN -> null
    }

    private fun hallFeePill(code: String?): String? = when (code) {
        "INCLUDED" -> "홀비 포함"
        "SEPARATE" -> "홀비 별도"
        else -> null
    }

    // ── 도우미 ──

    private fun json(s: String): JSONObject? = runCatching { JSONObject(s) }.getOrNull()

    private fun won(v: Int) = String.format(Locale.KOREA, "%,d", v)

    private fun strings(o: JSONObject, key: String): List<String> =
        o.optJSONArray(key)?.let { arr -> (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotEmpty() && it != "null" } }
            ?: emptyList()

    /** 빈 줄 · null 은 빼고 한 줄에 하나. */
    private fun lines(block: MutableList<String?>.() -> Unit): String =
        mutableListOf<String?>().apply(block).mapNotNull { it?.trim()?.takeIf { t -> t.isNotEmpty() && t != "null" } }.joinToString("\n")
}
