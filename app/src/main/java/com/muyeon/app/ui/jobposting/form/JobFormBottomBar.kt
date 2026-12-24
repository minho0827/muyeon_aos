package com.muyeon.app.ui.jobposting.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.jobposting.power.keepPlace
import com.muyeon.app.ui.jobposting.JobButton
import com.muyeon.app.ui.jobposting.power.PowerBill
import com.muyeon.app.ui.jobposting.power.PowerSumLine
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors

/** 등록 버튼 글자. */
internal enum class JobSubmitLabel { SUBMIT, SAVE, POWER, SHORT }

/** 아래 고정 — [미리보기] [등록하기]. [sum] = 파워 칸이 있을 때 합계 줄(확인 중이면 자리만). */
@Composable
internal fun JobFormBottomBar(label: JobSubmitLabel, saving: Boolean, bill: PowerBill, sum: Boolean?, onPreview: () -> Unit, onSubmit: () -> Unit) = Column {
    HorizontalDivider(color = AppColors.Divider)
    sum?.let { shown -> Column(Modifier.keepPlace(shown)) { PowerSumLine(bill, Modifier.padding(horizontal = 20.dp).padding(top = 8.dp)) } }
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        JobButton(stringResource(R.string.job_form_preview), filled = false, enabled = !saving, modifier = Modifier.weight(1f).testTag("job.preview"), back = true, onClick = onPreview)
        val text = if (saving) stringResource(R.string.job_form_saving) else when (label) {
            JobSubmitLabel.SUBMIT -> stringResource(R.string.job_form_submit)
            JobSubmitLabel.SAVE -> stringResource(R.string.job_form_save)
            JobSubmitLabel.POWER -> stringResource(R.string.power_submit, PointsFormat.number(bill.total))
            JobSubmitLabel.SHORT -> stringResource(R.string.power_submit_short)
        }
        JobButton(text, filled = true, enabled = !saving, modifier = Modifier.weight(2f).testTag("job.submit"), onClick = onSubmit)
    }
}
