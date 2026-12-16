package com.muyeon.app.ui.postingdetail

import com.muyeon.app.R
import com.muyeon.app.ui.common.jBool
import com.muyeon.app.ui.common.jInt
import com.muyeon.app.ui.common.jStr
import com.muyeon.app.ui.common.jStrings
import com.muyeon.app.ui.theme.CategoryColors.Level
import org.json.JSONObject

/** 공연 공고 JSON → 화면 값(웹 CastingDetail). */
internal object CastingDetailBuilder {
    fun build(c: JSONObject, now: Long, owner: Boolean): CastingDetailModel {
        val d = c.details()
        val dl = PostingRules.deadline(d.jStr("deadline"), now, openLabel = null)
        val closed = c.jStr("status") == "CLOSED" || dl?.closed == true
        return CastingDetailModel(
            title = c.jStr("title").orEmpty(),
            images = c.jStrings("images").ifEmpty { listOfNotNull(c.jStr("image") ?: c.jStr("imageUrl") ?: com.muyeon.app.ui.cover.DefaultCovers.url(c)) },
            chips = buildList {
                if (closed) add(closedChip()) else deadlineChip(dl, false)?.let(::add)
                c.jStr("genre")?.let { add(HeadChip(it, Level.Row)) }
                c.jStr("role")?.let { add(HeadChip(it, Level.Middle)) }
                if (c.jBool("videoRequired")) add(HeadChip("영상 필수", Level.High))
            },
            team = c.jStr("team"),
            deadline = deadlineBox(c, d.jStr("deadline"), dl, closed, R.string.posting_deadline_none, R.string.posting_deadline_unknown,
                R.string.posting_deadline_end, d.jStr("applyMethod"), showStat = !owner),
            items = items(c, d),
            externalUrl = externalUrl(c),
            closed = closed,
        )
    }

    private fun isExternal(c: JSONObject) = c.details().jStr("source") == "WEB"
    private fun externalUrl(c: JSONObject): String? = c.details().takeIf { isExternal(c) }?.let { it.jStr("applyUrl") ?: it.jStr("sourceUrl") }

    /** 마감 → 원문(웹 공고) → 지원함 → 지원하기. */
    fun button(c: JSONObject, m: CastingDetailModel, applied: Boolean): BarButton = when {
        m.closed -> BarButton(R.string.posting_closed)
        isExternal(c) && m.externalUrl == null -> BarButton(R.string.posting_no_source)
        isExternal(c) -> BarButton(if (c.details().jStr("applyUrl") != null) R.string.posting_apply_source else R.string.posting_open_source, BarAction.OPEN_LINK)
        applied -> BarButton(R.string.posting_applied)
        else -> BarButton(R.string.posting_apply_resume, BarAction.APPLY)
    }

    private fun items(c: JSONObject, d: JSONObject): List<PostingItem> = buildList {
        val external = isExternal(c)
        val role = c.jStr("role").orEmpty()
        val headcount = c.jInt("headcount") ?: 0
        val req = d.optJSONObject("requirements") ?: JSONObject()
        section(R.string.posting_sec_show)
        field(R.string.posting_f_genre, c.jStr("genre"))
        field(R.string.posting_f_show_date, PostingLabels.tbd(c.jStr("schedule")))
        field(R.string.posting_f_rehearsal, PostingLabels.tbd(d.jStr("rehearsal")))
        field(R.string.posting_f_place, c.jStr("place"))
        field(R.string.posting_f_deadline, d.jStr("deadline")?.trim()?.takeIf { it.isNotEmpty() && it != "-" } ?: "마감일 없음")

        section(R.string.posting_sec_condition)
        field(R.string.posting_f_role, if (headcount > 0) "$role ${headcount}명".trim() else PostingLabels.join(role, "인원 미정"))
        field(R.string.posting_f_body, PostingLabels.join(c.jStr("gender"), d.jStr("age"), c.jStr("height")))
        field(R.string.posting_f_major, d.jStr("major"))
        field(R.string.posting_f_award, if (c.jBool("awardPreferred")) "예" else "아니오")
        field(R.string.posting_f_video, if (c.jBool("videoRequired")) "필수" else "선택")
        field(R.string.posting_f_submit, listOfNotNull(
            "영상".takeIf { req.jBool("video") }, "프로필 사진".takeIf { req.jBool("photo") }, "수상경력".takeIf { req.jBool("award") },
            "공연경력".takeIf { req.jBool("career") }, "자기소개".takeIf { req.jBool("intro") },
        ).joinToString(", "))

        val cost = buildList {
            field(R.string.posting_f_fee, PostingLabels.castingFee(d.jStr("feeRange"), d.jStr("fee")))
            field(R.string.posting_f_rehearsal_fee, "지급".takeIf { paid(d, "rehearsalFee") })
            field(R.string.posting_f_transport_fee, "지급".takeIf { paid(d, "transportFee") })
        }
        if (cost.isNotEmpty()) { section(R.string.posting_sec_cost); addAll(cost) }

        area(R.string.posting_f_desc, c.jStr("description") ?: c.jStr("desc"))
        if (external) area(R.string.posting_f_summary, d.jStr("summary"))
        field(R.string.posting_f_apply_method, d.jStr("applyMethod"))
        field(R.string.posting_f_contact, d.jStr("contact"))

        if (external) {
            section(R.string.posting_sec_source)
            field(R.string.posting_f_source, d.jStr("sourceName"))
            field(R.string.posting_f_collected, d.jStr("collectedAt"))
            d.jStr("sourceUrl")?.let { add(PostingItem.Link(R.string.posting_f_source_link, R.string.posting_open_source_link, it)) }
            d.jStr("applyUrl")?.let { add(PostingItem.Link(R.string.posting_f_apply_link, R.string.posting_open_apply_link, it)) }
            add(PostingItem.Note(R.string.posting_source_note))
        }
    }

    /** 켜짐(true) 또는 글자가 들어 있으면 지급. */
    private fun paid(d: JSONObject, key: String): Boolean = d.jStr(key)?.let { it != "false" && it != "0" } ?: false

    fun mini(c: JSONObject, now: Long) = MiniPosting(
        c.optInt("id"), c.jStr("title") ?: "공연 캐스팅",
        PostingRules.deadline(c.details().jStr("deadline") ?: c.jStr("deadline"), now, openLabel = null),
        PostingLabels.join(c.jStr("team"), c.jStr("role"), c.jStr("genre")),
    )
}
