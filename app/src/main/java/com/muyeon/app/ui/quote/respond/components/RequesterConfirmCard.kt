package com.muyeon.app.ui.quote.respond.components

import com.muyeon.app.ui.common.fadeAlpha

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.app.ui.quote.confirm.RequesterConfirm
import com.muyeon.app.ui.quote.confirm.RequesterConfirmFormat

/**
 * ★ 2026-12-20 이 회원의 견적 확인(강사가 보는 요청 상세 · 요청 내용 위) — 시안 그대로.
 *   흰 카드 · 84dp 고리(확인률) · 오른쪽 두 줄 · 견적 받음 › 견적 확인 › 채팅 상담(★ 2026-12-24) · 확인 시간 막대 5개.
 *   색은 주황 톤온톤만(초록·빨강 금지) · 시스템 아이콘 없음 · 글자 크기 고정(자동 축소 없음).
 *
 * 4상태 — 불러오는 중: 자리만 잡고 투명 · 내용: 200ms 동안 나타남 · 빈 화면/오류: 카드를 넣지 않는다.
 */
@Composable
fun RequesterConfirmSection(state: PointsUiState<RequesterConfirm>, modifier: Modifier = Modifier) {
    when (state) {
        PointsUiState.Loading -> RequesterConfirmLoading(modifier)
        is PointsUiState.Content -> RequesterConfirmShown(state.data, modifier)
        PointsUiState.Empty, is PointsUiState.Error -> Unit
    }
}

/** 불러오는 중 — 같은 크기 카드를 투명하게 그려 자리를 잡는다(내용이 오면 밀리지 않게). */
@Composable
private fun RequesterConfirmLoading(modifier: Modifier) {
    RequesterConfirmCard(RequesterConfirm.PLACEHOLDER, modifier.alpha(0f), animate = false)
}

/** 내용 — 투명 → 불투명 200ms. */
@Composable
private fun RequesterConfirmShown(data: RequesterConfirm, modifier: Modifier) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(APPEAR_MS)) }
    RequesterConfirmCard(data, modifier.fadeAlpha(appear.value))
}

/** 카드 몸통 — 값이 이미 있을 때(GET /quotes/:id 와 함께 온 화면은 이것을 바로 쓴다). */
@Composable
fun RequesterConfirmCard(data: RequesterConfirm, modifier: Modifier = Modifier, animate: Boolean = true) {
    Column(
        modifier.fillMaxWidth()
            .clip(CardShape)
            .background(Color.White)
            .border(1.dp, CardLine, CardShape)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("quote.requesterConfirm"),
    ) {
        Header(data.received)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // ★ 2026-12-24 확인률이 없으면(받은 견적 3건 미만) 고리를 그리지 않는다(사용자 결정).
            data.rate?.let { rate ->
                RecordRing(rate, animate)
                Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                when {
                    data.rate == null && data.received == 0 -> FirstRequestLines(data)
                    data.rate == null -> FewRecordLines(data)
                    data.usuallyConfirms -> QuickLines(data)
                    else -> SlowLines(data)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        StepFlow(data)
        Spacer(Modifier.height(12.dp))
        TimeBars(data.bars, Modifier.fadeAlpha(if (data.hasRecord) 1f else SPARSE_ALPHA))
    }
}

@Composable
private fun Header(received: Int) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.quote_confirm_title), style = style(14f, FontWeight.Bold, Ink),
            maxLines = 1, softWrap = false, modifier = Modifier.weight(1f),
        )
        Text(stringResource(R.string.quote_confirm_basis, received.toString()), style = style(11f, FontWeight.Medium, Muted), maxLines = 1, softWrap = false)
    }
}

// ── 고리 — 기록 있을 때만 ──────────────────────────────

/** 기록 있음 — 확인률만큼 채움(600ms). 50% 아래면 흐린 갈색. */
@Composable
private fun RecordRing(rate: Int, animate: Boolean) {
    val target = rate / 100f
    val sweep = remember { Animatable(if (animate) 0f else target) }
    LaunchedEffect(target) { if (animate) sweep.animateTo(target, tween(RING_MS)) else sweep.snapTo(target) }
    val fill = if (rate < 50) RingLow else Orange
    Box(Modifier.size(RING), contentAlignment = Alignment.Center) {
        RingCanvas(sweep.value, fill)
        Text(stringResource(R.string.quote_confirm_percent, rate), style = style(20f, Black, Ink), maxLines = 1, softWrap = false)
    }
}

