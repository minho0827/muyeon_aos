package com.muyeon.app.ui.lesson

import com.muyeon.app.webview.withActiveType
import com.muyeon.app.BuildConfig
import com.muyeon.app.ui.quote.boolOrNull
import com.muyeon.app.ui.quote.doubleOrNull
import com.muyeon.app.ui.quote.intOrNull
import com.muyeon.app.ui.quote.map
import com.muyeon.app.ui.quote.stringList
import com.muyeon.app.ui.quote.stringOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * 레슨 개설 위저드 옵션·모델·API — iOS `Wizard/LessonWizardModels.swift` 1:1.
 *  ⚠️ 옵션 값(요일 dayOfWeek, 반복 주수 상한)은 **서버 계약**이다. 임의로 바꾸면 슬롯 생성이 어긋난다.
 */
object LessonOptions {

    val genres = listOf("발레", "한국무용", "현대무용", "실용무용", "바레", "발레핏", "필라테스")
    val levels = listOf("입문", "초급", "중급", "고급", "전공")

    /** 요일 — value = 백엔드 dayOfWeek(0=일). 표시는 월~일 순. */
    val weekdays = listOf(1 to "월", 2 to "화", 3 to "수", 4 to "목", 5 to "금", 6 to "토", 0 to "일")

    /** 06:00~22:30, 30분 간격. */
    val startTimes: List<String> = buildList {
        for (h in 6..22) for (m in listOf(0, 30)) add(String.format(Locale.US, "%02d:%02d", h, m))
    }

    val durations = listOf(50, 60, 80, 90, 100, 120)
    val capacities = listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 15, 20)
    val prices = listOf(0, 10000, 15000, 20000, 25000, 30000, 40000, 50000, 70000, 100000)

    /**
     * 예약 반복: 4/8/12주 + 매주 반복(=24주 롤링, 매일 크론이 앞으로 민다).
     *  ⚠️ 서버 부하 방지로 큰 weeksAhead 금지 — 24주 상한(슬롯 API @Max(24)와 통일).
     */
    const val WEEKS_RECURRING = 24
    val weeks = listOf(4, 8, 12, WEEKS_RECURRING)

    fun addMinutes(hhmm: String, mins: Int): String {
        val p = hhmm.split(":").mapNotNull { it.toIntOrNull() }
        if (p.size != 2) return hhmm
        val total = p[0] * 60 + p[1] + mins
        return String.format(Locale.US, "%02d:%02d", (total / 60) % 24, total % 60)
    }

    fun dayLabel(d: Int): String = listOf("일", "월", "화", "수", "목", "금", "토")[d.coerceIn(0, 6)]

    fun priceLabel(p: Int): String = if (p == 0) "무료" else "${String.format(Locale.KOREA, "%,d", p)}원"

    fun weeksLabel(w: Int): String = if (w >= WEEKS_RECURRING) "매주 반복" else "${w}주"

    /**
     * 수업 유형(서버 lesson_products.lessonKind) — ★ 2026-10-23 3종. 체험은 학원 수업만(서버도 막는다).
     *  정규 = 요일 + 반복, 원데이·체험 = 진행 날짜 여러 개. iOS LessonOptions.kinds · 웹 LESSON_KIND_OPTIONS 와 같음.
     */
    val lessonKinds: List<Pair<String, String>> =
        listOf("REGULAR" to "정규 클래스", "ONEDAY" to "원데이 클래스", "EXPERIENCE" to "체험 클래스")
    fun lessonKindLabel(kind: String): String = lessonKinds.firstOrNull { it.first == kind }?.second ?: "정규 클래스"
    fun isDatedKind(kind: String) = kind == "ONEDAY" || kind == "EXPERIENCE"

    /** 휠 선택지 — 시작 시간 06:00~23:50(10분), 수업 시간 40~240분(5분), 정원 1~20명, 가격 0~50만원(5천원). */
    val wheelStartTimes: List<String> = buildList {
        for (h in 6..23) for (m in 0 until 60 step 10) add(String.format(Locale.US, "%02d:%02d", h, m))
    }
    val wheelDurations = (40..240 step 5).toList()
    val wheelCapacities = (1..20).toList()
    fun capacityLabel(n: Int) = if (n == 1) "1명 (개인레슨)" else "${n}명"
    val wheelPrices = (0..500_000 step 5_000).toList()

    /** 정규 클래스 예약 반복 — 서버 repeatWeeks(0 = 매주 반복, 서버가 종료일 계산). */
    val repeatWeeks = listOf(4, 8, 12, 0)
    fun repeatLabel(w: Int) = if (w == 0) "매주 반복" else "${w}주"
    /** 날짜형 회차 상한(서버 MAX_LESSON_DATES·183일과 같게). */
    const val MAX_DATES = 30
    const val MAX_DAYS_AHEAD = 183

    fun won(n: Int): String = String.format(Locale.KOREA, "%,d", n) + "원"

    /** 가격 기준 설명 — 서버 reserve 와 같은 규칙(1건당이면 ×1). */
    fun priceFormula(price: Int, unit: String, headcount: Int): String {
        val n = maxOf(1, headcount)
        if (unit == "PER_BOOKING") {
            return if (n > 1) "예약 1건당 ${won(price)} (${n}명이 함께 와도 ${won(price)})" else "예약 1건당 ${won(price)}"
        }
        return "1인당 ${won(price)} × ${n}명 = ${won(price * n)}"
    }
    fun totalPrice(price: Int, unit: String, headcount: Int) = price * (if (unit == "PER_BOOKING") 1 else maxOf(1, headcount))

    /** 날짜형 일정 문구 — 서버 datedScheduleText 와 같은 모양("10/25(토)·11/1(토) 14:00~15:00", 4개부터 "외 N회"). */
    fun datedText(dates: List<String>, start: String, end: String): String {
        val sorted = dates.sorted()
        if (sorted.isEmpty() || start.isEmpty()) return ""
        fun lbl(ymd: String): String {
            val p = ymd.split("-").mapNotNull { it.toIntOrNull() }
            if (p.size != 3) return ymd
            return "${p[1]}/${p[2]}(${dayLabel(weekday(ymd))})"
        }
        val time = "$start~$end"
        return if (sorted.size <= 3) "${sorted.joinToString("·") { lbl(it) }} $time"
        else "${lbl(sorted[0])} $time 외 ${sorted.size - 1}회"
    }
    fun weekday(ymd: String): Int = runCatching { java.time.LocalDate.parse(ymd).dayOfWeek.value % 7 }.getOrDefault(0)
}

