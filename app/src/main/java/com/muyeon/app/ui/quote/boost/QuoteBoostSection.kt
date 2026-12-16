package com.muyeon.app.ui.quote.boost

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography

/**
 * ★ 2026-12-17 내 레슨 요청 상세 위 칸 — "알림 받은 강사님 n명 · 본 강사님 m명 · 견적 k개" + [재알림 100P] [조건 넓혀 다시 보내기](같은 크기).
 *   상태마다 다른 컴포넌트: 불러오는 중(자리만) · 내용 · 빈 화면(꺼짐 = 버튼 없음) · 오류(다시 시도).
 */
@Composable
fun QuoteBoostSection(stats: QuoteStats?, responseCount: Int, ui: QuoteBoostUi, onRemind: () -> Unit, onResend: () -> Unit, onRetry: () -> Unit) {
    if (stats == null && ui.section !is PointsUiState.Content && ui.section !is PointsUiState.Error) return
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().background(AppColors.Surface, RoundedCornerShape(14.dp)).padding(16.dp).testTag("boost.section"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 요청 상세(quote.stats)가 먼저, 없으면 다시 보내기 정보(stats)의 숫자.
        (stats ?: (ui.section as? PointsUiState.Content)?.data?.stats)?.let { StatsLine(it, responseCount) }
        when (val s = ui.section) {
            PointsUiState.Loading -> Box(Modifier.fillMaxWidth().height(44.dp))
            is PointsUiState.Content -> BoostButtons(s.data, ui.remind, onRemind, onResend)
            PointsUiState.Empty -> Unit
            is PointsUiState.Error -> BoostError(onRetry)
        }
    }
}

@Composable
private fun StatsLine(stats: QuoteStats, responses: Int) {
    val text = if (stats.seen != null) stringResource(R.string.boost_stats, PointsFormat.number(stats.notified.toLong()), PointsFormat.number(stats.seen.toLong()), responses.toString())
    else stringResource(R.string.boost_stats_no_seen, PointsFormat.number(stats.notified.toLong()), responses.toString())
    Text(text, style = AppTypography.Body14SemiBold, color = MuyeonTone.OR900, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("boost.stats"))
}

@Composable
private fun BoostButtons(info: QuoteBoostInfo, remind: RemindState, onRemind: () -> Unit, onResend: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (remind != RemindState.HIDDEN) {
                val label = if (remind == RemindState.DONE_TODAY) stringResource(R.string.boost_remind_done)
                else stringResource(R.string.boost_remind, PointsFormat.number(com.muyeon.app.ui.points.rememberPointCosts().cost(com.muyeon.app.ui.points.PointCostTable.REMIND)))
                BoostButton(label, primary = false, enabled = remind == RemindState.READY, tag = "boost.remind", modifier = Modifier.weight(1f), onClick = onRemind)
            }
            val resendLabel = when {
                info.usedUp -> stringResource(R.string.boost_resend_used)
                info.waiting() -> stringResource(R.string.boost_resend_tomorrow)
                else -> stringResource(R.string.boost_resend)
            }
            BoostButton(resendLabel, primary = true, enabled = !info.usedUp && !info.waiting(), tag = "boost.resend", modifier = Modifier.weight(1f), onClick = onResend)
        }
        if (!info.usedUp) Text(stringResource(R.string.boost_resend_left, info.left), style = AppTypography.Caption12, color = AppColors.TextSub, modifier = Modifier.testTag("boost.left"))
    }
}

@Composable
private fun BoostError(onRetry: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.boost_load_error), style = AppTypography.Sub13, color = AppColors.TextSub, modifier = Modifier.weight(1f))
        Text(
            stringResource(R.string.boost_retry), style = AppTypography.Sub13SemiBold, color = MuyeonTone.OR700,
            modifier = Modifier.testTag("boost.retry").clickable(onClick = onRetry).padding(horizontal = 8.dp, vertical = 12.dp),
        )
    }
}
