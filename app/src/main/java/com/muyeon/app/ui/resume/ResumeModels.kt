package com.muyeon.app.ui.resume

import com.muyeon.app.ui.quote.boolOrNull
import com.muyeon.app.ui.quote.doubleOrNull
import com.muyeon.app.ui.quote.intOrNull
import com.muyeon.app.ui.quote.map
import com.muyeon.app.ui.quote.stringList
import com.muyeon.app.ui.quote.stringOrNull
import org.json.JSONArray
import org.json.JSONObject

/**
 * 이력서 모델 — iOS `ResumeModels.swift` 1:1.
 *  스키마 정본: muyeon-backend/src/modules/resumes/profile-mirror.ts
 *
 * ⚠️ data JSON 은 **레거시 키 + 신규 키가 공존**한다(availableDays/availableTimeSlots 등).
 *   서버는 저장 시 spread 병합이라 클라가 모르는 키를 빼고 보내면 그 값이 날아간다.
 *   그래서 원본 JSONObject(raw)를 들고 있다가 저장 시 아는 키만 덮어쓴다(미지 키 보존).
 */

data class EduItem(var school: String = "", var major: String = "", var period: String = "") {
    companion object {
        fun from(o: JSONObject) = EduItem(o.optString("school"), o.optString("major"), o.optString("period"))
    }
    fun toJson(): JSONObject = JSONObject().put("school", school).put("major", major).put("period", period)
}

data class CareerItem(
    var academy: String = "",   // 기관(웹 폼과 동일 키)
    var position: String = "",
    var classes: String = "",
    var period: String = "",
) {
    companion object {
        fun from(o: JSONObject) =
            CareerItem(o.optString("academy"), o.optString("position"), o.optString("classes"), o.optString("period"))
    }
    fun toJson(): JSONObject = JSONObject()
        .put("academy", academy).put("position", position).put("classes", classes).put("period", period)
}

data class PerfItem(
    var year: String = "", var title: String = "", var role: String = "",
    /** ★ 2026-12-19 연결된 작품(공연 표 id) — 없으면 글만 보이는 줄. */
    var performanceId: Int? = null,
) {
    companion object {
        fun from(o: JSONObject) = PerfItem(
            o.optString("year"), o.optString("title"), o.optString("role"),
            if (o.isNull("performanceId")) null else o.optInt("performanceId").takeIf { it > 0 },
        )
    }
    /** 저장 — 연결이 있으면 그대로 보낸다. 없으면 키를 빼서 서버가 같은 줄(연도 + 제목)의 연결을 이어 붙이게 한다(null 은 끊기라 보내지 않는다). */
    fun toJson(): JSONObject = JSONObject().put("year", year).put("title", title).put("role", role).also { j ->
        performanceId?.let { j.put("performanceId", it) }
    }
}

data class ResumeBasic(
    var photo: String? = null,
    var name: String? = null,
    var birth: String? = null,   // YYYY.MM.DD
    var phone: String? = null,
    var email: String? = null,
) {
    companion object {
        fun from(o: JSONObject?) = o?.let {
            ResumeBasic(
                it.stringOrNull("photo"), it.stringOrNull("name"), it.stringOrNull("birth"),
                it.stringOrNull("phone"), it.stringOrNull("email"),
            )
        }
    }
    fun toJson(): JSONObject = JSONObject()
        .put("photo", photo).put("name", name).put("birth", birth).put("phone", phone).put("email", email)
}

data class ResumeEditorIdentity(
    val name: String,
    val birth: String,
    val phoneVerified: Boolean,
) {
    companion object {
        fun from(o: JSONObject): ResumeEditorIdentity {
            val digits = o.optString("birthDate").filter(Char::isDigit)
            val birth = if (digits.length == 8) {
                "${digits.substring(0, 4)}.${digits.substring(4, 6)}.${digits.substring(6, 8)}"
            } else ""
            return ResumeEditorIdentity(o.optString("name"), birth, o.optBoolean("phoneVerified", false))
        }
    }
}

