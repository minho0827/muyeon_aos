package com.muyeon.app.ui.ailesson

/**
 * ★ 2026-12-16 AI 레슨 만들기 — 서버 계약(docs/plans/ai-lesson-dev-plan.md §3)의 앱 쪽 모델.
 *   id 는 서버가 숫자로 주지만 화면은 글자로 들고 다닌다(보낼 때 숫자면 숫자로 — [AiLessonJson.idValue]).
 */
data class LessonTemplate(
    val id: String,
    val title: String,
    val summary: String,
    /** 인기 | 새로 | null */
    val badge: String?,
    val level: String?,
    val targets: List<String>,
    val format: String?,
    val durationMin: Int,
    /** 이 템플릿으로 내가 이미 레슨을 만들었는지. */
    val made: Boolean,
)

data class TemplateGenre(val code: String, val name: String, val templates: List<LessonTemplate>)

data class TemplateCatalog(val enabled: Boolean, val version: Int, val genres: List<TemplateGenre>) {
    /** 템플릿이 하나라도 있는 장르만 탭으로. */
    val visibleGenres: List<TemplateGenre> get() = genres.filter { it.templates.isNotEmpty() }
}

/** 내 정보 칩 — key: career · region · style · photos · availability. */
data class InfoChip(val key: String, val label: String, val value: String)

/** 레슨 시간 한 줄 — day 0=일(서버 dayOfWeek), 시각은 "HH:mm". */
data class TimeRow(val day: Int, val start: String, val end: String)

data class MyInfo(val chips: List<InfoChip>, val photos: List<String>, val schedule: List<TimeRow>)

data class AiDraft(
    val draftId: String,
    val redoLeft: Int,
    val title: String,
    val description: String,
    val recommendFor: List<String>,
    val curriculum: List<String>,
    val preparation: String,
    val promoText: String,
    val hashtags: List<String>,
)

/** 칸별 다시 쓰기 field 값(서버 계약 그대로). */
enum class DraftField(val key: String, val multiLine: Boolean) {
    TITLE("title", false),
    DESCRIPTION("description", true),
    RECOMMEND_FOR("recommendFor", true),
    CURRICULUM("curriculum", true),
    PREPARATION("preparation", false),
}

/** 반복 — 반복 안 함(이번 주 1번) / 매주. */
enum class RepeatMode { NONE, WEEKLY }

/** 반복 종료 — 4·8·12주 후 · 날짜 지정 · 종료 없음. */
sealed interface RepeatEnd {
    data class Weeks(val weeks: Int) : RepeatEnd
    data class OnDate(val ymd: String) : RepeatEnd
    data object Never : RepeatEnd
}

data class RepeatSpec(val mode: RepeatMode = RepeatMode.NONE, val end: RepeatEnd = RepeatEnd.Weeks(4))

/** 1회 가격 고르기 — 칩(4·5·6만원) · 직접 입력 · 건너뛰기. */
sealed interface PriceChoice {
    data object None : PriceChoice
    data class Preset(val won: Int) : PriceChoice
    data class Custom(val raw: String) : PriceChoice
    data object Skip : PriceChoice
}

/** 새 레슨 본문 블록 — 글 또는 사진(url = 서버 사진 · local = 앨범에서 고른 content uri). */
sealed interface ComposeBlock {
    val id: String

    data class Text(override val id: String, val value: String) : ComposeBlock
    data class Image(override val id: String, val url: String?, val local: String?) : ComposeBlock {
        val source: String get() = url ?: local.orEmpty()
    }
}

/** 새 레슨(글쓰기) 화면 값. */
data class ComposeState(
    val draftId: String,
    val title: String,
    val blocks: List<ComposeBlock>,
    val isPublic: Boolean = true,
    val acceptRequests: Boolean = true,
    /** 고친 것이 있으면 나가기 팝업. */
    val dirty: Boolean = false,
) {
    val imageCount: Int get() = blocks.count { it is ComposeBlock.Image }
    val bodyText: String get() = blocks.filterIsInstance<ComposeBlock.Text>().map { it.value.trim() }.filter { it.isNotEmpty() }.joinToString("\n\n")
}

object AiLessonLimits {
    const val MAX_PHOTOS = 10
    const val TITLE_MAX = 40
    const val PRICE_MIN = 10_000
    const val PRICE_MAX = 1_000_000
    const val PRICE_STEP = 1_000
    val PRICE_PRESETS = listOf(40_000, 50_000, 60_000)
    /** 되돌리기 토스트 머무는 시간. */
    const val UNDO_MS = 4_000
    /** 템플릿 목록 처음 열 때 회색 자리 최소 시간. */
    const val SKELETON_MS = 400L
    /** 종료 없음 = 8주 앞까지 자동 채움. */
    const val NEVER_WEEKS_AHEAD = 8
}
