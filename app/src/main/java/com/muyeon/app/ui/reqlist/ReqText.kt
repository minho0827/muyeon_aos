package com.muyeon.app.ui.reqlist

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.domain.model.reqlist.ReqCardRules
import com.muyeon.domain.model.reqlist.ReqListItem
import java.text.NumberFormat
import java.util.Locale

/** 시안 글자 — Pretendard 크기 · 굵기 · 색 그대로(줄 높이는 1.3배 기본). */
fun reqStyle(size: Float, weight: Int, color: Color, line: Float = 1.3f, spacing: Float = 0f): TextStyle = TextStyle(
    fontFamily = customFontFamily,
    fontWeight = FontWeight(weight),
    fontSize = size.sp,
    lineHeight = (size * line).sp,
    color = color,
    letterSpacing = if (spacing != 0f) (spacing / size).em else TextStyle.Default.letterSpacing,
)

fun points(n: Long): String = NumberFormat.getNumberInstance(Locale.KOREA).format(n)

/** 카드 · 시트 글자 묶음 — 서버가 만든 글자를 쓰고, 없을 때만 앱이 채운다. */
object ReqLabels {
    @Composable
    fun category(item: ReqListItem): String = item.categoryLabel ?: com.muyeon.app.ui.quote.QuoteUi.categoryLabel(item.categoryId)

    /** 대상 줄 — 학원은 "학원 이름 · 대상", 일반은 "성인 · 40대 · 여성". */
    fun who(item: ReqListItem): String? =
        if (item.isAcademy) listOfNotNull(item.academyName, item.targetSummary).joinToString(" · ").ifBlank { null }
        else item.targetSummary

    @Composable
    fun title(item: ReqListItem): String = item.cardTitle ?: category(item).let { c -> withLesson(c) { stringResource(R.string.reqlist_d_lesson, it) } }

    /** ★ 12-18 '레슨'으로 이미 끝나는 글엔 '레슨'을 또 붙이지 않는다('개인 레슨 레슨' 막기). [addLesson] 은 "%s 레슨" 글 만들기. */
    inline fun withLesson(base: String, addLesson: (String) -> String): String =
        if (base.trimEnd().endsWith("레슨")) base.trimEnd() else addLesson(base)

    /** 요일 · 시간 — 7일이면 '매일' · 월~금이면 '평일' · 둘 다 없으면 '요일 협의'(iOS ReqText.dayTime 과 같다). */
    @Composable
    fun dayTime(item: ReqListItem): String {
        val d = when {
            item.dayCodes.toSet().size == 7 -> stringResource(R.string.reqlist_everyday)
            ReqCardRules.isWeekdays(item.dayCodes) -> stringResource(R.string.reqlist_weekdays)
            else -> item.dayLabels.joinToString(" · ")
        }
        val t = item.timeLabels.joinToString(" · ")
        return listOf(d, t).filter { it.isNotBlank() }.joinToString(" ").ifBlank { stringResource(R.string.reqlist_days_flex) }
    }

    /** 지역 — 서버 글, 없으면 요청 지역 첫 곳(여러 곳이면 '서울 외 2곳'), 그것도 없으면 '지역 무관'. */
    @Composable
    fun region(item: ReqListItem): String {
        item.regionLabel?.let { return it }
        val parts = item.region.orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val first = parts.firstOrNull() ?: return stringResource(R.string.reqlist_region_any)
        return if (parts.size == 1) first else stringResource(R.string.reqlist_region_more, first, parts.size - 1)
    }

    /** 대상 줄(사진 칸 · 줄 보기) — 없으면 '대상 협의'. */
    @Composable
    fun whoLine(item: ReqListItem): String = who(item)?.ifBlank { null } ?: stringResource(R.string.reqlist_who_any)

    fun formats(item: ReqListItem): String? = item.formatLabels.joinToString(" · ").ifBlank { null }

    /** 수업 장소 — 강사 입장 이름(출강 · 강사 위치로 · 장소 상관없음). */
    @Composable
    fun method(item: ReqListItem): String = item.methodLabel ?: when (item.method) {
        "visitMe" -> stringResource(R.string.reqlist_method_visit_me_short)
        "visitThem" -> stringResource(R.string.reqlist_method_visit_them)
        else -> stringResource(R.string.reqlist_method_any_short)
    }

    @Composable
    fun start(item: ReqListItem): String = stringResource(if (ReqCardRules.startsSoon(item)) R.string.reqlist_start_asap else R.string.reqlist_start_nego)

    /** ★ 12-18 상세 시트 '마감' 칸 — 날짜만("6/14"). 카드에는 마감 배지(D-n · 오늘 마감)를 넣지 않는다(급해 보여서). */
    @Composable
    fun deadlineDate(item: ReqListItem): String? =
        ReqCardRules.endDate(item.expiresAt)?.let { stringResource(R.string.reqlist_deadline_date, it.monthValue, it.dayOfMonth) }

    /** 카드 사진 칸 가운데 글 — "발레 레슨" · 학원은 "발레 강사". */
    @Composable
    fun thumbTitle(item: ReqListItem): String =
        stringResource(if (item.isAcademy) R.string.reqlist_thumb_teacher else R.string.reqlist_d_lesson, category(item))

    @Composable
    fun ago(item: ReqListItem, now: Long): String? = when (val a = ReqCardRules.age(item.createdAt, now)) {
        is ReqCardRules.Age.Minutes -> stringResource(R.string.reqlist_ago_min, a.n)
        is ReqCardRules.Age.Hours -> stringResource(R.string.reqlist_ago_hour, a.n)
        is ReqCardRules.Age.Days -> stringResource(R.string.reqlist_ago_day, a.n)
        null -> null
    }

    /** "대상 · 지역" (상세 시트 · 작성 화면 요약). */
    @Composable
    fun whoRegion(item: ReqListItem): String = listOfNotNull(who(item)?.ifBlank { null }, region(item)).joinToString(" · ")
}
