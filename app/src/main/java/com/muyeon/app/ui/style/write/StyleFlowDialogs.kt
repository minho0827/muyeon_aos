package com.muyeon.app.ui.style.write

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.muyeon.app.R
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-06 나가기 확인 — "이 화면을 나가시겠습니까? 작성 중인 내용은 그대로 유지됩니다." [나가기] [삭제하고 나가기] [취소].
 *   이어 쓰기 묻기([StyleResumeDialog])와 같은 모양(글 + 세로 버튼 줄).
 */
@Composable
fun StyleLeaveDialog(onKeep: () -> Unit, onDelete: () -> Unit, onCancel: () -> Unit) {
    StyleChoiceDialog(
        stringResource(R.string.style_leave_draft_q),
        listOf(
            Triple(stringResource(R.string.style_leave_ok), false, onKeep),
            Triple(stringResource(R.string.style_leave_delete), true, onDelete),
            Triple(stringResource(R.string.common_cancel), false, onCancel),
        ),
        onDismiss = onCancel, tag = "style.leave",
    )
}

/** [+] 를 눌렀는데 쓰던 글이 있다 — [이어 쓰기] [새로 쓰기] [취소]. */
@Composable
fun StyleResumeDialog(onResume: () -> Unit, onNew: () -> Unit, onCancel: () -> Unit) {
    StyleChoiceDialog(
        stringResource(R.string.style_resume_q),
        listOf(
            Triple(stringResource(R.string.style_resume_ok), false, onResume),
            Triple(stringResource(R.string.style_resume_new), true, onNew),
            Triple(stringResource(R.string.common_cancel), false, onCancel),
        ),
        onDismiss = onCancel, tag = "style.resume",
    )
}

@Composable
private fun StyleChoiceDialog(message: String, buttons: List<Triple<String, Boolean, () -> Unit>>, onDismiss: () -> Unit, tag: String) {
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AppColors.Surface).testTag(tag)) {
            Text(
                message, style = AppTypography.Body15, color = AppColors.TextHead, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
            )
            buttons.forEachIndexed { i, (label, danger, onClick) ->
                HorizontalDivider(color = AppColors.Divider)
                Box(
                    Modifier.fillMaxWidth().height(50.dp).clickable(onClick = onClick).testTag("$tag.$i"),
                    contentAlignment = Alignment.Center,
                ) { Text(label, style = AppTypography.Body15Medium, color = if (danger) AppColors.Danger else AppColors.TextHead) }
            }
        }
    }
}

/**
 * [+] → 아래 시트 "스타일 올리기" · [사진](참고 영상 0~3초: 0.2~0.3초 올라옴, 뒤 회색). 동영상은 아직 없어 [사진] 한 줄.
 *   [사진]을 누르면 시트가 내려간 뒤(0.3초) [onPhoto].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StyleUploadSheet(onPhoto: () -> Unit, onDismiss: () -> Unit) {
    val sheet = rememberMuyeonSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = AppColors.Surface) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                stringResource(R.string.style_write_title), style = AppTypography.Section16, color = AppColors.TextHead,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            )
            Row(
                Modifier.fillMaxWidth().clickable { scope.launch { sheet.hide() }.invokeOnCompletion { onPhoto() } }
                    .padding(horizontal = Dimensions.gutter, vertical = 14.dp).testTag("style.uploadSheet.photo"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_chat_photos), null, tint = AppColors.TextHead, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.style_upload_photo), style = AppTypography.Body15, color = AppColors.TextHead)
            }
        }
    }
}

/**
 * 스타일 탭 맨 위 올리는 중 띠(참고 영상 96~103초) — 썸네일 · "사진 올리는 중" → "게시 중" → "완료" · 오른쪽 ✕ · 아래 진행 막대.
 *   실패하면 "올리지 못했어요" + [다시 시도] + ✕.
 */
@Composable
fun StyleUploadBanner(state: StyleUploadState, onRetry: () -> Unit, onDismiss: () -> Unit) {
    val text = when (state.phase) {
        StyleUploadState.Phase.PHOTOS -> stringResource(R.string.style_upload_state_photos)
        StyleUploadState.Phase.POSTING -> stringResource(R.string.style_upload_state_posting)
        StyleUploadState.Phase.DONE -> stringResource(R.string.style_upload_state_done)
        StyleUploadState.Phase.FAILED -> state.error ?: stringResource(R.string.style_upload_state_failed)
    }
    Column(Modifier.fillMaxWidth().background(AppColors.Surface).testTag("style.uploadBanner")) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(32.dp).clip(RoundedCornerShape(4.dp)).background(AppColors.ImagePlaceholder)) {
                RemoteImage(state.thumb, Modifier.size(32.dp), contentScale = ContentScale.Crop)
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text, style = AppTypography.Sub13, color = if (state.phase == StyleUploadState.Phase.FAILED) AppColors.Danger else AppColors.TextSub,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            if (state.phase == StyleUploadState.Phase.FAILED) Text(
                stringResource(R.string.style_upload_retry), style = AppTypography.Sub13SemiBold, color = AppColors.Primary,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onRetry).padding(horizontal = 8.dp, vertical = 6.dp).testTag("style.uploadBanner.retry"),
            )
            Box(Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onDismiss).testTag("style.uploadBanner.close"), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_web_close), stringResource(R.string.common_close), tint = AppColors.TextSub, modifier = Modifier.size(16.dp))
            }
        }
        if (state.phase != StyleUploadState.Phase.FAILED) {
            LinearProgressIndicator(
                progress = { state.progress }, modifier = Modifier.fillMaxWidth().height(2.dp),
                color = AppColors.TextHead, trackColor = AppColors.Divider, drawStopIndicator = {},
            )
        } else HorizontalDivider(color = AppColors.Divider)
    }
}
