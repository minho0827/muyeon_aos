package com.muyeon.app.ui.jobposting.form

import com.muyeon.app.ui.common.withoutMembershipCopy
import com.muyeon.app.ui.blocks.blockImeHideOnDrag
import com.muyeon.app.R
import com.muyeon.app.ui.common.requiredField
import com.muyeon.app.ui.common.RequiredHint
import com.muyeon.app.ui.common.market.AddressPickFields
import androidx.compose.ui.res.stringResource

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import com.muyeon.app.ui.lesson.LessonWizardApi
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.muyeon.app.ui.jobposting.power.keepPlace
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.aiList
import com.muyeon.app.ui.common.aiText
import com.muyeon.app.ui.quote.QuoteDialog
import com.muyeon.app.ui.quote.QuoteUi
import com.muyeon.app.ui.resume.ResumeOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun displayDeadline(raw: String?): String {
    if (raw == "-") return "상시 모집"
    val d = raw?.takeIf { it.isNotEmpty() } ?: return DEADLINE_PLACEHOLDER
    return d.take(10).replace("-", ".")
}

private const val DEADLINE_PLACEHOLDER = "날짜를 선택해 주세요"
private const val DEADLINE_REQUIRED_MESSAGE = "마감일을 선택하거나 상시 모집을 선택해 주세요."

@Composable
internal fun DeadlineRow(deadline: String?, onPick: () -> Unit, onToggleOpenEnded: (Boolean) -> Unit) {
    val text = displayDeadline(deadline)
    val openEnded = deadline == "-"
    val hasDate = !deadline.isNullOrEmpty() && !openEnded
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "지원 마감일",
            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp,
            lineHeight = 18.sp, color = MuyeonColors.textHead,
        )
        // 상시 모집이면 날짜 선택을 막는다(웹은 date 입력 disabled).
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .background(if (openEnded) Color(0xFFF7F7F7) else Color.Transparent)
                .border(1.dp, MuyeonColors.border, RoundedCornerShape(10.dp))
                .clickable(enabled = !openEnded, onClick = onPick)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text,
                fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp,
                lineHeight = 17.sp,
                color = if (hasDate) MuyeonColors.textHead else MuyeonColors.chevron,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.Filled.CalendarMonth, null, tint = MuyeonColors.chevron, modifier = Modifier.size(13.dp))
        }
        // 체크 = '-' 저장, 해제 = 미입력. 날짜가 있던 상태에서 체크하면 날짜는 지워진다.
        Row(
            Modifier.clickable { onToggleOpenEnded(!openEnded) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = openEnded, onCheckedChange = onToggleOpenEnded,
                colors = CheckboxDefaults.colors(checkedColor = MuyeonColors.primary),
            )
            Text(
                "상시 모집",
                fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp,
                lineHeight = 17.sp, color = MuyeonColors.textHead,
            )
        }
        // 날짜도 상시 모집도 고르지 않았으면 인라인 안내('다음'은 비활성).
        if (deadline.isNullOrBlank()) {
            Text(
                DEADLINE_REQUIRED_MESSAGE,
                fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp,
                lineHeight = 15.sp, color = MuyeonColors.danger,
            )
        }
    }
}


/** 마감일 달력 — [완료]를 눌렀을 때만 반영. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun JobDeadlinePicker(deadline: String?, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val ymd = remember { SimpleDateFormat("yyyy-MM-dd", Locale.KOREA).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") } }
    val state = rememberDatePickerState(initialSelectedDateMillis = deadline?.take(10)?.let { runCatching { ymd.parse(it)?.time }.getOrNull() } ?: System.currentTimeMillis())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton({ state.selectedDateMillis?.let { onPick(ymd.format(Date(it))) } ?: onDismiss() }) { Text(stringResource(R.string.common_done), fontFamily = customFontFamily, color = MuyeonColors.primary) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.common_cancel), fontFamily = customFontFamily, color = MuyeonColors.textSub) } },
    ) { DatePicker(state) }
}
