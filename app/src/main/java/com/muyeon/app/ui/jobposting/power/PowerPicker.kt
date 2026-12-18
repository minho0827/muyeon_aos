package com.muyeon.app.ui.jobposting.power

import androidx.compose.ui.semantics.disabled

import androidx.compose.ui.semantics.clearAndSetSemantics

import androidx.compose.ui.input.pointer.pointerInput

import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.runtime.getValue

import androidx.compose.runtime.collectAsState

import androidx.annotation.StringRes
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppFonts
import com.muyeon.domain.model.recruit.PowerAnim
import com.muyeon.domain.model.recruit.PowerColor
import com.muyeon.domain.model.recruit.PowerIcon
import com.muyeon.domain.model.recruit.PowerOutline
import com.muyeon.domain.model.recruit.PowerStyle
import com.muyeon.domain.model.recruit.PowerText

// 기획 시뮬레이션 색(따뜻한 회색 · 주황 톤온톤).
internal val PW_INK = Color(0xFF3A2A22)
internal val PW_SUB = Color(0xFF6E5E55)
internal val PW_LINE = Color(0xFFE5DCD5)
internal val PW_OR = Color(0xFFF58232)
internal val PW_OR_TEXT = Color(0xFFC2540F)
internal val PW_OR_DEEP = Color(0xFF9A4510)
internal val PW_OR_BG = Color(0xFFFFF6EF)

internal fun pwStyle(size: Float, weight: FontWeight, line: Float = 1.4f) =
    TextStyle(fontFamily = AppFonts.Pretendard, fontWeight = weight, fontSize = size.sp, lineHeight = (size * line).sp)

@StringRes fun PowerAnim.label(): Int = when (this) { PowerAnim.A -> R.string.power_anim_a; PowerAnim.B -> R.string.power_anim_b; PowerAnim.C -> R.string.power_anim_c }
@StringRes fun PowerAnim.nameRes(): Int = when (this) { PowerAnim.A -> R.string.power_anim_a_name; PowerAnim.B -> R.string.power_anim_b_name; PowerAnim.C -> R.string.power_anim_c_name }
@StringRes fun PowerColor.label(): Int = when (this) {
    PowerColor.ORANGE -> R.string.power_color_orange; PowerColor.CORAL -> R.string.power_color_coral; PowerColor.LAVENDER -> R.string.power_color_lavender
    PowerColor.SKY -> R.string.power_color_sky; PowerColor.GOLD -> R.string.power_color_gold; PowerColor.CHARCOAL -> R.string.power_color_charcoal
}
@StringRes fun PowerIcon.label(): Int = when (this) {
    PowerIcon.MEGA -> R.string.power_icon_mega; PowerIcon.BOLT -> R.string.power_icon_bolt; PowerIcon.STAR -> R.string.power_icon_star
    PowerIcon.HEART -> R.string.power_icon_heart; PowerIcon.NOTE -> R.string.power_icon_note; PowerIcon.CROWN -> R.string.power_icon_crown
}
@StringRes fun PowerOutline.label(): Int = when (this) {
    PowerOutline.NONE -> R.string.power_tone_none; PowerOutline.DEEP -> R.string.power_tone_deep; PowerOutline.BLACK -> R.string.power_tone_black
    PowerOutline.WHITE -> R.string.power_tone_white; PowerOutline.YELLOW -> R.string.power_tone_yellow; PowerOutline.CORAL -> R.string.power_tone_coral
}
@StringRes fun PowerText.label(): Int = when (this) {
    PowerText.WHITE -> R.string.power_tone_white; PowerText.BLACK -> R.string.power_tone_black; PowerText.YELLOW -> R.string.power_tone_yellow
    PowerText.CREAM -> R.string.power_tone_cream; PowerText.DEEP -> R.string.power_tone_deep
}

/** 확인 시트 한 줄 — "빛 스치기 · 하늘 · 왕관"(C 면 테두리 · 글자 색도). */
@Composable
fun powerStyleSummary(s: PowerStyle): String = buildList {
    add(stringResource(s.anim.nameRes()))
    if (s.anim == PowerAnim.C) { add(stringResource(s.outline.label())); add(stringResource(s.text.label())) }
    add(stringResource(s.color.label())); add(stringResource(s.icon.label()))
}.joinToString(" · ")

/**
 * ★ 2026-12-18 채용 목록 미리보기 + 움직임 · (C) 글자 테두리 색 · 바뀌는 글자 색 · 카드 색 · 아이콘 고르기.
 *   고르는 즉시 미리보기에 반영. 공고 쓰기 · 내 공고 스타일 시트가 같이 쓴다.
 */