/** 위저드 입력 스냅샷 — iOS LessonWizardDraft(로컬 임시저장). */
data class LessonWizardDraft(
    var title: String = "",
    var genre: String = "",
    var level: String = "",
    var isExperience: Boolean = false,
    var lessonKind: String = "REGULAR", // REGULAR(정규) / ONEDAY(원데이) / EXPERIENCE(체험, 학원만)
    var intro: String = "",
    var images: List<String> = emptyList(),
    var detailType: String = "TEXT",
    var detailImages: List<String> = emptyList(),
    /** 온라인(비대면) 레슨 — 서버에는 formats 의 "온라인" 으로 저장된다(LessonFormat). */
    var isOnline: Boolean = false,
    /** 진행 방식(formats) — 수정 때 서버 값을 그대로 들고 와서 "온라인" 만 토글로 넣고 뺀다. */
    var formats: List<String> = emptyList(),
    var place: String = "",
    var address: String = "",
    var addressDetail: String = "",
    var region: String = "",
    var regionCode: String = "",
    var lat: Double? = null,
    var lng: Double? = null,
    var days: List<Int> = emptyList(),
    var startTime: String = "19:00",
    var duration: Int = 60,
    var capacity: Int = 8,
    var price: Int = 20000,
    // 가격 기준·예약 결제 방식 — 서버 lesson_products.priceUnit/paymentMode/depositAmount(iOS·웹과 같은 키).
    //  NONE = 결제 없이 예약 즉시 확정, DEPOSIT = 예약금 결제 후 확정. 예약금은 PER_PERSON 이면 인원수만큼 곱해진다.
    var priceUnit: String = "PER_PERSON",
    var paymentMode: String = "NONE",
    var depositAmount: Int = 0,
    var weeksAhead: Int = 8,
    // ★ 2026-10-23 원데이·체험 = 진행 날짜(YYYY-MM-DD) 여러 개, 정규 = 요일 + 반복 주수(0=매주, 서버가 종료일 계산).
    var dates: List<String> = emptyList(),
    var repeatWeeks: Int = 8,
    /** 수정: 예전 '종료일 지정'으로 저장된 정규 레슨 — 반복을 안 건드리면 그 종료일을 그대로 둔다(웹 KEEP_END 와 같다). */
    var keptEndDate: String? = null,
    var keepEndDate: Boolean = false,
    var phone: String = "",
    var parkingInfo: String = "",
    var valetInfo: String = "",
    var homepage: String = "",
    var notice: String = "",
    var cancelPolicy: String = "",
    // 명의(소속) — null = 본인 명의(학원은 학원 이름, 강사는 개인 레슨).
    //  학원이면 이 강사 이름으로 노출(asTeacherId), 강사면 이 학원이 함께 관리(atAcademyId).
    var bylinePartyId: Int? = null,
) {
    val isDated: Boolean get() = LessonOptions.isDatedKind(lessonKind)

    /** 일정 문구 — 정규 "매주 월·수 19:00~20:00", 날짜형 "10/25(토)·11/1(토) 14:00~15:00"(서버 scheduleText 와 같은 모양). */
    fun scheduleText(): String {
        val end = LessonOptions.addMinutes(startTime, duration)
        if (isDated) return LessonOptions.datedText(dates, startTime, end)
        if (days.isEmpty()) return ""
        return "매주 ${days.sortedBy { (it + 6) % 7 }.joinToString("·") { LessonOptions.dayLabel(it) }} $startTime~$end"
    }

    /** 반복 표시 — "8주" / "매주 반복" / "2026-12-31까지". */
    fun repeatText(): String = if (keepEndDate) "${keptEndDate.orEmpty()}까지" else LessonOptions.repeatLabel(repeatWeeks)

    /** 서버 payload — 키 이름은 iOS/웹과 동일해야 한다(레슨 개설·수정 공용). */
    fun toPayload(): JSONObject = JSONObject().apply {
        put("title", title)
        put("genre", genre)
        put("level", level)
        put("lessonKind", lessonKind) // 서버가 isExperience 를 유형에 맞춰 둔다
        put("description", intro)
        put("images", JSONArray(images))
        put("detailType", detailType)
        put("detailImages", JSONArray(detailImages))
        put("formats", JSONArray(LessonFormat.applyOnline(formats, isOnline)))
        put("place", LessonFormat.payloadPlace(place, isOnline))
        put("address", listOf(address, addressDetail).filter { it.isNotEmpty() }.joinToString(" "))
        put("region", region)
        put("regionCode", regionCode)
        lat?.let { put("lat", it) }
        lng?.let { put("lng", it) }
        // schedule — 날짜형(원데이·체험)은 날짜 항목만, 정규는 요일 항목만(서버가 섞이면 거부). 종료 시간도 같이 보낸다.
        val end = LessonOptions.addMinutes(startTime, duration)
        put(
            "schedule",
            JSONArray().apply {
                if (isDated) dates.sorted().forEach { put(JSONObject().put("date", it).put("startTime", startTime).put("endTime", end)) }
                else days.sortedBy { (it + 6) % 7 }.forEach { d -> put(JSONObject().put("dayOfWeek", d).put("startTime", startTime).put("endTime", end)) }
            },
        )
        scheduleText().takeIf { it.isNotEmpty() }?.let { put("scheduleText", it) }
        // 정규 반복 주수 — 서버가 종료일을 계산한다(0 = 매주 반복). '지금 종료일 유지'면 보내지 않는다.
        if (!isDated && !keepEndDate) put("repeatWeeks", repeatWeeks)
        put("duration", duration)
        put("maxParticipants", capacity)
        put("price", price)
        put("priceUnit", priceUnit)
        put("paymentMode", paymentMode)
        put("depositAmount", if (paymentMode == "DEPOSIT") depositAmount else 0)
        put("phone", phone)
        put("parkingInfo", parkingInfo)
        put("valetInfo", valetInfo)
        put("homepage", homepage)
        put("notice", notice)
        put("cancelPolicy", cancelPolicy)
    }

    /**
     * 개설(POST)에만 붙이는 명의 키. 수정(PUT)은 서버가 명의를 바꾸지 않으므로 넣지 않는다.
     *  넣어봐야 무시되고 "바꿨는데 안 바뀐다"는 오해만 만든다.
     */
    /**
     * '체험 가능' 은 학원 수업에만 의미가 있다 — 홈 '체험 가능한 학원' 칸이 학원 수업만 보여서(2026-10-22, iOS 와 같음).
     *  학원 본인, 학원 수업으로 올리는 강사(명의 선택), 이미 체험으로 켜 둔 레슨 수정(끌 수 있게)만 보인다.
     */
    fun experienceVisible(mode: com.muyeon.domain.model.member.LessonOwnerMode, isEdit: Boolean): Boolean =
        mode.experienceVisible(hasByline = bylinePartyId != null, isEdit = isEdit, isExperience = isExperience)

    /** 고를 수 있는 유형 — 체험은 학원 수업만. */
    fun kindOptions(mode: com.muyeon.domain.model.member.LessonOwnerMode, isEdit: Boolean): List<Pair<String, String>> =
        LessonOptions.lessonKinds.filter { it.first != "EXPERIENCE" || experienceVisible(mode, isEdit) }

    /** 명의 칸 이름은 주체 모드가 정한다(학원 asTeacherId · 개인 atAcademyId). */
    fun toCreatePayload(mode: com.muyeon.domain.model.member.LessonOwnerMode): JSONObject = toPayload().apply {
        bylinePartyId?.let { put(mode.bylineField, it) }
    }
}