data class DesiredCond(var job: String? = null, var region: String? = null, var salary: String? = null) {
    companion object {
        fun from(o: JSONObject?) = o?.let {
            DesiredCond(it.stringOrNull("job"), it.stringOrNull("region"), it.stringOrNull("salary"))
        }
    }
    fun toJson(): JSONObject = JSONObject().put("job", job).put("region", region).put("salary", salary)
}

/** 이력서 data — 레거시+신규 키 공존. raw 를 보존해 미지 키가 날아가지 않게 한다. */
data class ResumeData(
    var raw: JSONObject = JSONObject(),
    var basic: ResumeBasic? = null,
    var oneLiner: String? = null,
    var intro: String? = null,
    var image: String? = null,
    var images: List<String>? = null,
    var genres: List<String>? = null,
    var fields: List<String>? = null,
    /**
     * 가르칠 수 있는 수업 대상(KIDS/ELEM/TEEN/ADULT/EXAM/MAJOR).
     *  웹 이력서는 진작부터 저장하고 있었는데 앱에만 없어, 앱으로 쓴 이력서는 이 축이 빈 채였다.
     *  대타 목록의 '내 조건에 맞는 공고만'과 관심조건 매칭이 이 값을 본다.
     */
    var targets: List<String>? = null,
    var activeRegion: String? = null,
    var activeRegions: List<String>? = null,
    var activeRegionCode: String? = null,
    var desiredRegion: String? = null,
    var desiredRegionCode: String? = null,
    var availableDays: List<String>? = null,
    var availableTimeSlots: List<String>? = null,
    var educations: List<EduItem>? = null,
    var careers: List<CareerItem>? = null,
    var career: String? = null,          // 경력 버킷 NEW/Y1_3/…
    var certificates: String? = null,    // 여러 줄(줄당 1건) — 레거시 유지
    var performances: List<PerfItem>? = null,
    var awards: String? = null,
    var sns: List<String>? = null,
    var desired: DesiredCond? = null,
    // 레거시 학력(단일 문자열) — 신규 educations 비어있을 때 시드용
    var artMiddle: String? = null,
    var artHigh: String? = null,
    var university: String? = null,
    var gradSchool: String? = null,
    // 무용수(DANCER) 전용
    var gender: String? = null,
    var height: String? = null,
    var weight: String? = null,
    var companyCareer: String? = null,
    var videoUrl: String? = null,
    /** ★ 2026-12-23 포트폴리오 영상(숨긴 것 포함, 최대 3). null = 못 읽음 → 저장에 싣지 않아 서버 값 유지, 빈 목록 = 모두 삭제. */
    var portfolioVideos: List<com.muyeon.domain.model.video.PortfolioVideo>? = null,
    // 이력서 역할(TEACHER|DANCER) — 목록 필터/저장 태깅. 서버 정본 resumes.service.normalizeRole
    var roleIntent: String? = null,
    /** ★ 2026-12-20 내 레슨 스타일(리뷰 칩 코드, 최대 3) — 읽기 전용(지원자 화면 등). 저장 body 에는 넣지 않는다(프로필 PATCH 로만). */
    var lessonStyles: List<String>? = null,
) {
    /** 학력: 신규 배열 없으면 레거시 4필드에서 생성(iOS seededEducations). */
    fun seededEducations(): List<EduItem> {
        educations?.takeIf { it.isNotEmpty() }?.let { return it }
        return listOf(
            (artMiddle ?: "") to "예술중", (artHigh ?: "") to "예술고",
            (university ?: "") to "대학교", (gradSchool ?: "") to "대학원",
        ).filter { it.first.isNotEmpty() }.map { EduItem(school = it.first, major = it.second) }
    }

    /** 저장 payload — raw 위에 아는 키만 덮어쓴다(서버 spread 병합에서 미지 키 보존). */
    fun toJson(): JSONObject {
        val o = JSONObject(raw.toString())   // deep copy
        basic?.let { o.put("basic", it.toJson()) }
        o.putOpt("oneLiner", oneLiner); o.putOpt("intro", intro); o.putOpt("image", image)
        images?.let { o.put("images", JSONArray(it)) }
        genres?.let { o.put("genres", JSONArray(it)) }
        fields?.let { o.put("fields", JSONArray(it)) }
        targets?.let { o.put("targets", JSONArray(it)) }
        o.putOpt("activeRegion", activeRegion)
        activeRegions?.let { o.put("activeRegions", JSONArray(it)) }
        o.putOpt("activeRegionCode", activeRegionCode)
        o.putOpt("desiredRegion", desiredRegion); o.putOpt("desiredRegionCode", desiredRegionCode)
        availableDays?.let { o.put("availableDays", JSONArray(it)) }
        availableTimeSlots?.let { o.put("availableTimeSlots", JSONArray(it)) }
        educations?.let { list -> o.put("educations", JSONArray().apply { list.forEach { put(it.toJson()) } }) }
        careers?.let { list -> o.put("careers", JSONArray().apply { list.forEach { put(it.toJson()) } }) }
        o.putOpt("career", career); o.putOpt("certificates", certificates)
        performances?.let { list -> o.put("performances", JSONArray().apply { list.forEach { put(it.toJson()) } }) }
        o.putOpt("awards", awards)
        sns?.let { o.put("sns", JSONArray(it)) }
        desired?.let { o.put("desired", it.toJson()) }
        o.putOpt("gender", gender); o.putOpt("height", height); o.putOpt("weight", weight)
        o.putOpt("companyCareer", companyCareer); o.putOpt("videoUrl", videoUrl)
        // null 이면 원본에 있던 값도 빼서 보낸다 — 서버가 기존 영상을 그대로 둔다.
        portfolioVideos?.let { o.put(com.muyeon.data.common.PortfolioVideoJson.KEY, com.muyeon.data.common.PortfolioVideoJson.toJson(it)) }
            ?: o.remove(com.muyeon.data.common.PortfolioVideoJson.KEY)
        o.putOpt("roleIntent", roleIntent)
        // ★ 2026-12-20 레슨 스타일은 프로필 값(PATCH /auth/me/profile)이라 이력서 저장에 싣지 않는다 — 예전 raw 값도 뺀다.
        o.remove("lessonStyles")
        return o
    }

    companion object {
        fun from(o: JSONObject?): ResumeData {
            if (o == null) return ResumeData()
            return ResumeData(
                raw = o,
                basic = ResumeBasic.from(o.optJSONObject("basic")),
                oneLiner = o.stringOrNull("oneLiner"),
                intro = o.stringOrNull("intro"),
                image = o.stringOrNull("image"),
                images = o.stringList("images"),
                genres = o.stringList("genres"),
                fields = o.stringList("fields"),
                targets = o.stringList("targets"),
                activeRegion = o.stringOrNull("activeRegion"),
                activeRegions = o.stringList("activeRegions"),
                activeRegionCode = o.stringOrNull("activeRegionCode"),
                desiredRegion = o.stringOrNull("desiredRegion"),
                desiredRegionCode = o.stringOrNull("desiredRegionCode"),
                availableDays = o.stringList("availableDays"),
                availableTimeSlots = o.stringList("availableTimeSlots"),
                educations = o.optJSONArray("educations")?.map { EduItem.from(it) },
                careers = o.optJSONArray("careers")?.map { CareerItem.from(it) },
                career = o.stringOrNull("career"),
                certificates = o.stringOrNull("certificates"),
                performances = o.optJSONArray("performances")?.map { PerfItem.from(it) },
                awards = o.stringOrNull("awards"),
                sns = o.stringList("sns"),
                desired = DesiredCond.from(o.optJSONObject("desired")),
                artMiddle = o.stringOrNull("artMiddle"),
                artHigh = o.stringOrNull("artHigh"),
                university = o.stringOrNull("university"),
                gradSchool = o.stringOrNull("gradSchool"),
                gender = o.stringOrNull("gender"),
                height = o.stringOrNull("height"),
                weight = o.stringOrNull("weight"),
                companyCareer = o.stringOrNull("companyCareer"),
                videoUrl = o.stringOrNull("videoUrl"),
                portfolioVideos = com.muyeon.data.common.PortfolioVideoJson.listOrNull(o),
                roleIntent = o.stringOrNull("roleIntent"),
                lessonStyles = if (o.has("lessonStyles")) com.muyeon.app.ui.lessonstyle.LessonStyles.parse(o, "lessonStyles") else null,
            )
        }
    }
}

