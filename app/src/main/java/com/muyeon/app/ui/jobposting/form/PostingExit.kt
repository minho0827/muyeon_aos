package com.muyeon.app.ui.jobposting.form

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonDialog
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind
import com.muyeon.app.ui.common.WriteExitDialog

/** 나가기 방식 — 새 공고 · 임시저장 = 임시저장/삭제, 이미 올린 공고 = 저장/저장 안 함(지우거나 내리지 않는다). */
enum class PostingExitMode { DRAFT, PUBLISHED;
    companion object { fun of(isEdit: Boolean, status: String?) = if (isEdit && status != "DRAFT") PUBLISHED else DRAFT }
}

/** 저장할 상태 — 임시저장이면 DRAFT, 올린 공고(마감 · 보류 포함)는 그대로, 나머지는 OPEN. */
fun postingStatusToSave(asDraft: Boolean, current: String?): String = when {
    asDraft -> "DRAFT"
    current.isNullOrEmpty() || current == "DRAFT" -> "OPEN"
    else -> current
}

@Composable
fun PostingExitDialog(mode: PostingExitMode, onSave: () -> Unit, onDiscard: () -> Unit, onDismiss: () -> Unit) = when (mode) {
    PostingExitMode.DRAFT -> WriteExitDialog(onKeepAndLeave = onSave, onDeleteAndLeave = onDiscard, onDismiss = onDismiss)
    PostingExitMode.PUBLISHED -> MuyeonDialog(
        title = stringResource(R.string.posting_exit_title),
        message = stringResource(R.string.posting_exit_edit_message),
        actions = listOf(
            MuyeonDialogAction(stringResource(R.string.posting_exit_save), MuyeonDialogKind.PRIMARY, onSave),
            MuyeonDialogAction(stringResource(R.string.posting_exit_discard), MuyeonDialogKind.DESTRUCTIVE, onDiscard),
            MuyeonDialogAction(stringResource(R.string.common_cancel), MuyeonDialogKind.CANCEL),
        ),
        onDismiss = onDismiss,
    )
}

/** 쓰던 새 공고 이어 쓰기. */
@Composable
fun PostingResumeDialog(onResume: () -> Unit, onNew: () -> Unit) = MuyeonDialog(
    title = stringResource(R.string.posting_resume_title),
    actions = listOf(
        MuyeonDialogAction(stringResource(R.string.posting_resume_go), MuyeonDialogKind.PRIMARY, onResume),
        MuyeonDialogAction(stringResource(R.string.posting_resume_new), MuyeonDialogKind.DESTRUCTIVE, onNew),
    ),
    force = true, dismissOnAction = false, onDismiss = {},
)
