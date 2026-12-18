package com.muyeon.app.ui.reqlist.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.quote.QuoteUi
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import com.muyeon.app.ui.components.SheetAction
import com.muyeon.app.ui.components.SheetButton
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.reqlist.ReqListFilter
import com.muyeon.domain.model.reqlist.ReqListFilter.Companion.toggle

/** 앱 하단 시트 모서리. */
internal val SheetShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)

/** 시·도 17 — 표준 행정구역 앞 2자리. */
val REQ_SIDO: List<Pair<String, String>> = listOf(
    "서울" to "11", "경기" to "41", "인천" to "28", "부산" to "26", "대구" to "27", "광주" to "29",
    "대전" to "30", "울산" to "31", "세종" to "36", "강원" to "51", "충북" to "43", "충남" to "44",
    "전북" to "52", "전남" to "46", "경북" to "47", "경남" to "48", "제주" to "50",
)

/** 구·군 한 칸(코드 5자리 · 이름). */
data class ReqGu(val code: String, val name: String)

/** iOS ReqFilter.categoryOrder 와 같은 차례. */
val REQ_CATEGORIES = listOf("ballet", "barre", "korean", "modern", "practical", "balletfit", "pilates", "musical")

/**
 * ★ 2026-12-18 필터 시트(시안 rl-sheet) — 지역(시·도 17 + 구·군) · 전공 · 요일 · 시간대 · 레슨 형태 · 대상 · 수업 장소 · 바로 시작 · 안 보낸 것만.
 *   고르는 값은 [draft] 에만 담고, 아래 [n건 보기]를 눌러야 목록에 건다. n 은 고르는 동안 서버에 묻는다([count] null = 묻는 중).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReqFilterSheet(
    draft: ReqListFilter,
    onDraft: (ReqListFilter) -> Unit,
    count: Int?,
    sidoCounts: Map<String, Int>,
    mySido: String?,
    guOf: (String) -> List<ReqGu>,
    onReset: () -> Unit,
    onApply: () -> Unit,
    onClose: () -> Unit,
) {
    // ★ 12-18 저녁 iOS .large 시트처럼 — 상태 표시줄 아래 10 까지 꽉 찬 높이 · 위에 손잡이.
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight().statusBarsPadding().padding(top = 10.dp)
                .clip(SheetShape).background(AppColors.Surface)
                .clickable(remember { MutableInteractionSource() }, indication = null) { }
                .testTag("reqlist.filterSheet"),
        ) {
            Box(Modifier.fillMaxWidth().padding(top = 5.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(36.dp, 5.dp).clip(RoundedCornerShape(2.5.dp)).background(Color.Black.copy(alpha = .22f)))
            }
            // 앱 시트 머리 — 제목 + [닫기].
            Row(Modifier.fillMaxWidth().padding(start = Dimensions.gutter, end = Dimensions.gutter, top = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.reqlist_filter), style = AppTypography.Title18, color = AppColors.TextHead, modifier = Modifier.weight(1f))
                // iOS 와 같은 글자 [닫기](13 semibold 회색).
                Text(
                    stringResource(R.string.reqlist_close), style = AppTypography.Sub13SemiBold, color = AppColors.TextSub,
                    modifier = Modifier.clickable(onClick = onClose).padding(4.dp).testTag("reqlist.f.close"),
                )
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = Dimensions.gutter, end = Dimensions.gutter, bottom = 10.dp)) {
                RegionGroup(draft, onDraft, sidoCounts, mySido, guOf)
                Group(stringResource(R.string.reqlist_f_genre)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        REQ_CATEGORIES.forEach { c -> Chip(QuoteUi.categoryLabel(c), c in draft.categories) { onDraft(draft.copy(categories = toggle(draft.categories, c))) } }
                    }
                }
                Group(stringResource(R.string.reqlist_f_days)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        DAYS.forEach { (code, label) ->
                            Chip(stringResource(label), code in draft.days, Modifier.weight(1f).height(36.dp)) { onDraft(draft.copy(days = toggle(draft.days, code))) }
                        }
                    }
                }
                Group(stringResource(R.string.reqlist_f_times)) { ChipFlow(TIMES, draft.times) { onDraft(draft.copy(times = toggle(draft.times, it))) } }
                Group(stringResource(R.string.reqlist_f_formats)) { ChipFlow(FORMATS, draft.formats) { onDraft(draft.copy(formats = toggle(draft.formats, it))) } }
                Group(stringResource(R.string.reqlist_f_classes)) { ChipFlow(CLASSES, draft.classes) { onDraft(draft.copy(classes = toggle(draft.classes, it))) } }
                Group(stringResource(R.string.reqlist_f_method), stringResource(R.string.reqlist_f_method_sub)) {
                    ChipFlow(METHODS, draft.methods) { onDraft(draft.copy(methods = toggle(draft.methods, it))) }
                }
                Column(Modifier.padding(vertical = 10.dp)) {
                    Toggle(stringResource(R.string.reqlist_f_asap), draft.asap, "reqlist.f.asap") { onDraft(draft.copy(asap = !draft.asap)) }
                    Toggle(stringResource(R.string.reqlist_f_not_sent), draft.notSent, "reqlist.f.notSent") { onDraft(draft.copy(notSent = !draft.notSent)) }
                }
            }
            HorizontalDivider(color = AppColors.Divider, thickness = 1.dp)
            // 앱 시트 버튼(SheetButton) — [초기화] [n건 보기] 같은 크기.
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(start = Dimensions.gutter, end = Dimensions.gutter, top = 10.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SheetButton(SheetAction(stringResource(R.string.reqlist_f_reset), false, onReset), Modifier.weight(1f).testTag("reqlist.f.reset"))
                SheetButton(
                    SheetAction(count?.let { stringResource(R.string.reqlist_f_apply, it.toString()) } ?: stringResource(R.string.reqlist_f_apply_wait), true, onApply),
                    Modifier.weight(1f).testTag("reqlist.f.apply"),
                )
            }
        }
    }
}

private val DAYS = listOf(
    "mon" to R.string.reqlist_day_mon, "tue" to R.string.reqlist_day_tue, "wed" to R.string.reqlist_day_wed, "thu" to R.string.reqlist_day_thu,
    "fri" to R.string.reqlist_day_fri, "sat" to R.string.reqlist_day_sat, "sun" to R.string.reqlist_day_sun,
)
private val TIMES = listOf(
    "dawn" to R.string.reqlist_time_dawn, "morning" to R.string.reqlist_time_morning, "noon" to R.string.reqlist_time_noon,
    "afternoon" to R.string.reqlist_time_afternoon, "evening" to R.string.reqlist_time_evening, "night" to R.string.reqlist_time_night,
)
private val FORMATS = listOf(
    "private" to R.string.reqlist_format_private, "group" to R.string.reqlist_format_group,
    "academy" to R.string.reqlist_format_academy, "online" to R.string.reqlist_format_online,
)
private val CLASSES = listOf("adult" to R.string.reqlist_class_adult, "teen" to R.string.reqlist_class_teen, "kids" to R.string.reqlist_class_kids)
private val METHODS = listOf(
    "visitMe" to R.string.reqlist_method_visit_me, "visitThem" to R.string.reqlist_method_visit_them, "any" to R.string.reqlist_method_any,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipFlow(options: List<Pair<String, Int>>, picked: Set<String>, onToggle: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (code, label) -> Chip(stringResource(label), code in picked, tag = "reqlist.f.$code") { onToggle(code) } }
    }
}

@Composable
private fun Group(title: String, sub: String? = null, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = AppTypography.Section16, color = AppColors.TextHead, modifier = Modifier.weight(1f))
            if (sub != null) Text(sub, style = AppTypography.Caption12, color = AppColors.TextHint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        content()
    }
    HorizontalDivider(color = AppColors.Divider, thickness = 1.dp)
}

/** 칩 — 채용 필터 시트(RecruitFilterSheet)와 같은 모양: 알약 · 고르면 검정 바탕 흰 글자 · 아니면 회색 테두리. */
@Composable
private fun Chip(text: String, on: Boolean, modifier: Modifier = Modifier.height(36.dp), dim: Boolean = false, tag: String? = null, onClick: () -> Unit) {
    Box(
        modifier.alpha(if (dim) .35f else 1f).clip(RoundedCornerShape(50))
            .background(if (on) AppColors.ChipSelectedBg else AppColors.Surface)
            .border(1.dp, if (on) AppColors.ChipSelectedBg else AppColors.ChipBorder, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = AppTypography.Chip14, color = if (on) AppColors.TextOnPrimary else AppColors.ChipText, maxLines = 1) }
}

