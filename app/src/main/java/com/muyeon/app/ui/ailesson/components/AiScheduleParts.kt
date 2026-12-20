package com.muyeon.app.ui.ailesson.components

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.ailesson.AiLessonLimits
import com.muyeon.app.ui.ailesson.AiLessonPrice
import com.muyeon.app.ui.ailesson.AiLessonSchedule
import com.muyeon.app.ui.ailesson.PriceChoice
import com.muyeon.app.ui.ailesson.RepeatEnd
import com.muyeon.app.ui.ailesson.RepeatMode
import com.muyeon.app.ui.ailesson.RepeatSpec
import com.muyeon.app.ui.ailesson.TimeRow
import com.muyeon.app.ui.common.WheelColumn
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import com.muyeon.app.ui.common.rememberMuyeonSheetState

@Composable
fun dayNames(): List<String> = stringResource(R.string.ai_lesson_day_names).split(",")

@Composable
fun bandLabel(start: String): String = stringResource(
    when (AiLessonSchedule.band(start)) {
        "dawn" -> R.string.ai_lesson_band_dawn
        "morning" -> R.string.ai_lesson_band_morning
        "noon" -> R.string.ai_lesson_band_noon
        "afternoon" -> R.string.ai_lesson_band_afternoon
        "evening" -> R.string.ai_lesson_band_evening
        else -> R.string.ai_lesson_band_night
    },
)

/** "매주 화·목" / "반복 안 함" / "-" */
@Composable
fun repeatText(rows: List<TimeRow>, spec: RepeatSpec): String {
    if (rows.isEmpty()) return "-"
    val names = dayNames()
    if (spec.mode == RepeatMode.NONE) return stringResource(R.string.ai_lesson_repeat_none)
    val days = AiLessonSchedule.sortRows(rows).map { names[it.day] }.distinct().joinToString("·")
    return stringResource(R.string.ai_lesson_repeat_weekly_days, days)
}

/** "이번 주만" / "4주 후" / "1.12(화)까지" / "종료 없음" */
@Composable
fun repeatEndText(rows: List<TimeRow>, spec: RepeatSpec): String {
    if (rows.isEmpty()) return "-"
    if (spec.mode == RepeatMode.NONE) return stringResource(R.string.ai_lesson_end_this_week)
    return when (val e = spec.end) {
        is RepeatEnd.Weeks -> stringResource(R.string.ai_lesson_end_weeks, e.weeks)
        is RepeatEnd.OnDate -> stringResource(R.string.ai_lesson_end_until, AiLessonSchedule.shortDate(e.ymd, dayNames()))
        RepeatEnd.Never -> stringResource(R.string.ai_lesson_end_never)
    }
}

/** 설정 시트 '레슨 시간' 값 — "화 19:00~20:00 · 목 19:00~20:00". */
@Composable
fun scheduleLine(rows: List<TimeRow>): String {
    val names = dayNames()
    return AiLessonSchedule.sortRows(rows).joinToString(" · ") { "${names[it.day]} ${it.start}~${it.end}" }
}