@Composable
private fun RingCanvas(sweep: Float, fill: Color) {
    Canvas(Modifier.size(RING)) {
        val w = RING_STROKE.toPx()
        val inset = w / 2f
        val arcSize = Size(size.width - w, size.height - w)
        drawArc(RingTrack, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(w))
        if (sweep > 0f) drawArc(fill, -90f, 360f * sweep.coerceIn(0f, 1f), false, Offset(inset, inset), arcSize, style = Stroke(w, cap = StrokeCap.Round))
    }
}

// ── 오른쪽 두 줄 — 상태마다 따로 ──────────────────────────────

/** 확인률 50% 이상 — 받은·확인 수 / 보통 ○ 안에 확인. */
@Composable
private fun QuickLines(data: RequesterConfirm) {
    ReceivedLine(data)
    Line(R.string.quote_confirm_line_usually, medianText(data.medianMinutes))
}

/** 확인률 50% 아래 — 받은·확인 수 / 하루 넘게 걸릴 때가 많아요. */
@Composable
private fun SlowLines(data: RequesterConfirm) {
    ReceivedLine(data)
    Line(R.string.quote_confirm_line_slow)
}

/** 첫 요청(받은 견적 0) — 기록 없음 / 무용연 전체 확인률. */
@Composable
private fun FirstRequestLines(data: RequesterConfirm) {
    Line(R.string.quote_confirm_line_first)
    PlatformLine(data.platformRate)
}

/** 받은 견적 1~2건 — 받은 수 / 무용연 전체 확인률. */
@Composable
private fun FewRecordLines(data: RequesterConfirm) {
    Line(R.string.quote_confirm_line_few, data.received.toString())
    PlatformLine(data.platformRate)
}

@Composable
private fun ReceivedLine(data: RequesterConfirm) =
    Line(R.string.quote_confirm_line_received, data.received.toString(), data.confirmed.toString())

@Composable
private fun PlatformLine(rate: Int) =
    Line(R.string.quote_confirm_line_platform, stringResource(R.string.quote_confirm_percent, rate))

/** 한 줄 — 글 속 값(%n$s)은 굵게 · 진한 색. */
@Composable
private fun Line(@StringRes template: Int, vararg args: String) {
    Text(boldArgs(stringResource(template), args.toList()), style = style(12.5f, FontWeight.Medium, Body, line = 1.4f))
}

// ── 받음 › 확인 › 상담 · 막대 ──────────────────────────────────────────────

/** 견적 받음 › 견적 확인 › 채팅 상담 — 세 수 모두 이 회원의 전체 기록(하루 지난 견적). */
@Composable
private fun StepFlow(data: RequesterConfirm) {
    Row(
        Modifier.fillMaxWidth().height(STEP_HEIGHT).clip(StatShape).background(StatBg).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepCell(data.received, R.string.quote_confirm_step_received)
        StepArrow()
        StepCell(data.confirmed, R.string.quote_confirm_step_confirmed)
        StepArrow()
        StepCell(data.chat, R.string.quote_confirm_step_chat)
    }
}

/** 한 단계 — 0건이면 숫자를 흐리게. */
@Composable
private fun RowScope.StepCell(count: Int, @StringRes label: Int) {
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(R.string.quote_confirm_count_value, count), style = style(17f, Black, if (count > 0) Ink else Muted),
            maxLines = 1, softWrap = false,
        )
        Spacer(Modifier.height(2.dp))
        Text(stringResource(label), style = style(11.5f, FontWeight.SemiBold, StatLabel), maxLines = 1, softWrap = false)
    }
}

@Composable
private fun StepArrow() {
    Canvas(Modifier.size(width = 6.dp, height = 11.dp)) {
        val w = 2.dp.toPx()
        val tip = Offset(size.width - w / 2, size.height / 2)
        drawLine(RingLow, Offset(w / 2, w / 2), tip, w, StrokeCap.Round)
        drawLine(RingLow, tip, Offset(w / 2, size.height - w / 2), w, StrokeCap.Round)
    }
}

