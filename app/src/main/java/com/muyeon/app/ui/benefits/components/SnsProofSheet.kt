package com.muyeon.app.ui.benefits.components

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.muyeon.app.ui.common.MuyeonTone
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.components.MdButton
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.BenefitMission

/**
 * ★ 2026-12-16 SNS 미션 인증 시트(시안 insta) — 3단계 안내 · [팔로우하러 가기](공식 계정) · [캡처 사진 올리기](사진 고르기).
 * ★ 12-18 1안 — 캡처를 고르면([picked]) 같은 시트가 미리 보기로 바뀐다: "<미션> 인증" · 확인 안내 · 사진 · [다시 고르기][확인].
 *   [확인] 만 올린다. 올리는 동안 [확인] 돌기 · 두 버튼 · 닫기 · 끌어내리기를 막는다(두 번 보내기 방지).
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun SnsProofSheet(
    mission: BenefitMission,
    uploading: Boolean,
    picked: String?,
    onOpenAccount: (() -> Unit)?,
    onPick: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    /** 시트가 떠 있는 동안 생긴 알림 — 시트 창이 화면 알림을 가려 시트 안에도 띄운다(실패 토스트). */
    toast: MuyeonToastData? = null,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true, confirmValueChange = { !uploading }),
        containerColor = AppColors.Surface,
        dragHandle = null,
    ) {
      Box(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(Dimensions.gutter).semantics { testTagsAsResourceId = true }.testTag("benefits.snsSheet"),
            verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXL),
        ) {
            if (picked != null) {
                SnsProofPreview(
                    stringResource(R.string.benefits_sns_preview_title, mission.title), stringResource(if (mission.code.endsWith("_repost")) R.string.benefits_sns_preview_hint_repost else R.string.benefits_sns_preview_hint),
                    picked, uploading, onPick, onConfirm, onDismiss,
                )
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS)) {
                        Text(mission.title, style = AppTypography.Title18, color = AppColors.TextHead)
                        Text(
                            mission.amountText ?: stringResource(R.string.benefits_mission_amount, PointsFormat.number(mission.amount)),
                            style = AppTypography.Sub13SemiBold, color = AppColors.Primary,
                        )
                    }
                    CloseIcon(!uploading, onDismiss)
                }
                Column(verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM)) {
                    // ★ 12-18 리포스트 미션(sns_*_repost)은 팔로우가 아니라 게시물 리포스트 안내.
                    val repost = mission.code.endsWith("_repost")
                    Step(1, stringResource(if (repost) R.string.benefits_sns_step1_repost else R.string.benefits_sns_step1))
                    Step(2, stringResource(if (repost) R.string.benefits_sns_step2_repost else R.string.benefits_sns_step2))
                    Step(3, stringResource(R.string.benefits_sns_step3))
                }
                Text(stringResource(R.string.benefits_sns_note), style = AppTypography.Caption12, color = AppColors.TextHint)
                Column(verticalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
                    onOpenAccount?.let { open -> MdButton(stringResource(if (mission.code.endsWith("_repost")) R.string.benefits_sns_open_repost else R.string.benefits_sns_open), open, filled = false, enabled = !uploading, tag = "benefits.snsOpen") }
                    MdButton(stringResource(R.string.benefits_sns_upload), onPick, enabled = !uploading, loading = uploading, tag = "benefits.snsUpload")
                }
            }
        }
        MuyeonToastHost(toast, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
      }
    }
}

/** ★ 12-18 1안 미리 보기 — [다시 고르기](테두리) · [확인](주황) 같은 줄 같은 크기. 비트 스토어의 캡처 올리기도 같이 쓴다. */
@Composable
internal fun SnsProofPreview(title: String, hint: String, picked: String, uploading: Boolean, onRepick: () -> Unit, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS)) {
            Text(title, style = AppTypography.Title18, color = AppColors.TextHead)
            Text(hint, style = AppTypography.Caption12, color = AppColors.TextHint)
        }
        CloseIcon(!uploading, onDismiss)
    }
    AsyncImage(
        model = picked, contentDescription = stringResource(R.string.benefits_sns_preview_image), contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxWidth().height(PREVIEW_H).clip(RoundedCornerShape(12.dp)).background(MuyeonTone.OR50).testTag("benefits.snsPreview"),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
        MdButton(stringResource(R.string.benefits_sns_repick), onRepick, Modifier.weight(1f), filled = false, enabled = !uploading, tag = "benefits.snsRepick")
        MdButton(stringResource(R.string.benefits_sns_confirm), onConfirm, Modifier.weight(1f), loading = uploading, tag = "benefits.snsConfirm")
    }
}

@Composable
private fun CloseIcon(enabled: Boolean, onDismiss: () -> Unit) {
    Icon(
        painterResource(R.drawable.ic_web_close), contentDescription = stringResource(R.string.common_close), tint = AppColors.TextHead,
        modifier = Modifier.size(Dimensions.iconL).clickable(enabled = enabled, onClick = onDismiss),
    )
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
private val PREVIEW_H = 180.dp