data class ResumeListItem(val id: Int, val title: String, val isDefault: Boolean, val needsPeriodFix: Boolean?) {
    companion object {
        fun from(o: JSONObject) = ResumeListItem(
            o.optInt("id"), o.optString("title"),
            o.optBoolean("isDefault", false), o.boolOrNull("needsPeriodFix"),
        )
    }
}

data class ResumeDetail(val id: Int, var title: String, var data: ResumeData) {
    companion object {
        fun from(o: JSONObject): ResumeDetail {
            val data = ResumeData.from(o.optJSONObject("data"))
            // ★ 2026-12-20 레슨 스타일 — 서버가 맨 위에 주면 그 값, 아니면 data 안의 값.
            if (o.has("lessonStyles")) data.lessonStyles = com.muyeon.app.ui.lessonstyle.LessonStyles.parse(o, "lessonStyles")
            return ResumeDetail(o.optInt("id"), o.optString("title"), data)
        }
    }
}

/** 공개범위 플래그 — profileHidden(강사 목록 전체 숨김)은 별도. */
data class FieldVisibilityFlags(
    val flags: MutableMap<String, Boolean> = mutableMapOf(),
    var careerItems: List<Int>? = null,
    var performanceItems: List<Int>? = null,
) {
    /** iOS isOn — 값이 명시적으로 false 일 때만 꺼짐(미설정=켜짐). */
    fun isOn(key: String): Boolean = flags[key] != false
    fun set(key: String, on: Boolean) { flags[key] = on }

    fun toJson(): JSONObject = JSONObject().apply {
        flags.forEach { (k, v) -> put(k, v) }
        careerItems?.let { put("careerItems", JSONArray(it)) }
        performanceItems?.let { put("performanceItems", JSONArray(it)) }
    }

    companion object {
        /**
         * 서버가 받는 공개 키(profile-mirror.ts VISIBILITY_KEYS)와 강사 기준 이름(iOS FieldVisibilityView 순서).
         *  ★ 2026-12-20 서버에 없는 "contact" 를 뺐다 — 토글을 꺼도 아무것도 숨겨지지 않았다.
         */
        val KEYS = listOf(
            "photo" to "프로필 사진", "name" to "이름", "oneLiner" to "한줄 소개", "fields" to "전문 분야",
            "region" to "활동 지역", "body" to "신체정보 (성별·키·몸무게)", "lessonTime" to "레슨 가능 시간",
            "career" to "경력", "education" to "학력", "certificate" to "자격증", "performance" to "공연 이력",
            "award" to "수상 이력", "sns" to "SNS 링크",
        )

        fun from(o: JSONObject?): FieldVisibilityFlags {
            val f = FieldVisibilityFlags()
            if (o == null) return f
            KEYS.forEach { (k, _) -> if (o.has(k) && !o.isNull(k)) f.flags[k] = o.optBoolean(k, true) }
            f.careerItems = o.optJSONArray("careerItems")?.let { arr -> (0 until arr.length()).map { arr.optInt(it) } }
            f.performanceItems = o.optJSONArray("performanceItems")?.let { arr -> (0 until arr.length()).map { arr.optInt(it) } }
            return f
        }
    }
}