@Composable
fun PowerStylePicker(style: PowerStyle, text: PowerCardText, onChange: (PowerStyle) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        PowerListPreview(style, text)
        Label(R.string.power_label_anim)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PowerAnim.entries.forEach { a ->
                SegButton(a == style.anim, "power.anim.${a.key}", Modifier.weight(1f), stringResource(a.label()), onClick = { onChange(style.copy(anim = a)) }) {
                    Text(stringResource(a.label()), style = pwStyle(11.5f, FontWeight.Bold), color = if (a == style.anim) PW_OR_TEXT else PW_SUB, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        // C 글자 바뀜에서만 쓰는 두 줄 — A · B 일 때도 자리는 그대로, 흐리게 + 누를 수 없음 + 안내 한 줄.
        val isC = style.anim == PowerAnim.C
        Column(Modifier.fillMaxWidth().keepPlace(isC, hiddenAlpha = 0.35f).testTag("power.c.rows"), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            val deep = Color(style.color.c0)
            Label(R.string.power_label_outline)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PowerOutline.entries.forEach { o ->
                    val bg = if (o == PowerOutline.NONE) Color.White else o.argb?.let { Color(it) } ?: deep
                    val fg = if (o == PowerOutline.NONE) Color(0xFF8E8E8E) else if (o == PowerOutline.WHITE || o == PowerOutline.YELLOW) Color(0xFF101116) else Color.White
                    Swatch(o == style.outline, "power.outline.${o.key}", stringResource(o.label()), Brush.linearGradient(listOf(bg, bg)), { onChange(style.copy(outline = o)) }) {
                        if (o == PowerOutline.NONE) Text(stringResource(R.string.power_tone_none), style = pwStyle(10f, FontWeight.Bold), color = fg, maxLines = 1)
                    }
                }
            }
            Caption(stringResource(R.string.power_picked_outline, stringResource(style.outline.label())))
            Label(R.string.power_label_text)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PowerText.entries.forEach { t ->
                    val bg = t.argb?.let { Color(it) } ?: deep
                    val fg = if (t == PowerText.BLACK || t == PowerText.DEEP) Color.White else Color(0xFF101116)
                    Swatch(t == style.text, "power.text.${t.key}", stringResource(t.label()), Brush.linearGradient(listOf(bg, bg)), { onChange(style.copy(text = t)) }) {
                        Text(stringResource(R.string.power_text_sample), style = pwStyle(13f, FontWeight.Bold), color = fg, maxLines = 1)
                    }
                }
            }
            Caption(if (isC) stringResource(R.string.power_picked_text, stringResource(style.text.label())) else stringResource(R.string.power_c_only))
        }
        Label(R.string.power_label_color)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PowerColor.entries.forEach { c ->
                Swatch(c == style.color, "power.color.${c.key}", stringResource(c.label()), Brush.linearGradient(listOf(Color(c.c1), Color(c.c2))), { onChange(style.copy(color = c)) })
            }
        }
        Caption(stringResource(R.string.power_picked_color, stringResource(style.color.label())))
        Label(R.string.power_label_icon)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            PowerIcon.entries.forEach { i ->
                SegButton(i == style.icon, "power.icon.pick.${i.key}", Modifier.weight(1f), stringResource(i.label()), onClick = { onChange(style.copy(icon = i)) }) {
                    Icon(PowerIcons.of(i), null, tint = if (i == style.icon) PW_OR else Color(0xFF8E8E8E), modifier = Modifier.size(18.dp))
                }
            }
        }
        Caption(stringResource(R.string.power_picked_icon, stringResource(style.icon.label())))
    }
}

/** 채용 목록 미리보기 — 회색 칸 안 파워 카드 + 옆 일반 카드(예시). */
@Composable
fun PowerListPreview(style: PowerStyle, text: PowerCardText) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFFF4F4F4)).padding(top = 8.dp, bottom = 10.dp).testTag("power.preview")) {
        Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.power_preview_title), style = pwStyle(11.5f, FontWeight.Bold), color = PW_INK, maxLines = 1, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.power_preview_sub), style = pwStyle(9.5f, FontWeight.SemiBold), color = PW_OR_DEEP, maxLines = 1)
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            PowerCard(style, text)
            SampleCard()
        }
    }
}

@Composable
private fun SampleCard() {
    Column(Modifier.width(100.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, Color(0xFFEDEDED), RoundedCornerShape(12.dp)).background(Color.White)) {
        Box(Modifier.fillMaxWidth().height(92.dp).background(Brush.linearGradient(listOf(Color(0xFFFBE3EC), Color(0xFFF7C9DA)))), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.power_preview_sample_head), style = pwStyle(10f, FontWeight.Bold), color = Color(0xFFC2185B), maxLines = 1)
        }
        Column(Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 8.dp)) {
            Text(stringResource(R.string.power_preview_sample_title), style = pwStyle(11f, FontWeight.Bold, 1.35f), color = Color(0xFF101116), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.power_preview_sample_region), style = pwStyle(9f, FontWeight.Medium), color = Color(0xFF8E8E8E), maxLines = 1)
        }
    }
}

