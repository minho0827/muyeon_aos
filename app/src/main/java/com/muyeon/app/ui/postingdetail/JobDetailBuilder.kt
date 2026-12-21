package com.muyeon.app.ui.postingdetail

import com.muyeon.app.R
import com.muyeon.app.ui.common.jBool
import com.muyeon.app.ui.common.jDouble
import com.muyeon.app.ui.common.jInt
import com.muyeon.app.ui.common.jObjects
import com.muyeon.app.ui.common.jStr
import com.muyeon.app.ui.common.jStrings
import com.muyeon.app.ui.jobposting.SubOptions
import com.muyeon.app.ui.theme.CategoryColors.Level
import org.json.JSONObject

/** 채용 공고 JSON → 화면 값(웹 JobDetail 과 같은 항목·순서·빈값 숨김). 화면·시계 없는 순수 함수. */
internal object JobDetailBuilder {
    fun build(d: JSONObject, now: Long, pendingOwner: Boolean): JobDetailModel {
        val det = d.details()
        val dl = PostingRules.deadline(det.jStr("deadline"), now)
        val statusClosed = d.jStr("status") == "CLOSED"
        val closed = statusClosed || dl?.closed == true
        val demo = isDemo(d)
        val membership = d.jBool("profileMembershipActive")
        val detailImages = d.jStrings("detailImages")
        // ★ 12-17 글 · 사진 블록 — 있으면 쓴 순서 그대로(상세 설명 칸 대신). 없으면 예전 모양.
        val blocks = com.muyeon.app.ui.blocks.ContentBlocks.fromServer(d.opt("contentBlocks") ?: det.opt("contentBlocks"))
        return JobDetailModel(
            title = d.jStr("title").orEmpty(),
            images = (listOfNotNull(d.jStr("imageUrl")) + d.jStrings("images") + listOfNotNull(d.jStr("image"))).distinct(),
            chips = buildList {
                deadlineChip(dl, closed)?.let(::add)
                if (dl == null && statusClosed) add(closedChip())
                d.jStr("genre")?.let { add(HeadChip(it, Level.High)) }
                d.jStr("job")?.let { add(HeadChip(it, Level.Middle)) }
                d.jStr("region")?.let { add(HeadChip(it, Level.End)) }
                if (demo) add(HeadChip("공고 예시", Level.High))
                if (pendingOwner) add(HeadChip("인증 대기", Level.End))
            },
            summary = PostingLabels.join(d.jStr("job"), d.jStr("region"), PostingLabels.careers(d.jStrings("careerLevels"))),
            academy = d.jStr("academy"),
            academyId = d.jInt("authorId"),
            representative = d.jStr("representativeLabel"),
            deadline = deadlineBox(d, det.jStr("deadline"), dl, closed, R.string.posting_deadline_open, R.string.posting_deadline_unknown,
                R.string.posting_deadline_end, det.jStr("applyMethod"), showStat = true),
            body = when {
                blocks != null -> JobBody.Blocks(items(d, det, withDesc = false), blocks, membership)
                // ★ 2026-12-21 멤버십 정리 — 사진형 상세컷은 멤버십과 상관없이 '상세컷이 있으면' 보인다(서버도 늘 true).
                d.jStr("detailType") == "IMAGE" && detailImages.isNotEmpty() -> JobBody.Images(detailImages)
                membership -> JobBody.Membership(items(d, det))
                else -> JobBody.Fields(items(d, det))
            },
            location = location(d, det),
            closed = closed,
            demo = demo,
        )
    }

    fun isDemo(d: JSONObject) = d.details().let { it.jBool("isDemoPosting") || it.jBool("viewOnly") }

    fun button(m: JobDetailModel, applied: Boolean) = when {
        m.closed -> BarButton(R.string.posting_closed)
        m.demo -> BarButton(R.string.posting_demo)
        applied -> BarButton(R.string.posting_applied)
        else -> BarButton(R.string.posting_apply_resume, BarAction.APPLY)
    }

    private fun items(d: JSONObject, det: JSONObject, withDesc: Boolean = true): List<PostingItem> {
        val salary = PostingLabels.salary(d.jStr("salary"))
        val pay = d.jStr("pay")
        val pref = det.optJSONObject("preferences") ?: JSONObject()
        val prefs = listOfNotNull(
            "예고 출신 우대".takeIf { pref.jBool("artHigh") },
            ("대학 졸업 우대" + pref.jStr("universityName")?.let { " ($it)" }.orEmpty()).takeIf { pref.jBool("university") },
            "무용단 출신 우대".takeIf { pref.jBool("company") },
            pref.jStrings("fields").takeIf { it.isNotEmpty() }?.joinToString(", ", "지도분야: ") { SubOptions.fieldLabel(it) },
            "자격증 필수".takeIf { pref.jBool("certRequired") },
            "영상 포트폴리오 필수".takeIf { pref.jBool("videoRequired") },
            pref.jStr("note"),
        )
        return buildList {
            section(R.string.posting_sec_recruit)
            field(R.string.posting_f_genre, d.jStr("genre"))
            field(R.string.posting_f_job, d.jStr("job"))
            field(R.string.posting_f_worktime, "${d.jStr("days").orEmpty()} ${d.jStr("time").orEmpty()}".trim())
            field(R.string.posting_f_pay, if (salary != null && pay != null) "$salary ($pay)" else salary ?: pay)
            field(R.string.posting_f_career, PostingLabels.join(PostingLabels.careers(d.jStrings("careerLevels")), d.jStr("careerText")))
            field(R.string.posting_f_conditions, d.jStrings("conditions").joinToString(", "))
            field(R.string.posting_f_employment, PostingLabels.employment(det.jStr("employment")))
            field(R.string.posting_f_target, det.jStr("target")?.let(SubOptions::targetLabel))
            field(R.string.posting_f_headcount, (det.jInt("headcount") ?: d.jInt("headcount"))?.takeIf { it > 0 }?.let { "${it}명" })
            field(R.string.posting_f_deadline, deadlineText(det.jStr("deadline")))
            field(R.string.posting_f_apply_method, det.jStr("applyMethod"))
            field(R.string.posting_f_address, det.jStr("address"))
            field(R.string.posting_f_subway, det.jStr("subway"))
            area(R.string.posting_f_preference, prefs.joinToString("\n"))
            if (withDesc) area(R.string.posting_f_desc, d.jStr("description") ?: d.jStr("desc"))
        }
    }

