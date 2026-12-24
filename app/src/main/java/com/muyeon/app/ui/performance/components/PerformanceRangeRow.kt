package com.muyeon.app.ui.performance.components

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.domain.model.performance.PerformanceRangeFilter
import com.muyeon.domain.model.performance.PerformanceRangeFilter.Quick
import com.muyeon.domain.model.performance.PerformanceRegion
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

private val KST = ZoneId.of("Asia/Seoul")
private fun utcDay(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
/** [적용] 꺼짐 — 주황 40% 를 흰 바탕에 섞은 색(투명도 층을 쓰지 않음). */
private val ApplyOff = Color(0xFFFBCDAD)
private val Ink = Color(0xFF3A2A22)
private val Gray = Color(0xFF9C8E84)
private fun chipText(c: Color, bold: Boolean = false) = TextStyle(fontFamily = customFontFamily, fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold, fontSize = 13.sp, color = c)

/** 칩 글 — 화면 밖에서 시험. */
object PerformanceRangeText {
    fun md(d: LocalDate) = "${d.monthValue}.${d.dayOfMonth}"
    fun date(r: PerformanceRangeFilter): String? {
        if (!r.hasDate) return null
        val f = r.from ?: r.to ?: return null
        val t = r.to ?: f
        return if (f == t) md(f) else "${md(f)}~${md(t)}"
    }
    /** 날짜 시트 안내 줄 — iOS PerformanceDateSheet.hint 와 같은 문구. */
    fun hint(s: LocalDate?, e: LocalDate?): String = when {
        s == null -> "시작 날짜 고르기"
        e == null || e == s -> "${md(s)} · 종료 날짜 선택"
        else -> "${md(s)}~${md(e)}"
    }
    fun region(r: PerformanceRangeFilter): String? = r.sido?.let { listOfNotNull(r.sidoName ?: it, r.gu).joinToString(" ") }
}

/**
 * ★ 2026-12-19 공연 칸 거르기 줄 — [날짜] [지역] | [오늘] [이번 주말] [이번 달] · 고른 칩은 주황 + ✕.
 *   [캐스팅] 칸에서는 [enabled]=false — 자리 그대로 흐리게(누를 수 없음).
 */
@Composable
fun PerformanceRangeRow(
    range: PerformanceRangeFilter,
    onChange: (PerformanceRangeFilter) -> Unit,
    onQuick: (Quick) -> Unit,
    onOpenDate: () -> Unit,
    onOpenRegion: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier.fillMaxWidth().fadeAlpha(if (enabled) 1f else .35f).horizontalScroll(rememberScrollState(), enabled = enabled)
            .padding(horizontal = 20.dp, vertical = 8.dp).testTag("perf.range"),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        val d = PerformanceRangeText.date(range)
        RangeChip(d ?: "날짜", selected = d != null, enabled = enabled, tag = "perf.range.date", onClick = onOpenDate,
            onClear = { onChange(range.copy(from = null, to = null)) })
        val r = PerformanceRangeText.region(range)
        RangeChip(r ?: "지역", selected = r != null, enabled = enabled, tag = "perf.range.region", onClick = onOpenRegion,
            onClear = { onChange(range.copy(sido = null, sidoName = null, gu = null)) })
        Box(Modifier.width(1.dp).height(18.dp).background(Color(0xFFE6DDD6)))
        listOf(Quick.TODAY to "오늘", Quick.WEEKEND to "이번 주말", Quick.MONTH to "이번 달").forEach { (q, label) ->
            RangeChip(label, selected = range.quick == q, enabled = enabled, tag = "perf.range.${q.key}", onClick = { onQuick(q) }, onClear = { onQuick(q) })
        }
    }
}

@Composable
private fun RangeChip(text: String, selected: Boolean, enabled: Boolean, tag: String, onClick: () -> Unit, onClear: () -> Unit) {
    Row(
        Modifier.height(34.dp).clip(CircleShape)
            .then(if (selected) Modifier.background(Color(0xFFFFEFE4)).border(BorderStroke(1.dp, AppColors.Primary), CircleShape) else Modifier.border(BorderStroke(1.dp, Color(0xFFE6DDD6)), CircleShape))
            .clickable(enabled = enabled, onClick = if (selected) onClear else onClick)
            .padding(start = 12.dp, end = 12.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text, style = chipText(if (selected) AppColors.Primary else Ink, selected), maxLines = 1, softWrap = false)
        // ✕ 는 고른 칩에만 — 안 고른 칩에 빈 ✕ 자리를 남기지 않음(칩 너비 = 글자만큼).
        if (selected) Text("✕", style = chipText(AppColors.Primary).copy(fontSize = 11.sp))
    }
}

