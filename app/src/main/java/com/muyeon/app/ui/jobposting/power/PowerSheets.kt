package com.muyeon.app.ui.jobposting.power

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.domain.model.recruit.PowerColor
import com.muyeon.domain.model.recruit.PowerStyle

/**
 * ★ 2026-12-18 파워 공고 안내 3장 — ① 파워 공고란? ② 포인트 차감 ③ 움직임 · 색 · 아이콘 고르기.
 *   버튼: 첫 장 [다시 보지 않기][다음] · 가운데 [이전][다음] · 끝 [이전][확인](같은 줄 같은 크기).
 *   바깥 누름 · 시스템 뒤로 = 끝까지 안 보고 닫기(본 적 저장 안 함).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun PowerGuideSheet(
    page: Int, style: PowerStyle, cardText: PowerCardText, bill: PowerBill,
    onSkip: () -> Unit, onPrev: () -> Unit, onNext: () -> Unit, onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true), containerColor = Color.White, dragHandle = null) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).semantics { testTagsAsResourceId = true }.testTag("power.guide"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)) {
                repeat(PowerWriteUi.PAGES) { i ->
                    Box(Modifier.height(6.dp).width(if (i == page) 16.dp else 6.dp).clip(RoundedCornerShape(3.dp)).background(if (i == page) PW_OR else PW_LINE))
                }
            }
            Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(12.dp)).background(PW_OR_BG).testTag("power.guide.art.$page"), contentAlignment = Alignment.Center) {
                when (page) {
                    0 -> PowerCard(style, cardText, Modifier.scale(.82f))
                    1 -> PowerBillBox(bill, guide = true, modifier = Modifier.padding(horizontal = 14.dp))
                    else -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PowerColor.entries.take(4).forEach { c -> Box(Modifier.size(26.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(c.c1), Color(c.c2))))) }
                    }
                }
            }
            val (title, body) = when (page) {
                0 -> R.string.power_guide_1_title to R.string.power_guide_1_body
                1 -> R.string.power_guide_2_title to R.string.power_guide_2_body
                else -> R.string.power_guide_3_title to R.string.power_guide_3_body
            }
            Text(stringResource(title), style = pwStyle(16f, FontWeight.Bold, 1.35f), color = Color(0xFF101116), modifier = Modifier.testTag("power.guide.title"))
            Text(if (page == 0) stringResource(body, powerHours()) else stringResource(body), style = pwStyle(12f, FontWeight.Medium, 1.55f), color = Color(0xFF4A4A4A))
            PowerButtonRow(
                left = stringResource(if (page == 0) R.string.power_guide_skip else R.string.power_guide_prev),
                right = stringResource(if (page < PowerWriteUi.PAGES - 1) R.string.power_guide_next else R.string.power_guide_ok),
                onLeft = if (page == 0) onSkip else onPrev, onRight = onNext,
                leftTag = if (page == 0) "power.guide.skip" else "power.guide.prev", rightTag = if (page < PowerWriteUi.PAGES - 1) "power.guide.next" else "power.guide.ok",
            )
        }
    }
}

/** ★ 등록 확인 시트 — 받는 곳 · 쓰는 포인트 합계 · 등록 뒤 내 포인트 · [취소][500P 쓰고 등록]. 보내는 중에는 닫히지 않는다. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun PowerConfirmSheet(bill: PowerBill, style: PowerStyle, sending: Boolean, onPay: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = { if (!sending) onDismiss() },
        sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true, confirmValueChange = { !sending }),
        containerColor = Color.White, dragHandle = null,
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).semantics { testTagsAsResourceId = true }.testTag("power.confirm"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.power_confirm_title), style = pwStyle(16f, FontWeight.Bold, 1.35f), color = Color(0xFF101116))
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(PW_OR_BG).padding(horizontal = 14.dp, vertical = 4.dp)) {
                PowerBillBox(bill, guide = false, styleLine = if (bill.on) powerStyleSummary(style) else null)
            }
            PowerButtonRow(
                left = stringResource(R.string.power_cancel), right = stringResource(R.string.power_pay, PointsFormat.number(bill.total)),
                onLeft = onDismiss, onRight = onPay, leftTag = "power.confirm.cancel", rightTag = "power.confirm.pay", enabled = !sending,
            )
        }
    }
}

/**
 * 포인트 표 — 공고 등록 200P · 파워 공고 300P · 합계 · (안내) 내 포인트 a → b · (확인) 등록 뒤 내 포인트.
 *   [guide] 안내 2장은 파워를 켠 것으로 늘 보인다.
 */
