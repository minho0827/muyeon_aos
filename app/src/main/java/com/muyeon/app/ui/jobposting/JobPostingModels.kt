package com.muyeon.app.ui.jobposting

import com.muyeon.app.ui.cover.putCover
import com.muyeon.app.BuildConfig
import com.muyeon.app.ui.quote.boolOrNull
import com.muyeon.app.ui.quote.intOrNull
import com.muyeon.app.ui.quote.map
import com.muyeon.app.ui.quote.stringList
import com.muyeon.app.ui.quote.stringOrNull
import com.muyeon.app.ui.resume.ResumeOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * 채용 공고 — iOS `JobPosting/JobPostingModels.swift` 1:1.
 *  공고 종류 3종(JOB 채용 / SUB 대타 / CASTING 공연)을 하나의 목록에서 관리한다.
 */
data class MyPosting(
    val kind: String,      // JOB | SUB | CASTING
    val id: Int,
    val title: String?,
    val status: String?,   // OPEN | CLOSED | HOLD | DRAFT
    val genre: String?,
    val region: String?,
    val fields: List<String>?,
    val days: String?,
    val target: String?,
    val deadline: String?,
    val applicants: Int?,
    val views: Int?,
    val updatedAt: String?,
    val createdAt: String?,
    // 본인 전용 작성값 원본(서버 postingCard.preview) — 상세 화면을 GET 응답 전에 바로 그린다(2026-10-04).
    val preview: JSONObject? = null,
    // 인증 대기(비공개) 공고 — 서버는 status=OPEN 이지만 인증 승인 전까지 작성자에게만 보인다.
    //  '채용중'으로 보이면 오해하므로 '인증 대기'로 표시하고 보류·마감 동작을 숨긴다(iOS 와 동일).
    val pendingVerification: Boolean = false,
    val hiddenByRole: String? = null,
    /** ★ 2026-12-17 포인트 3차 끌어올리기 — 스위치 꺼짐(칸 없음)이면 null. */
    val bump: com.muyeon.app.ui.jobposting.bump.PostingBump? = null,
    /** ★ 2026-12-17 공고 반려(운영 검수) — 반려가 아니면 null. */
    val reject: com.muyeon.app.ui.jobposting.bump.PostingReject? = null,
    /** ★ 2026-12-18 파워 공고(채용만) — 스위치 꺼짐(칸 없음)이면 null. */
    val power: com.muyeon.app.ui.jobposting.power.PostingPower? = null,
) {
    /** kind 가 달라도 id 가 겹칠 수 있어 목록 key 는 조합. */
    val uid: String get() = "$kind-$id"

    /**
     * D-day — OPEN + 마감일이 있을 때만. "-"(미정)은 null. 인증 대기 공고는 아직 모집 전이라 표시하지 않는다.
     *  마감일(KST) 당일 = 0(오늘 마감), 전날 = 1, 지남 = 음수. 서버는 마감일 KST 하루가 끝난 뒤 마감한다.
     */
    val dday: Int?
        get() {
            if (status != "OPEN" || pendingVerification) return null
            return ddayOf(deadline)
        }

    /** 카드 서브라인 — 모집분야(최대 2) 또는 장르 + 요일. */
    val subLine: String
        get() {
            val parts = mutableListOf<String>()
            val fs = fields
            if (!fs.isNullOrEmpty()) parts.add(fs.take(2).joinToString(", ") { ResumeOptions.fieldLabel(it) })
            else genre?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }
            days?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }
            return parts.joinToString(" · ")
        }

    companion object {
        private val KST: ZoneId = ZoneId.of("Asia/Seoul")

        /** 'YYYY-MM-DD' 마감일과 오늘(KST) 사이 달력 일수. 형식이 틀리거나 "-"면 null. */
        fun ddayOf(deadline: String?, today: LocalDate = LocalDate.now(KST)): Int? {
            val d = deadline ?: return null
            if (d == "-" || d.length < 10) return null
            val due = runCatching { LocalDate.parse(d.take(10)) }.getOrNull() ?: return null
            return ChronoUnit.DAYS.between(today, due).toInt()
        }

        fun from(o: JSONObject) = MyPosting(
            o.optString("kind").ifEmpty { "JOB" }, o.optInt("id"),
            o.stringOrNull("title"), o.stringOrNull("status"), o.stringOrNull("genre"),
            o.stringOrNull("region"), o.stringList("fields"), o.stringOrNull("days"),
            o.stringOrNull("target"), o.stringOrNull("deadline"),
            o.intOrNull("applicants"), o.intOrNull("views"),
            o.stringOrNull("updatedAt"), o.stringOrNull("createdAt"),
            o.optJSONObject("preview"),
            pendingVerification = o.optBoolean("pendingVerification", false),
            hiddenByRole = o.stringOrNull("hiddenByRole"),
            bump = com.muyeon.app.ui.jobposting.bump.PostingBump.from(o),
            reject = com.muyeon.app.ui.jobposting.bump.PostingReject.from(o),
            power = com.muyeon.app.ui.jobposting.power.PostingPower.from(o),
        )
    }
}