/** 공개 프로필(/teachers/:id) — 미러된 profile 스프레드 응답. */
data class PublicProfile(
    val id: Int,
    val name: String?,
    val image: String?,
    val images: List<String>?,
    val oneLiner: String?,
    val intro: String?,
    val genres: List<String>?,
    val fields: List<String>?,
    val activeRegion: String?,
    val availableDays: List<String>?,
    val availableTimeSlots: List<String>?,
    val career: String?,
    val careers: List<CareerItem>?,
    val educations: List<EduItem>?,
    val certificates: String?,
    val performances: List<PerfItem>?,
    val awards: String?,
    val sns: List<String>?,
    val ratingAvg: Double?,
    val ratingCount: Int?,
    val contactVisible: Boolean?,
    val contactPhone: String?,  // 서버가 열람 권한을 판단해 내려준 번호(contactVisible 과 한 쌍)
    val scrapped: Boolean?,
    val chatRoomId: Int?,       // 기존 채팅방 — 있어야만 [문의하기] 노출
    val phone: String?,         // 원장+이용권(full) 열람 시에만 서버가 내려줌
    val email: String?,
    val full: Boolean?,         // 전체 이력서 열람됨(이용권/본인)
    val selfView: Boolean?,     // 본인 열람(서버 키는 "self")
    val isDemoProfile: Boolean?, // 무용연 공식 프로필 예시 — 거래 CTA 비활성
    val myQuoteId: Int?,
    val myQuoteHasResponse: Boolean?,
    val badges: CredentialBadges? = null, // ★ 2026-10-12 본인 인증·전문 정보 확인 배지
    // ★ 2026-12-21 멤버십 정리 — 사진형 상세컷은 detailType=IMAGE + 상세컷이 있으면 보인다(멤버십 여부를 읽지 않는다).
    val detailType: String? = null,          // TEXT | IMAGE(상세컷 세로 스택)
    val detailImages: List<String>? = null,
    val desiredRegion: String? = null,
    val desiredSalary: String? = null,
    val companyCareer: String? = null,
    val videoUrl: String? = null,   // ★ 2026-10-31 영상 포트폴리오 링크(카드 '영상 보유'와 같은 값)
    val careerYears: String? = null, // ★ 2026-11-04 기본 정보 '경력' 줄(웹 TeacherDetail careerLabel · careerYears)
    /** ★ 2026-12-20 내 레슨 스타일(코드, 최대 3) — 없으면 빈 목록, 줄을 그리지 않는다. */
    val lessonStyles: List<String> = emptyList(),
    /** ★ 2026-12-24 위 코드의 글자(같은 순서) — 서버가 함께 준다. 지원자 이력서처럼 없으면 화면이 목록에서 찾는다. */
    val lessonStyleLabels: List<String> = emptyList(),
    val targets: List<String> = emptyList(),
    /** ★ 2026-12-23 포트폴리오 영상(숨긴 것은 서버가 뺀다). */
    val portfolioVideos: List<com.muyeon.domain.model.video.PortfolioVideo> = emptyList(),
) {
    companion object {
        /**
         * 지원자 응답 → 공개 프로필. iOS `PublicProfileDTO.init(applicant:)` 1:1.
         *  ★ 연락처/이메일은 항상 비운다 — 지원자 이력서에는 노출하지 않는 규약.
         */
        fun from(applicant: Applicant): PublicProfile {
            val d = applicant.mergedData
            return PublicProfile(
                id = applicant.applicantId,
                name = d.basic?.name ?: applicant.applicantName,
                image = d.image ?: d.basic?.photo,
                images = d.images,
                oneLiner = d.oneLiner, intro = d.intro,
                genres = d.genres, fields = d.fields,
                activeRegion = d.activeRegion,
                availableDays = d.availableDays, availableTimeSlots = d.availableTimeSlots,
                career = d.career, careers = d.careers,
                educations = d.seededEducations(),
                certificates = d.certificates, performances = d.performances,
                awards = d.awards, sns = d.sns,
                ratingAvg = null, ratingCount = null,
                contactVisible = false, contactPhone = null,
                scrapped = false, chatRoomId = null,
                phone = null, email = null,
                full = true, selfView = false,
                isDemoProfile = false,
                myQuoteId = null, myQuoteHasResponse = null,
                badges = applicant.applicantBadges,
                lessonStyles = com.muyeon.app.ui.lessonstyle.LessonStyles.normalize(d.lessonStyles),
                targets = d.targets.orEmpty(),
                portfolioVideos = d.portfolioVideos.orEmpty().filterNot { it.hidden },
            )
        }

        fun from(o: JSONObject) = PublicProfile(
            id = o.optInt("id"),
            name = o.stringOrNull("name"), image = o.stringOrNull("image"), images = o.stringList("images"),
            oneLiner = o.stringOrNull("oneLiner"), intro = o.stringOrNull("intro"),
            genres = o.stringList("genres"), fields = o.stringList("fields"),
            activeRegion = o.stringOrNull("activeRegion"),
            availableDays = o.stringList("availableDays"), availableTimeSlots = o.stringList("availableTimeSlots"),
            career = o.stringOrNull("career"),
            careers = o.optJSONArray("careers")?.map { CareerItem.from(it) },
            educations = o.optJSONArray("educations")?.map { EduItem.from(it) },
            certificates = o.stringOrNull("certificates"),
            performances = o.optJSONArray("performances")?.map { PerfItem.from(it) },
            awards = o.stringOrNull("awards"), sns = o.stringList("sns"),
            ratingAvg = o.doubleOrNull("ratingAvg"), ratingCount = o.intOrNull("ratingCount"),
            contactVisible = o.boolOrNull("contactVisible"),
            contactPhone = o.stringOrNull("contactPhone"),
            scrapped = o.boolOrNull("scrapped"),
            chatRoomId = o.intOrNull("chatRoomId"),
            phone = o.stringOrNull("phone"), email = o.stringOrNull("email"),
            full = o.boolOrNull("full"),
            selfView = o.boolOrNull("self"),
            isDemoProfile = o.boolOrNull("isDemoProfile"),
            myQuoteId = o.optJSONObject("myQuote")?.intOrNull("quoteId"),
            myQuoteHasResponse = o.optJSONObject("myQuote")?.boolOrNull("hasResponse"),
            badges = CredentialBadges.from(o.optJSONObject("badges")),
            detailType = o.stringOrNull("detailType"),
            detailImages = o.stringList("detailImages"),
            desiredRegion = o.stringOrNull("desiredRegion"),
            desiredSalary = o.stringOrNull("desiredSalary"),
            companyCareer = o.stringOrNull("companyCareer"),
            videoUrl = o.stringOrNull("videoUrl"),
            careerYears = o.opt("careerYears")?.takeIf { it != org.json.JSONObject.NULL }?.toString()?.takeIf { it.isNotBlank() && it != "null" },
            lessonStyles = com.muyeon.app.ui.lessonstyle.LessonStyles.parse(o, "lessonStyles"),
            lessonStyleLabels = com.muyeon.app.ui.lessonstyle.LessonStyles.parse(o, "lessonStyleLabels"),
            targets = o.stringList("targets").orEmpty(),
            portfolioVideos = com.muyeon.data.common.PortfolioVideoJson.list(o).filterNot { it.hidden },
        )
    }
}

