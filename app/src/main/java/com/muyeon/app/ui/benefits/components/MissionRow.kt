package com.muyeon.app.ui.benefits.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import com.muyeon.app.ui.common.MuyeonTone
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.RewardAnchor
import com.muyeon.app.ui.benefits.motion.RewardAnchors
import com.muyeon.app.ui.benefits.motion.rewardAnchor
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.BenefitMission
import com.muyeon.domain.model.points.MissionState

/** 미션 묶음 머리 — '매일 미션' 같은 이름. */
@Composable
fun MissionGroupHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        title, style = AppTypography.Section16, color = AppColors.TextHead,
        modifier = modifier.fillMaxWidth().padding(start = Dimensions.gutter, end = Dimensions.gutter, top = Dimensions.spacingXL, bottom = Dimensions.spacingXS),
    )
}

/**
 * ★ 2026-12-16 미션 한 줄.
 *   ★ 12-17 A안(S7 · C18 · C19): 그림 뺌 · 첫 줄 "<주황 금액> 제목" · 둘째 줄 보조 글(+ 진행 n/m) ·
 *   오른쪽 [참여](작은 주황 버튼, 너비 고정) · [nP 받기] 알약 · "12.23 적립 예정"(주황 알약) · 완료(따뜻한 회색 알약) · 참여 불가(회색 글).
 */
@Composable
fun MissionRow(
    mission: BenefitMission,
    busy: Boolean,
    anchors: RewardAnchors,
    onGo: () -> Unit,
    onClaim: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingM).testTag("benefits.mission.${mission.code}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS)) {
            val amount = mission.amountText ?: stringResource(R.string.benefits_mission_amount_plain, PointsFormat.number(mission.amount))
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = MuyeonTone.OR700)) { append(amount) }
                    append(" ")
                    append(mission.title)
                },
                style = AppTypography.CardTitle16, color = AppColors.TextHead, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            val sub = mission.subtitle
            val p = mission.progress
            if (sub != null || p != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
                sub?.let { Text(it, style = AppTypography.Caption12, color = AppColors.TextHint, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)) }
                p?.let { ProgressChip(it.cur, it.max) }
            }
        }
        Box(Modifier.rewardAnchor(anchors, RewardAnchor.mission(mission.code))) {
            MissionAction(mission, busy, onGo, onClaim)
        }
    }
}

@Composable
private fun MissionAction(mission: BenefitMission, busy: Boolean, onGo: () -> Unit, onClaim: () -> Unit) {
    when (mission.state) {
        MissionState.GO -> GoButton(stringResource(R.string.benefits_mission_go), !busy, "benefits.go.${mission.code}", onGo)
        MissionState.CLAIM -> PointCapsule(
            stringResource(R.string.benefits_mission_claim, PointsFormat.number(mission.claimable.takeIf { it > 0 } ?: mission.amount)), onClaim,
            Modifier.testTag("benefits.claim.${mission.code}"), enabled = !busy,
        )
        // 레슨 미션은 등록 즉시 적립(12-16 결정)이라 날짜 대신 "확인 중".
        MissionState.WAITING -> {
            val t = PointsFormat.kst(mission.waitingUntilIso)
            val text = if (t != null && mission.group != com.muyeon.domain.model.points.MissionGroup.LESSON)
                stringResource(R.string.benefits_mission_waiting_date, t.month, t.day) else stringResource(R.string.benefits_mission_waiting)
            Pill(text, MuyeonTone.OR100, MuyeonTone.OR800, "benefits.waiting.${mission.code}")
        }
        MissionState.DONE -> Pill(stringResource(R.string.benefits_mission_done), MuyeonTone.WARM100, MuyeonTone.WARM700, "benefits.done.${mission.code}")
        // note = 참여 못 하는 까닭 코드(identity · age · status …) — 1차 이벤트와 같은 문구.
        MissionState.UNAVAILABLE -> GreyLabel(
            mission.note?.let { stringResource(BenefitsLabels.reason(com.muyeon.domain.model.points.BenefitIneligibleReason.from(it))) }
                ?: stringResource(R.string.benefits_mission_unavailable),
            "benefits.unavailable.${mission.code}",
        )
    }
}

/** [참여] — 높이 30 · 너비 56 고정 · OR500 바탕 흰 글자(막힘 = 회색). */
@Composable
private fun GoButton(text: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Text(
        text, style = AppTypography.Caption12.copy(fontWeight = FontWeight.Bold), maxLines = 1, textAlign = TextAlign.Center,
        color = if (enabled) AppColors.TextOnPrimary else AppColors.TextDisabled,
        modifier = Modifier.testTag(tag).width(GO_W).height(GO_H).clip(shape)
            .background(if (enabled) MuyeonTone.OR500 else AppColors.SurfaceMuted)
            .semantics { role = Role.Button }
            .clickable(enabled = enabled, onClick = onClick).wrapContentHeight(),
    )
}

/** 상태 알약 — 높이 20 · 모서리 6. */
@Composable
private fun Pill(text: String, bg: Color, fg: Color, tag: String) {
    Text(
        text, style = AppTypography.Caption12.copy(fontWeight = FontWeight.SemiBold), color = fg, maxLines = 1,
        modifier = Modifier.testTag(tag).background(bg, RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

@Composable
private fun ProgressChip(cur: Int, max: Int) {
    Text(
        stringResource(R.string.benefits_mission_progress, cur.coerceAtMost(max), max), style = AppTypography.Caption12, color = MuyeonTone.OR800,
        modifier = Modifier.background(MuyeonTone.OR100, RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = Dimensions.spacingXXS),
    )
}

@Composable
private fun GreyLabel(text: String, tag: String) {
    Text(text, style = AppTypography.Sub13, color = AppColors.TextHint, maxLines = 1, modifier = Modifier.padding(start = Dimensions.spacingS).testTag(tag))
}

private val GO_W = 56.dp
private val GO_H = 30.dp