object JobPostingOptions {
    val kindLabel = mapOf("JOB" to "채용", "SUB" to "대타", "CASTING" to "공연")
    const val PENDING_LABEL = "인증 대기"

    fun statusLabel(s: String?): String = when (s) {
        "OPEN" -> "채용중"
        "CLOSED" -> "마감"
        "HOLD" -> "보류"
        "DRAFT" -> "임시저장"
        else -> ""
    }

    fun statusPriority(status: String?): Int = when (status) {
        "OPEN" -> 0
        "HOLD" -> 1
        "CLOSED" -> 2
        else -> 3
    }

    val tabs = listOf("ALL" to "전체", "OPEN" to "채용중", "HOLD" to "보류", "CLOSED" to "마감")
}

/** 등록 폼 옵션 — 웹 jobOptions/subOptions 와 **값 계약**. */
object JobFormOptions {
    val genres = listOf("발레", "한국무용", "현대무용", "실용무용", "뮤지컬", "바레", "발레핏", "필라테스") // ★ 12-24 웹 · AI 와 같게 뮤지컬 추가
    // ANY(상관없음)는 채용공고 허용 경력 전용 — 고르면 다른 경력은 해제된다(iOS·웹과 동일).
    val careerLevels = listOf(
        "ANY" to "상관없음", "NEW" to "신입", "Y1_3" to "1~3년", "Y3_5" to "3~5년", "Y5_10" to "5~10년", "Y10" to "10년 이상",
    )
    val salaryRanges = listOf(
        "W1_2" to "1만~2만원", "W2_3" to "2만~3만원", "W3_4" to "3만~4만원",
        "W4_5" to "4만~5만원", "W5_6" to "5만~6만원", "W6_8" to "6만~8만원", "W8_UP" to "8만원 이상", "NEGOTIABLE" to "추후 협의",
    )
    val employments = listOf(
        "FULLTIME" to "정규직", "CONTRACT" to "계약직", "PARTTIME" to "파트타임", "FREELANCE" to "프리랜서",
    )
    val weekDays = listOf("월", "화", "수", "목", "금", "토", "일")
    // 모집분야·수업대상은 ResumeOptions.teachingFields / classTargets 재사용

    // ── 코드 → 표시 문구 (iOS JobFormOptions 와 같은 규칙) ──
    fun salaryLabel(v: String?): String =
        v?.let { code -> salaryRanges.firstOrNull { it.first == code }?.second } ?: ""

    fun employmentLabel(v: String?): String =
        v?.let { code -> employments.firstOrNull { it.first == code }?.second } ?: ""

    fun careerLevelLabel(v: String): String =
        careerLevels.firstOrNull { it.first == v }?.second ?: v

    fun careerLevelsLabel(list: List<String>?): String =
        (list ?: emptyList()).joinToString(", ") { careerLevelLabel(it) }
}