/** 명의 후보 — 학원이면 소속 강사, 강사면 소속 학원(GET /academy-teachers/{mine,invites}?status=ACTIVE). */
data class LessonByline(val rowId: Int, val partyId: Int, val partyName: String) {
    companion object {
        fun from(o: JSONObject): LessonByline? {
            val u = o.optJSONObject("user") ?: return null
            val pid = u.optInt("id", 0)
            if (pid == 0) return null
            return LessonByline(o.optInt("id"), pid, u.stringOrNull("name") ?: "이름 없음")
        }
    }
}

/** 수정 모드 프리필 — GET /lesson-products/:id 응답(필요 필드만). */
data class LessonProductDetail(
    val title: String?,
    val genre: String?,
    val level: String?,
    val isExperience: Boolean?,
    val lessonKind: String?,
    val description: String?,
    val images: List<String>?,
    val place: String?,
    val address: String?,
    val region: String?,
    val regionCode: String?,
    val lat: Double?,
    val lng: Double?,
    val schedule: List<Pair<Int, String>>?,   // (dayOfWeek, startTime)
    val scheduleDates: List<String>?,         // 날짜형(원데이·체험) 회차 날짜
    val endDate: String?,
    val duration: Int?,
    val maxParticipants: Int?,
    val price: Int?,
    val priceUnit: String?,
    val paymentMode: String?,
    val depositRequired: Boolean?,
    val depositAmount: Int?,
    val phone: String?,
    val parkingInfo: String?,
    val valetInfo: String?,
    val homepage: String?,
    val notice: String?,
    val cancelPolicy: String?,
    val calendarId: Int?,
    val detailType: String?,
    val detailImages: List<String>?,
    val purposes: List<String>?,
    val ageGroups: List<String>?,
    val formats: List<String>?,
    /** ★ 12-17 서버가 붙인 coverDefault.id(사진 없고 스위치 켜짐일 때만). */
    val coverDefaultId: Int? = null,
) {
    /** 프리필 draft 로 변환. */
    fun toDraft() = LessonWizardDraft(
        title = title.orEmpty(), genre = genre.orEmpty(), level = level.orEmpty(),
        isExperience = isExperience == true, intro = description.orEmpty(),
        lessonKind = lessonKind?.takeIf { k -> LessonOptions.lessonKinds.any { it.first == k } }
            ?: if (isExperience == true) "EXPERIENCE" else "REGULAR",
        dates = scheduleDates ?: emptyList(),
        // 예전에 종료일을 지정한 정규 레슨은 그 종료일을 그대로 둘 수 있게(반복 선택지 맨 앞). 없으면 매주 반복.
        keptEndDate = endDate?.take(10)?.takeIf { it.isNotEmpty() && scheduleDates.isNullOrEmpty() },
        keepEndDate = !endDate.isNullOrEmpty() && scheduleDates.isNullOrEmpty(),
        repeatWeeks = 0,
        images = images ?: emptyList(),
        detailType = detailType ?: "TEXT", detailImages = detailImages ?: emptyList(),
        isOnline = LessonFormat.isOnline(formats, place), formats = formats ?: emptyList(),
        place = place.orEmpty(), address = address.orEmpty(),
        region = region.orEmpty(), regionCode = regionCode.orEmpty(), lat = lat, lng = lng,
        days = if (scheduleDates.isNullOrEmpty()) schedule?.map { it.first }?.distinct() ?: emptyList() else emptyList(),
        startTime = schedule?.firstOrNull()?.second ?: "19:00",
        duration = duration ?: 60, capacity = maxParticipants ?: 8, price = price ?: 20000,
        // 예전 상품은 depositRequired 만 있다 — iOS LessonWizardModels 와 같은 규칙(있으면 DEPOSIT·2만원).
        priceUnit = priceUnit ?: "PER_PERSON",
        paymentMode = paymentMode ?: if (depositRequired == true) "DEPOSIT" else "NONE",
        depositAmount = depositAmount ?: if (depositRequired == true) 20_000 else 0,
        phone = phone.orEmpty(), parkingInfo = parkingInfo.orEmpty(), valetInfo = valetInfo.orEmpty(),
        homepage = homepage.orEmpty(), notice = notice.orEmpty(), cancelPolicy = cancelPolicy.orEmpty(),
    )

    companion object {
        fun from(o: JSONObject) = LessonProductDetail(
            title = o.stringOrNull("title"), genre = o.stringOrNull("genre"), level = o.stringOrNull("level"),
            isExperience = o.boolOrNull("isExperience"), lessonKind = o.stringOrNull("lessonKind"),
            description = o.stringOrNull("description"),
            images = o.stringList("images"),
            coverDefaultId = com.muyeon.app.ui.cover.DefaultCovers.id(o),
            place = o.stringOrNull("place"), address = o.stringOrNull("address"),
            region = o.stringOrNull("region"), regionCode = o.stringOrNull("regionCode"),
            lat = o.doubleOrNull("lat"), lng = o.doubleOrNull("lng"),
            schedule = o.optJSONArray("schedule")?.map { it.optInt("dayOfWeek") to it.optString("startTime") },
            scheduleDates = o.optJSONArray("schedule")?.map { it.stringOrNull("date") }?.filterNotNull()?.takeIf { it.isNotEmpty() },
            endDate = o.stringOrNull("endDate"),
            duration = o.intOrNull("duration"), maxParticipants = o.intOrNull("maxParticipants"),
            price = o.intOrNull("price"),
            priceUnit = o.stringOrNull("priceUnit"), paymentMode = o.stringOrNull("paymentMode"),
            depositRequired = o.boolOrNull("depositRequired"), depositAmount = o.intOrNull("depositAmount"),
            phone = o.stringOrNull("phone"),
            parkingInfo = o.stringOrNull("parkingInfo"), valetInfo = o.stringOrNull("valetInfo"),
            homepage = o.stringOrNull("homepage"), notice = o.stringOrNull("notice"),
            cancelPolicy = o.stringOrNull("cancelPolicy"), calendarId = o.intOrNull("calendarId"),
            detailType = o.stringOrNull("detailType"), detailImages = o.stringList("detailImages"),
            purposes = o.stringList("purposes"), ageGroups = o.stringList("ageGroups"),
            formats = o.stringList("formats"),
        )
    }
}

