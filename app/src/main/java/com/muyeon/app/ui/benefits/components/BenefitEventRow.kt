package com.muyeon.app.ui.benefits.components

import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.BenefitsRules
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.BenefitEvent
import com.muyeon.domain.model.points.BenefitState

/**
 * ★ 2026-12-08 이벤트 한 줄 — [그림 상자] 제목 · 한 줄 설명(1회 nP · 오늘 n / nP) · (받기면 'M월 d일까지 받기') · 오른쪽 상태 칸.
 *   그림: 스타일 글 보기 = 스타일 탭 그림(ic_tab_style), 그 밖 = 이벤트 선물 그림(ic_menu_event, MY 이벤트 메뉴와 같은 그림).
 *   스타일 줄 아래에는 오늘 진행 막대.
 *   오른쪽: 참여하기 > · [P nP] 알약 · 보러가기 > · 완료(회색) · 참여 못 하는 까닭(회색).
 */
@Composable
fun BenefitEventRow(
    event: BenefitEvent,
    claiming: Boolean,
    onConsent: () -> Unit,
    onClaim: () -> Unit,
    onGo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = event.code == BenefitEvent.CODE_STYLE_VIEW
    Column(modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingL).testTag("benefits.event.${event.code}")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingM)) {
            Box(Modifier.size(ICON_BOX).background(AppColors.SurfaceMuted, RoundedCornerShape(ICON_RADIUS)), contentAlignment = Alignment.Center) {
                Icon(
                    painterResource(if (style) R.drawable.ic_tab_style else R.drawable.ic_menu_event),
                    contentDescription = null, tint = AppColors.TextHead, modifier = Modifier.size(Dimensions.iconL),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS)) {
                Text(event.title, style = AppTypography.CardTitle16, color = AppColors.TextHead)
                Text(
                    stringResource(
                        R.string.benefits_event_sub,
                        PointsFormat.number(event.amount), PointsFormat.number(event.todayTotal), PointsFormat.number(event.dailyCap),
                    ),
                    style = AppTypography.Sub13, color = AppColors.TextSub,
                )
                if (event.state == BenefitState.CLAIM) {
                    PointsFormat.kst(event.claimByIso)?.let { t ->
                        Text(stringResource(R.string.benefits_claim_by, t.month, t.day), style = AppTypography.Caption12, color = AppColors.Primary)
                    }
                }
            }
            EventAction(event, claiming, onConsent, onClaim, onGo)
        }
        if (style) {
            BenefitProgressBar(BenefitsRules.todayRatio(event), Modifier.padding(top = Dimensions.spacingM, start = ICON_BOX + Dimensions.spacingM))
        }
    }
}

@Composable
private fun EventAction(event: BenefitEvent, claiming: Boolean, onConsent: () -> Unit, onClaim: () -> Unit, onGo: () -> Unit) {
    when (event.state) {
        BenefitState.CONSENT -> BenefitsTextAction(stringResource(R.string.benefits_join), onConsent, Modifier.testTag("benefits.consent"))
        BenefitState.CLAIM -> PointCapsule(
            stringResource(R.string.points_amount, PointsFormat.number(event.claimable)), onClaim,
            Modifier.testTag("benefits.claim"), enabled = !claiming,
        )
        BenefitState.PROGRESS -> BenefitsTextAction(stringResource(R.string.benefits_go), onGo, Modifier.testTag("benefits.go"))
        BenefitState.DONE -> GreyText(stringResource(R.string.benefits_done))
        BenefitState.UNAVAILABLE -> GreyText(stringResource(BenefitsLabels.reason(event.ineligibleReason)))
    }
}

@Composable
private fun GreyText(text: String) {
    Text(text, style = AppTypography.Sub13, color = AppColors.TextHint, modifier = Modifier.padding(start = Dimensions.spacingS))
}

private val ICON_BOX = 44.dp
private val ICON_RADIUS = 14.dp