/** 등록 폼 — 서버 create/update payload 와 키 일치. */
data class JobForm(
    var title: String = "",
    var academy: String? = null,
    var genre: String? = null,
    var region: String? = null,
    var regionCode: String? = null,
    var fields: List<String>? = null,
    var target: String? = null,
    var imageUrl: String? = null,
    var images: List<String>? = null,
    var address: String? = null,
    // ★ 2026-12-09 근무지는 카카오 검색으로 고른 도로명 주소(address) + 좌표(lat·lng) + 나머지 주소(addressDetail).
    //  옛 공고의 자유 주소는 address 에 그대로, 좌표는 null(서버가 저장 때 주소로 한 번 찾는다).
    var addressDetail: String? = null,
    var lat: Double? = null,
    var lng: Double? = null,
    var subway: String? = null,
    var days: String? = null,       // "월·수·금"
    var time: String? = null,
    var employment: String? = null,
    var headcount: Int? = null,
    var deadline: String? = null,   // "yyyy-MM-dd" | "-"(상시 모집) | null(미입력)
    var applyMethod: String? = null, // 지원 방법(선택, 최대 200자). 서버 저장 위치 details.applyMethod
    var salary: String? = null,
    var pay: String? = null,
    var careerLevels: List<String>? = null,
    var careerText: String? = null,
    var description: String? = null,
    var status: String? = null,     // DRAFT(임시저장) | OPEN
    // 예전 상세 칸(TEXT | IMAGE) — ★ 12-17 부터 블록에서 맞춰 넣는다([setBlocks]). images(좌우 넘겨보기)와 별개.
    var detailType: String? = null,
    var detailImages: List<String>? = null,
    // 원하는 강사 조건 — 웹 JobCreate·iOS JobPreferences 와 **키 이름까지 동일**해야 한다.
    //  한쪽만 바꾸면 저장은 되는데 다른 화면에서 안 보이는 형태로 조용히 어긋난다.
    var pref: JobPref = JobPref(),
    /** ★ 12-17 불러온 공고의 coverDefault.id(사진 없고 스위치 켜짐일 때만) — 본문에는 안 넣는다(저장은 DefaultCoverViewModel 값). */
    var coverDefaultId: Int? = null,
    /** ★ 12-17 상세 내용 = 글 · 사진 블록(PACERA 글쓰기). null = 아직 안 만듦(예전 칸에서 만든다 — [withBlocks]). */
    var blocks: List<com.muyeon.app.ui.blocks.ContentBlock>? = null,
    /** ★ 12-24 넣은 AI 공고 글 번호(POST /posting-ai) — 저장할 때만 싣는다. */
    var aiRunId: Int? = null,
) {
    /** 블록이 없으면 예전 칸(상세 설명 + 상세 이미지)으로 만든다. 끝은 늘 빈 글 칸. */
    fun withBlocks(): JobForm =
        if (blocks != null && com.muyeon.app.ui.blocks.ContentBlocks.hasContent(blocks!!)) this
        else copy(blocks = com.muyeon.app.ui.blocks.ContentBlocks.fromLegacy(description, detailImages))

    /** 블록이 바뀜 — 예전 칸(description · detailType · detailImages)도 같은 값으로 맞춘다(서버도 같은 규칙으로 채움). */
    fun setBlocks(list: List<com.muyeon.app.ui.blocks.ContentBlock>): JobForm = copy(
        blocks = list,
        description = com.muyeon.app.ui.blocks.ContentBlocks.bodyText(list).ifEmpty { null },
        detailType = "TEXT",
        detailImages = com.muyeon.app.ui.blocks.ContentBlocks.imageUrls(list).ifEmpty { null },
    )

    fun toJson(isEdit: Boolean = false): JSONObject = JSONObject().apply {
        put("title", title)
        putOpt("academy", academy); putOpt("genre", genre)
        // 서버 region 은 필수 글자 — 임시저장은 안 골랐어도 빈 글자로 보낸다.
        if (region == null && status == "DRAFT") put("region", "") else putOpt("region", region)
        putOpt("regionCode", regionCode); putOpt("aiRunId", aiRunId)
        fields?.let { put("fields", JSONArray(it)) }
        putOpt("target", target)
        if (isEdit) put("imageUrl", imageUrl.orEmpty()) else putOpt("imageUrl", imageUrl)
        if (isEdit) put("images", JSONArray(images ?: emptyList<String>()))
        else images?.let { put("images", JSONArray(it)) }
        putOpt("address", address); putOpt("subway", subway)
        // 나머지 주소 — 수정에서는 빈 문자열도 보내야 지운 내용이 반영된다. 좌표는 있을 때만(없으면 서버가 찾는다).
        val detail = addressDetail?.trim().orEmpty()
        if (isEdit) put("addressDetail", detail) else if (detail.isNotEmpty()) put("addressDetail", detail)
        if (lat != null && lng != null) { put("lat", lat); put("lng", lng) }
        putOpt("days", days); putOpt("time", time)
        putOpt("employment", employment)
        headcount?.let { put("headcount", it) }
        putOpt("deadline", deadline); putOpt("salary", salary); putOpt("pay", pay)
        // 지원 방법 — 서버는 최상위 applyMethod 를 받아 details.applyMethod 에 저장한다.
        //  수정에서는 빈 문자열도 보내야 지운 내용이 반영된다(서버 update 는 undefined 만 건너뛴다).
        val method = applyMethod?.trim().orEmpty()
        if (isEdit) put("applyMethod", method) else if (method.isNotEmpty()) put("applyMethod", method)
        careerLevels?.let { put("careerLevels", JSONArray(it)) }
        putOpt("careerText", careerText); putOpt("description", description)
        putOpt("status", status)
        putOpt("detailType", detailType)
        // 수정은 빈 목록도 보내야 지운 이미지가 반영된다(iOS saveJob 과 동일).
        if (isEdit) put("detailImages", JSONArray(detailImages ?: emptyList<String>()))
        else detailImages?.takeIf { it.isNotEmpty() }?.let { put("detailImages", JSONArray(it)) }
        pref.toJson()?.let { put("preferences", it) }
        // ★ 12-17 쓴 순서 그대로(글 · 사진). 수정에서 다 지웠으면 빈 배열.
        blocks?.let { b -> com.muyeon.app.ui.blocks.ContentBlocks.toServer(b)?.let { put("contentBlocks", it) } }
    }

    companion object {
        /**
         * 서버 findOne 응답 → 폼.
         *  ⚠️ 일부 필드는 최상위가 아니라 **details 안**에 있다(target/address/subway/employment/
         *   headcount/deadline) — iOS loadJob 과 동일하게 갈라 읽는다.
         */
        fun from(o: JSONObject): JobForm {
            val d = o.optJSONObject("details") ?: JSONObject()
            return JobForm(
                title = o.optString("title"),
                // ★ 12-24 상태를 읽어야 마감 · 보류 공고를 고칠 때 다시 공개로 바뀌지 않는다.
                status = o.stringOrNull("status"),
                academy = o.stringOrNull("academy"), genre = o.stringOrNull("genre"),
                region = o.stringOrNull("region"), regionCode = o.stringOrNull("regionCode"),
                fields = o.stringList("fields"),
                imageUrl = o.stringOrNull("imageUrl"), images = o.stringList("images"),
                coverDefaultId = com.muyeon.app.ui.cover.DefaultCovers.id(o),
                days = o.stringOrNull("days"), time = o.stringOrNull("time"),
                salary = o.stringOrNull("salary"), pay = o.stringOrNull("pay"),
                careerLevels = o.stringList("careerLevels"), careerText = o.stringOrNull("careerText"),
                description = o.stringOrNull("description"),
                detailType = o.stringOrNull("detailType"), detailImages = o.stringList("detailImages"),
                blocks = com.muyeon.app.ui.blocks.ContentBlocks.fromServer(o.opt("contentBlocks"))?.let { com.muyeon.app.ui.blocks.ContentBlocks.mergeTexts(it) },
                target = d.stringOrNull("target"), address = d.stringOrNull("address"),
                addressDetail = d.stringOrNull("addressDetail"),
                lat = d.coordOrNull("lat"), lng = d.coordOrNull("lng"),
                subway = d.stringOrNull("subway"), employment = d.stringOrNull("employment"),
                headcount = d.intOrNull("headcount"), deadline = d.stringOrNull("deadline"),
                applyMethod = d.stringOrNull("applyMethod"),
                // 서버는 preferences 를 details 안에 넣는다(웹과 동일 위치).
                pref = JobPref.from(d.optJSONObject("preferences")),
            )
        }
    }
}

