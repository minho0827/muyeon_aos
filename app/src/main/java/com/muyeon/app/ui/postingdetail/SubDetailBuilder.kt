package com.muyeon.app.ui.postingdetail

import com.muyeon.app.R
import com.muyeon.app.ui.common.jBool
import com.muyeon.app.ui.common.jInt
import com.muyeon.app.ui.common.jStr
import com.muyeon.app.ui.common.jStrings
import com.muyeon.app.ui.jobposting.SubDispatch
import com.muyeon.app.ui.jobposting.SubOptions
import com.muyeon.app.ui.jobposting.num
import com.muyeon.app.ui.theme.CategoryColors.Level
import org.json.JSONObject

/** 대타 공고 JSON → 화면 값(웹 SubDetail). 버튼·안내 줄의 우선순위도 웹과 같다. */
internal object SubDetailBuilder {
    private val PENDING = setOf("APPLIED", "REVIEWING", "OFFERED")
    private val CONFIRMED = setOf("ACCEPTED", "HIRED")
    private val CANCELED_AFTER = setOf("TEACHER", "POSTER")
    /** 공고가 다시 열리면 다시 지원할 수 있는 미선정 사유. */
    private val REVIVABLE = setOf("CONFIRMED_OTHER", "CLOSED")

    /** 지금 상태 — 버튼·안내가 같은 값을 본다. */
    class Status(d: JSONObject, now: Long) {
        val dispatch = SubDispatch.isDispatch(d)
        val pay = d.num("currentPay")?.takeIf { it > 0 } ?: d.num("payPerSession")?.takeIf { it > 0 }
        val started = PostingRules.classStart(d.jStr("classDate"), d.jStr("classTime"), d.jStr("classStartAt"))?.let { now >= it } ?: false
        val closed = d.jStr("status") == "CLOSED" || d.jBool("closed")
        val ended = closed || started || PostingRules.subDeadline(d.jStr("classDate"), d.jStr("classStartAt"), now)?.closed == true
        val archived = d.jBool("isArchived") || d.jStr("status") == "ARCHIVED"
        val hold = d.jStr("status") == "HOLD"
        val demo = d.jStr("creatorRole") == "DEMO"
        val confirmed = (d.jInt("confirmedApplicationId") ?: 0) > 0
        private val offer: JSONObject? = d.optJSONObject("myOffer")
        private val offerStatus = offer?.jStr("status")
        val pending = offerStatus in PENDING
        val mine = offerStatus in CONFIRMED
        val hasOffer = offer != null
        val withdrawn = offerStatus == "CANCELED" && offer?.jStr("canceledBy") == "WITHDRAW"
        val canceledAfter = offerStatus == "CANCELED" && offer?.jStr("canceledBy") in CANCELED_AFTER
        val rejected = offerStatus == "REJECTED"
        val reason = offer?.jStr("resultReason")
        val appliedPay = offer?.num("acceptedPay")?.takeIf { it > 0 }
        val effectivePay = offer?.num("effectivePay")?.takeIf { it > 0 } ?: listOfNotNull(appliedPay, pay).maxOrNull()
        val confirmedOther = confirmed && !mine
        val restrictedUntil = d.optJSONObject("myRestriction")?.jStr("restrictedUntil")
        val canRevive = !ended && !archived && !hold && !confirmed && (withdrawn || (rejected && reason in REVIVABLE))
    }