/** 결과 0개 — "조건에 맞는 공연 없음" + [필터 초기화]. */
@Composable
fun PerformanceRangeEmpty(onReset: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 80.dp, bottom = 40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("조건에 맞는 공연 없음", style = chipText(Color(0xFF161210), true).copy(fontSize = 15.sp))
        Text("날짜나 지역을 넓혀 보기", style = chipText(Gray).copy(fontSize = 12.5.sp))
        Box(
            Modifier.padding(top = 6.dp).width(140.dp).height(40.dp).clip(RoundedCornerShape(10.dp)).border(1.5.dp, AppColors.Primary, RoundedCornerShape(10.dp))
                .clickable(onClick = onReset).testTag("perf.range.reset"),
            contentAlignment = Alignment.Center,
        ) { Text("필터 초기화", style = chipText(AppColors.Primary, true)) }
    }
}

/** [날짜] 달력 시트 — 시작 · 끝을 차례로. 지난 날짜는 흐리고 못 고름. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerformanceDateSheet(range: PerformanceRangeFilter, onApply: (LocalDate, LocalDate) -> Unit, onDismiss: () -> Unit) {
    val today = LocalDate.now(KST)
    val todayMs = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val toMs = { d: LocalDate? -> d?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli() }
    val st = rememberDateRangePickerState(
        initialSelectedStartDateMillis = toMs(range.from), initialSelectedEndDateMillis = toMs(range.to),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= todayMs
            override fun isSelectableYear(year: Int) = year >= today.year
        },
    )
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color.White) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().semantics { testTagsAsResourceId = true }.testTag("perf.dateSheet")) {
            DateRangePicker(
                state = st, modifier = Modifier.heightIn(max = 520.dp), showModeToggle = false,
                title = { Text("날짜", style = chipText(Color(0xFF161210), true).copy(fontSize = 18.sp), modifier = Modifier.padding(start = 24.dp, top = 8.dp)) },
                // 고른 날짜 줄 — 한 줄 고정(iOS 와 같은 문구). 기본 "2026년 12월 22일 - 2026년 12월 24일" 은 두 줄로 늘어 달력이 밀렸다.
                headline = {
                    Text(
                        PerformanceRangeText.hint(st.selectedStartDateMillis?.let(::utcDay), st.selectedEndDateMillis?.let(::utcDay)),
                        style = chipText(Gray).copy(fontSize = 15.sp), maxLines = 1,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp).testTag("perf.date.hint"),
                    )
                },
                colors = DatePickerDefaults.colors(
                    containerColor = Color.White,
                    selectedDayContainerColor = AppColors.Primary,
                    dayInSelectionRangeContainerColor = Color(0xFFFFE4D2),
                    todayDateBorderColor = AppColors.Primary,
                ),
            )
            val s = st.selectedStartDateMillis?.let(::utcDay)
            val e = st.selectedEndDateMillis?.let(::utcDay)
            Box(Modifier.padding(horizontal = 20.dp)) { SheetButtons(enabled = s != null, onCancel = onDismiss) { s?.let { onApply(it, e ?: it) } } }
        }
    }
}

/**
 * [지역] 시트 — 시 · 도 → 구 · 시 두 단계. 숫자는 지금 보이는 공연 수.
 *   시트는 지금 단계의 컴포넌트 하나만 담음 — [RegionSidoEmptyStep] · [RegionSidoStep] · [RegionGuStep].
 *   목록 칸은 높이 고정 — 단계가 바뀌어도 시트 높이 · [닫기][적용] 자리가 밀리지 않음.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerformanceRegionSheet(regions: List<PerformanceRegion>, range: PerformanceRangeFilter, onApply: (PerformanceRegion?, String?) -> Unit, onDismiss: () -> Unit, regionsLoaded: Boolean = true) {
    // ★ 12-20 고른 시 · 도는 코드로 들고 숫자는 지금 받은 목록에서 — 시트를 연 뒤 장르 · 날짜 조건 숫자가 새로 와도 맞게.
    var sidoCode by remember { mutableStateOf(range.sido) }
    val sido = regions.firstOrNull { it.sido == sidoCode }
    var gu by remember { mutableStateOf(range.gu) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color.White) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).semantics { testTagsAsResourceId = true }.testTag("perf.regionSheet")) {
            val cur = sido
            when {
                cur != null -> RegionGuStep(sido = cur, gu = gu, onBack = { sidoCode = null; gu = null }, onPick = { gu = it })
                regions.isEmpty() && !regionsLoaded -> RegionSidoLoadingStep()
                regions.isEmpty() -> RegionSidoEmptyStep()
                else -> RegionSidoStep(regions = regions, selectedSido = range.sido, onPick = { sidoCode = it.sido; gu = null })
            }
            SheetButtons(enabled = sido != null, onCancel = onDismiss) { onApply(sido, gu) }
        }
    }
}

/** 1단계 — 제목 "지역" + 시 · 도 줄. */
@Composable
private fun RegionSidoStep(regions: List<PerformanceRegion>, selectedSido: String?, onPick: (PerformanceRegion) -> Unit) {
    Column {
        RegionTitle("지역")
        RegionList {
            regions.forEach { r -> RegionLine(r.name, r.count, selected = selectedSido == r.sido, tag = "perf.region.${r.sido}") { onPick(r) } }
        }
    }
}