/** 숫자 칸(좌표) — 없거나 null·숫자 아님이면 null. */
private fun JSONObject.coordOrNull(key: String): Double? =
    if (!has(key) || isNull(key)) null else optDouble(key).takeIf { !it.isNaN() && !it.isInfinite() }

/** 공고 근무지 표시 — '도로명 주소 + 나머지 주소'. 주소가 없으면 null. */
fun JobForm.fullAddress(): String? {
    val a = address?.trim().orEmpty()
    if (a.isEmpty()) return null
    return listOf(a, addressDetail?.trim().orEmpty()).filter { it.isNotEmpty() }.joinToString(" ")
}

/** 원하는 강사 조건 — null = 조건 없음(예/아니오 미선택). */
data class JobPref(
    val artHigh: Boolean? = null,        // 예고 출신 우대
    val university: Boolean? = null,     // 대학 졸업 우대
    val universityName: String? = null,  // 우대 대학명
    val company: Boolean? = null,        // 무용단 출신 우대
    val fields: List<String>? = null,    // 지도 가능 분야(우대)
    val certRequired: Boolean? = null,   // 자격증 필수
    val videoRequired: Boolean? = null,  // 영상 포트폴리오 필수
    val note: String? = null,            // 기타 우대 조건
) {
    /** 아무것도 안 골랐으면 null — 빈 객체를 보내 details 를 지저분하게 만들지 않는다. */
    fun toJson(): JSONObject? {
        val o = JSONObject()
        artHigh?.let { o.put("artHigh", it) }
        university?.let { o.put("university", it) }
        universityName?.takeIf { it.isNotBlank() }?.let { o.put("universityName", it) }
        company?.let { o.put("company", it) }
        fields?.takeIf { it.isNotEmpty() }?.let { o.put("fields", JSONArray(it)) }
        certRequired?.let { o.put("certRequired", it) }
        videoRequired?.let { o.put("videoRequired", it) }
        note?.takeIf { it.isNotBlank() }?.let { o.put("note", it) }
        return if (o.length() == 0) null else o
    }

    companion object {
        fun from(o: JSONObject?): JobPref {
            if (o == null) return JobPref()
            return JobPref(
                artHigh = o.boolOrNull("artHigh"), university = o.boolOrNull("university"),
                universityName = o.stringOrNull("universityName"), company = o.boolOrNull("company"),
                fields = o.stringList("fields"),
                certRequired = o.boolOrNull("certRequired"), videoRequired = o.boolOrNull("videoRequired"),
                note = o.stringOrNull("note"),
            )
        }
    }
}

