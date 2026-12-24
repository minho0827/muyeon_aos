package com.muyeon.app.ui.bitconsult.room.sheets

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonDialog
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind

/** 대화와 기억 지우기 확인 — 기억 창을 닫고 이것만 띄운다(창은 한 번에 하나). */
@Composable
fun ClearMemoryDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    MuyeonDialog(
        title = stringResource(R.string.bitc_clear_title),
        message = stringResource(R.string.bitc_clear_body),
        actions = listOf(
            MuyeonDialogAction(stringResource(R.string.bitc_clear_yes), MuyeonDialogKind.DESTRUCTIVE, onConfirm),
            MuyeonDialogAction(stringResource(R.string.common_cancel), MuyeonDialogKind.CANCEL),
        ),
        onDismiss = onDismiss,
    )
}
