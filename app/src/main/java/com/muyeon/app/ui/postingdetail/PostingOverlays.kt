package com.muyeon.app.ui.postingdetail

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonDialog
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.components.ReportSheet
import com.muyeon.app.ui.jobposting.JobButton
import com.muyeon.app.ui.jobposting.JobPostingApi
import com.muyeon.app.ui.jobposting.SubCancelDialog
import com.muyeon.app.ui.resume.ResumeListItem
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/** 공고 상세 위에 뜨는 시트·팝업 — 뒤로가기는 이것만 닫는다. */
@Composable
internal fun PostingOverlays(vm: PostingDetailViewModel, state: PostingDetailState, token: () -> String?, onWriteResume: () -> Unit) {
    val close = { vm.show(null) }
    when (val o = state.overlay) {
        null -> Unit
        is PostingOverlay.PickResume -> ResumeSheet(o, state.busy, onDismiss = close, onWriteResume = { close(); onWriteResume() },
            onApply = { vm.apply(it, dispatch = o.pay != null) })
        is PostingOverlay.CancelConfirmed -> SubCancelDialog(remember { JobPostingApi(token()) }, o.applicationId, onDismiss = close, onDone = vm::onConfirmedCanceled)
        PostingOverlay.Withdraw -> MuyeonDialog(
            title = stringResource(R.string.posting_withdraw_q), message = stringResource(R.string.posting_withdraw_desc),
            actions = listOf(
                MuyeonDialogAction(stringResource(R.string.posting_cancel_apply), MuyeonDialogKind.DESTRUCTIVE, vm::withdraw),
                MuyeonDialogAction(stringResource(R.string.common_close), MuyeonDialogKind.CANCEL),
            ),
            onDismiss = close,
        )
        PostingOverlay.Report -> ReportSheet(state.busy, vm::submitReport, close)
        PostingOverlay.DispatchHelp -> Notice(stringResource(R.string.posting_hint_dispatch), stringResource(R.string.posting_help_dispatch), close)
        is PostingOverlay.PayHistory -> Notice(stringResource(R.string.posting_pay_history), o.lines.joinToString("\n"), close)
        is PostingOverlay.Notice -> Notice(o.title, o.body, close)
    }
}

@Composable
private fun Notice(title: String, body: String, onClose: () -> Unit) =
    MuyeonDialog(title = title, message = body, actions = listOf(MuyeonDialogAction(stringResource(R.string.common_confirm))), onDismiss = onClose)

/** 이력서 고르기 — 기본 이력서가 먼저 골라져 있다. 없으면 작성하기. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ResumeSheet(o: PostingOverlay.PickResume, busy: Boolean, onDismiss: () -> Unit, onWriteResume: () -> Unit, onApply: (Int?) -> Unit) {
    ModalBottomSheet(onDismiss, sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true), containerColor = AppColors.Surface) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Dimensions.gutter).padding(bottom = Dimensions.spacingXXL).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
        ) {
            if (o.resumes.isEmpty()) NoResume(onDismiss, onWriteResume) else PickResume(o, busy, onDismiss, onApply)
        }
    }
}

@Composable
private fun NoResume(onDismiss: () -> Unit, onWriteResume: () -> Unit) {
    Text(stringResource(R.string.posting_no_resume), style = AppTypography.Title18, color = AppColors.TextHead)
    SheetButtons(stringResource(R.string.posting_write_resume), true, onDismiss, onWriteResume)
}

@Composable
private fun PickResume(o: PostingOverlay.PickResume, busy: Boolean, onDismiss: () -> Unit, onApply: (Int?) -> Unit) {
    var picked by remember(o.resumes) { mutableStateOf((o.resumes.firstOrNull { it.isDefault } ?: o.resumes.first()).id) }
    Text(o.pay?.let { stringResource(R.string.posting_accept_q, it) } ?: stringResource(R.string.posting_apply_q), style = AppTypography.Title18, color = AppColors.TextHead)
    Text(stringResource(if (o.pay != null) R.string.posting_accept_desc else R.string.posting_apply_desc), style = AppTypography.Body14, color = AppColors.TextSub)
    o.resumes.forEach { r -> ResumeRow(r, r.id == picked) { picked = r.id } }
    SheetButtons(stringResource(R.string.posting_apply), !busy, onDismiss) { onApply(picked) }
}

@Composable
private fun ResumeRow(r: ResumeListItem, on: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(Dimensions.buttonRadius)
    Row(
        Modifier.fillMaxWidth().clip(shape).border(1.dp, if (on) AppColors.TextHead else AppColors.ChipBorder, shape).clickable(onClick = onClick).padding(Dimensions.spacingL),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(r.title.ifBlank { stringResource(R.string.posting_resume_untitled) }, style = AppTypography.Body15Medium, color = AppColors.TextHead, modifier = Modifier.weight(1f))
        if (r.isDefault) Text(stringResource(R.string.posting_resume_default), style = AppTypography.Caption12, color = AppColors.TextHint)
    }
}

@Composable
private fun SheetButtons(confirm: String, enabled: Boolean, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    Row(Modifier.padding(top = Dimensions.spacingS), horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingM)) {
        JobButton(stringResource(R.string.common_cancel), filled = false, enabled = true, modifier = Modifier.weight(1f), onClick = onDismiss)
        JobButton(confirm, filled = true, enabled = enabled, modifier = Modifier.weight(1f), onClick = onConfirm)
    }
}
