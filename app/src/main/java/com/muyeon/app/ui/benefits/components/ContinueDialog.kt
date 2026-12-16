package com.muyeon.app.ui.benefits.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.BenefitsRules
import com.muyeon.app.ui.benefits.CollectGoal
import com.muyeon.app.ui.common.MuyeonDialog
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind
import com.muyeon.app.ui.points.PointsFormat

/** ★ 2026-12-16 모으기 목표를 채움 — "진행 중이던 ○○로 이동할까요?" [이동] [나중에]. */
@Composable
fun ContinueDialog(goal: CollectGoal, balance: Long, onGo: () -> Unit, onLater: () -> Unit) {
    val label = goal.label.ifBlank { stringResource(R.string.points_feature_default) }
    MuyeonDialog(
        title = stringResource(R.string.benefits_continue_title, BenefitsRules.withRo(label)),
        message = stringResource(R.string.benefits_continue_body, PointsFormat.number(balance), PointsFormat.number(goal.required)),
        actions = listOf(
            MuyeonDialogAction(stringResource(R.string.benefits_continue_go), MuyeonDialogKind.PRIMARY, onGo),
            MuyeonDialogAction(stringResource(R.string.benefits_continue_later), MuyeonDialogKind.CANCEL),
        ),
        onDismiss = onLater,
    )
}
