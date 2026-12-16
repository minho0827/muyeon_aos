package com.muyeon.app.ui.benefits.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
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
 * ★ 2026-12-16 미션 한 줄(시안 혜택 목록) — [그림] 제목 · 'nP 받기'(또는 '최대 200P') · 진행 n/m · 오른쪽 상태 칸.
 *   상태별 오른쪽: 참여 > · [P nP 받기] 알약 · 확인 중(회색) · 완료(회색) · 참여 불가(회색).
 *   확인 중이면 둘째 줄에 'M월 d일 H시까지 확인'.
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
        Box(Modifier.size(ICON_BOX).background(AppColors.SurfaceMuted, RoundedCornerShape(ICON_RADIUS)), contentAlignment = Alignment.Center) {
            Icon(painterResource(MissionLabels.icon(mission)), contentDescription = null, tint = AppColors.TextHead, modifier = Modifier.size(Dimensions.iconL))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS)) {
            Text(mission.title, style = AppTypography.CardTitle16, color = AppColors.TextHead, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
                Text(
                    mission.amountText ?: stringResource(R.string.benefits_mission_amount, PointsFormat.number(mission.amount)),
                    style = AppTypography.Sub13SemiBold, color = AppColors.Primary, maxLines = 1,
                )
                mission.progress?.let { p -> ProgressChip(p.cur, p.max) }
            }
            mission.subtitle?.let { Text(it, style = AppTypography.Sub13, color = AppColors.TextSub, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            if (mission.state == MissionState.WAITING) WaitingUntil(mission.waitingUntilIso)
        }
        Box(Modifier.rewardAnchor(anchors, RewardAnchor.mission(mission.code))) {
            MissionAction(mission, busy, onGo, onClaim)
        }
    }
}

@Composable
private fun MissionAction(mission: BenefitMission, busy: Boolean, onGo: () -> Unit, onClaim: () -> Unit) {
    when (mission.state) {
        MissionState.GO -> BenefitsTextAction(stringResource(R.string.benefits_mission_go), onGo, Modifier.testTag("benefits.go.${mission.code}"), enabled = !busy)
        MissionState.CLAIM -> PointCapsule(
            stringResource(R.string.benefits_mission_claim, PointsFormat.number(mission.claimable.takeIf { it > 0 } ?: mission.amount)), onClaim,
            Modifier.testTag("benefits.claim.${mission.code}"), enabled = !busy,
        )
        MissionState.WAITING -> GreyLabel(stringResource(R.string.benefits_mission_waiting), "benefits.waiting.${mission.code}")
        MissionState.DONE -> GreyLabel(stringResource(R.string.benefits_mission_done), "benefits.done.${mission.code}")
        // note = 참여 못 하는 까닭 코드(identity · age · status …) — 1차 이벤트와 같은 문구.
        MissionState.UNAVAILABLE -> GreyLabel(
            mission.note?.let { stringResource(BenefitsLabels.reason(com.muyeon.domain.model.points.BenefitIneligibleReason.from(it))) }
                ?: stringResource(R.string.benefits_mission_unavailable),
            "benefits.unavailable.${mission.code}",
        )
    }
}

@Composable
private fun ProgressChip(cur: Int, max: Int) {
    Text(
        stringResource(R.string.benefits_mission_progress, cur.coerceAtMost(max), max), style = AppTypography.Caption12, color = AppColors.TextSub,
        modifier = Modifier.background(AppColors.SurfaceMuted, CircleShape).padding(horizontal = Dimensions.spacingS, vertical = Dimensions.spacingXXS),
    )
}

@Composable
private fun WaitingUntil(iso: String?) {
    val t = PointsFormat.kst(iso) ?: return
    Text(stringResource(R.string.benefits_mission_waiting_until, t.month, t.day, t.hour), style = AppTypography.Caption12, color = AppColors.TextHint)
}

@Composable
private fun GreyLabel(text: String, tag: String) {
    Text(text, style = AppTypography.Sub13, color = AppColors.TextHint, maxLines = 1, modifier = Modifier.padding(start = Dimensions.spacingS).testTag(tag))
}

private val ICON_BOX = 44.dp
private val ICON_RADIUS = 14.dp