/** 레슨 시간 카드 — 줄마다 X(되돌리기) · [+ 요일 · 시간 추가] · 반복 · 반복 종료 · 요약. 내 정보 확인 · 설정 시트 공용. */
@Composable
fun AiScheduleCard(
    rows: List<TimeRow>,
    repeat: RepeatSpec,
    today: String,
    onRemove: (Int, String) -> Unit,
    onSave: (Int, TimeRow) -> Unit,
    onRepeatMode: (RepeatMode) -> Unit,
    onRepeatEnd: (RepeatEnd) -> Unit,
    onNeedWeekly: () -> Unit,
) {
    var wheel by rememberSaveable { mutableStateOf<Int?>(null) } // null 닫힘 · -1 추가 · n 수정
    var sheet by rememberSaveable { mutableStateOf(0) } // 0 닫힘 · 1 반복 · 2 반복 종료
    val names = dayNames()
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, AiInk.line, RoundedCornerShape(14.dp))
            .background(Color.White).padding(14.dp).testTag("ai.schedule"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.ai_lesson_time_title), style = aiText(14, FontWeight.Bold), color = AiInk.head, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.ai_lesson_time_source), style = aiText(12), color = AiInk.hint, textAlign = TextAlign.End, modifier = Modifier.weight(1f, fill = false))
        }
        Text(stringResource(R.string.ai_lesson_time_hint), style = aiText(12), color = AiInk.hint, modifier = Modifier.padding(top = 2.dp))
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rows.forEachIndexed { i, r ->
                val removed = stringResource(R.string.ai_lesson_time_row_removed, names[r.day], r.start, r.end)
                Row(
                    Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(10.dp)).background(AiInk.fill)
                        .aiClick { wheel = i }.padding(start = 12.dp).testTag("ai.row.$i"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(names[r.day], style = aiText(14, FontWeight.Bold), color = AiInk.head, softWrap = false, modifier = Modifier.widthIn(min = 22.dp).padding(end = 6.dp))
                    Text(bandLabel(r.start), style = aiText(12), color = AiInk.hint, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f).padding(end = 8.dp))
                    Text(stringResource(R.string.ai_lesson_time_row, r.start, r.end), style = aiText(14, FontWeight.Bold), color = AiInk.head)
                    Box(
                        Modifier.size(44.dp).aiClick { onRemove(i, removed) }
                            .semantics { contentDescription = "ai.row.remove.$i" }.testTag("ai.row.remove.$i"),
                        Alignment.Center,
                    ) { Icon(painterResource(R.drawable.ic_web_close), null, tint = AiInk.hint, modifier = Modifier.size(12.dp)) }
                }
            }
            Box(
                Modifier.fillMaxWidth().height(44.dp).dashed(AiInk.or300).aiClick { wheel = -1 }.testTag("ai.row.add"),
                Alignment.Center,
            ) { Text(stringResource(R.string.ai_lesson_time_add), style = aiText(13, FontWeight.SemiBold), color = AiInk.or700) }
        }
        Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(1.dp).background(AiInk.fill))
        RepeatLine(stringResource(R.string.ai_lesson_repeat), repeatText(rows, repeat), enabled = true, tag = "ai.repeat") { sheet = 1 }
        Box(Modifier.fillMaxWidth().height(1.dp).background(AiInk.fill))
        RepeatLine(stringResource(R.string.ai_lesson_repeat_end), repeatEndText(rows, repeat), enabled = repeat.mode == RepeatMode.WEEKLY, tag = "ai.repeat.end") {
            if (repeat.mode == RepeatMode.NONE) onNeedWeekly() else sheet = 2
        }
        AiScheduleSummary(rows, repeat, today)
    }
    wheel?.let { idx ->
        TimeWheelSheet(
            editing = rows.getOrNull(idx), usedDays = rows.map { it.day }, seedStart = rows.firstOrNull()?.start ?: "19:00",
            seedMinutes = rows.firstOrNull()?.let { AiLessonSchedule.minutes(it.end) - AiLessonSchedule.minutes(it.start) } ?: 60,
            onDismiss = { wheel = null },
        ) { row -> wheel = null; onSave(idx, row) }
    }
    if (sheet == 1) RepeatSheet(repeat.mode, onDismiss = { sheet = 0 }) { sheet = 0; onRepeatMode(it) }
    if (sheet == 2) RepeatEndSheet(repeat.end, today, onDismiss = { sheet = 0 }) { sheet = 0; onRepeatEnd(it) }
}

@Composable
private fun RepeatLine(title: String, value: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(46.dp).fadeAlpha(if (enabled) 1f else 0.45f).aiClick(onClick = onClick).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = aiText(13, FontWeight.SemiBold), color = AiInk.head, modifier = Modifier.weight(1f))
        Text(value, style = aiText(13, FontWeight.Bold), color = AiInk.head, modifier = Modifier.padding(end = 4.dp).testTag("$tag.value"))
        AiChevron()
    }
}