/** 원장이 여는 지원자 상세 — 지원 메타 + 이력서 원본. */
/** 지원 공고 종류 — iOS `ApplicantPostingKind` 1:1. */
enum class ApplicantPostingKind(val raw: String) {
    JOB("JOB"),   // 구인 공고
    SUB("SUB"),   // 대타 공고
    /** ★ 2026-11-08 캐스팅 공고 지원자 — 열람·채팅만(확정 버튼 없음, 웹 ApplicantResume isCastingApplication 과 같다). */
    CASTING("CASTING");

    val apiPath: String get() = when (this) { SUB -> "subs"; CASTING -> "casting"; JOB -> "jobs" }
    val confirmTitle: String get() = when (this) { SUB -> "대타 확정"; CASTING -> "캐스팅 확정"; JOB -> "채용 확정" }

    companion object {
        fun from(s: String?) = when (s) { "SUB" -> SUB; "CASTING" -> CASTING; else -> JOB }
    }
}

data class Applicant(
    val id: Int,
    val applicantId: Int,
    val applicantName: String?,
    val applicantType: String?,
    // 지원자가 프로필 노출 멤버십 보유 — true 면 공개 프로필 화면을 그대로 보여준다(iOS 와 동일)
    val profileMembershipActive: Boolean?,
    val postingHeadcount: Int?,
    val applicantPhone: String?,
    val phoneUnlocked: Boolean?,
    val status: String?,
    val appliedAt: String?,
    // ★ 2026-10-05 지금 상태 안내용 — 서버가 결과를 정하고 화면은 문장만 고른다.
    val canceledBy: String? = null,          // WITHDRAW(확정 전 수락 철회) / TEACHER / POSTER
    val resultReason: String? = null,        // CONFIRMED_OTHER / CLOSED / EXPIRED / DELETED
    val acceptedPay: Int? = null,
    val viaDispatch: Boolean? = null,
    val postingStatus: String? = null,
    val postingConfirmedApplicationId: Int? = null,
    val postingClassStartAt: String? = null,
    val applicantProfile: ResumeData?,
    val applicantBadges: CredentialBadges? = null, // ★ 2026-10-12
    val resumeTitle: String?,
    val resumeData: ResumeData?,
    /** ★ 2026-12-21 대타 매너 온도(대타 지원만 · 예전 서버는 null). */
    val applicantManner: com.muyeon.domain.model.account.SubManner? = null,
) {
    /**
     * 웹과 동일 규칙 — 공개 프로필 위에 첨부 이력서를 덮어 병합.
     *  첨부에 값이 있는 키만 덮는다(iOS mergedData take()).
     */
    val mergedData: ResumeData
        get() {
            val base = applicantProfile ?: ResumeData()
            val a = resumeData ?: return base
            return base.copy(
                basic = a.basic ?: base.basic,
                oneLiner = a.oneLiner ?: base.oneLiner,
                intro = a.intro ?: base.intro,
                image = a.image ?: base.image,
                images = a.images ?: base.images,
                genres = a.genres ?: base.genres,
                fields = a.fields ?: base.fields,
                activeRegion = a.activeRegion ?: base.activeRegion,
                activeRegions = a.activeRegions ?: base.activeRegions,
                activeRegionCode = a.activeRegionCode ?: base.activeRegionCode,
                desiredRegion = a.desiredRegion ?: base.desiredRegion,
                desiredRegionCode = a.desiredRegionCode ?: base.desiredRegionCode,
                availableDays = a.availableDays ?: base.availableDays,
                availableTimeSlots = a.availableTimeSlots ?: base.availableTimeSlots,
                educations = a.educations ?: base.educations,
                careers = a.careers ?: base.careers,
                career = a.career ?: base.career,
                certificates = a.certificates ?: base.certificates,
                performances = a.performances ?: base.performances,
                awards = a.awards ?: base.awards,
                sns = a.sns ?: base.sns,
                desired = a.desired ?: base.desired,
                artMiddle = a.artMiddle ?: base.artMiddle,
                artHigh = a.artHigh ?: base.artHigh,
                university = a.university ?: base.university,
                gradSchool = a.gradSchool ?: base.gradSchool,
                gender = a.gender ?: base.gender,
                height = a.height ?: base.height,
                weight = a.weight ?: base.weight,
                companyCareer = a.companyCareer ?: base.companyCareer,
                videoUrl = a.videoUrl ?: base.videoUrl,
                portfolioVideos = a.portfolioVideos ?: base.portfolioVideos,
            )
        }

    companion object {
        fun from(o: JSONObject): Applicant {
            val r = o.optJSONObject("resume")
            return Applicant(
                id = o.optInt("id"), applicantId = o.optInt("applicantId"),
                applicantName = o.stringOrNull("applicantName"),
                applicantType = o.stringOrNull("applicantType"),
                profileMembershipActive = o.boolOrNull("profileMembershipActive"),
                postingHeadcount = if (o.has("postingHeadcount")) o.optInt("postingHeadcount") else null,
                applicantPhone = o.stringOrNull("applicantPhone"),
                phoneUnlocked = o.boolOrNull("phoneUnlocked"),
                status = o.stringOrNull("status"), appliedAt = o.stringOrNull("appliedAt"),
                canceledBy = o.stringOrNull("canceledBy"),
                resultReason = o.stringOrNull("resultReason"),
                acceptedPay = o.intOrNull("acceptedPay"),
                viaDispatch = o.boolOrNull("viaDispatch"),
                postingStatus = o.stringOrNull("postingStatus"),
                postingConfirmedApplicationId = o.intOrNull("postingConfirmedApplicationId"),
                postingClassStartAt = o.stringOrNull("postingClassStartAt"),
                applicantProfile = o.optJSONObject("applicantProfile")?.let { ResumeData.from(it) },
                applicantBadges = CredentialBadges.from(o.optJSONObject("applicantBadges")),
                resumeTitle = r?.stringOrNull("title"),
                resumeData = r?.optJSONObject("data")?.let { ResumeData.from(it) },
                applicantManner = o.optJSONObject("applicantManner")?.let(::mannerFrom),
            )
        }

        /** applicantManner { temperature, shown, ratingCount, doneCount, topTags[{code,label,count}] }. */
        private fun mannerFrom(m: JSONObject): com.muyeon.domain.model.account.SubManner {
            val tags = m.optJSONArray("topTags")
            return com.muyeon.domain.model.account.SubManner(
                temperature = m.optDouble("temperature", com.muyeon.domain.model.account.SubManner.BASE).takeIf { !it.isNaN() }
                    ?: com.muyeon.domain.model.account.SubManner.BASE,
                shown = m.optBoolean("shown", false),
                ratingCount = m.optInt("ratingCount", 0),
                doneCount = m.optInt("doneCount", 0),
                topTags = if (tags == null) emptyList() else (0 until tags.length()).mapNotNull { i ->
                    val t = tags.optJSONObject(i) ?: return@mapNotNull null
                    val code = t.optString("code").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    com.muyeon.domain.model.account.SubMannerTag(code, t.optString("label").ifBlank { code }, t.optInt("count", 0))
                },
            )
        }
    }
}

