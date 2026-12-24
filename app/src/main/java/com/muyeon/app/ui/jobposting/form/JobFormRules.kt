package com.muyeon.app.ui.jobposting.form

import com.muyeon.app.ui.common.aiList
import com.muyeon.app.ui.common.aiText
import com.muyeon.app.ui.jobposting.JobForm
import com.muyeon.app.ui.jobposting.JobFormOptions
import com.muyeon.app.ui.postingai.PostingAiContext
import com.muyeon.app.ui.postingai.PostingFact
import com.muyeon.app.ui.resume.ResumeOptions
import org.json.JSONObject

/** ★ 2026-12-24 채용공고 한 페이지 — 화면 없는 규칙(시험 대상). */

/** 자동 제목 재료 — "성인 발레"(대상 + 장르). 장르가 없으면 빈 글자. */
internal fun JobForm.autoTitleHead(): String =
    genre?.let { g -> listOfNotNull(ResumeOptions.classTargets.firstOrNull { it.first == target }?.second, g).joinToString(" ") }.orEmpty()

/** 제목이 비었거나 직전 자동 제목 그대로일 때만 새 자동 제목으로(직접 쓴 제목은 건드리지 않는다). */
internal fun autoTitled(before: JobForm, after: JobForm, title: (String) -> String): JobForm {
    val old = before.autoTitleHead().let { if (it.isEmpty()) "" else title(it) }
    val now = after.autoTitleHead().let { if (it.isEmpty()) "" else title(it) }
    val typed = after.title != before.title
    return if (!typed && old != now && (after.title.isBlank() || after.title == old)) after.copy(title = now) else after
}

/** 사진 한 줄 — 첫 장 = 대표(imageUrl), 나머지 = images. 줄을 건드리기 전에는 저장된 값을 바꾸지 않는다. */
internal val JobForm.photos: List<String> get() = (listOfNotNull(imageUrl?.takeIf { it.isNotBlank() }) + images.orEmpty()).distinct()
internal fun JobForm.withPhotos(list: List<String>): JobForm = copy(imageUrl = list.firstOrNull(), images = list.drop(1).ifEmpty { null })

/** 추가 작성 칸 중 채운 칸 수. */
internal fun JobForm.moreCount(): Int = listOf(
    !subway.isNullOrBlank(), headcount != null, !careerLevels.isNullOrEmpty(), !careerText.isNullOrBlank(),
    pref.toJson() != null, !applyMethod.isNullOrBlank(), !pay.isNullOrBlank(),
).count { it }

/** 새 공고 — 학원 프로필에 저장된 이름 · 주소로 빈 칸만 채운다(필수 칸을 매번 다시 쓰지 않게). */
internal fun JobForm.withAcademy(p: com.muyeon.domain.model.academy.AcademyProfileForm): JobForm {
    val named = if (academy.isNullOrBlank() && p.academyName.isNotBlank()) copy(academy = p.academyName.trim()) else this
    return if (address.isNullOrBlank() && p.academyAddress.isNotBlank())
        named.copy(address = p.academyAddress.trim(), lat = p.academyLat, lng = p.academyLng, addressDetail = addressDetail?.takeIf { it.isNotBlank() } ?: p.academyAddressDetail.trim().ifEmpty { null })
    else named
}

/** 기기 임시 보관 ↔ 폼 — 서버 응답 모양(일부 칸은 details 안)으로 저장해 같은 읽기를 쓴다. */
internal fun JobForm.toLocalJson(): JSONObject = toJson(isEdit = true).let { o -> o.put("details", JSONObject(o.toString())) }
internal fun jobFormFromLocal(o: JSONObject): JobForm = JobForm.from(o).withBlocks()

/** AI 가 쓴 글 넣기 — 본문 글만 바꾸고 본문 사진은 뒤에 그대로. 제목은 [ownTitle](직접 쓴 제목)이 아니면 바꾼다. */
internal fun JobForm.withAiText(aiTitle: String, text: String, ownTitle: Boolean): JobForm {
    val pics = blocks.orEmpty().filterIsInstance<com.muyeon.app.ui.blocks.ContentBlock.Image>()
    val next = com.muyeon.app.ui.blocks.ContentBlocks.ensureTail(listOf(com.muyeon.app.ui.blocks.ContentBlocks.text(text)) + pics)
    return setBlocks(next).copy(title = if (ownTitle || aiTitle.isBlank()) title else aiTitle)
}