/**
 * 공고 공개 한도 초과(403 POSTING_MEMBERSHIP_REQUIRED).
 *  서버 data = { kind: JOB|SUB|CASTING, limit, used } — 한도는 종류별(2026-10-01).
 *  ★ 2026-12-21 멤버십 정리 — 등급(tier)은 더 쓰지 않아 읽지 않는다.
 *  data 가 없으면(구 서버) [hasData] = false → 종전 무료 회원 안내 그대로.
 */
class PostingLimitException(
    val serverMessage: String?,
    val hasData: Boolean,
    val kind: String?,
    val limit: Int?,
    val used: Int?,
) : Exception(serverMessage ?: CODE) {

    /** 종류 한글 이름 — 서버 POSTING_KINDS.label 과 같은 표. */
    val kindLabel: String
        get() = when (kind) { "SUB" -> "대타"; "CASTING" -> "캐스팅"; else -> "채용" }

    companion object {
        const val CODE = "POSTING_MEMBERSHIP_REQUIRED"

        fun from(message: String?, data: JSONObject?) = PostingLimitException(
            serverMessage = message,
            hasData = data != null,
            kind = data?.stringOrNull("kind"),
            limit = data?.intOrNull("limit"),
            used = data?.intOrNull("used"),
        )
    }
}

/** 서버 공통 에러 { code, message, data } — message 는 그대로 사용자 문구로 쓴다. */
class PostingApiException(val code: String?, message: String, val data: JSONObject?) : IllegalStateException(message)

