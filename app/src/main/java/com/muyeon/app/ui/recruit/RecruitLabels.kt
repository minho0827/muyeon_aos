package com.muyeon.app.ui.recruit

import androidx.annotation.StringRes
import com.muyeon.app.R
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * 채용 탭 문구 — 웹 constants/jobOptions.js(CAREER·SALARY) · subOptions.js(SCHEDULE·TARGET·CLASS_COUNT) · util/date deadlineInfo 와 같은 값.
 *   경력·분야 이름은 LessonLabels, 급여 이름은 HomeLabels.salary 를 같이 쓴다.
 */
object RecruitLabels {
    /** ★ 2026-11-14 사진 없는 채용 공고 썸네일 — 장르별 '○○ 강사 구해요!' 그림(drawable-nodpi). 웹 jobThumb·iOS 같은 규칙. */
    fun jobThumb(genre: String?): Int = when (genre?.trim()) {
        "발레" -> com.muyeon.app.R.drawable.job_thumb_ballet
        "바레" -> com.muyeon.app.R.drawable.job_thumb_barre
        "한국무용" -> com.muyeon.app.R.drawable.job_thumb_korean
        "현대무용" -> com.muyeon.app.R.drawable.job_thumb_modern
        "실용무용" -> com.muyeon.app.R.drawable.job_thumb_practical
        "발레핏" -> com.muyeon.app.R.drawable.job_thumb_balletfit
        "필라테스" -> com.muyeon.app.R.drawable.job_thumb_pilates
        "뮤지컬" -> com.muyeon.app.R.drawable.job_thumb_musical
        else -> com.muyeon.app.R.drawable.job_thumb_default
    }

    /** ★ 2026-11-16 사진 없는 대타 공고 — 장르별 '○○ 대타 구해요!' 그림(채용과 같은 색, 시계 아이콘). 웹 subThumb·iOS 같은 규칙. */
    fun subThumb(genre: String?): Int = when (genre?.trim()) {
        "발레" -> com.muyeon.app.R.drawable.sub_thumb_ballet
        "바레" -> com.muyeon.app.R.drawable.sub_thumb_barre
        "한국무용" -> com.muyeon.app.R.drawable.sub_thumb_korean
        "현대무용" -> com.muyeon.app.R.drawable.sub_thumb_modern
        "실용무용" -> com.muyeon.app.R.drawable.sub_thumb_practical
        "발레핏" -> com.muyeon.app.R.drawable.sub_thumb_balletfit
        "필라테스" -> com.muyeon.app.R.drawable.sub_thumb_pilates
        "뮤지컬" -> com.muyeon.app.R.drawable.sub_thumb_musical
        else -> com.muyeon.app.R.drawable.sub_thumb_default
    }

    val CAREERS = listOf("NEW", "Y1_3", "Y3_5", "Y5_10", "Y10")
    val SALARIES = listOf("W1_2", "W2_3", "W3_4", "W4_5", "W5_6", "W6_8", "W8_UP", "NEGOTIABLE")
    val FIELDS = listOf("BASIC", "HOBBY", "MAJOR", "EXAM", "REPERTOIRE", "CONCOURS", "AUDITION", "PILATES", "STRETCH", "OTHER")
    val TARGETS = listOf("KIDS", "ELEM", "TEEN", "EXAM", "MAJOR", "ADULT")
    val SCHEDULES = listOf("ONE_DAY", "SHORT", "REGULAR")
    val CLASS_COUNTS = listOf(1, 2, 3, 5)

    @StringRes
    fun target(code: String?): Int? = when (code) {
        "KIDS" -> R.string.target_kids
        "ELEM" -> R.string.target_elem
        "TEEN" -> R.string.target_teen
        "ADULT" -> R.string.target_adult
        "EXAM" -> R.string.target_exam
        "MAJOR" -> R.string.target_major
        else -> null
    }

    @StringRes
    fun schedule(code: String?): Int? = when (code) {
        "ONE_DAY" -> R.string.sub_schedule_one_day
        "SHORT" -> R.string.sub_schedule_short
        "REGULAR" -> R.string.sub_schedule_regular
        else -> null
    }

    /** 마감 표시 — '-' 상시 모집 · 0일 오늘 마감 · 그 밖 D-n. 지났거나 없으면 null(웹 deadlineInfo). [urgent] 3일 이하. */
    data class Deadline(@StringRes val res: Int, val days: Long, val urgent: Boolean)

    fun deadline(value: String?): Deadline? {
        val v = value?.trim().orEmpty()
        if (v.isEmpty()) return null
        if (v == "-") return Deadline(R.string.recruit_deadline_always, -1, false)
        val date = runCatching { LocalDate.parse(v.take(10)) }.getOrNull() ?: return null
        return deadlineOf(ChronoUnit.DAYS.between(LocalDate.now(KST), date))
    }

    /**
     * ★ 12-18 남은 날(한국 날짜 기준) → 마감 표시. 채용 카드와 레슨을 찾는 회원(카드 · 줄 · 상세 시트 · 홈)이 같은 규칙 하나를 쓴다.
     *   지났거나 모르면 null.
     */
    fun deadlineOf(days: Long?): Deadline? {
        if (days == null || days < 0) return null
        return Deadline(if (days == 0L) R.string.recruit_deadline_today else R.string.recruit_deadline_d, days, days <= 3)
    }

    @androidx.compose.runtime.Composable
    fun deadlineText(d: Deadline): String =
        if (d.days > 0) androidx.compose.ui.res.stringResource(d.res, d.days) else androidx.compose.ui.res.stringResource(d.res)

    private val KST: ZoneId = ZoneId.of("Asia/Seoul")

    /** 날짜 '-' = 미정(웹 tbd). */
    fun tbd(v: String?): String? = v?.let { if (it == "-") null else it }
}
