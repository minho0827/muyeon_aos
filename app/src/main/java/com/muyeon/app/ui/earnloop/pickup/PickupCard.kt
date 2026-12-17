package com.muyeon.app.ui.earnloop.pickup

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.PickupSheetUi
import com.muyeon.app.ui.benefits.RewardAnchor
import com.muyeon.app.ui.benefits.components.PointCoin
import com.muyeon.app.ui.benefits.motion.RewardAnchors
import com.muyeon.app.ui.benefits.motion.rewardAnchor
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.components.MdButton
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.BenefitPickup

/**
 * ★ 2026-12-17 떨어진 포인트 줍기 카드(기획 2번 points-proto) — 3초 미션 맨 위.
 *   "떨어진 포인트 nP" · 미션 보너스 줄 · [줍기]. 주운 날은 "오늘 줍기 완료 · 내일 nP".
 *   결과 [확인] 뒤([ask]) "내일 nP · 최대 nP" + [알림 받기] / [직접 올게요](같은 크기).
 */
@Composable
fun PickupCard(
    pickup: BenefitPickup,
    busy: Boolean,
    ask: Boolean,
    reminderBusy: Boolean,
    anchors: RewardAnchors,
    onPick: () -> Unit,
    onReminder: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onAllOn: () -> Unit = {},
) {
    val shape = RoundedCornerShape(Dimensions.cardRadius)
    Column(
        modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter)
            .background(MuyeonTone.OR50, shape).border(1.dp, MuyeonTone.OR200, shape)
            .padding(Dimensions.spacingL).testTag("benefits.pickup"),
        verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingM)) {
            Box(Modifier.rewardAnchor(anchors, RewardAnchor.PICKUP)) { PointCoin(size = 40.dp) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS)) {
                Text(
                    stringResource(R.string.earn_pickup_title, PointsFormat.number(pickup.todayAmount)), style = AppTypography.Section16, color = AppColors.TextHead,
                    maxLines = 1, modifier = Modifier.testTag("pickup.title"),
                )
                val sub = when {
                    pickup.pickedToday -> stringResource(R.string.earn_pickup_done, PointsFormat.number(pickup.tomorrowAmount))
                    pickup.bonus <= 0 -> null
                    pickup.bonusReady -> stringResource(R.string.earn_pickup_bonus_ready, PointsFormat.number(pickup.bonus))
                    else -> stringResource(R.string.earn_pickup_bonus_wait, PointsFormat.number(pickup.bonus))
                }
                sub?.let {
                    Text(
                        it, style = AppTypography.Sub13, maxLines = 1, modifier = Modifier.testTag("pickup.sub"),
                        color = if (!pickup.pickedToday && pickup.bonusReady) MuyeonTone.OR700 else AppColors.TextSub,
                    )
                }
            }
            if (!pickup.pickedToday) PickButton(busy, onPick)
        }
        if (ask && pickup.pickedToday) {
            Text(
                stringResource(R.string.earn_pickup_next, PointsFormat.number(pickup.tomorrowAmount), PointsFormat.number(pickup.maxAmount)),
                style = AppTypography.Sub13.copy(fontWeight = FontWeight.SemiBold), color = MuyeonTone.OR800, modifier = Modifier.testTag("pickup.next"),
            )
            if (!pickup.reminderConsent) Text(
                stringResource(R.string.earn_pickup_consent), style = AppTypography.Sub13, color = AppColors.TextSub, modifier = Modifier.testTag("pickup.consent"),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
                // 오전 8시 알림은 광고 알림 — 수신 동의가 없으면 [알림 받기] 대신 [알림 모두 켜기](같은 크기 · ★ 12-18 화면 이동 없이 서버가 모두 켬).
                if (pickup.reminderConsent) MdButton(stringResource(R.string.earn_pickup_remind_on), { onReminder(true) }, Modifier.weight(1f), enabled = !reminderBusy, loading = reminderBusy, tag = "pickup.remindOn")
                else MdButton(stringResource(R.string.earn_pickup_consent_settings), onAllOn, Modifier.weight(1f), enabled = !reminderBusy, loading = reminderBusy, tag = "pickup.allOn")
                MdButton(stringResource(R.string.earn_pickup_remind_skip), { onReminder(false) }, Modifier.weight(1f), filled = false, enabled = !reminderBusy, tag = "pickup.remindSkip")
            }
        }
    }
}

/** [줍기] — 높이 36 · 너비 64 고정(글자 줄이지 않음). */
@Composable
private fun PickButton(busy: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.testTag("pickup.go").width(PICK_W).height(PICK_H).clip(shape).background(if (busy) AppColors.SurfaceMuted else MuyeonTone.OR500)
            .semantics { role = Role.Button }.clickable(enabled = !busy, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (busy) CircularProgressIndicator(color = MuyeonTone.OR500, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
        else Text(
            stringResource(R.string.earn_pickup_go), style = AppTypography.Sub13.copy(fontWeight = FontWeight.Bold), color = AppColors.TextOnPrimary,
            maxLines = 1, textAlign = TextAlign.Center, modifier = Modifier.wrapContentHeight(),
        )
    }
}

/** 줍기 결과 시트 — "nP + 2P 받음" · [확인](닫기도 같음 · 포인트는 이미 적립). */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun PickupResultSheet(sheet: PickupSheetUi, onOk: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onOk, sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true), containerColor = AppColors.Surface, dragHandle = null) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(Dimensions.gutter).semantics { testTagsAsResourceId = true }.testTag("pickup.sheet"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
        ) {
            PointCoin(size = 56.dp)
            Text(
                if (sheet.bonus > 0) stringResource(R.string.earn_pickup_result, PointsFormat.number(sheet.base), PointsFormat.number(sheet.bonus))
                else stringResource(R.string.earn_pickup_result_plain, PointsFormat.number(sheet.amount)),
                style = AppTypography.Title22, color = AppColors.TextHead, modifier = Modifier.testTag("pickup.result"),
            )
            Text(stringResource(R.string.earn_pickup_next, PointsFormat.number(sheet.tomorrow), PointsFormat.number(sheet.max)), style = AppTypography.Sub13, color = AppColors.TextSub)
            MdButton(stringResource(R.string.earn_pickup_ok), onOk, modifier = Modifier.padding(top = Dimensions.spacingS), tag = "pickup.ok")
        }
    }
}

private val PICK_W = 64.dp
private val PICK_H = 36.dp