/** 공고 종류 → 웹·API 경로 조각(웹 KIND_PATH 와 같은 규약). */
object PostingKind {
    fun seg(kind: String): String = when (kind) { "SUB" -> "subs"; "CASTING" -> "casting"; else -> "jobs" }
}

class JobPostingApi(internal val token: String?) {

    private val client = com.muyeon.app.ui.common.NativeHttp.sharedClient
    private val apiBase = BuildConfig.API_BASE_URL + "/api"

    data class PostingPage(val items: List<MyPosting>, val hasMore: Boolean, val nextCursor: String?,
        val counts: Map<String, Int>, val archivedCount: Int, val totalApplicants: Int)
    suspend fun postingsPage(
        archived: Boolean = false,
        tab: String = "ALL",
        cursor: String? = null,
        filter: com.muyeon.app.ui.common.ListFilter = com.muyeon.app.ui.common.ListFilter(),
    ): Result<PostingPage> {
        val suffix = cursor?.let { "&cursor=" + java.net.URLEncoder.encode(it, "UTF-8") } ?: ""
        val path = if (archived) "/me/postings/archived/page" else "/me/postings/page"
        // ★ 2026-11-06 목록 필터 — 기간(period)만. 상태는 탭이 이미 상태라 보내지 않는다.
        val f = filter.queryString { null }.takeIf { it.isNotEmpty() }?.let { "&$it" } ?: ""
        return call("$path?limit=30&sort=native&tab=$tab$f$suffix").mapCatching {
            val obj = JSONObject(it)
            val counts = obj.optJSONObject("counts")
            PostingPage(obj.getJSONArray("items").map(MyPosting::from), obj.getBoolean("hasMore"), obj.stringOrNull("nextCursor"),
                counts?.keys()?.asSequence()?.associateWith { key -> counts.optInt(key) } ?: emptyMap(),
                obj.optInt("archivedCount"), obj.optInt("totalApplicants"))
        }
    }
    suspend fun postingSummary(kind: String, id: Int): Result<JSONObject> =
        call("/me/postings/$kind/$id").mapCatching { JSONObject(it) }

    suspend fun myPostings(): Result<List<MyPosting>> =
        call("/me/postings").map { JSONArray(it.ifBlank { "[]" }).map(MyPosting::from) }

    /** 복사 → DRAFT 사본 id. */
    suspend fun duplicate(kind: String, id: Int): Result<Int> =
        call("/me/postings/$kind/$id/duplicate", "POST").map { JSONObject(it.ifBlank { "{}" }).optInt("id", 0) }

    suspend fun setStatus(kind: String, id: Int, status: String): Result<Unit> =
        call("/me/postings/$kind/$id/status", "PATCH", JSONObject().put("status", status)).map { }

    /** 삭제 = 보관(ARCHIVED) 소프트 처리. 지원 이력은 서버에 그대로 남는다. */
    suspend fun remove(kind: String, id: Int): Result<Unit> =
        call("/me/postings/$kind/$id", "DELETE").map { }

    /** 보관(삭제)한 공고 목록 — 보관함/복원 UI용. */
    suspend fun archived(): Result<List<MyPosting>> =
        call("/me/postings/archived").map { JSONArray(it.ifBlank { "[]" }).map(MyPosting::from) }

    /** 보관 해제(복원) — 삭제 직전 상태로 되돌린다(무조건 공개되지 않는다). */
    suspend fun restore(kind: String, id: Int): Result<Unit> =
        call("/me/postings/$kind/$id/restore", "POST").map { }

    /** 보관한 공고 한 건 영구 삭제 — 지원 이력은 서버에 보존된다. */
    suspend fun purge(kind: String, id: Int): Result<Unit> =
        call("/me/postings/$kind/$id/permanent", "DELETE").map { }

    suspend fun loadJob(id: Int): Result<JobForm> = call("/jobs/$id").map { JobForm.from(JSONObject(it)) }