/** AI 재료 — 이미 고른 값(보이는 글자). 칩은 장르 · 대상 · 모집 분야로 거른다. */
internal fun JobForm.aiContext(): PostingAiContext {
    fun MutableList<PostingFact>.put(label: String, v: String?) { v?.trim()?.takeIf { it.isNotEmpty() }?.let { add(PostingFact(label, it)) } }
    val facts = buildList {
        put("장르", genre)
        put("수업 대상", ResumeOptions.classTargets.firstOrNull { it.first == target }?.second)
        put("모집 분야", fields.orEmpty().joinToString(", ") { ResumeOptions.fieldLabel(it) })
        put("근무 지역", region); put("근무 요일", days); put("근무 시간", time)
        put("급여(시급)", JobFormOptions.salaryLabel(salary)); put("급여 설명", pay)
        put("고용 형태", JobFormOptions.employmentLabel(employment))
        put("마감", if (deadline == "-") "상시 모집" else deadline)
        put("모집 인원", headcount?.let { "${it}명" }); put("허용 경력", JobFormOptions.careerLevelsLabel(careerLevels)); put("가까운 역", subway)
    }
    return PostingAiContext(genre, listOfNotNull(target) + fields.orEmpty(), facts, description.orEmpty())
}

/** "HH:MM ~ HH:MM" ↔ 시작 · 끝(한쪽만 골라도 남는다). */
internal fun timeSides(value: String?): Pair<String?, String?> {
    val p = value.orEmpty().split("~").map { it.trim() }
    fun at(i: Int) = p.getOrNull(i)?.takeIf { Regex("^\\d{2}:\\d{2}$").matches(it) }
    return at(0) to at(1)
}
internal fun timeText(start: String?, end: String?): String? =
    if (start == null && end == null) null else "${start.orEmpty()} ~ ${end.orEmpty()}".trim()

/**
 * ★ 2026-11-02 AI 지도 분야 코드 → 앱 칩 코드.
 *  ★ 2026-11-07 앱 칩(ResumeOptions.teachingFields)을 서버·웹·iOS 와 같은 새 코드(BASIC…OTHER)로 바꿔 AI 코드를 그대로 받는다.
 *  옛 코드로 온 값만 뜻이 같은 새 코드로 옮긴다(애매한 유아·초등·한국무용 등은 버림).
 */
private val AI_FIELD_TO_APP_CHIP = mapOf(
    "BALLET_ADULT" to "HOBBY",
    "BALLET_MAJOR" to "MAJOR",
    "BALLET_EXAM" to "EXAM",
)

private fun mapAiTeachingFields(codes: List<String>): List<String> =
    codes.map { it.uppercase() }
        .mapNotNull { c -> AI_FIELD_TO_APP_CHIP[c] ?: c.takeIf { code -> ResumeOptions.teachingFields.any { it.first == code } } }
        .distinct()

/**
 * ★ 2026-11-02 AI draft → 위저드 폼. 웹 JobCreate.applyAiAutofill 과 같은 규칙(빈 값은 기존 유지).
 *  ★ 비어 있는 칸만 채운다 — 사용자가 이미 적거나 고른 값은 덮지 않는다(위저드는 새 공고 전용이라 대개 비어 있다).
 *  선택지 칸은 이 화면 칩에 있는 값만 받는다 — 칩에 없는 값이 들어가면 화면엔 안 보이는데 저장만 된다.
 */