/** 요약 한 줄 — 기간 · 예약 칸 개수. */
@Composable
fun AiScheduleSummary(rows: List<TimeRow>, spec: RepeatSpec, today: String) {
    val names = dayNames()
    val (head, sub) = when {
        rows.isEmpty() -> stringResource(R.string.ai_lesson_sum_empty) to stringResource(R.string.ai_lesson_sum_empty_sub)
        else -> {
            val end = AiLessonSchedule.endDate(spec, today)
            val count = AiLessonSchedule.slots(rows, spec, today).size
            when {
                spec.mode == RepeatMode.NONE -> stringResource(R.string.ai_lesson_sum_range, AiLessonSchedule.shortDate(today, names), AiLessonSchedule.shortDate(end!!, names), count) to
                    stringResource(R.string.ai_lesson_sum_once_sub)
                end != null -> stringResource(R.string.ai_lesson_sum_range, AiLessonSchedule.shortDate(today, names), AiLessonSchedule.shortDate(end, names), count) to
                    stringResource(R.string.ai_lesson_sum_weekly_sub, repeatText(rows, spec))
                else -> stringResource(R.string.ai_lesson_sum_never, AiLessonSchedule.shortDate(today, names)) to stringResource(R.string.ai_lesson_sum_never_sub)
            }
        }
    }
    Column(
        Modifier.padding(top = 4.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(AiInk.or50)
            .padding(horizontal = 12.dp, vertical = 10.dp).testTag("ai.summary"),
    ) {
        Text(head, style = aiText(13, FontWeight.Bold), color = AiInk.head, modifier = Modifier.testTag("ai.summary.head"))
        Text(sub, style = aiText(12), color = AiInk.sub)
    }
}

private fun Modifier.dashed(color: Color): Modifier = this.clip(RoundedCornerShape(10.dp)).drawBehind {
    drawRoundRect(
        color = color, cornerRadius = CornerRadius(10.dp.toPx()),
        style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))),
    )
}

/** 시트 머리 — 제목 + ✕. */
@Composable
fun AiSheetHeader(title: String, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = aiText(18, FontWeight.Bold), color = AiInk.head, modifier = Modifier.weight(1f))
        val close = stringResource(R.string.ai_lesson_close)
        Box(Modifier.size(44.dp).aiClick(onClick = onClose).semantics { contentDescription = close }, Alignment.Center) {
            Icon(painterResource(R.drawable.ic_web_close), null, tint = AiInk.hint, modifier = Modifier.size(18.dp))
        }
    }
}