    /** ★ 2026-11-10 레슨 요청 답으로 공고 미리 채우기. GET /quotes/recruit-prefill/:id → { sub, job } 중 job. */
    suspend fun recruitPrefillJob(id: String): Result<JSONObject> =
        call("/quotes/recruit-prefill/" + java.net.URLEncoder.encode(id, "UTF-8").replace("+", "%20")).mapCatching {
            JSONObject(it).optJSONObject("job") ?: error("no job")
        }

    /**
     * 공고 상세 원본 — 종류별 GET /{jobs|subs|casting}/:id (인증 헤더 포함).
     *  ⚠️ 대타(SUB)는 토큰이 있어야 올린 분 전용 dispatchStats 가 붙는다.
     */
    suspend fun loadPosting(kind: String, id: Int): Result<JSONObject> =
        call("/${PostingKind.seg(kind)}/$id").map { JSONObject(it.ifBlank { "{}" }) }

    /** 마감 시 미선정 처리될 대기 지원자 수 — 채용·대타만(iOS pendingApplicantCount 동일). */
    suspend fun pendingApplicantCount(kind: String, id: Int): Result<Int> =
        call("/${PostingKind.seg(kind)}/$id/pending-applicants/count")
            .map { JSONObject(it.ifBlank { "{}" }).optInt("count", 0) }

    /** 마감 + 남은 지원자 일괄 미선정 안내 → 미선정 처리된 인원. */
    suspend fun closeWithApplicantResults(kind: String, id: Int): Result<Int> =
        call("/${PostingKind.seg(kind)}/$id/close", "PATCH", JSONObject().put("rejectPending", true))
            .map { JSONObject(it.ifBlank { "{}" }).optInt("rejectedCount", 0) }

    // ★ 2026-10-05 금액 올려 다시 보내기(raiseDispatch) 폐지 — 금액은 공고 수정으로 바꾼다.

    /** 긴급 대타 — 발송 중지(재발송·금액 권유 멈춤). */
    /** 지원자 화면 — 이미 지원했는지(GET /{jobs|subs}/:id/applied → { applied }). */
    suspend fun applied(kind: String, id: Int): Boolean =
        call("/${PostingKind.seg(kind)}/$id/applied").map { runCatching { JSONObject(it).optBoolean("applied", false) }.getOrDefault(false) }.getOrDefault(false)

    /**
     * 지원 — 고른 이력서로(웹 JobDetail·SubDetail 과 같은 본문).
     *  ★ 2026-11-16 대타 지원은 서버가 원장님과의 채팅방을 바로 열고 그 번호(roomId)를 돌려준다(없으면 null).
     */
    suspend fun apply(kind: String, id: Int, resumeId: Int?): Result<Int?> =
        call("/${PostingKind.seg(kind)}/$id/apply", "POST", JSONObject().apply { resumeId?.let { put("resumeId", it) } })
            .map { body -> runCatching { JSONObject(body).optInt("roomId", 0).takeIf { it > 0 } }.getOrNull() }

    /** 확정된 대타 취소 — 쌓일 벌점 미리보기(GET /subs/applications/:id/cancel-preview → { points }). */
    suspend fun subCancelPreview(applicationId: Int): Int? =
        call("/subs/applications/$applicationId/cancel-preview").map { runCatching { JSONObject(it).optInt("points", -1).takeIf { p -> p >= 0 } }.getOrNull() }.getOrNull()

    /** 확정된 대타 취소(강사). 결과 { points, restriction{ points90d } }. */
    suspend fun cancelSubApplication(applicationId: Int, reason: String?): Result<JSONObject> =
        call("/subs/applications/$applicationId/cancel", "POST", JSONObject().apply { reason?.takeIf { it.isNotBlank() }?.let { put("reason", it) } })
            .map { runCatching { JSONObject(it) }.getOrDefault(JSONObject()) }

    /** 공고 열람 기록(채용 — 목록 '열람함'). 실패해도 무시. */
    suspend fun recordView(id: Int) { call("/jobs/$id/view", "POST") }

    suspend fun stopDispatch(id: Int): Result<Unit> = call("/subs/$id/dispatch/stop", "POST").map { }

