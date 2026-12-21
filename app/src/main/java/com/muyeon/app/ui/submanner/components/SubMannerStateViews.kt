package com.muyeon.app.ui.submanner.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.muyeon.domain.model.account.MySubManner

/*
 * ★ 2026-12-21 MY 대타 매너 온도 4상태 중 셋 — 불러오는 중 · 빈 화면 · 오류(다시 시도). 내용은 SubMannerScreen.
 *   모두 스크롤되는 칸 안에 둔다 — 그 위에서도 당겨서 새로 고침이 된다.
 */

@Composable
fun SubMannerLoading() {
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("manner.loading"), contentAlignment = Alignment.TopCenter) {
        CircularProgressIndicator(color = MuyeonTone.OR500, strokeWidth = 2.dp, modifier = Modifier.padding(top = Dimensions.emptyTop).size(28.dp))
    }
}

/** 빈 화면 — 온도와 기준은 보이고, 남길 평가 · 받은 평가 자리에 '없어요' 한 줄. */
@Composable
fun SubMannerEmpty(d: MySubManner) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("manner.empty")) {
        MannerHero(d)
        MannerSectionTitle(R.string.manner_sec_pending)
        MannerEmptyLine(stringResource(R.string.manner_pending_empty), "manner.pending.empty")
        MannerSectionTitle(R.string.manner_sec_received)
        ReceivedEmptyLine(d.waitingCount)
        MannerSectionTitle(R.string.manner_sec_rules)
        MannerRules()
    }
}

@Composable
fun SubMannerError(message: String?, onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("manner.error")) {
        EmptyView(title = stringResource(R.string.manner_failed), content = message, buttonText = stringResource(R.string.common_retry), onButton = onRetry)
    }
}
