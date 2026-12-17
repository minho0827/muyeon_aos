package com.muyeon.app.ui.postingdetail

import androidx.annotation.StringRes
import com.muyeon.app.R
import com.muyeon.app.ui.theme.CategoryColors.Level
import com.muyeon.domain.model.scrap.ScrapTarget
import org.json.JSONObject
import java.time.LocalDate

/** 공고 종류 — 주소·찜·문구만 다르다. 화면은 종류마다 따로 있다(JobDetailScreen · SubDetailScreen · CastingDetailScreen). */
enum class DetailKind(val code: String, val path: String, val scrap: ScrapTarget, @StringRes val title: Int, @StringRes val similarTitle: Int) {
    JOB("JOB", "jobs", ScrapTarget.JOB, R.string.posting_detail_title_job, R.string.posting_similar),
    SUB("SUB", "subs", ScrapTarget.SUB, R.string.posting_detail_title_sub, R.string.posting_similar_sub),
    CASTING("CASTING", "casting", ScrapTarget.CASTING, R.string.posting_detail_title_casting, R.string.posting_similar),
}

/** 머리 칩 한 개. */
data class HeadChip(val text: String, val level: Level)

/** 상세 본문 한 줄 — 순서대로 그린다. 값이 빈 것은 만들지 않는다. */
sealed interface PostingItem {
    data class Section(@StringRes val title: Int) : PostingItem
    data class Field(@StringRes val label: Int, val value: String) : PostingItem
    data class Area(@StringRes val label: Int, val value: String) : PostingItem
    data class Link(@StringRes val label: Int, @StringRes val text: Int, val url: String) : PostingItem
    data class Note(@StringRes val text: Int) : PostingItem
    /** 대타 급여 변경 — 이전 값(취소선) + 나머지 글 + 변경 이력 줄. */
    data class PayChange(val before: String?, val after: String?, val history: List<String>) : PostingItem
}

/** 접수 기간 상자의 상태 줄. */
sealed interface DeadlineState {
    data object Closed : DeadlineState
    data class Open(@StringRes val text: Int) : DeadlineState
    data class Empty(@StringRes val text: Int) : DeadlineState
    data class Counting(val end: LocalDate, val urgent: Boolean) : DeadlineState
    data object Unknown : DeadlineState
}

data class DeadlineBox(
    val start: String?,
    /** 끝 날짜. 무기한이면 null 이고 [endRes] 문구를 쓴다. */
    val end: String?,
    @StringRes val endRes: Int?,
    @StringRes val endLabel: Int,
    val state: DeadlineState,
    val applyMethod: String?,
    val applicants: ApplicantStat?,
)

sealed interface ApplicantStat {
    data object Few : ApplicantStat
    data class Count(val n: Int) : ApplicantStat
}

data class PostingLocation(val name: String, val address: String, val lat: Double?, val lng: Double?)

/** 하단 버튼을 누르면 할 일. null 이면 눌리지 않는 상태 문구. */
enum class BarAction { APPLY, CANCEL_CONFIRMED, WITHDRAW, OPEN_LINK }

data class BarButton(@StringRes val label: Int, val action: BarAction? = null, val arg: String? = null)

/** 대타 하단 버튼 위 한 줄. */
data class SubHint(@StringRes val text: Int, val args: List<String> = emptyList(), val danger: Boolean = false, val help: Boolean = false)

/** 비슷한 공고·같은 학원 공고 한 줄. */
data class MiniPosting(val id: Int, val title: String, val deadline: DeadlineInfo?, val meta: String)

data class JobDetailModel(
    val title: String, val images: List<String>, val chips: List<HeadChip>, val summary: String,
    val academy: String?, val academyId: Int?, val representative: String?,
    val deadline: DeadlineBox, val body: JobBody, val location: PostingLocation?, val closed: Boolean, val demo: Boolean,
)

/** 채용 본문 모양 — 상세 이미지 · 프로필 멤버십 · 보통. */
sealed interface JobBody {
    data class Images(val urls: List<String>) : JobBody
    data class Membership(val items: List<PostingItem>) : JobBody
    data class Fields(val items: List<PostingItem>) : JobBody
    /** ★ 12-17 칸들(상세 설명 뺌) + 쓴 순서 그대로 글 · 사진. */
    data class Blocks(val items: List<PostingItem>, val blocks: List<com.muyeon.app.ui.blocks.ContentBlock>, val membership: Boolean) : JobBody
}

data class SubDetailModel(
    val title: String, val images: List<String>, val chips: List<HeadChip>, val place: String,
    val deadline: DeadlineBox, val items: List<PostingItem>, val location: PostingLocation?,
    val hint: SubHint?, val button: BarButton,
)

data class CastingDetailModel(
    val title: String, val images: List<String>, val chips: List<HeadChip>, val team: String?,
    val deadline: DeadlineBox, val items: List<PostingItem>, val externalUrl: String?, val closed: Boolean,
)

data class AcademySummary(
    val id: Int, val name: String?, val image: String?, val sub: String, val address: String?, val jobs: List<MiniPosting>,
)

/** 상세 본문 상태 — 하나씩 따로 그린다. */
sealed interface PostingContent {
    data object Loading : PostingContent
    data class Failed(val message: String?) : PostingContent
    /** 404 — 서버 안내 문구 + 비슷한 공고. */
    data class Gone(val message: String, val similar: List<JSONObject>) : PostingContent
    data class Loaded(
        val json: JSONObject, val similar: List<JSONObject> = emptyList(),
        val academy: JSONObject? = null, val applicantCount: Int = 0,
    ) : PostingContent
}