    /**
     * 대타 지원자 한 명의 이름 — 공고 상세 '○○ 강사로 확정' 문장용.
     *  지원자 상세(/applicants/:appId)는 열람 시각을 찍으므로 목록에서 찾는다.
     */
    suspend fun subApplicantName(postingId: Int, applicationId: Int): Result<String?> =
        call("/subs/$postingId/applicants").map { text ->
            JSONArray(text.ifBlank { "[]" }).map { it }
                .firstOrNull { it.optInt("id") == applicationId }?.stringOrNull("applicantName")
        }

    /** 공고 대표·상세 이미지 업로드 — 이력서·견적과 같은 /uploads/image. */
    suspend fun uploadImage(bytes: ByteArray): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val body = MultipartBody.Builder().setType(MultipartBody.FORM)
                .addFormDataPart("file", "image.jpg", bytes.toRequestBody("image/jpeg".toMediaType()))
                .build()
            val req = Request.Builder().url("$apiBase/uploads/image").post(body)
                .apply { if (!token.isNullOrEmpty()) addHeader("Authorization", "Bearer $token") }
                .build()
            client.newCall(req).execute().use { res ->
                val text = res.body?.string().orEmpty()
                if (!res.isSuccessful) error("이미지 업로드에 실패했어요.")
                JSONObject(text).optString("url").ifEmpty { error("이미지 업로드에 실패했어요.") }
            }
        }
    }

    /** [power] ★ 12-18 새 공고 [등록]에서만 — power:true + powerStyle(200P + 300P 한 번에 확인, 모자라면 402 · 아무것도 안 만듦). */
    suspend fun saveJob(id: Int?, form: JobForm, cover: com.muyeon.app.ui.cover.CoverSave? = null, power: com.muyeon.domain.model.recruit.PowerStyle? = null): Result<Int> {
        val path = if (id != null) "/jobs/$id" else "/jobs"
        val method = if (id != null) "PATCH" else "POST"
        val body = form.toJson(isEdit = id != null).putCover(cover)
        if (power != null && id == null) body.put("power", true).put("powerStyle", JSONObject(power.toMap()))
        return call(path, method, body).map {
            JSONObject(it.ifBlank { "{}" }).optInt("id", id ?: 0)
        }
    }

    private suspend fun call(path: String, method: String = "GET", body: JSONObject? = null): Result<String> =
        withContext(Dispatchers.IO) {
            com.muyeon.app.util.runCatchingCancellable {
                val payload = when {
                    body != null -> body.toString().toRequestBody(JSON)
                    method != "GET" && method != "DELETE" -> "".toRequestBody(JSON)
                    else -> null
                }
                val req = Request.Builder().url(apiBase + path).method(method, payload)
                    .addHeader("Content-Type", "application/json")
                    .apply { if (!token.isNullOrEmpty()) addHeader("Authorization", "Bearer $token") }
                    .build()
                client.newCall(req).execute().use { res ->
                    val text = res.body?.string().orEmpty()
                    if (!res.isSuccessful) {
                        val obj = runCatching { JSONObject(text) }.getOrNull()
                        val msg = obj?.optString("message")?.ifEmpty { null }
                        // 공고 공개 한도(403, 서버 공통 에러 필터 { code, message, data }) — 종류·한도·쓴 수만 읽는다.
                        if (obj?.optString("code") == PostingLimitException.CODE) {
                            throw PostingLimitException.from(msg, obj.optJSONObject("data"))
                        }
                        // ★ 12-18 포인트 부족(402 POINT_INSUFFICIENT · POINTS_SHORT) — '모으기 먼저' 시트가 읽는 모양으로.
                        com.muyeon.app.ui.common.NativeHttp.shortageOf(text)?.let { sh ->
                            throw com.muyeon.app.ui.common.ApiMessageError(msg ?: "포인트 부족", res.code, obj?.optString("code"), obj?.optJSONObject("data"), sh)
                        }
                        // 긴급 대타 등 코드로 분기하는 화면이 있어 code·data 를 함께 싣는다.
                        throw PostingApiException(
                            obj?.optString("code")?.ifEmpty { null }, msg ?: "요청에 실패했어요.", obj?.optJSONObject("data"),
                        )
                    }
                    text
                }
            }
        }

    private companion object { val JSON = "application/json".toMediaType() }
}
