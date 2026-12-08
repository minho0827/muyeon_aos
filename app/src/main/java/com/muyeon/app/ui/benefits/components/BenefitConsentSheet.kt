package com.muyeon.app.ui.benefits.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.components.SheetAction
import com.muyeon.app.ui.components.SheetButton
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.BenefitEvent

/**
 * ★ 2026-12-08 이벤트 참여 동의 시트 — 공용 하단 시트(ActionSheet 와 같은 틀: 제목 줄 + 닫기 X + 반반 버튼).
 *   개조식 줄 5개(숫자는 이벤트 값) · [취소] [동의하고 참여]. 보내는 동안([busy]) 버튼·닫기를 막는다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BenefitConsentSheet(event: BenefitEvent, busy: Boolean, onAgree: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true, confirmValueChange = { !busy }),
        containerColor = AppColors.Surface,
        dragHandle = null,
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(Dimensions.gutter).testTag("benefits.consentSheet"),
            verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXL),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.benefits_consent_title), style = AppTypography.Title18, color = AppColors.TextHead, modifier = Modifier.weight(1f))
                Icon(
                    painterResource(R.drawable.ic_web_close),
                    contentDescription = stringResource(R.string.common_close),
                    tint = AppColors.TextHead,
                    modifier = Modifier.size(Dimensions.iconL).clickable(enabled = !busy, onClick = onDismiss),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
                listOf(
                    stringResource(R.string.benefits_consent_view, PointsFormat.number(event.amount)),
                    stringResource(R.string.benefits_consent_caps, PointsFormat.number(event.dailyCap), PointsFormat.number(event.userCap)),
                    stringResource(R.string.benefits_consent_expire),
                    stringResource(R.string.benefits_consent_target),
                    stringResource(R.string.benefits_consent_revoke),
                ).forEach { Bullet(it) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
                SheetButton(SheetAction(stringResource(R.string.common_cancel), primary = false, onClick = onDismiss), Modifier.weight(1f), enabled = !busy)
                SheetButton(
                    SheetAction(stringResource(R.string.benefits_consent_agree), primary = true, onClick = onAgree),
                    Modifier.weight(1f).testTag("benefits.agree"), enabled = !busy,
                )
            }
        }
    }
}

@Composable
private fun Bullet(text: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
        Text(stringResource(R.string.points_guide_bullet), style = AppTypography.Body15, color = AppColors.TextSub)
        Text(text, style = AppTypography.Body15, color = AppColors.TextBody, modifier = Modifier.weight(1f))
    }
}