/** 레슨 상품(개설/수정) API — iOS LessonWizardService. */
class LessonWizardApi(internal val token: String?) {

    private val client = com.muyeon.app.ui.common.AppHttp.client
    private val apiBase = BuildConfig.API_BASE_URL + "/api"

    /** 개설 — POST /lesson-products (예약 슬롯 자동 생성). 성공 시 생성 id. */
    suspend fun createProduct(payload: JSONObject): Result<Int> =
        write("/lesson-products", "POST", payload, "레슨 개설에 실패했어요.")

    /** 수정 — PUT /lesson-products/:id. */
    suspend fun updateProduct(id: Int, payload: JSONObject): Result<Int> =
        write("/lesson-products/$id", "PUT", payload, "레슨 수정에 실패했어요.")

    /**
     * 소속(ACTIVE) 목록 — 학원이면 소속 강사, 강사면 소속 학원.
     *  명의는 선택 항목이라 실패해도 폼은 그대로 쓸 수 있어야 한다 → 빈 목록으로 흘린다.
     */
    suspend fun affiliations(mode: com.muyeon.domain.model.member.LessonOwnerMode): List<LessonByline> = withContext(Dispatchers.IO) {
        val path = mode.affiliationPath
        runCatching {
            val req = Request.Builder().url("$apiBase$path?status=ACTIVE")
                .apply { token?.let { header("Authorization", "Bearer $it") } }.withActiveType().build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use emptyList()
                JSONArray(res.body?.string().orEmpty().ifBlank { "[]" })
                    .map { it }.mapNotNull(LessonByline::from)
            }
        }.getOrDefault(emptyList())
    }

    /**
     * 지난 레슨 장소(10-23 '반복 입력 줄이기') — 내 레슨에서 주소가 다른 것만 최근순 3개.
     *  레슨 개설 위치 단계에서 칩으로 골라 장소·주소·지역·좌표·전화·주차를 한 번에 채운다.
     */
    suspend fun recentPlaces(): List<LessonWizardDraft> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url("$apiBase/lesson-products/mine")
                .apply { token?.let { header("Authorization", "Bearer $it") } }.withActiveType().build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use emptyList()
                val arr = JSONArray(res.body?.string().orEmpty().ifBlank { "[]" })
                (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
                    .filter { it.optString("address").isNotBlank() && it.optString("place") != LessonFormat.ONLINE_PLACE }
                    .distinctBy { it.optString("address").trim() }
                    .take(3)
                    .map { o ->
                        LessonWizardDraft(
                            place = o.optString("place"), address = o.optString("address"),
                            region = o.optString("region"), regionCode = o.optString("regionCode"),
                            lat = o.optDouble("lat").takeIf { v -> !v.isNaN() && v != 0.0 },
                            lng = o.optDouble("lng").takeIf { v -> !v.isNaN() && v != 0.0 },
                            phone = o.optString("phone").takeIf { v -> v != "null" }.orEmpty(),
                            parkingInfo = o.optString("parkingInfo").takeIf { v -> v != "null" }.orEmpty(),
                        )
                    }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun getProduct(id: Int): Result<LessonProductDetail> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url("$apiBase/lesson-products/$id")
                .apply { if (!token.isNullOrEmpty()) addHeader("Authorization", "Bearer $token") }.withActiveType()
                .build()
            client.newCall(req).execute().use { res ->
                val text = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw IllegalStateException("레슨 정보를 불러오지 못했어요.")
                LessonProductDetail.from(JSONObject(text))
            }
        }
    }

    /**
     * 레슨 이미지 꾸미기(DETAIL_IMAGE) 사용 가능 여부.
     *  서버·웹과 같은 판정 — /monetization/membership/me 의 `features` 에 DETAIL_IMAGE 가 있는가.
     *  (예전엔 이용권 행만 봐서 멤버십 등급으로 열린 회원도 잠겨 보일 수 있었다.)
     *  features 가 없는 구 서버·조회 실패면 예전 이용권(entitlements) 판정으로 폴백한다.
     */
    suspend fun hasDetailImage(): Boolean = withContext(Dispatchers.IO) {
        membershipFeatures()?.let { return@withContext "DETAIL_IMAGE" in it }
        hasDetailImageEntitlement()
    }

    /** membership/me `features`. 필드가 없거나 실패하면 null(폴백 신호). */
    private fun membershipFeatures(): Set<String>? = runCatching {
        val req = Request.Builder().url("$apiBase/monetization/membership/me")
            .apply { if (!token.isNullOrEmpty()) addHeader("Authorization", "Bearer $token") }.withActiveType()
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return@use null
            val arr = JSONObject(res.body?.string().orEmpty().ifBlank { "{}" }).optJSONArray("features")
                ?: return@use null
            (0 until arr.length()).mapNotNull { i ->
                when (val v = arr.opt(i)) {
                    is String -> v
                    is JSONObject -> v.stringOrNull("featureType")
                    else -> null
                }
            }.toSet()
        }
    }.getOrNull()

    /** 구 판정 — DETAIL_IMAGE 이용권(ACTIVE) 보유 여부. */
    private fun hasDetailImageEntitlement(): Boolean =
        runCatching {
            val req = Request.Builder().url("$apiBase/monetization/entitlements/me")
                .apply { if (!token.isNullOrEmpty()) addHeader("Authorization", "Bearer $token") }.withActiveType()
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use false
                val arr = JSONArray(res.body?.string().orEmpty().ifBlank { "[]" })
                (0 until arr.length()).any { i ->
                    val o = arr.optJSONObject(i) ?: return@any false
                    val status = o.stringOrNull("status")
                    o.optString("featureType") == "DETAIL_IMAGE" && (status == null || status == "ACTIVE")
                }
            }
        }.getOrDefault(false)

    suspend fun uploadImage(bytes: ByteArray): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val body = MultipartBody.Builder().setType(MultipartBody.FORM)
                .addFormDataPart("file", "image.jpg", bytes.toRequestBody("image/jpeg".toMediaType()))
                .build()
            val req = Request.Builder().url("$apiBase/uploads/image").post(body)
                .apply { if (!token.isNullOrEmpty()) addHeader("Authorization", "Bearer $token") }.withActiveType()
                .build()
            client.newCall(req).execute().use { res ->
                val text = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw IllegalStateException("업로드 실패(${res.code})")
                JSONObject(text).optString("url")
            }
        }
    }

    private suspend fun write(path: String, method: String, payload: JSONObject, failMsg: String): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder().url(apiBase + path)
                    .method(method, payload.toString().toRequestBody("application/json".toMediaType()))
                    .addHeader("Content-Type", "application/json")
                    .apply { if (!token.isNullOrEmpty()) addHeader("Authorization", "Bearer $token") }.withActiveType()
                    .build()
                client.newCall(req).execute().use { res ->
                    val text = res.body?.string().orEmpty()
                    if (!res.isSuccessful) {
                        val obj = runCatching { JSONObject(text) }.getOrNull()
                        val msg = obj?.optString("message")?.ifEmpty { null }
                        // 레슨 판매 한도 — 공고 한도(PostingLimitException)처럼 팝업으로 안내한다.
                        if (obj?.optString("code") == LessonLimitException.CODE) {
                            throw LessonLimitException.from(msg, obj)
                        }
                        throw IllegalStateException(msg ?: failMsg)
                    }
                    JSONObject(text.ifBlank { "{}" }).optInt("id", 0)
                }
            }
        }
}

