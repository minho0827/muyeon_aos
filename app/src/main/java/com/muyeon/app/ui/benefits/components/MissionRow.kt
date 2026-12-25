package com.muyeon.app.ui.benefits.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
    /** ★ 12-25 [참여] 대신 쓸 버튼 글. */
    goText: String? = null,
) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingM).testTag("benefits.mission.${mission.code}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS)) {
            val amount = mission.amountText ?: stringResource(R.string.benefits_mission_amount_plain, PointsFormat.number(mission.amount))
            // ★ 2026-12-19 진행 숫자(cur/max)는 웹과 같게 제목 줄 바로 옆. 칩은 제목 글자 높이 안에 들어가 줄 높이가 바뀌지 않는다.
            //  (보조 글에서 "하루 1번" 같은 횟수 말은 서버가 뺐다 — 횟수는 이 숫자로만.)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = MuyeonTone.OR700)) { append(amount) }
                        append(" ")
                        append(mission.title)
                    },
                    style = AppTypography.CardTitle16, color = AppColors.TextHead, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                mission.progress?.let { ProgressChip(it.cur, it.max) }
            }
            val sub = MissionRowRules.subtitle(mission, stringResource(R.string.benefits_sns_rejected))
            sub?.let { Text(it, style = AppTypography.Caption12, color = if (mission.isRejected) MuyeonTone.OR800 else AppColors.TextHint, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
        Box(Modifier.rewardAnchor(anchors, RewardAnchor.mission(mission.code))) {
            MissionAction(mission, busy, goText, onGo, onClaim)
        }
    }
}

@Composable
private fun MissionAction(mission: BenefitMission, busy: Boolean, goText: String?, onGo: () -> Unit, onClaim: () -> Unit) {
    val t = PointsFormat.kst(mission.waitingUntilIso)
    when (MissionRowRules.action(mission, t != null)) {
        MissionRowRules.Action.GO -> GoButton(goText ?: stringResource(R.string.benefits_mission_go), !busy, "benefits.go.${mission.code}", onGo)
        // ★ 12-18 SNS 반려 — 주황 테두리 [다시 올리기] · 같은 인증 시트를 연다.
        MissionRowRules.Action.RETRY -> RetryButton(stringResource(R.string.benefits_sns_retry), !busy, "benefits.retry.${mission.code}", onGo)
        MissionRowRules.Action.CLAIM -> PointCapsule(
            stringResource(R.string.benefits_mission_claim, PointsFormat.number(mission.claimable.takeIf { it > 0 } ?: mission.amount)), onClaim,
            Modifier.testTag("benefits.claim.${mission.code}"), enabled = !busy,
        )
        MissionRowRules.Action.WAITING_DATE -> Pill(stringResource(R.string.benefits_mission_waiting_date, t?.month ?: 0, t?.day ?: 0), MuyeonTone.OR100, MuyeonTone.OR800, "benefits.waiting.${mission.code}")
        MissionRowRules.Action.WAITING -> Pill(stringResource(R.string.benefits_mission_waiting), MuyeonTone.OR100, MuyeonTone.OR800, "benefits.waiting.${mission.code}")
        // ★ 12-18 SNS 인증 확인 중 — 연한 주황 칩(버튼과 같은 크기 고정 · 누를 수 없음).
        MissionRowRules.Action.REVIEWING -> FixedChip(stringResource(R.string.benefits_sns_reviewing), "benefits.waiting.${mission.code}")
        MissionRowRules.Action.DONE -> Pill(stringResource(R.string.benefits_mission_done), MuyeonTone.WARM100, MuyeonTone.WARM700, "benefits.done.${mission.code}")
        // note = 참여 못 하는 까닭 코드(identity · age · status …) — 1차 이벤트와 같은 문구.
        MissionRowRules.Action.UNAVAILABLE -> GreyLabel(
            mission.note?.let { stringResource(BenefitsLabels.reason(com.muyeon.domain.model.points.BenefitIneligibleReason.from(it))) }
                ?: stringResource(R.string.benefits_mission_unavailable),
            "benefits.unavailable.${mission.code}",
        )
    }
}

/** [다시 올리기] — 높이 30 · 너비 [WIDE_W] 고정 · 흰 바탕 OR500 테두리 OR700 글자(막힘 = 회색). */
@Composable
private fun RetryButton(text: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Text(
        text, style = AppTypography.Caption12.copy(fontWeight = FontWeight.Bold), maxLines = 1, textAlign = TextAlign.Center,
        color = if (enabled) MuyeonTone.OR700 else AppColors.TextDisabled,
        modifier = Modifier.testTag(tag).width(WIDE_W).height(GO_H).clip(shape)
            .background(AppColors.Surface)
            .border(1.dp, if (enabled) MuyeonTone.OR500 else AppColors.Divider, shape)
            .semantics { role = Role.Button }
            .clickable(enabled = enabled, onClick = onClick).wrapContentHeight(),
    )
}

/** "관리자 확인 중" — 높이 30 · 너비 [WIDE_W] 고정 · OR100 바탕 OR800 글자 · 누를 수 없음. */
@Composable
private fun FixedChip(text: String, tag: String) {
    Text(
        text, style = AppTypography.Caption12.copy(fontWeight = FontWeight.SemiBold), color = MuyeonTone.OR800, maxLines = 1, textAlign = TextAlign.Center,
        modifier = Modifier.testTag(tag).width(WIDE_W).height(GO_H).background(MuyeonTone.OR100, RoundedCornerShape(8.dp)).wrapContentHeight(),
    )
}

/** [참여] — 높이 30 · 너비 56(글이 길면 늘어남) · OR500 바탕 흰 글자(막힘 = 회색). */
@Composable
private fun GoButton(text: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Text(
        text, style = AppTypography.Caption12.copy(fontWeight = FontWeight.Bold), maxLines = 1, textAlign = TextAlign.Center,
        color = if (enabled) AppColors.TextOnPrimary else AppColors.TextDisabled,
        modifier = Modifier.testTag(tag).widthIn(min = GO_W).height(GO_H).clip(shape)
            .background(if (enabled) MuyeonTone.OR500 else AppColors.SurfaceMuted)
            .semantics { role = Role.Button }
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = Dimensions.spacingS).wrapContentHeight(),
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
        stringResource(R.string.benefits_mission_progress, cur.coerceAtMost(max), max), style = AppTypography.Caption12, color = MuyeonTone.OR800, maxLines = 1,
        modifier = Modifier.testTag("benefits.progress").background(MuyeonTone.OR100, RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = Dimensions.spacingXXS),
    )
}

@Composable
private fun GreyLabel(text: String, tag: String) {
    Text(text, style = AppTypography.Sub13, color = AppColors.TextHint, maxLines = 1, modifier = Modifier.padding(start = Dimensions.spacingS).testTag(tag))
}

private val GO_W = 56.dp
private val GO_H = 30.dp
/** ★ 12-18 [다시 올리기] · "관리자 확인 중" — 글자 7자가 줄지 않게 넓게 고정. */
private val WIDE_W = 92.dp
