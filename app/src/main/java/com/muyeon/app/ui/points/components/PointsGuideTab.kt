package com.muyeon.app.ui.points.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.PointsRules

/**
 * ★ 2026-12-08 [이용 안내] 탭 — 서버 숫자표(/points/rules)로 개조식 줄. 문구 틀은 strings.xml.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PointsGuideTab(
    rules: PointsUiState<PointsRules>,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = modifier.fillMaxSize()) {
        when (rules) {
            PointsUiState.Loading -> PointsLoading(header = false, rows = 4)
            is PointsUiState.Content -> PointsGuideContent(rules.data)
            PointsUiState.Empty -> PointsEmpty(stringResource(R.string.points_disabled))
            is PointsUiState.Error -> PointsError(stringResource(R.string.points_guide_error), rules.message, onRetry)
        }
    }
}

/**
 * 내용 — 개조식 줄.
 *   ★ 12-17 A안(S15): 묶음 제목(포인트 적립 · 유효기간 · 사용 · 회수) 아래 개조식. 적립 · 회수 묶음은 적립이 켜져 있을 때만.
 */
@Composable
fun PointsGuideContent(rules: PointsRules, modifier: Modifier = Modifier) {
    val sections = buildList {
        if (rules.earn) add(R.string.points_guide_h_earn to listOf(stringResource(R.string.points_guide_earn_member), stringResource(R.string.points_guide_earn_cap)))
        add(R.string.points_guide_h_expiry to listOf(stringResource(R.string.points_guide_expiry, rules.expiryYears)))
        add(
            R.string.points_guide_h_use to listOf(
                stringResource(R.string.points_guide_min_balance, PointsFormat.number(rules.minBalance)),
                stringResource(R.string.points_guide_unit, PointsFormat.number(rules.unit)),
                stringResource(R.string.points_guide_max_rate, PointsFormat.percent(rules.maxRate)),
                stringResource(R.string.points_guide_lesson),
            ),
        )
        add(
            R.string.points_guide_h_revoke to buildList {
                if (rules.earn) add(stringResource(R.string.points_guide_revoke))
                add(stringResource(R.string.points_guide_withdraw))
            },
        )
    }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingXL).testTag("points.guide"),
        verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXL),
    ) {
        sections.forEach { (title, lines) ->
            Column(verticalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
                Text(stringResource(title), style = AppTypography.Body15Medium, color = AppColors.TextHead)
                lines.forEach { GuideLine(it) }
            }
        }
    }
}

@Composable
private fun GuideLine(text: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
        Text(stringResource(R.string.points_guide_bullet), style = AppTypography.Sub13, color = AppColors.TextSub)
        Text(text, style = AppTypography.Sub13, color = AppColors.TextSub, modifier = Modifier.weight(1f))
    }
}
