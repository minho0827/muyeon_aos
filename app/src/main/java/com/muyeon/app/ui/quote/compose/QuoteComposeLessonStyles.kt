package com.muyeon.app.ui.quote.compose

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.result.rememberResultLauncher
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.lessonstyle.LessonStyles
import com.muyeon.app.ui.reqlist.ReqPalette
import com.muyeon.app.ui.reqlist.reqStyle
import com.muyeon.app.ui.resume.ResumeActivity
import com.muyeon.app.ui.resume.ResumeApi
import com.muyeon.app.ui.resume.ResumeMode
import com.muyeon.app.utils.TokenManager
import com.muyeon.app.webview.ActiveRole
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-20 B안 — 견적 쓰기의 내 레슨 스타일 한 줄: "내 레슨 스타일 · 없음" + 작은 [고르기].
 *  고른 스타일이 있으면 '없음' 자리에 그 스타일(이모지 + 글자). [고르기]는 기존 프로필의 레슨 스타일 고르기 칸으로.
 */
@Composable
fun QuoteComposeLessonStyleRow(styles: List<String>, onPick: () -> Unit, modifier: Modifier = Modifier) {
    val value = if (styles.isEmpty()) stringResource(R.string.lesson_style_quote_none)
    else styles.joinToString(", ") { LessonStyles.label(it) }
    Row(
        modifier.fillMaxWidth().testTag("quoteCompose.lessonStyles"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.lesson_style_quote_row, value),
            style = reqStyle(14f, 700, if (styles.isEmpty()) ReqPalette.Sub else ReqPalette.Ink),
            maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).testTag("quoteCompose.lessonStylesValue"),
        )
        Box(
            Modifier.height(32.dp).clip(RoundedCornerShape(8.dp))
                .border(1.dp, MuyeonTone.OR200, RoundedCornerShape(8.dp))
                .clickable(onClick = onPick)
                .padding(horizontal = 12.dp)
                .testTag("quoteCompose.lessonStylesPick"),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.lesson_style_quote_pick), style = reqStyle(13f, 700, MuyeonTone.OR800, 1f))
        }
    }
}

/**
 * [고르기] — 지금 유형의 프로필(기본 이력서, 없으면 첫 이력서 · 하나도 없으면 새로)을 연다.
 *  돌아오면 [onBack] 으로 스타일을 다시 읽는다(쓰던 견적 내용은 그대로).
 */
@Composable
fun rememberLessonStyleRegister(onBack: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberResultLauncher { onBack() }
    return remember(launcher) {
        {
            scope.launch {
                val mode = ResumeMode.forActiveType(ActiveRole.current(context))
                val list = ResumeApi(TokenManager.getAccessToken(context)).list(mode).getOrNull().orEmpty()
                val id = (list.firstOrNull { it.isDefault } ?: list.firstOrNull())?.id
                launcher.launch(ResumeActivity.editIntent(context, id, mode.raw, seekProfile = true))
            }
            Unit
        }
    }
}
