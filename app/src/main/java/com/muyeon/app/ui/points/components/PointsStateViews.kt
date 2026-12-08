package com.muyeon.app.ui.points.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.Dimensions

/*
 * ★ 2026-12-08 포인트 4상태 부품 — 불러오는 중([PointsLoading]) · 빈 화면([PointsEmpty]) · 오류([PointsError]).
 *   내용은 화면마다 따로(PointsBalanceHeader · PointsHistoryList · PointsGuideTab).
 *   빈 화면·오류는 스크롤되는 칸 안에 둔다 — 당겨서 새로 고침이 그 위에서도 된다.
 */

/** 불러오는 중 — 회색 줄 자리표시(머리 + 줄 [rows] 개). 스크롤은 막는다. */
@Composable
fun PointsLoading(modifier: Modifier = Modifier, header: Boolean = true, rows: Int = 6) {
    Column(
        modifier.fillMaxSize().padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingL).testTag("points.loading"),
        verticalArrangement = Arrangement.spacedBy(Dimensions.spacingL),
    ) {
        if (header) {
            Bar(72.dp, 12.dp)
            Bar(160.dp, 32.dp)
            Bar(220.dp, 12.dp)
            Box(Modifier.height(Dimensions.spacingS))
        }
        repeat(rows) {
            Column(verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXS)) {
                Bar(140.dp, 14.dp)
                Bar(80.dp, 12.dp)
            }
        }
    }
}

@Composable
private fun Bar(width: Dp, height: Dp) {
    Box(Modifier.width(width).height(height).clip(RoundedCornerShape(4.dp)).background(AppColors.Placeholder))
}

/** 빈 화면 — [title] 한 줄(내역 없음 · 서비스 준비 중). */
@Composable
fun PointsEmpty(title: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("points.empty")) {
        EmptyView(title = title, modifier = Modifier.fillMaxWidth())
    }
}

/** 오류 — 제목 + 서버 문구 + [다시 시도]. */
@Composable
fun PointsError(title: String, message: String?, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("points.error")) {
        EmptyView(title = title, content = message, buttonText = stringResource(R.string.common_retry), onButton = onRetry)
    }
}
