package com.muyeon.app.ui.jobposting

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import kotlinx.coroutines.launch

/** 확정된 대타 취소 — 쌓일 벌점 안내 · 사유(선택) · [닫기][취소하기]. 웹 SubCancelModal(강사 쪽)과 같은 문구. */
@Composable
internal fun SubCancelDialog(api: JobPostingApi, applicationId: Int, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var points by remember { mutableStateOf<Int?>(null) }
    var reason by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(applicationId) { points = api.subCancelPreview(applicationId) }
    androidx.compose.ui.window.Dialog(onDismiss) {
        Column(Modifier.fillMaxWidth().background(AppColors.Surface, RoundedCornerShape(16.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.posting_cancel_title), style = AppTypography.Title18, color = AppColors.TextHead)
            Text(points?.let { stringResource(R.string.posting_cancel_points, it) } ?: stringResource(R.string.posting_cancel_body),
                style = AppTypography.Body14, color = AppColors.TextBody)
            Box(Modifier.fillMaxWidth().border(1.dp, AppColors.ChipBorder, RoundedCornerShape(12.dp)).padding(14.dp)) {
                if (reason.isEmpty()) Text(stringResource(R.string.posting_cancel_reason), style = AppTypography.Body14, color = AppColors.TextHint)
                androidx.compose.foundation.text.BasicTextField(reason, { reason = it }, textStyle = AppTypography.Body14.copy(color = AppColors.TextHead), modifier = Modifier.fillMaxWidth())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                JobButton(stringResource(R.string.common_close), filled = false, enabled = !busy, modifier = Modifier.weight(1f)) { onDismiss() }
                JobButton(stringResource(R.string.posting_cancel_confirm), filled = true, enabled = !busy && applicationId > 0, modifier = Modifier.weight(1f)) {
                    busy = true
                    scope.launch {
                        api.cancelSubApplication(applicationId, reason)
                            .onSuccess { r ->
                                val p = r.optInt("points", 0)
                                onDone(if (p > 0) context.getString(R.string.posting_cancel_done_points, p) else context.getString(R.string.posting_cancel_done))
                            }
                            .onFailure { Toast.makeText(context, it.message ?: context.getString(R.string.posting_apply_failed), Toast.LENGTH_LONG).show(); busy = false }
                    }
                }
            }
        }
    }
}