    fun build(d: JSONObject, now: Long, owner: Boolean, pendingOwner: Boolean, applied: Boolean): SubDetailModel {
        val st = Status(d, now)
        val dl = PostingRules.subDeadline(d.jStr("classDate"), d.jStr("classStartAt"), now)
        val genre = d.jStr("genre") ?: d.jStr("field")?.let(SubOptions::fieldLabel)
        val place = d.jStr("address") ?: d.jStr("location") ?: d.jStr("region")
        val closedChip = st.closed || dl?.closed == true
        return SubDetailModel(
            title = d.jStr("title") ?: d.jStr("academy").orEmpty(),
            images = d.jStrings("images").ifEmpty { listOfNotNull(d.jStr("imageUrl") ?: d.jStr("image") ?: com.muyeon.app.ui.cover.DefaultCovers.url(d)) },
            chips = buildList {
                if (!closedChip) deadlineChip(dl, false)?.let(::add)
                genre?.let { add(HeadChip(it, Level.Middle)) }
                PostingLabels.join(SubOptions.scheduleLabel(d.jStr("scheduleType")), SubOptions.classCountLabel(d.num("classCount")))
                    .takeIf { it.isNotEmpty() }?.let { add(HeadChip(it, Level.End)) }
                d.jStr("target")?.let { add(HeadChip(SubOptions.targetLabel(it), Level.End)) }
                if (closedChip) add(closedChip())
                if (pendingOwner) add(HeadChip("인증 대기", Level.End))
            },
            place = PostingLabels.join(d.jStr("academy"), place),
            deadline = deadlineBox(d, d.jStr("classDate"), dl, st.ended || st.archived || st.confirmed, R.string.posting_class_unknown,
                R.string.posting_class_unknown, R.string.posting_class_day, null, showStat = !owner, end = PostingRules.subEnd(d.jStr("classDate"))),
            items = items(d, genre, place, st),
            location = (d.jStr("location") ?: d.jStr("region"))?.let { fallback ->
                val address = d.jStr("address") ?: fallback
                PostingLocation(d.jStr("academy") ?: address, address, null, null)
            },
            hint = hint(st),
            button = button(st, applied),
        )
    }

    private fun items(d: JSONObject, genre: String?, place: String?, st: Status): List<PostingItem> = buildList {
        section(R.string.posting_sec_class)
        field(R.string.posting_f_academy_place, place)
        field(R.string.posting_f_schedule, SubOptions.scheduleLabel(d.jStr("scheduleType")))
        field(R.string.posting_f_class_count, SubOptions.classCountLabel(d.num("classCount")))
        field(R.string.posting_f_class_date, PostingLabels.tbd(d.jStr("classDate")))
        field(R.string.posting_f_class_time, d.jStr("classTime"))
        field(R.string.posting_f_class_field, genre)
        field(R.string.posting_f_class_sub_field, d.jStrings("fields").joinToString(", ") { SubOptions.fieldLabel(it) })
        field(R.string.posting_f_target, d.jStr("target")?.let(SubOptions::targetLabel))
        field(R.string.posting_f_pay, PostingLabels.join(PostingLabels.salary(d.jStr("salary")), d.jStr("pay")))
        payChange(d, st)?.let(::add)
        field(R.string.posting_f_need_career, PostingLabels.careers(d.jStrings("careerLevels")) ?: PostingLabels.career(d.jStr("career")))
        val guide = buildList {
            field(R.string.posting_f_materials, d.jStr("materials") ?: d.jStr("prepare"))
            area(R.string.posting_f_caution, d.jStr("notice") ?: d.jStr("caution"))
            area(R.string.posting_f_class_desc, d.jStr("description") ?: d.jStr("content") ?: d.jStr("desc"))
        }
        if (guide.isNotEmpty()) { section(R.string.posting_sec_guide); addAll(guide) }
    }

    private fun payChange(d: JSONObject, st: Status): PostingItem.PayChange? {
        val history = SubDispatch.payHistoryLines(d)
        val changed = d.jStr("payChangedAt") != null
        val prev = d.num("prevPay")?.takeIf { it > 0 }
        val prevText = d.jStr("prevPayText")
        return when {
            changed && prev != null && st.pay != null && prev != st.pay -> PostingItem.PayChange(
                "타임당 ${SubDispatch.won(prev)}", " → 타임당 ${SubDispatch.won(st.pay)} · ${if (st.pay > prev) "올렸어요" else "내렸어요"}", history)
            changed && prevText != null -> PostingItem.PayChange(prevText, " → 급여가 바뀌었어요", history)
            history.isNotEmpty() -> PostingItem.PayChange(null, null, history)
            else -> null
        }
    }