@Composable
private fun TimeBars(bars: List<Int>, modifier: Modifier) {
    val max = bars.maxOrNull() ?: 0
    val peak = RequesterConfirmFormat.peakIndex(bars)
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(BAR_HEIGHT), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            bars.forEachIndexed { i, v ->
                Box(
                    Modifier.weight(1f).fillMaxHeight(RequesterConfirmFormat.barFraction(v, max))
                        .clip(BarShape).background(if (i == peak) Orange else BarSoft),
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BUCKET_LABELS.forEach { l ->
                Text(
                    stringResource(l), style = style(9.5f, FontWeight.SemiBold, Muted), textAlign = TextAlign.Center,
                    maxLines = 1, softWrap = false, modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun medianText(minutes: Int?): String = when (val m = RequesterConfirmFormat.median(minutes)) {
    is RequesterConfirmFormat.Median.Minutes -> stringResource(R.string.quote_confirm_minutes, m.n)
    is RequesterConfirmFormat.Median.Hours -> stringResource(R.string.quote_confirm_hours, m.n)
    RequesterConfirmFormat.Median.OverDay -> stringResource(R.string.quote_confirm_over_day)
    RequesterConfirmFormat.Median.None -> stringResource(R.string.quote_confirm_none)
}

/** "%1$s건 중 %2$s건" 같은 틀에 값을 넣되 값만 굵게. "%%" 는 "%". */
internal fun boldArgs(template: String, args: List<String>): AnnotatedString = buildAnnotatedString {
    val token = Regex("%(\\d+)\\\$s|%%")
    var at = 0
    token.findAll(template).forEach { m ->
        append(template.substring(at, m.range.first))
        if (m.value == "%%") append("%")
        else {
            val v = args.getOrNull(m.groupValues[1].toInt() - 1).orEmpty()
            pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Strong))
            append(v)
            pop()
        }
        at = m.range.last + 1
    }
    append(template.substring(at))
}

private fun style(size: Float, weight: FontWeight, color: Color, line: Float = 1.3f) = TextStyle(
    fontFamily = customFontFamily, fontWeight = weight, fontSize = size.sp, lineHeight = (size * line).sp, color = color,
)

private const val APPEAR_MS = 200
private const val RING_MS = 600
private const val SPARSE_ALPHA = .4f
private val RING = 84.dp
private val RING_STROKE = 9.dp
private val STEP_HEIGHT = 62.dp
private val BAR_HEIGHT = 50.dp
private val CardShape = RoundedCornerShape(14.dp)
private val StatShape = RoundedCornerShape(10.dp)
private val BarShape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
/** Pretendard Black(900) — 글꼴 묶음에 없으면 가장 가까운 굵기(Bold)로 그린다. */
private val Black = FontWeight.Black

// 주황 톤온톤.
private val Orange = Color(0xFFF58232)
private val RingLow = Color(0xFFC9B8AA)
private val RingTrack = Color(0xFFF4EFEA)
private val BarSoft = Color(0xFFFFD9BD)
private val StatBg = Color(0xFFFBF7F3)
private val StatLabel = Color(0xFF8A6A55)
private val Ink = Color(0xFF2B1D15)
private val Body = Color(0xFF5C4A3E)
private val Strong = Color(0xFF101116)
private val Muted = Color(0xFF9C8E84)
private val CardLine = Color(0xFFF0EAE5)

private val BUCKET_LABELS = listOf(
    R.string.quote_confirm_bucket_10m, R.string.quote_confirm_bucket_1h, R.string.quote_confirm_bucket_6h,
    R.string.quote_confirm_bucket_1d, R.string.quote_confirm_bucket_over,
)

/**
 * ★ 2026-12-20 요청 목록 상세 시트(강사)처럼 목록 값만 있는 곳 — GET /quotes/:id 로 따로 읽어 그린다(요청마다 ViewModel 하나).
 */
@Composable
fun RequesterConfirmLoader(quoteId: Int, modifier: Modifier = Modifier) {
    val vm: com.muyeon.app.ui.quote.confirm.RequesterConfirmViewModel =
        org.koin.androidx.compose.koinViewModel(key = "requester-confirm-$quoteId") { org.koin.core.parameter.parametersOf(quoteId) }
    val state by vm.state.collectAsState()
    val note by vm.note.collectAsState()
    RequesterConfirmSection(state, modifier)
    note?.let { com.muyeon.app.ui.bitconsult.note.ConsultNoteBlock(it, modifier) }
}