internal fun applyJobAiDraft(f: JobForm, d: org.json.JSONObject): JobForm {
    fun <T> pick(v: String?, opts: List<Pair<String, T>>) = v?.takeIf { c -> opts.any { it.first == c } }
    fun String?.empty() = this.isNullOrBlank()
    fun List<*>?.empty() = this.isNullOrEmpty()
    val genre = d.aiText("genre")?.takeIf { it in JobFormOptions.genres }
    val days = d.aiList("workDays").toSet().let { set -> JobFormOptions.weekDays.filter { it in set } }
    val careers = d.aiList("careerLevels").filter { c -> JobFormOptions.careerLevels.any { it.first == c } }
        .let { if ("ANY" in it) listOf("ANY") else it }
    // ★ 12-24 사진에서 읽은 수업 분야 = 모집 분야(필수 버튼). 예전엔 우대 분야로 들어가 버튼이 비어 있었다.
    val teachFields = mapAiTeachingFields(d.aiList("fields"))
    val headcount = d.aiText("headcount")?.let { Regex("\\d+").find(it)?.value?.toIntOrNull() }?.takeIf { it > 0 }
    val deadline = d.aiText("deadline")?.takeIf { it == "-" || Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(it) }
    val note = d.aiText("preferred")
    return f.copy(
        title = if (f.title.isBlank()) d.aiText("title") ?: f.title else f.title,
        academy = if (f.academy.empty()) d.aiText("academy") ?: f.academy else f.academy,
        fields = if (f.fields.empty()) teachFields.ifEmpty { null } ?: f.fields else f.fields,
        genre = if (f.genre.empty()) genre ?: f.genre else f.genre,
        days = if (f.days.empty()) days.takeIf { it.isNotEmpty() }?.joinToString("·") ?: f.days else f.days,
        time = if (f.time.empty()) d.aiText("workTime")?.let(::parseAiTimeRange) ?: f.time else f.time,
        salary = if (f.salary.empty()) pick(d.aiText("salary"), JobFormOptions.salaryRanges) ?: f.salary else f.salary,
        pay = if (f.pay.empty()) d.aiText("pay") ?: f.pay else f.pay,
        careerLevels = if (f.careerLevels.empty()) careers.ifEmpty { null } ?: f.careerLevels else f.careerLevels,
        employment = if (f.employment.empty()) pick(d.aiText("employment"), JobFormOptions.employments) ?: f.employment else f.employment,
        target = if (f.target.empty()) pick(d.aiText("target"), ResumeOptions.classTargets) ?: f.target else f.target,
        headcount = f.headcount ?: headcount,
        deadline = if (f.deadline.empty()) deadline ?: f.deadline else f.deadline,
        address = if (f.address.empty()) d.aiText("address") ?: f.address else f.address,
        applyMethod = if (f.applyMethod.empty()) d.aiText("applyMethod")?.take(APPLY_METHOD_MAX) ?: f.applyMethod else f.applyMethod,
        description = if (f.description.empty()) d.aiText("description") ?: f.description else f.description,
        pref = f.pref.copy(
            note = if (f.pref.note.empty()) note ?: f.pref.note else f.pref.note,
        ),
    )
}

/**
 * ★ 2026-11-10 레슨 요청 미리 채우기 — job { form{title,genre,target,region,regionCode,workTime,desc}, workDays[], fields[] } → 빈 칸만.
 *  iOS applyRecruitPrefill 과 같다: AI 초안 규칙(허용 코드만·빈 칸만)을 쓰고, 모집 분야(fields)·지역은 따로 채운다.
 *  모집 분야는 job.fields(요청 쪽 값)를 쓴다.
 */
internal fun applyRecruitPrefill(f: JobForm, job: org.json.JSONObject): JobForm {
    val src = job.optJSONObject("form") ?: org.json.JSONObject()
    val d = org.json.JSONObject(src.toString())
    if (!d.has("description") && d.has("desc")) d.put("description", d.opt("desc"))
    job.optJSONArray("workDays")?.let { d.put("workDays", it) }
    d.remove("fields")
    var out = applyJobAiDraft(f, d)
    if (out.fields.isNullOrEmpty()) {
        val fields = job.aiList("fields").filter { c -> com.muyeon.app.ui.resume.ResumeOptions.teachingFields.any { it.first == c } }
        if (fields.isNotEmpty()) out = out.copy(fields = fields)
    }
    if (out.region.isNullOrBlank()) {
        d.aiText("region")?.let { out = out.copy(region = it, regionCode = d.aiText("regionCode")) }
    }
    return out
}

/**
 * ★ 2026-11-02 근무 시간 원문 → 시간 선택 칸 형식 "HH:MM ~ HH:MM"(5분 단위).
 *  "14:00~22:00", "14시~22시 30분", "오후 2시 ~ 10시", "14~22시" 를 읽는다. 못 읽으면 null(기존 값 유지) —
 *  자유 문장을 그대로 넣으면 선택 칸엔 안 보이는데 저장만 된다.
 */
private fun parseAiTimeRange(raw: String): String? {
    val sides = raw.split('~', '-', '–', '∼', '〜').map { it.trim() }.filter { it.isNotEmpty() }
    if (sides.size != 2) return null
    val re = Regex("(오전|오후)?\\s*(\\d{1,2})\\s*(?:[:시]\\s*(\\d{1,2})?)?")
    var pm = false
    val times = sides.map { side ->
        val m = re.find(side) ?: return null
        val ampm = m.groupValues[1]
        if (ampm == "오후") pm = true else if (ampm == "오전") pm = false
        var h = m.groupValues[2].toIntOrNull() ?: return null
        val min = m.groupValues[3].toIntOrNull() ?: 0
        // '오후 2시 ~ 10시' 처럼 뒤쪽 오전/오후가 생략되면 앞쪽을 따른다.
        if (pm && h < 12) h += 12
        if (h > 23 || min > 59) return null
        "%02d:%02d".format(h, min - min % 5)
    }
    return "${times[0]} ~ ${times[1]}"
}

/** 지원 방법 최대 길이 — 서버 CreateJobDto.applyMethod @MaxLength(200). */
internal const val APPLY_METHOD_MAX = 200