/** 휠 — 5분 단위, 시작 ~ 종료. 종료가 시작보다 앞이면 [확인] 꺼짐. 추가면 요일 고르기 줄. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeWheelSheet(
    editing: TimeRow?,
    usedDays: List<Int>,
    seedStart: String,
    seedMinutes: Int,
    onDismiss: () -> Unit,
    onDone: (TimeRow) -> Unit,
) {
    val names = dayNames()
    val start0 = AiLessonSchedule.snap(editing?.start ?: seedStart)
    val end0 = AiLessonSchedule.snap(editing?.end ?: AiLessonSchedule.addMinutes(start0, seedMinutes))
    var day by rememberSaveable { mutableStateOf(editing?.day ?: AiLessonSchedule.DAY_ORDER.firstOrNull { it !in usedDays } ?: 1) }
    var sh by rememberSaveable { mutableStateOf(start0.take(2)) }
    var sm by rememberSaveable { mutableStateOf(start0.takeLast(2)) }
    var eh by rememberSaveable { mutableStateOf(end0.take(2)) }
    var em by rememberSaveable { mutableStateOf(end0.takeLast(2)) }
    val start = "$sh:$sm"
    val end = "$eh:$em"
    val wheelTouch = remember { WheelTouch() }
    val ok = AiLessonSchedule.validRange(start, end)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true) { v -> v != SheetValue.Hidden || !wheelTouch.busy() }, containerColor = Color.White) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp).testTag("ai.wheel").aiTags()) {
            AiSheetHeader(if (editing == null) stringResource(R.string.ai_lesson_wheel_add) else stringResource(R.string.ai_lesson_wheel_edit, names[editing.day]), onDismiss)
            if (editing == null) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    AiLessonSchedule.DAY_ORDER.forEach { d ->
                        val on = d == day
                        Box(
                            Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(18.dp))
                                .background(if (on) AiInk.head else Color.White)
                                .border(1.dp, if (on) AiInk.head else AiInk.line, RoundedCornerShape(18.dp))
                                .aiClick { day = d }.testTag("ai.wheel.day.$d"),
                            Alignment.Center,
                        ) { Text(names[d], style = aiText(13, FontWeight.SemiBold), color = if (on) Color.White else AiInk.body) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text(stringResource(R.string.ai_lesson_wheel_start), style = aiText(13, FontWeight.SemiBold), color = Color(0xFF4D4F53), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.ai_lesson_wheel_end), style = aiText(13, FontWeight.SemiBold), color = Color(0xFF4D4F53), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth().height(160.dp).padding(horizontal = 12.dp).nestedScroll(WheelKeepsScroll).watchWheel(wheelTouch), verticalAlignment = Alignment.CenterVertically) {
                WheelColumn(AiLessonSchedule.HOURS, sh, { it }, true, { sh = it }, Modifier.weight(1f).semantics { contentDescription = "시작 시" }.testTag("ai.wheel.sh"), visibleRows = 5)
                Text(":", style = aiText(16, FontWeight.Bold), color = AiInk.head)
                WheelColumn(AiLessonSchedule.MINUTES, sm, { it }, true, { sm = it }, Modifier.weight(1f).semantics { contentDescription = "시작 분" }.testTag("ai.wheel.sm"), visibleRows = 5)
                Text("~", style = aiText(16, FontWeight.Bold), color = AiInk.head, modifier = Modifier.padding(horizontal = 6.dp))
                WheelColumn(AiLessonSchedule.HOURS, eh, { it }, true, { eh = it }, Modifier.weight(1f).semantics { contentDescription = "종료 시" }.testTag("ai.wheel.eh"), visibleRows = 5)
                Text(":", style = aiText(16, FontWeight.Bold), color = AiInk.head)
                WheelColumn(AiLessonSchedule.MINUTES, em, { it }, true, { em = it }, Modifier.weight(1f).semantics { contentDescription = "종료 분" }.testTag("ai.wheel.em"), visibleRows = 5)
            }
            Text(
                if (ok) stringResource(R.string.ai_lesson_wheel_range, start, end, AiLessonSchedule.minutes(end) - AiLessonSchedule.minutes(start))
                else stringResource(R.string.ai_lesson_wheel_invalid),
                style = aiText(12, if (ok) FontWeight.Normal else FontWeight.SemiBold), color = if (ok) AiInk.sub else AiInk.or700,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag("ai.wheel.text"),
            )
            AiPrimaryButton(stringResource(R.string.ai_lesson_confirm), enabled = ok, tag = "ai.wheel.ok", modifier = Modifier.padding(horizontal = 16.dp)) {
                onDone(TimeRow(day, start, end))
            }
        }
    }
}

@Composable
private fun OptionLine(title: String, sub: String?, on: Boolean, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(52.dp).aiClick(onClick = onClick).padding(horizontal = 20.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = aiText(14, FontWeight.Bold), color = AiInk.head)
        if (!sub.isNullOrEmpty()) Text(sub, style = aiText(12), color = AiInk.hint, modifier = Modifier.padding(start = 6.dp))
        Box(Modifier.weight(1f))
        if (on) Icon(painterResource(R.drawable.check), null, tint = AiInk.or500, modifier = Modifier.size(18.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepeatSheet(mode: RepeatMode, onDismiss: () -> Unit, onPick: (RepeatMode) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true), containerColor = Color.White) {
        Column(Modifier.aiTags().fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
            AiSheetHeader(stringResource(R.string.ai_lesson_repeat), onDismiss)
            OptionLine(stringResource(R.string.ai_lesson_repeat_none), stringResource(R.string.ai_lesson_repeat_none_sub), mode == RepeatMode.NONE, "ai.repeat.none") { onPick(RepeatMode.NONE) }
            OptionLine(stringResource(R.string.ai_lesson_repeat_weekly), stringResource(R.string.ai_lesson_repeat_weekly_sub), mode == RepeatMode.WEEKLY, "ai.repeat.weekly") { onPick(RepeatMode.WEEKLY) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepeatEndSheet(end: RepeatEnd, today: String, onDismiss: () -> Unit, onPick: (RepeatEnd) -> Unit) {
    val names = dayNames()
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    val choices = remember(today) { AiLessonSchedule.dateChoices(today) }
    val wheelTouch = remember { WheelTouch() }
    var date by rememberSaveable { mutableStateOf((end as? RepeatEnd.OnDate)?.ymd?.takeIf { it in choices } ?: choices[3]) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true) { v -> v != SheetValue.Hidden || !wheelTouch.busy() }, containerColor = Color.White) {
        Column(Modifier.aiTags().fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
            AiSheetHeader(stringResource(R.string.ai_lesson_repeat_end), onDismiss)
            if (!pickingDate) {
                listOf(4, 8, 12).forEach { w ->
                    OptionLine(stringResource(R.string.ai_lesson_end_weeks, w), null, end == RepeatEnd.Weeks(w), "ai.end.w$w") { onPick(RepeatEnd.Weeks(w)) }
                }
                OptionLine(
                    stringResource(R.string.ai_lesson_end_date),
                    (end as? RepeatEnd.OnDate)?.let { AiLessonSchedule.shortDate(it.ymd, names) }, end is RepeatEnd.OnDate, "ai.end.date",
                ) { pickingDate = true }
                OptionLine(stringResource(R.string.ai_lesson_end_never), stringResource(R.string.ai_lesson_end_never_sub), end == RepeatEnd.Never, "ai.end.never") { onPick(RepeatEnd.Never) }
            } else {
                WheelColumn(
                    choices, date, { AiLessonSchedule.shortDate(it, names) }, true, { date = it },
                    Modifier.fillMaxWidth().height(160.dp).padding(horizontal = 80.dp).nestedScroll(WheelKeepsScroll).watchWheel(wheelTouch).testTag("ai.end.wheel"), visibleRows = 5,
                )
                AiPrimaryButton(stringResource(R.string.ai_lesson_confirm), enabled = true, tag = "ai.end.date.ok", modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    onPick(RepeatEnd.OnDate(date))
                }
            }
        }
    }
}

/** 1회 가격 — 칩 + 직접 입력(1만~100만원 · 1,000원 단위 · 쉼표). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiPriceCard(price: PriceChoice, allowSkip: Boolean, showHeader: Boolean, onPrice: (PriceChoice) -> Unit) {
    val focus = LocalFocusManager.current
    Column(Modifier.fillMaxWidth().testTag("ai.price")) {
        if (showHeader) {
            Text(stringResource(R.string.ai_lesson_price_title), style = aiText(14, FontWeight.Bold), color = AiInk.head)
            Text(stringResource(R.string.ai_lesson_price_sub), style = aiText(12), color = AiInk.hint)
        }
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AiLessonLimits.PRICE_PRESETS.forEach { won ->
                AiPill(stringResource(R.string.ai_lesson_manwon, won / 10_000), price == PriceChoice.Preset(won), "ai.price.$won") { focus.clearFocus(); onPrice(PriceChoice.Preset(won)) }
            }
            AiPill(stringResource(R.string.ai_lesson_price_custom), price is PriceChoice.Custom, "ai.price.custom") {
                if (price !is PriceChoice.Custom) onPrice(PriceChoice.Custom(""))
            }
            if (allowSkip) AiPill(stringResource(R.string.ai_lesson_price_skip), price == PriceChoice.Skip, "ai.price.skip") { focus.clearFocus(); onPrice(PriceChoice.Skip) }
        }
        if (price is PriceChoice.Custom) {
            val check = AiLessonPrice.check(price.raw)
            val bad = check == AiLessonPrice.Check.Step || check == AiLessonPrice.Check.Range
            Row(
                Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .border(1.5.dp, AiInk.or500, RoundedCornerShape(10.dp)).background(Color.White).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f).height(44.dp), Alignment.CenterStart) {
                    if (price.raw.isEmpty()) Text(stringResource(R.string.ai_lesson_price_input), style = aiText(15, FontWeight.SemiBold), color = AiInk.off)
                    BasicTextField(
                        value = price.raw,
                        onValueChange = { onPrice(PriceChoice.Custom(AiLessonPrice.digits(it))) },
                        singleLine = true,
                        textStyle = aiText(15, FontWeight.SemiBold).copy(color = AiInk.head),
                        cursorBrush = SolidColor(AiInk.or500),
                        visualTransformation = CommaTransformation,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                        modifier = Modifier.fillMaxWidth().testTag("ai.price.input"),
                    )
                }
                Text(stringResource(R.string.ai_lesson_price_unit), style = aiText(14, FontWeight.Bold), color = AiInk.head)
            }
            Text(
                stringResource(
                    when (check) {
                        AiLessonPrice.Check.Step -> R.string.ai_lesson_price_err_step
                        AiLessonPrice.Check.Range -> R.string.ai_lesson_price_err_range
                        else -> R.string.ai_lesson_price_rule
                    },
                ),
                style = aiText(12, if (bad) FontWeight.SemiBold else FontWeight.Normal), color = if (bad) AiInk.or700 else AiInk.hint,
                modifier = Modifier.padding(top = 4.dp).testTag("ai.price.rule"),
            )
        }
    }
}

/** 숫자 → 쉼표(커서 자리 맞춤). */
private object CommaTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val out = AiLessonPrice.comma(raw).ifEmpty { raw }
        // 원본 i 번째 숫자 뒤 위치 → 쉼표 넣은 글의 위치.
        val map = IntArray(raw.length + 1)
        var j = 0
        for (i in 0..raw.length) {
            while (j < out.length && out.substring(0, j).count { it.isDigit() } < i) j++
            map[i] = j
        }
        return TransformedText(AnnotatedString(out), object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = map[offset.coerceIn(0, raw.length)]
            override fun transformedToOriginal(offset: Int) = out.substring(0, offset.coerceIn(0, out.length)).count { it.isDigit() }.coerceAtMost(raw.length)
        })
    }
}

/** 휠 끝까지 돌린 뒤 남은 밀기가 시트를 끌어내려 닫지 않게 여기서 다 먹는다. */
private object WheelKeepsScroll : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = available
    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
}


/** 휠을 만지는 중이거나 막 뗀 때(0.4초) — 이때 시트가 닫히려 하면 막는다(휠 끝까지 돌린 손이 시트를 끌어내림). */
internal class WheelTouch {
    @Volatile var down = false
    @Volatile var upAt = 0L
    fun busy() = down || android.os.SystemClock.uptimeMillis() - upAt < 400
}

private fun Modifier.watchWheel(t: WheelTouch): Modifier = pointerInput(t) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        t.down = true
        do {
            val e = awaitPointerEvent(PointerEventPass.Initial)
        } while (e.changes.any { it.pressed })
        t.down = false
        t.upAt = android.os.SystemClock.uptimeMillis()
    }
}
