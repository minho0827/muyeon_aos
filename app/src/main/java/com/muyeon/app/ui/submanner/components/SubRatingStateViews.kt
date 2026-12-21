package com.muyeon.app.ui.submanner.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.theme.Dimensions

/* ★ 2026-12-21 대타 평가 — 불러오는 중 · 오류(다시 시도). 내용은 SubRatingScreen. */

@Composable
fun SubRatingLoading() {
    Box(Modifier.fillMaxSize().testTag("rating.loading"), contentAlignment = Alignment.TopCenter) {
        CircularProgressIndicator(color = MuyeonTone.OR500, strokeWidth = 2.dp, modifier = Modifier.padding(top = Dimensions.emptyTop).size(28.dp))
    }
}

@Composable
fun SubRatingError(message: String?, onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize().testTag("rating.error")) {
        EmptyView(title = stringResource(R.string.subrating_failed), content = message, buttonText = stringResource(R.string.common_retry), onButton = onRetry)
    }
}
