package com.muyeon.app.ui.postingdetail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import kotlinx.coroutines.delay
import java.time.LocalDate

/** 접수 기간 상자 — 기간 · 남은 시간(1초) · 지원 방법 · 지원 현황. 남은 시간이 다 되면 [onFinished](화면 전체가 마감으로). */
@Composable
internal fun PostingDeadlineCard(box: DeadlineBox, onFinished: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter).padding(top = Dimensions.spacingL)
            .background(AppColors.SurfaceMuted, RoundedCornerShape(Dimensions.cardRadius)).padding(Dimensions.spacingL).testTag("posting.deadline"),
        verticalArrangement = Arrangement.spacedBy(Dimensions.spacingS),
    ) {
        Text(stringResource(R.string.posting_period_title), style = AppTypography.Section16, color = AppColors.TextHead)
        val end = box.end ?: box.endRes?.let { stringResource(it) }
        PeriodLine(box.start, end, stringResource(box.endLabel))
        StateLine(box.state, onFinished)
        box.applyMethod?.let { InfoLine(stringResource(R.string.posting_f_apply_method), it) }
        box.applicants?.let { InfoLine(stringResource(R.string.posting_period_applicants), applicantText(it)) }
    }
}

@Composable
private fun PeriodLine(start: String?, end: String?, endLabel: String) {
    val label = when {
        start != null && end != null -> stringResource(R.string.posting_period)
        end != null -> endLabel
        else -> stringResource(R.string.posting_period_created)
    }
    val text = listOfNotNull(start, end).joinToString(" ~ ")
    if (text.isNotEmpty()) InfoLine(label, text)
}

@Composable
private fun applicantText(s: ApplicantStat) = when (s) {
    ApplicantStat.Few -> stringResource(R.string.posting_period_few)
    is ApplicantStat.Count -> stringResource(R.string.posting_period_count, s.n)
}

@Composable
private fun StateLine(state: DeadlineState, onFinished: () -> Unit) {
    val label = stringResource(R.string.posting_period_state)
    when (state) {
        DeadlineState.Closed -> InfoLine(label, stringResource(R.string.posting_closed), AppColors.Danger, bold = true)
        is DeadlineState.Open -> InfoLine(label, stringResource(state.text), AppColors.Primary, bold = true)
        is DeadlineState.Empty -> InfoLine(label, stringResource(state.text), bold = true)
        is DeadlineState.Counting -> CountdownLine(state.end, state.urgent, onFinished)
        DeadlineState.Unknown -> Unit
    }
}

/** 남은 시간 — 화면이 보이는 동안만 1초마다. */
@Composable
private fun CountdownLine(end: LocalDate, urgent: Boolean, onFinished: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    val finished by rememberUpdatedState(onFinished)
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(end, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                if (PostingRules.countdown(end, now) == null) { finished(); break }
                delay(1000 - now % 1000)
            }
        }
    }
    val left = PostingRules.countdown(end, now) ?: return
    InfoLine(stringResource(R.string.posting_period_left), left.text, if (urgent) AppColors.Danger else AppColors.Primary, bold = true)
}

@Composable
private fun InfoLine(label: String, value: String, color: Color = AppColors.TextHead, bold: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
        Text(label, style = AppTypography.Body14, color = AppColors.TextSub)
        Text(
            value, color = color, modifier = Modifier.weight(1f),
            style = AppTypography.Body14.copy(fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal, fontFeatureSettings = "tnum"),
        )
    }
}
