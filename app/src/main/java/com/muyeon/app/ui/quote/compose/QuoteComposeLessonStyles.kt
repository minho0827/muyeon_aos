package com.muyeon.app.ui.quote.compose

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.result.rememberResultLauncher
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.lessonstyle.LessonStyleChips
import com.muyeon.app.ui.reqlist.ReqPalette
import com.muyeon.app.ui.reqlist.reqStyle
import com.muyeon.app.ui.resume.ResumeActivity
import com.muyeon.app.ui.resume.ResumeApi
import com.muyeon.app.ui.resume.ResumeMode
import com.muyeon.app.utils.TokenManager
import com.muyeon.app.webview.ActiveRole
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-20 견적 쓰기 — 프로필에 등록한 내 레슨 스타일(읽기 전용). 보내는 견적에 자동으로 함께 보인다.
 *  고를 것이 없어 칩은 누를 수 없다.
 */
@Composable
fun QuoteComposeLessonStyles(styles: List<String>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().testTag("quoteCompose.lessonStyles"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.lesson_style_quote_title), style = reqStyle(14f, 700, ReqPalette.Ink))
        Text(stringResource(R.string.lesson_style_quote_sub), style = reqStyle(12f, 500, ReqPalette.Muted))
        LessonStyleChips(styles, Modifier.padding(top = 6.dp))
    }
}

/** 레슨 스타일을 아직 안 고른 강사 — 안내 한 줄 + [등록하기](프로필 수정). */
@Composable
fun QuoteComposeLessonStylesEmpty(onRegister: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().testTag("quoteCompose.lessonStylesEmpty"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.lesson_style_quote_empty),
            style = reqStyle(13f, 500, ReqPalette.Sub),
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier.height(32.dp).clip(RoundedCornerShape(8.dp))
                .border(1.dp, MuyeonTone.OR200, RoundedCornerShape(8.dp))
                .clickable(onClick = onRegister)
                .padding(horizontal = 12.dp)
                .testTag("quoteCompose.lessonStylesRegister"),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.lesson_style_quote_register), style = reqStyle(13f, 700, MuyeonTone.OR800, 1f))
        }
    }
}

/**
 * [등록하기] — 지금 유형의 프로필(기본 이력서, 없으면 첫 이력서 · 하나도 없으면 새로)을 연다.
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
