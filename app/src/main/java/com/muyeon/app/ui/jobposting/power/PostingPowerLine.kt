package com.muyeon.app.ui.jobposting.power

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.jobposting.JobFormOptions
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import kotlinx.coroutines.delay
import java.time.Instant

/**
 * ★ 2026-12-18 내 공고 채용 카드 아래 한 줄 — 파워 중 "파워 공고 · HH:MM까지" + [스타일 바꾸기](무료) · 끝났으면 [다시 올리기 300P].
 *   둘 다 아니면 아무것도 안 그린다. 버튼은 끌어올리기와 같은 크기(140 × 36 고정).
 */
@Composable
fun PostingPowerLine(power: PostingPower, tagKey: String, onChangeStyle: () -> Unit, onRepost: () -> Unit) {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(power) { while (true) { delay(60_000); now = Instant.now() } }
    val active = power.activeAt(now)
    if (!active && !power.canRepost(now)) return
    Row(Modifier.fillMaxWidth().testTag("power.line.$tagKey"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) {
            val until = power.until
            if (active && until != null) Text(
                stringResource(R.string.power_active_until, PowerTime.hm(until)), style = AppTypography.Caption12, color = MuyeonTone.OR800,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("power.active.$tagKey").height(28.dp).background(MuyeonTone.OR50, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp).wrapContentHeight(),
            )
        }
        if (active) LineButton(stringResource(R.string.power_change_style), "power.style.$tagKey", onChangeStyle)
        else LineButton(stringResource(R.string.power_repost, PointsFormat.number(power.cost)), "power.repost.$tagKey", onRepost)
    }
}

@Composable
private fun LineButton(text: String, tag: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Text(
        text, style = AppTypography.Sub13SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, color = MuyeonTone.OR800,
        modifier = Modifier.testTag(tag).width(140.dp).height(36.dp).clip(shape).background(MuyeonTone.OR50).border(1.dp, MuyeonTone.OR200, shape)
            .semantics { role = Role.Button }.clickable(onClick = onClick).wrapContentHeight(),
    )
}

/**
 * 스타일 시트 — 미리보기 + 고르기 · (다시 올리기) 보유 포인트 → 남는 포인트 · [취소][저장] / [취소][300P 쓰고 올리기].
 *   시스템 뒤로 · 바깥 누름 = [취소]. 보내는 중에는 닫히지 않는다.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun PowerStyleSheet(ui: PowerSheetUi, onStyle: (com.muyeon.domain.model.recruit.PowerStyle) -> Unit, onConfirm: () -> Unit, onDismiss: () -> Unit, onRetryBalance: () -> Unit) {
    val t = ui.target
    ModalBottomSheet(
        onDismissRequest = { if (!ui.sending) onDismiss() },
        sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true, confirmValueChange = { !ui.sending }),
        containerColor = Color.White, dragHandle = null,
    ) {
        Column(Modifier.fillMaxWidth().statusBarsPadding().navigationBarsPadding().semantics { testTagsAsResourceId = true }.testTag("power.sheet")) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(if (t.repost) R.string.power_repost_sheet_title else R.string.power_style_sheet_title), style = AppTypography.Title20, color = AppColors.TextHead)
                Text(t.title, style = AppTypography.Sub13, color = AppColors.TextSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (t.repost) stringResource(R.string.power_repost_effect, powerHours()) else stringResource(R.string.power_style_sheet_free),
                    style = AppTypography.Body14SemiBold, color = MuyeonTone.OR900,
                )
                PowerStylePicker(ui.style, sheetCardText(t), onStyle)
                if (t.repost) BalanceRow(ui, onRetryBalance)
            }
            Box(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp, top = 4.dp)) {
                PowerButtonRow(
                    left = stringResource(R.string.power_cancel),
                    right = if (t.repost) stringResource(R.string.power_repost_pay, PointsFormat.number(t.cost)) else stringResource(R.string.power_style_save),
                    onLeft = onDismiss, onRight = onConfirm, leftTag = "power.sheet.cancel", rightTag = "power.sheet.confirm", enabled = !ui.sending,
                )
            }
        }
    }
}

@Composable
private fun sheetCardText(t: PowerTarget): PowerCardText =
    powerCardText(genre = t.genre, salaryLabel = null, pay = null, title = t.title, region = t.region, days = t.days, time = null)

/** 보유 포인트 줄 — 4상태. */
@Composable
private fun BalanceRow(ui: PowerSheetUi, onRetry: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(AppColors.SurfaceMuted, RoundedCornerShape(12.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.power_bill_mine), style = AppTypography.Sub13, color = AppColors.TextSub, modifier = Modifier.weight(1f))
        when (val b = ui.balance) {
            PointsUiState.Loading -> Text(stringResource(R.string.power_balance_loading), style = AppTypography.Body14SemiBold, color = AppColors.TextHead, maxLines = 1)
            is PointsUiState.Content -> Text(
                stringResource(R.string.power_points_change, PointsFormat.number(b.data), PointsFormat.number((b.data - ui.target.cost).coerceAtLeast(0))),
                style = AppTypography.Body14SemiBold, color = AppColors.TextHead, maxLines = 1, modifier = Modifier.testTag("power.sheet.balance"),
            )
            PointsUiState.Empty -> Text(stringResource(R.string.power_points, PointsFormat.number(ui.target.cost)), style = AppTypography.Body14SemiBold, color = AppColors.TextHead, maxLines = 1)
            is PointsUiState.Error -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.power_balance_error), style = AppTypography.Body14SemiBold, color = AppColors.TextHead, maxLines = 1)
                Text(stringResource(R.string.boost_retry), style = AppTypography.Sub13SemiBold, color = MuyeonTone.OR700, modifier = Modifier.clickable(onClick = onRetry))
            }
        }
    }
}

/** 공고 쓰기 화면 밖(카드 글자)에서 급여 코드 → 이름. */
internal fun salaryName(code: String?): String? = code?.takeIf { it.isNotBlank() && it != "NEGOTIABLE" }?.let { JobFormOptions.salaryLabel(it).ifBlank { null } }
