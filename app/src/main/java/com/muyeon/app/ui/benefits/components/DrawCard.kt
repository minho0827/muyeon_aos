package com.muyeon.app.ui.benefits.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.RewardAnchor
import com.muyeon.app.ui.benefits.motion.RewardAnchors
import com.muyeon.app.ui.benefits.motion.rewardAnchor
import com.muyeon.app.ui.components.MdButton
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.BenefitDraw

/**
 * ★ 2026-12-16 오늘의 포인트 뽑기 카드(시안 draw) — 제목 · 50P부터 200P까지 · [포인트 뽑기].
 *   뽑은 날은 버튼 대신 '오늘 nP 당첨'(회색 칸).
 */
@Composable
fun DrawCard(draw: BenefitDraw, busy: Boolean, anchors: RewardAnchors, onDraw: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter)
            .background(AppColors.Surface, RoundedCornerShape(Dimensions.cardRadius))
            .border(1.dp, AppColors.Divider, RoundedCornerShape(Dimensions.cardRadius))
            .padding(Dimensions.spacingL).testTag("benefits.draw"),
        verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingM)) {
            PointCoin(size = 40.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS)) {
                Text(stringResource(R.string.benefits_draw_title), style = AppTypography.Section16, color = AppColors.TextHead)
                val costs = com.muyeon.app.ui.points.rememberPointCosts()
                Text(stringResource(R.string.benefits_draw_sub, PointsFormat.number(costs.drawMin), PointsFormat.number(costs.drawMax)), style = AppTypography.Sub13, color = AppColors.TextSub)
            }
        }
        Box(Modifier.fillMaxWidth().rewardAnchor(anchors, RewardAnchor.DRAW)) {
            if (draw.drawnToday) DrawDone(draw.amount) else DrawButton(busy, onDraw)
        }
    }
}

@Composable
private fun DrawButton(busy: Boolean, onDraw: () -> Unit) {
    MdButton(stringResource(R.string.benefits_draw_button), onDraw, enabled = !busy, loading = busy, tag = "benefits.drawGo")
}

@Composable
private fun DrawDone(amount: Long?) {
    val text = amount?.let { stringResource(R.string.benefits_draw_done, PointsFormat.number(it)) } ?: stringResource(R.string.benefits_draw_done_plain)
    MdButton(text, {}, enabled = false, tag = "benefits.drawDone")
}
