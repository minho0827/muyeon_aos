package com.muyeon.app.ui.bitconsult.room.timeline

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bitconsult.common.ConsultColors
import com.muyeon.app.ui.bitconsult.common.consultText
import com.muyeon.app.ui.quote.QuoteUi
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** 대화를 시작한 때 — 오늘이면 '오늘 오후 2:20', 아니면 날짜까지. 아직 서버 시각이 없으면(첫 말을 보내는 중) 지금. */
@Composable
fun DateLine(at: String?) {
    val now = remember { System.currentTimeMillis() }
    val time = remember(at) { QuoteUi.parseDate(at) ?: now }
    val today = kst("yyyyMMdd", time) == kst("yyyyMMdd", now)
    Text(
        if (today) stringResource(R.string.bitc_today, kst("a h:mm", time)) else kst("M월 d일 a h:mm", time),
        style = consultText(13f, 18f, ConsultColors.faint), textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
    )
}

private fun kst(pattern: String, millis: Long): String =
    SimpleDateFormat(pattern, Locale.KOREA).apply { timeZone = TimeZone.getTimeZone("Asia/Seoul") }.format(Date(millis))