    /** 하단 버튼 — 내가 확정 → 다른 강사 확정 → 삭제 → 보류 → 마감 → 지원 중 → 취소됨 → 정지 → 지원함 → 지원하기. */
    fun button(s: Status, applied: Boolean): BarButton {
        val pay = s.pay?.let(SubDispatch::won)
        return when {
            s.demo -> BarButton(R.string.posting_demo)
            s.mine && (s.started || s.archived) -> BarButton(R.string.posting_confirmed)
            s.mine -> BarButton(R.string.posting_cancel_apply, BarAction.CANCEL_CONFIRMED)
            s.confirmedOther -> BarButton(R.string.posting_confirmed_other)
            s.archived -> BarButton(R.string.posting_archived)
            s.hold -> BarButton(R.string.posting_hold)
            s.ended -> BarButton(R.string.posting_closed)
            s.dispatch && s.pending -> BarButton(R.string.posting_cancel_apply, BarAction.WITHDRAW)
            s.canceledAfter -> BarButton(R.string.posting_canceled)
            s.dispatch && s.restrictedUntil != null -> BarButton(R.string.posting_restricted)
            (applied || s.pending || s.rejected) && !s.canRevive -> BarButton(R.string.posting_applied)
            s.dispatch && pay != null -> BarButton(if (s.canRevive) R.string.posting_reapply_pay else R.string.posting_apply_pay, BarAction.APPLY, pay)
            s.canRevive -> BarButton(R.string.posting_reapply, BarAction.APPLY)
            else -> BarButton(R.string.posting_apply_resume, BarAction.APPLY)
        }
    }

    /** 보는 사람의 지금 상태 한 문장. */
    private fun stateText(s: Status): Int? = when {
        s.mine && (s.started || s.archived) -> R.string.posting_hint_confirmed
        s.mine -> R.string.posting_hint_confirmed_points
        s.confirmedOther -> R.string.posting_hint_confirmed_other
        s.archived -> R.string.posting_hint_archived
        s.hold -> R.string.posting_hint_hold
        s.ended -> (if (s.rejected) resultText(s.reason) else null) ?: R.string.posting_hint_ended
        s.withdrawn -> R.string.posting_hint_withdrawn
        s.canceledAfter -> R.string.posting_hint_canceled
        s.rejected && s.canRevive -> R.string.posting_hint_reopened
        s.rejected -> resultText(s.reason) ?: R.string.posting_hint_rejected
        else -> null
    }

    private fun resultText(reason: String?): Int? = when (reason) {
        "CONFIRMED_OTHER" -> R.string.posting_result_confirmed_other
        "CLOSED" -> R.string.posting_result_closed
        "EXPIRED" -> R.string.posting_result_expired
        "DELETED" -> R.string.posting_result_deleted
        else -> null
    }

    fun hint(s: Status): SubHint? {
        val state = stateText(s)
        if (!s.dispatch) return state?.takeIf { s.hasOffer || s.archived || s.hold || s.confirmedOther }?.let { SubHint(it) }
        // 아래 버튼과 같은 말이면 두 번 보이지 않게 도움말 이름만.
        if (state == R.string.posting_hint_confirmed_other || state == R.string.posting_hint_confirmed) return SubHint(R.string.posting_hint_dispatch, help = true)
        if (state != null) return SubHint(state, help = true)
        s.restrictedUntil?.let { return SubHint(R.string.posting_hint_restricted, listOf(SubDispatch.kstDateTime(it)), danger = true, help = true) }
        if (!s.pending) return SubHint(R.string.posting_hint_dispatch, help = true)
        val applied = s.appliedPay ?: return SubHint(R.string.posting_hint_pending, help = true)
        val eff = s.effectivePay ?: applied
        val won = SubDispatch.won(applied)
        return when {
            eff > applied -> SubHint(R.string.posting_hint_pending_up, listOf(won, SubDispatch.won(eff)), help = true)
            s.pay != null && s.pay < applied -> SubHint(R.string.posting_hint_pending_down, listOf(won), help = true)
            else -> SubHint(R.string.posting_hint_pending_pay, listOf(won), help = true)
        }
    }

    fun mini(s: JSONObject, now: Long) = MiniPosting(
        s.optInt("id"), s.jStr("title") ?: s.jStr("academy") ?: "대타 모집",
        PostingRules.subDeadline(s.jStr("classDate"), s.jStr("classStartAt"), now),
        PostingLabels.join(s.jStr("academy"), s.jStr("region"),
            listOfNotNull(PostingLabels.tbd(s.jStr("classDate")), s.jStr("classTime")).joinToString(" ")),
    )
}