    private fun deadlineText(v: String?) = when {
        v.isNullOrBlank() -> "마감일 미정"
        v.trim() == "-" -> PostingRules.OPEN_JOB
        else -> v
    }

    /** 지도 — 서버 좌표·주소가 먼저, 없으면 상세 주소 → 지역 글자. */
    private fun location(d: JSONObject, det: JSONObject): PostingLocation? {
        val loc = d.optJSONObject("location")
        val address = loc?.jStr("address") ?: det.jStr("address") ?: d.jStr("region") ?: return null
        val name = loc?.jStr("name") ?: d.jStr("academy") ?: address
        return PostingLocation(name, address, loc?.jDouble("lat"), loc?.jDouble("lng"))
    }

    /** 학원 요약 + 같은 학원의 다른 공고(최대 3). */
    fun academy(a: JSONObject, academyId: Int, postingId: Int, fallbackName: String?): AcademySummary = AcademySummary(
        id = academyId,
        name = a.jStr("academyName") ?: fallbackName,
        image = a.jStr("image"),
        sub = PostingLabels.join(a.jStr("representativeLabel"), *a.jStrings("academyGenres").toTypedArray()),
        address = a.jStr("academyAddress") ?: a.jStr("region"),
        jobs = a.optJSONArray("openJobs")?.jObjects().orEmpty().filter { it.optInt("id") != postingId }.take(MAX_ACADEMY_JOBS)
            .map { MiniPosting(it.optInt("id"), it.jStr("title") ?: DEFAULT_TITLE, null, PostingLabels.join(it.jStr("genre"), it.jStr("region"))) },
    )

    fun mini(j: JSONObject, now: Long) = MiniPosting(
        j.optInt("id"), j.jStr("title") ?: DEFAULT_TITLE,
        PostingRules.deadline(j.details().jStr("deadline") ?: j.jStr("deadline"), now),
        PostingLabels.join(j.jStr("academy"), j.jStr("region"), PostingLabels.salary(j.jStr("salary")) ?: j.jStr("pay")),
    )

    private const val MAX_ACADEMY_JOBS = 3
    private const val DEFAULT_TITLE = "강사 모집"
}

// 세 종류가 같이 쓰는 조각.
internal fun JSONObject.details(): JSONObject = optJSONObject("details") ?: JSONObject()
internal fun MutableList<PostingItem>.section(title: Int) { add(PostingItem.Section(title)) }
internal fun MutableList<PostingItem>.field(label: Int, value: String?) { if (!value.isNullOrBlank()) add(PostingItem.Field(label, value)) }
internal fun MutableList<PostingItem>.area(label: Int, value: String?) { if (!value.isNullOrBlank()) add(PostingItem.Area(label, value)) }

internal fun closedChip() = HeadChip(PostingRules.CLOSED, Level.End)
internal fun deadlineChip(dl: DeadlineInfo?, closed: Boolean): HeadChip? {
    val label = dl?.label ?: return null
    return when {
        closed -> closedChip()
        dl.urgent -> HeadChip(label, Level.VeryHigh)
        else -> HeadChip(label, Level.High)
    }
}

/** 접수 기간 상자. [end] 를 따로 주면 그 날짜가 끝(대타 기간 수업의 마지막 날). */
internal fun deadlineBox(
    d: JSONObject, deadline: String?, info: DeadlineInfo?, closed: Boolean,
    openRes: Int, emptyRes: Int, endLabel: Int, applyMethod: String?, showStat: Boolean,
    end: java.time.LocalDate? = PostingRules.parseYmd(deadline),
): DeadlineBox {
    val blank = deadline.isNullOrBlank()
    val open = deadline?.trim() == "-"
    val stat = d.optJSONObject("applicantStat")?.takeIf { showStat }
    return DeadlineBox(
        start = PostingRules.dotDate(d.jStr("createdAt")),
        end = end?.let(PostingRules::dot), endRes = openRes.takeIf { open }, endLabel = endLabel,
        state = when {
            closed || info?.closed == true -> DeadlineState.Closed
            open -> DeadlineState.Open(openRes)
            blank -> DeadlineState.Empty(emptyRes)
            end != null -> DeadlineState.Counting(end, info?.urgent == true)
            else -> DeadlineState.Unknown
        },
        applyMethod = applyMethod,
        applicants = when {
            stat == null -> null
            stat.jBool("few") -> ApplicantStat.Few
            else -> stat.jInt("count")?.let(ApplicantStat::Count)
        },
    )
}
