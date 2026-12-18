package com.muyeon.app.ui.jobposting.power

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.points.PointsFormat

/**
 * ★ 2026-12-18 공고 쓰기 마지막 칸 — [파워 공고로 올리기 +300P] 체크(기본 꺼짐) · 안내 다시 보기 링크 ·
 *   켜면 채용 목록 미리보기 + 고르기. 스위치 꺼짐(404) · 확인 실패면 칸 자체가 없다(부르는 쪽이 [PowerWriteUi.available] 로 거른다).
 */
@Composable
fun PowerWriteSection(ui: PowerWriteUi, powerCost: Long, cardText: PowerCardText, onToggle: () -> Unit, onHelp: () -> Unit, onStyle: (com.muyeon.domain.model.recruit.PowerStyle) -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (ui.on) PW_OR_BG else Color(0xFFFFFCFA))
            .border(1.5.dp, if (ui.on) PW_OR else Color(0xFFF3D9C4), shape)
            .padding(12.dp).testTag("power.section"),
    ) {
        Row(
            Modifier.fillMaxWidth()
                .semantics(mergeDescendants = true) {
                    role = Role.Checkbox
                    toggleableState = ToggleableState(ui.on)
                    stateDescription = if (ui.on) "켜짐" else "꺼짐"
                }
                .clickable(onClick = onToggle).testTag("power.toggle"),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val box = RoundedCornerShape(7.dp)
            Box(
                Modifier.size(24.dp).clip(box).background(if (ui.on) PW_OR else Color.White).border(2.dp, if (ui.on) PW_OR else Color(0xFFD9CFC7), box),
                contentAlignment = Alignment.Center,
            ) { if (ui.on) Icon(PowerIcons.Check, null, tint = Color.White, modifier = Modifier.size(14.dp)) }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.power_check_title), style = pwStyle(14f, FontWeight.Bold), color = Color(0xFF101116), maxLines = 1)
                Text(stringResource(R.string.power_check_sub, powerHours()), style = pwStyle(11f, FontWeight.Medium), color = PW_SUB, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(stringResource(R.string.power_check_cost, PointsFormat.number(powerCost)), style = pwStyle(13f, FontWeight.Bold), color = PW_OR_TEXT, maxLines = 1)
        }
        Text(
            stringResource(R.string.power_help),
            style = pwStyle(11f, FontWeight.SemiBold).copy(textDecoration = TextDecoration.Underline), color = PW_OR_DEEP,
            modifier = Modifier.padding(top = 6.dp).semantics { role = Role.Button }.clickable(onClick = onHelp).padding(vertical = 4.dp).testTag("power.help"),
        )
        // 켜기 전에도 자리는 그대로 흐리게(0.35 · 누를 수 없음) — 빈 구멍 없이, 켜면 0.2초에 또렷하게.
        PowerStylePicker(ui.style, cardText, onStyle, Modifier.padding(top = 8.dp).keepPlace(ui.on, hiddenAlpha = 0.35f).testTag("power.picker"))
    }
}

/**
 * 아래 고정 합계 줄 — "공고 200P + 파워 공고 300P · 등록 뒤 1,124P 남음 / 150P 부족". 보유를 모르면 오른쪽은 비운다.
 */
@Composable
fun PowerSumLine(bill: PowerBill, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().testTag("power.sum"), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (bill.on) stringResource(R.string.power_sum_both, PointsFormat.number(bill.post), PointsFormat.number(bill.power))
            else stringResource(R.string.power_sum_post, PointsFormat.number(bill.post)),
            style = pwStyle(11f, FontWeight.SemiBold), color = PW_SUB, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        val after = bill.after
        if (after != null) {
            val tail = if (after >= 0) stringResource(R.string.power_sum_after, PointsFormat.number(after)) else stringResource(R.string.power_sum_short, PointsFormat.number(-after))
            // "등록 뒤 1,124P 남음" 은 숫자 부분만 진하게, 부족이면 줄 전체 진하게.
            val text = buildAnnotatedString {
                if (after >= 0) {
                    val num = PointsFormat.number(after) + "P 남음"
                    val i = tail.indexOf(num)
                    if (i >= 0) { append(tail.substring(0, i)); withStyle(SpanStyle(color = PW_OR_TEXT, fontWeight = FontWeight.Bold)) { append(num) } } else append(tail)
                } else withStyle(SpanStyle(color = PW_OR_TEXT, fontWeight = FontWeight.Bold)) { append(tail) }
            }
            Text(text, style = pwStyle(11f, FontWeight.SemiBold), color = PW_SUB, maxLines = 1, modifier = Modifier.testTag("power.sum.after"))
        }
    }
}
