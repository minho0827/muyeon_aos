package com.muyeon.app.ui.benefits.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.BenefitsRules
import com.muyeon.app.ui.benefits.CollectGoal
import com.muyeon.app.ui.common.MuyeonDialog
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/**
 * ★ 2026-12-16 모으기 목표를 채움 — 이동 팝업.
 *   ★ 12-17 A안(S2 · C10~C12): 제목 "작성 중인 견적서" · 본문 "진행 중이던 견적서로 이동할까요?" ·
 *   회색 칸 "견적 보내기 200P · 보유 210P" · [이동] [나중에](공통 팝업 — 주 버튼 위, 취소 아래).
 */
@Composable
fun ContinueDialog(goal: CollectGoal, balance: Long, onGo: () -> Unit, onLater: () -> Unit) {
    val label = goal.label.ifBlank { stringResource(R.string.points_feature_default) }
    val noun = BenefitsRules.docNoun(label)
    MuyeonDialog(
        title = stringResource(R.string.benefits_continue_title, noun),
        message = stringResource(R.string.benefits_continue_body, BenefitsRules.withRo(noun)),
        actions = listOf(
            MuyeonDialogAction(stringResource(R.string.benefits_continue_go), MuyeonDialogKind.PRIMARY, onGo),
            MuyeonDialogAction(stringResource(R.string.benefits_continue_later), MuyeonDialogKind.CANCEL),
        ),
        content = {
            Column(
                Modifier.fillMaxWidth().background(AppColors.SurfaceMuted, RoundedCornerShape(Dimensions.cardRadius))
                    .padding(Dimensions.spacingM).testTag("benefits.continueCard"),
            ) {
                Text(
                    stringResource(R.string.benefits_continue_card, label, PointsFormat.number(goal.required), PointsFormat.number(balance)),
                    style = AppTypography.Caption12, color = AppColors.TextSub,
                )
            }
        },
        onDismiss = onLater,
    )
}