@Composable
fun PowerBillBox(bill: PowerBill, guide: Boolean, modifier: Modifier = Modifier, styleLine: String? = null) {
    val b = if (guide) bill.copy(on = true) else bill
    Column(modifier.fillMaxWidth().padding(vertical = 6.dp).testTag("power.bill")) {
        BillRow(stringResource(R.string.power_bill_post), stringResource(R.string.power_points, PointsFormat.number(b.post)))
        if (b.on) BillRow(
            styleLine?.let { stringResource(R.string.power_bill_power_style, it) } ?: stringResource(R.string.power_bill_power, powerHours()),
            stringResource(R.string.power_points, PointsFormat.number(b.power)),
        )
        Box(Modifier.fillMaxWidth().padding(top = 4.dp).height(1.dp).drawBehind {
            drawLine(Color(0xFFE5C9B2), Offset.Zero, Offset(size.width, 0f), strokeWidth = size.height, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))
        })
        BillRow(stringResource(R.string.power_bill_total), stringResource(R.string.power_points, PointsFormat.number(b.total)), total = true, tag = "power.bill.total")
        val bal = b.balance
        if (bal != null) {
            val after = b.after ?: 0
            if (guide) BillRow(
                stringResource(R.string.power_bill_mine),
                if (after >= 0) stringResource(R.string.power_points_change, PointsFormat.number(bal), PointsFormat.number(after))
                else stringResource(R.string.power_points_change_short, PointsFormat.number(bal), PointsFormat.number(-after)),
            ) else BillRow(stringResource(R.string.power_bill_after), stringResource(R.string.power_points, PointsFormat.number(after.coerceAtLeast(0))), tag = "power.bill.after")
        }
    }
}

@Composable
private fun BillRow(label: String, value: String, total: Boolean = false, tag: String? = null) {
    val style = pwStyle(12f, if (total) FontWeight.Bold else FontWeight.SemiBold, 1.9f)
    val color = if (total) PW_OR_TEXT else Color(0xFF101116)
    Row(Modifier.fillMaxWidth().then(if (tag != null) Modifier.testTag(tag) else Modifier), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(value, style = style, color = color, maxLines = 1)
    }
}

/** 같은 줄 두 버튼 — 같은 너비(반씩) · 높이 44 고정 · 글자 크기 그대로(넘치면 말줄임). */
@Composable
fun PowerButtonRow(left: String, right: String, onLeft: () -> Unit, onRight: () -> Unit, leftTag: String, rightTag: String, enabled: Boolean = true) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PowerButton(left, primary = false, enabled = enabled, tag = leftTag, onClick = onLeft, modifier = Modifier.weight(1f))
        PowerButton(right, primary = true, enabled = enabled, tag = rightTag, onClick = onRight, modifier = Modifier.weight(1f))
    }
}

@Composable
fun PowerButton(text: String, primary: Boolean, enabled: Boolean, tag: String, onClick: () -> Unit, modifier: Modifier = Modifier, height: androidx.compose.ui.unit.Dp = 44.dp) {
    val shape = RoundedCornerShape(11.dp)
    val alpha = if (enabled) 1f else .5f
    Box(
        modifier.height(height).clip(shape)
            .background(if (primary) PW_OR.copy(alpha = alpha) else Color.White)
            .then(if (primary) Modifier else Modifier.border(1.5.dp, PW_OR.copy(alpha = alpha), shape))
            .semantics { role = Role.Button }
            .clickable(enabled = enabled, onClick = onClick).testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, style = pwStyle(14f, FontWeight.Bold), color = if (primary) Color.White else PW_OR_TEXT.copy(alpha = alpha),
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}