/**
 * 레슨 판매 한도 초과(403 LESSON_MEMBERSHIP_REQUIRED).
 *  서버 본문 = { code, message, limit, current } — 숫자가 data 안에 올 수도 있어 둘 다 본다.
 *  숫자가 없으면(구 서버) 서버 message 를 그대로 쓴다.
 */
class LessonLimitException(
    val serverMessage: String?,
    val limit: Int?,
    val current: Int?,
) : Exception(serverMessage ?: CODE) {

    /** 팝업 본문 — "레슨은 N개까지 올릴 수 있어요(현재 N개)". */
    val dialogMessage: String
        get() = if (limit != null && limit >= 0) {
            "레슨은 ${limit}개까지 올릴 수 있어요" + (current?.let { "(현재 ${it}개)" } ?: "") +
                ".\n멤버십 등급을 올리면 더 올릴 수 있어요."
        } else serverMessage ?: "레슨 등록 한도를 넘었어요. 멤버십 등급을 올리면 더 올릴 수 있어요."

    companion object {
        const val CODE = "LESSON_MEMBERSHIP_REQUIRED"

        fun from(message: String?, body: JSONObject): LessonLimitException {
            val data = body.optJSONObject("data")
            return LessonLimitException(
                serverMessage = message,
                limit = body.intOrNull("limit") ?: data?.intOrNull("limit"),
                current = body.intOrNull("current") ?: data?.intOrNull("current") ?: data?.intOrNull("used"),
            )
        }
    }
}
