package com.muyeon.network.dto.account

import com.muyeon.domain.model.account.MySubManner
import com.muyeon.domain.model.account.SubManner
import com.muyeon.domain.model.account.SubMannerTag
import com.muyeon.domain.model.account.SubRatingForm
import com.muyeon.domain.model.account.SubRatingMine
import com.muyeon.domain.model.account.SubRatingOption
import com.muyeon.domain.model.account.SubRatingPending
import com.muyeon.domain.model.account.SubRatingReceived
import com.muyeon.domain.model.account.SubRatingTheirs
import com.squareup.moshi.JsonClass

/* ★ 2026-12-21 대타 매너 온도 · 서로 평가 — 서버 sub-rating.service.ts(form · mine · mannerOf) 응답 모양. */

@JsonClass(generateAdapter = true)
data class SubMannerTagDto(val code: String? = null, val label: String? = null, val count: Double? = null)

/** applicantManner · manner — { temperature, shown, ratingCount, doneCount, topTags }. */
@JsonClass(generateAdapter = true)
data class SubMannerDto(
    val temperature: Double? = null, val shown: Boolean? = null, val ratingCount: Double? = null,
    val doneCount: Double? = null, val topTags: List<SubMannerTagDto>? = null,
) {
    fun toDomain() = SubManner(
        temperature = temperature ?: SubManner.BASE,
        shown = shown == true,
        ratingCount = ratingCount?.toInt() ?: 0,
        doneCount = doneCount?.toInt() ?: 0,
        topTags = topTags.orEmpty().mapNotNull { t ->
            val code = t.code?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            SubMannerTag(code, t.label?.takeIf { it.isNotBlank() } ?: code, t.count?.toInt() ?: 0)
        },
    )
}

@JsonClass(generateAdapter = true)
data class SubRatingPendingDto(
    val applicationId: Long? = null, val postingId: Long? = null, val postingTitle: String? = null,
    val classDate: String? = null, val classTime: String? = null, val side: String? = null,
    val partnerId: Long? = null, val partnerName: String? = null, val closesAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class SubRatingReceivedDto(
    val applicationId: Long? = null, val postingTitle: String? = null, val classDate: String? = null,
    val mood: String? = null, val moodLabel: String? = null, val tags: List<String>? = null, val createdAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class MySubMannerDto(
    val manner: SubMannerDto? = null, val pending: List<SubRatingPendingDto>? = null,
    val received: List<SubRatingReceivedDto>? = null, val waitingCount: Double? = null,
) {
    fun toDomain() = MySubManner(
        manner = manner?.toDomain() ?: SubManner.EMPTY,
        pending = pending.orEmpty().mapNotNull { p ->
            SubRatingPending(
                applicationId = p.applicationId ?: return@mapNotNull null, postingId = p.postingId,
                postingTitle = p.postingTitle?.takeIf { it.isNotBlank() }, classDate = p.classDate?.takeIf { it.isNotBlank() },
                classTime = p.classTime?.takeIf { it.isNotBlank() }, side = p.side.orEmpty(),
                partnerName = p.partnerName?.takeIf { it.isNotBlank() }, closesAt = p.closesAt,
            )
        },
        received = received.orEmpty().mapNotNull { r ->
            SubRatingReceived(
                applicationId = r.applicationId ?: return@mapNotNull null, postingTitle = r.postingTitle?.takeIf { it.isNotBlank() },
                moodLabel = r.moodLabel.orEmpty(), tags = r.tags.orEmpty().filter { it.isNotBlank() }, createdAt = r.createdAt,
            )
        },
        waitingCount = waitingCount?.toInt() ?: 0,
    )
}

@JsonClass(generateAdapter = true)
data class SubRatingOptionDto(val code: String? = null, val label: String? = null)

@JsonClass(generateAdapter = true)
data class SubRatingOptionsDto(
    val moods: List<SubRatingOptionDto>? = null, val goodTags: List<SubRatingOptionDto>? = null, val badTags: List<SubRatingOptionDto>? = null,
)

@JsonClass(generateAdapter = true)
data class SubRatingMineDto(val mood: String? = null, val goodTags: List<String>? = null, val badTags: List<String>? = null, val paid: String? = null)

@JsonClass(generateAdapter = true)
data class SubRatingTheirsDto(val mood: String? = null, val goodTags: List<String>? = null, val labels: List<String>? = null)

@JsonClass(generateAdapter = true)
data class SubRatingFormDto(
    val applicationId: Long? = null, val postingTitle: String? = null, val classDate: String? = null, val classTime: String? = null,
    val side: String? = null, val partnerName: String? = null, val canRate: Boolean? = null, val locked: Boolean? = null,
    val notYet: Boolean? = null, val closed: Boolean? = null, val canEditPaid: Boolean? = null,
    val options: SubRatingOptionsDto? = null, val mine: SubRatingMineDto? = null, val partnerRated: Boolean? = null,
    val theirs: SubRatingTheirsDto? = null,
    /** ★ 12-21 확정 때 정한 금액(타임당) — 없으면 null. */
    val agreedPay: Double? = null,
) {
    fun toDomain(fallbackId: Long): SubRatingForm {
        fun opts(l: List<SubRatingOptionDto>?) = l.orEmpty().mapNotNull { o ->
            val c = o.code?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            SubRatingOption(c, o.label?.takeIf { it.isNotBlank() } ?: c)
        }
        return SubRatingForm(
            applicationId = applicationId ?: fallbackId,
            postingTitle = postingTitle?.takeIf { it.isNotBlank() }, classDate = classDate?.takeIf { it.isNotBlank() },
            classTime = classTime?.takeIf { it.isNotBlank() }, side = side.orEmpty(), partnerName = partnerName?.takeIf { it.isNotBlank() },
            canRate = canRate == true, locked = locked == true, notYet = notYet == true, closed = closed == true,
            canEditPaid = canEditPaid == true,
            moods = opts(options?.moods), goodTags = opts(options?.goodTags), badTags = opts(options?.badTags),
            mine = mine?.mood?.takeIf { it.isNotBlank() }?.let {
                SubRatingMine(it, mine.goodTags.orEmpty(), mine.badTags.orEmpty(), mine.paid?.takeIf { p -> p.isNotBlank() })
            },
            partnerRated = partnerRated == true,
            theirs = theirs?.mood?.takeIf { it.isNotBlank() }?.let { SubRatingTheirs(it, theirs.labels.orEmpty()) },
            agreedPay = agreedPay?.toInt()?.takeIf { it > 0 },
        )
    }
}

/** POST 본문 — paid 는 대타 강사만(null 이면 Moshi 가 빼고 보낸다 · 서버는 없음=null). */
@JsonClass(generateAdapter = true)
data class SubRatingBody(val mood: String, val goodTags: List<String>, val badTags: List<String>, val paid: String? = null)

@JsonClass(generateAdapter = true)
data class SubRatingPaidBody(val paid: String)