/**
 * 긴급 대타 알림 조건 — iOS `SubDispatchPrefs` 1:1. 지역·장르·대상·시간대는 서버가 프로필 본문으로 매칭하고
 *  요일은 보지 않으므로 앱은 타임 수·타임당 최소 금액만 다룬다. null = 상관없음. GET 의 그 밖의 키는 무시한다.
 */
data class SubDispatchPrefs(
    val enabled: Boolean = false,
    val minClassCount: Int? = null,
    val maxClassCount: Int? = null,
    val minPayPerSession: Int? = null,
) {
    /** PUT 본문 — '상관없음'(null)은 키를 빼지 않고 null 로 보내야 서버가 이전 값을 지운다. */
    fun toJson(): JSONObject = JSONObject()
        .put("enabled", enabled)
        .put("minClassCount", minClassCount ?: JSONObject.NULL)
        .put("maxClassCount", maxClassCount ?: JSONObject.NULL)
        .put("minPayPerSession", minPayPerSession ?: JSONObject.NULL)

    companion object {
        fun from(o: JSONObject) = SubDispatchPrefs(
            enabled = o.optBoolean("enabled", false),
            minClassCount = o.intOrNull("minClassCount"),
            maxClassCount = o.intOrNull("maxClassCount"),
            minPayPerSession = o.intOrNull("minPayPerSession"),
        )
    }
}