@Composable
private fun Label(@StringRes res: Int) = Text(stringResource(res), style = pwStyle(11.5f, FontWeight.Bold), color = PW_INK)

@Composable
private fun Caption(s: String) = Text(s, style = pwStyle(10.5f, FontWeight.SemiBold), color = PW_SUB, maxLines = 1, overflow = TextOverflow.Ellipsis)

/** 같은 줄 버튼 — 너비는 weight 로 같게 · 높이 36 고정. */
@Composable
private fun SegButton(on: Boolean, tag: String, modifier: Modifier, desc: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(9.dp)
    Box(
        modifier.height(36.dp).clip(shape).background(Color.White)
            .border(if (on) 2.5.dp else 1.5.dp, if (on) PW_OR else PW_LINE, shape)
            .semantics { role = Role.Button; selected = on; contentDescription = desc }
            .clickable(onClick = onClick).testTag(tag),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** 동그란 색 32 — 고르면 검은 테두리. */
@Composable
private fun Swatch(on: Boolean, tag: String, desc: String, fill: Brush, onClick: () -> Unit, content: @Composable () -> Unit = {}) {
    Box(
        Modifier.size(32.dp).border(if (on) 2.5.dp else 1.dp, if (on) Color(0xFF101116) else Color(0xFFDDDDDD), CircleShape)
            .padding(2.dp).clip(CircleShape).background(fill)
            .semantics { role = Role.RadioButton; selected = on; contentDescription = desc }
            .clickable(onClick = onClick).testTag(tag),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** 카드 글자 만들기 — 분야(장르) · 급여 요약(없으면 지역) · 제목 · 지역 · 시간. */
object PowerCardTexts {
    fun salaryText(salaryLabel: String?, pay: String?, hourly: (String) -> String): String? =
        salaryLabel?.takeIf { it.isNotBlank() }?.let(hourly) ?: pay?.takeIf { it.isNotBlank() }

    fun meta(region: String?, days: String?, time: String?): String =
        listOfNotNull(region?.takeIf { it.isNotBlank() }, listOfNotNull(days?.takeIf { it.isNotBlank() }, time?.takeIf { it.isNotBlank() }).joinToString(" ").ifBlank { null })
            .joinToString(" · ")
}

/** 분야 → "발레 강사 구해요!"(분야 없음 = "강사 구해요!"). */
@Composable
fun powerHeadline(genre: String?): String =
    genre?.takeIf { it.isNotBlank() }?.let { stringResource(R.string.power_card_headline, it) } ?: stringResource(R.string.power_card_headline_any)

@Composable
fun powerCardText(genre: String?, salaryLabel: String?, pay: String?, title: String, region: String?, days: String?, time: String?): PowerCardText {
    val hourly = stringResource(R.string.power_salary_hourly, "%s")
    val second = PowerCardTexts.salaryText(salaryLabel, pay) { hourly.replace("%s", it) } ?: region.orEmpty()
    return PowerCardText(powerHeadline(genre), second, title, PowerCardTexts.meta(region, days, time))
}

/** ★ 12-18 파워 공고 노출 시간 — GET /points/costs 의 powerHours(없으면 48). 문구에 숫자를 박지 않는다. */
@androidx.compose.runtime.Composable
fun powerHours(): Int = com.muyeon.app.ui.points.PointCosts.state.collectAsState().value.powerHours

/**
 * ★ 12-18 보였다 숨기는 칸 규칙 — 빼지 않고(자리 그대로) 투명도만 0.2초에 바꾼다. 다른 칸이 밀리거나 당겨지지 않는다.
 *   [shown] false 면 [hiddenAlpha](0 = 안 보임, 0.35 = 흐리게)로 바꾸고 누를 수 없게 막는다. 0 이면 읽어 주기에서도 뺀다.
 */
@androidx.compose.runtime.Composable
fun Modifier.keepPlace(shown: Boolean, hiddenAlpha: Float = 0f): Modifier {
    val a by androidx.compose.animation.core.animateFloatAsState(if (shown) 1f else hiddenAlpha, androidx.compose.animation.core.tween(200), label = "keepPlace")
    return this.graphicsLayer { alpha = a }.then(
        if (shown) Modifier else Modifier
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }
            .then(if (hiddenAlpha == 0f) Modifier.clearAndSetSemantics { } else Modifier.semantics { disabled() }),
    )
}
