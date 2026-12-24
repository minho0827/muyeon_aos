package com.muyeon.network.dto.recruit

import com.muyeon.domain.model.recruit.JobCard
import com.muyeon.domain.model.recruit.RecruitCategory
import com.muyeon.domain.model.recruit.SubRow
import com.squareup.moshi.JsonClass

/** jobs.service.ts listPage 카드(설명·사진 묶음 제외 + details{deadline}). */
@JsonClass(generateAdapter = true)
data class JobCardDto(
    val id: Long? = null, val title: String? = null, val academy: String? = null,
    val image: String? = null, val imageUrl: String? = null,
    val genre: String? = null, val job: String? = null, val region: String? = null,
    val days: String? = null, val time: String? = null, val pay: String? = null, val salary: String? = null,
    val fields: List<String>? = null, val details: JobDetailsDto? = null, val createdAt: String? = null,
    /** ★ 2026-12-17 포인트 3차 끌어올림 강조(꺼짐이면 없음). */
    val highlighted: Boolean? = null,
    /** ★ 12-17 대표 사진 기본 이미지(사진 없고 스위치 켜짐일 때만). */
    val coverDefault: com.muyeon.network.dto.write.CoverDefaultDto? = null,
    /** ★ 2026-12-18 파워 공고 모양(객체 · 옛 응답은 JSON 글자일 수 있음) · 끝나는 시각. 파워가 아니면 없음. */
    val powerStyle: Any? = null,
    val powerUntil: String? = null,
) {
    /** [power] true = 파워 줄 항목(모양이 없어도 기본 모양). */
    fun toDomain(power: Boolean = false) = id?.let {
        JobCard(
            it, title?.takeIf { t -> t.isNotBlank() }.orEmpty(), academy?.takeIf { a -> a.isNotBlank() },
            (image?.takeIf { s -> s.isNotBlank() } ?: imageUrl?.takeIf { s -> s.isNotBlank() })?.takeIf { s -> s.isNotBlank() }, genre?.takeIf { s -> s.isNotBlank() }, job?.takeIf { s -> s.isNotBlank() },
            region?.takeIf { s -> s.isNotBlank() }, days?.takeIf { s -> s.isNotBlank() }, time?.takeIf { s -> s.isNotBlank() },
            pay?.takeIf { s -> s.isNotBlank() }, salary, fields.orEmpty(), details?.deadline, createdAt, highlighted == true,
            power = com.muyeon.domain.model.recruit.PowerStyle.fromRaw(powerStyle) ?: com.muyeon.domain.model.recruit.PowerStyle.DEFAULT.takeIf { power },
            powerUntil = powerUntil?.takeIf { s -> s.isNotBlank() },
        )
    }
}

/** ★ 2026-12-18 GET /jobs/power — { items:[…] } (배열로 와도 받는다 — 저장소에서 가른다). */
@JsonClass(generateAdapter = true)
data class PowerJobsDto(val items: List<JobCardDto>? = null)

@JsonClass(generateAdapter = true)
data class JobDetailsDto(val deadline: String? = null)

@JsonClass(generateAdapter = true)
data class JobCategoriesDto(val items: List<JobCategoryDto>? = null)

@JsonClass(generateAdapter = true)
data class JobCategoryDto(val code: String? = null, val name: String? = null) {
    fun toDomain() = RecruitCategory(code?.trim().orEmpty(), name?.trim().orEmpty()).takeIf { it.code.isNotEmpty() && it.name.isNotEmpty() }
}

/** subs.service.ts list 행. 금액 변경은 웹 payChangeOf(constants/subDispatch.js)와 같은 규칙으로 계산. */
@JsonClass(generateAdapter = true)
data class SubRowDto(
    val id: Long? = null, val title: String? = null, val academy: String? = null, val region: String? = null,
    val genre: String? = null, val target: String? = null, val scheduleType: String? = null, val classCount: Int? = null,
    val classDate: String? = null, val classTime: String? = null, val salary: String? = null, val pay: String? = null,
    val payChangedAt: String? = null, val currentPay: Double? = null, val prevPay: Double? = null,
    /** ★ 2026-12-17 포인트 3차 끌어올림 강조(꺼짐이면 없음). */
    val highlighted: Boolean? = null,
) {
    fun toDomain(nowMs: Long, parse: (String?) -> Long?) = id?.let {
        val changedAt = parse(payChangedAt)
        val recent = changedAt != null && nowMs - changedAt < 24 * 3600 * 1000L
        val change = if (!recent || currentPay == null || prevPay == null || currentPay == prevPay) 0 else if (currentPay > prevPay) 1 else -1
        SubRow(it, title?.takeIf { t -> t.isNotBlank() }, academy?.takeIf { a -> a.isNotBlank() }, region?.takeIf { s -> s.isNotBlank() },
            genre?.takeIf { s -> s.isNotBlank() }, target, scheduleType, classCount, classDate, classTime, salary, pay?.takeIf { s -> s.isNotBlank() }, change, highlighted == true)
    }
}

/** POST /subs 본문(CreateSubDto). null 칸은 보내지 않는다(Moshi 기본). */
@JsonClass(generateAdapter = true)
data class SubCreateBody(
    val title: String, val academy: String?, val genre: String?, val target: String?, val fields: List<String>,
    val scheduleType: String?, val classDate: String?, val classTime: String?, val classCount: Int?,
    val region: String?, val regionCode: String?, val salary: String?, val pay: String?, val description: String?,
    val career: String? = null, val image: String? = null,
    /** ★ 12-17 대표 사진 기본 이미지(비트) 번호 — null 이면 안 보냄. */
    val coverDefaultId: Int? = null,
    /** ★ 12-24 DRAFT | OPEN · 넣은 AI 공고 글 번호. */
    val status: String? = null, val aiRunId: Int? = null,
)

@JsonClass(generateAdapter = true)
data class CreatedIdDto(val id: Long? = null)

@JsonClass(generateAdapter = true)
data class RecruitPrefillDto(val sub: SubPrefillPartDto? = null)

@JsonClass(generateAdapter = true)
data class SubPrefillPartDto(val form: Map<String, String>? = null, val fields: List<String>? = null) {
    fun toDomain(): com.muyeon.domain.model.recruit.SubPrefill {
        val f = form.orEmpty()
        fun v(k: String) = f[k]?.takeIf { it.isNotBlank() }
        return com.muyeon.domain.model.recruit.SubPrefill(v("title"), v("genre"), v("target"), v("region"), v("regionCode"),
            v("classDate"), v("classTime"), v("content") ?: v("description"), fields.orEmpty())
    }
}