@Composable
private fun Toggle(text: String, on: Boolean, tag: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = AppTypography.Body14, color = AppColors.TextHead, modifier = Modifier.weight(1f))
        Box(Modifier.size(42.dp, 24.dp).clip(RoundedCornerShape(12.dp)).background(if (on) AppColors.Primary else AppColors.DividerStrong)) {
            Box(Modifier.offset(x = if (on) 21.dp else 3.dp, y = 3.dp).size(18.dp).clip(RoundedCornerShape(9.dp)).background(Color.White))
        }
    }
}

/** 지역 — 시·도 6칸 격자(요청 수 배지) + 고른 시·도의 구·군 상자. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RegionGroup(draft: ReqListFilter, onDraft: (ReqListFilter) -> Unit, sidoCounts: Map<String, Int>, mySido: String?, guOf: (String) -> List<ReqGu>) {
    val firstPicked = draft.regionCodes.firstOrNull()?.take(2)
    var focus by remember { mutableStateOf(firstPicked ?: mySido ?: "11") }
    val names = REQ_SIDO.associate { it.second to it.first }
    val picked = draft.regionCodes.sorted().map { c -> if (c.length == 2) stringResource(R.string.reqlist_f_sido_all, names[c] ?: c) else guOf(c.take(2)).firstOrNull { it.code == c }?.name ?: c }
    Group(stringResource(R.string.reqlist_f_region), if (picked.isEmpty()) stringResource(R.string.reqlist_f_region_hint) else picked.joinToString(" · ")) {
        Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            REQ_SIDO.chunked(6).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    row.forEach { (name, code) ->
                        val on = code in draft.regionCodes
                        val part = draft.hasGuIn(code)
                        val n = sidoCounts[code] ?: 0
                        Box(Modifier.weight(1f).height(38.dp)) {
                            Box(
                                Modifier.fillMaxWidth().height(38.dp).clip(RoundedCornerShape(10.dp))
                                    .border(if (code == focus) 2.dp else 1.dp, if (code == focus || on) AppColors.ChipSelectedBg else AppColors.ChipBorder, RoundedCornerShape(10.dp))
                                    .background(if (on) AppColors.ChipSelectedBg else if (part) AppColors.SurfaceMuted else AppColors.Surface)
                                    .clickable { focus = code }
                                    .testTag("reqlist.f.sido.$code"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    name, style = if (on || part) AppTypography.Chip14Selected else AppTypography.Chip14,
                                    color = if (on) AppColors.TextOnPrimary else AppColors.ChipText, maxLines = 1,
                                )
                            }
                            // 요청 수 — iOS 처럼 숫자 그대로 · 최소 16×16 알약.
                            Box(
                                Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-6).dp).alpha(if (n > 0) 1f else 0f)
                                    .heightIn(min = 16.dp).widthIn(min = 16.dp)
                                    .clip(RoundedCornerShape(50)).background(AppColors.Primary).padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) { Text(n.toString(), style = AppTypography.Tiny10, color = AppColors.TextOnPrimary) }
                        }
                    }
                    repeat(6 - row.size) { Box(Modifier.weight(1f)) }
                }
            }
            val focusName = names[focus] ?: ""
            val allOn = focus in draft.regionCodes
            Column(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AppColors.SurfaceMuted).padding(10.dp)) {
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(focusName, style = AppTypography.Body14SemiBold, color = AppColors.TextHead, modifier = Modifier.weight(1f))
                    Chip(stringResource(R.string.reqlist_f_sido_all, focusName), allOn, tag = "reqlist.f.sidoAll") { onDraft(draft.toggleSido(focus)) }
                }
                val gus = guOf(focus)
                FlowRow(
                    Modifier.heightIn(max = 150.dp).verticalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    gus.forEach { g -> Chip(g.name, g.code in draft.regionCodes, dim = allOn, tag = "reqlist.f.gu.${g.code}") { onDraft(draft.toggleGu(g.code)) } }
                }
            }
        }
    }
}