/** 1단계 · 받기 전 — 제목만, 같은 높이 빈 줄(문구 없음). */
@Composable
private fun RegionSidoLoadingStep() {
    Column {
        RegionTitle("지역")
        RegionList { Text(" ", style = chipText(Gray), modifier = Modifier.padding(vertical = 24.dp)) }
    }
}

/** 1단계 · 맞는 지역 없음 — 제목 "지역" + "조건에 맞는 지역 없음". */
@Composable
private fun RegionSidoEmptyStep() {
    Column {
        RegionTitle("지역")
        RegionList { Text("조건에 맞는 지역 없음", style = chipText(Gray), modifier = Modifier.padding(vertical = 24.dp)) }
    }
}

/** 2단계 — "‹ 인천"(누르면 1단계로) + "인천 전체" + 구 · 시 줄. */
@Composable
private fun RegionGuStep(sido: PerformanceRegion, gu: String?, onBack: () -> Unit, onPick: (String?) -> Unit) {
    Column {
        RegionTitle("‹ ${sido.name}", modifier = Modifier.clickable(onClick = onBack))
        RegionList {
            RegionLine("${sido.name} 전체", sido.count, selected = gu == null, tag = "perf.region.all") { onPick(null) }
            sido.gus.forEach { (name, n) -> RegionLine(name, n, selected = gu == name, tag = "perf.gu.$name") { onPick(name) } }
        }
    }
}

@Composable
private fun RegionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = chipText(Color(0xFF161210), true).copy(fontSize = 18.sp), modifier = modifier.padding(vertical = 8.dp))
}

@Composable
private fun RegionList(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).animateContentSize(androidx.compose.animation.core.tween(200)).verticalScroll(rememberScrollState())) { content() }
}

@Composable
private fun RegionLine(name: String, count: Int, selected: Boolean, tag: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(48.dp).clickable(onClick = onClick).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = chipText(if (selected) AppColors.Primary else Ink, selected).copy(fontSize = 15.sp), modifier = Modifier.weight(1f))
        Text("$count", style = chipText(Gray))
    }
}

@Composable
private fun SheetButtons(enabled: Boolean, onCancel: () -> Unit, onApply: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 0.dp, vertical = 12.dp).height(50.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, Color(0xFFE6DDD6), RoundedCornerShape(12.dp)).clickable(onClick = onCancel).testTag("perf.sheet.cancel"),
            contentAlignment = Alignment.Center,
        ) { Text("닫기", style = chipText(Ink, true).copy(fontSize = 15.sp)) }
        Box(
            Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(12.dp)).background(if (enabled) AppColors.Primary else ApplyOff)
                .clickable(enabled = enabled, onClick = onApply).testTag("perf.sheet.apply"),
            contentAlignment = Alignment.Center,
        ) { Text("적용", style = chipText(Color.White, true).copy(fontSize = 15.sp)) }
    }
}
