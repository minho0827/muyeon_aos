package com.muyeon.app.ui.benefits.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.components.MdButton
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.BenefitMission

/**
 * ★ 2026-12-16 SNS 미션 인증 시트(시안 insta) — 3단계 안내 · [팔로우하러 가기](공식 계정) · [캡처 사진 올리기](사진 고르기 → 올리기).
 *   올리는 동안 닫기·버튼을 막는다. 보내면 미션 줄이 '확인 중'으로 바뀐다(24시간 안 운영 확인).
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun SnsProofSheet(
    mission: BenefitMission,
    uploading: Boolean,
    onOpenAccount: (() -> Unit)?,
    onPick: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true, confirmValueChange = { !uploading }),
        containerColor = AppColors.Surface,
        dragHandle = null,
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(Dimensions.gutter).semantics { testTagsAsResourceId = true }.testTag("benefits.snsSheet"),
            verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXL),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS)) {
                    Text(mission.title, style = AppTypography.Title18, color = AppColors.TextHead)
                    Text(
                        mission.amountText ?: stringResource(R.string.benefits_mission_amount, PointsFormat.number(mission.amount)),
                        style = AppTypography.Sub13SemiBold, color = AppColors.Primary,
                    )
                }
                Icon(
                    painterResource(R.drawable.ic_web_close), contentDescription = stringResource(R.string.common_close), tint = AppColors.TextHead,
                    modifier = Modifier.size(Dimensions.iconL).clickable(enabled = !uploading, onClick = onDismiss),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM)) {
                Step(1, stringResource(R.string.benefits_sns_step1))
                Step(2, stringResource(R.string.benefits_sns_step2))
                Step(3, stringResource(R.string.benefits_sns_step3))
            }
            Text(stringResource(R.string.benefits_sns_note), style = AppTypography.Caption12, color = AppColors.TextHint)
            Column(verticalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
                onOpenAccount?.let { open -> MdButton(stringResource(R.string.benefits_sns_open), open, filled = false, enabled = !uploading, tag = "benefits.snsOpen") }
                MdButton(stringResource(R.string.benefits_sns_upload), onPick, enabled = !uploading, loading = uploading, tag = "benefits.snsUpload")
            }
        }
    }
}

@Composable
private fun Step(n: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingM)) {
        Box(Modifier.size(STEP).background(AppColors.PrimarySoft, CircleShape), contentAlignment = Alignment.Center) {
            Text(n.toString(), style = AppTypography.Caption12, color = AppColors.PrimaryDeep)
        }
        Text(text, style = AppTypography.Body15, color = AppColors.TextBody, modifier = Modifier.weight(1f))
    }
}

private val STEP = 24.dp
