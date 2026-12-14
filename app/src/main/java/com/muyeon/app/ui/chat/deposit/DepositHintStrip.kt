package com.muyeon.app.ui.chat.deposit

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.common.MuyeonSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width

/**
 * ★ 2026-12-14 딜 바 바로 아래 한 줄 안내(주황 8% 바탕) + [닫기] 글자 버튼.
 *  닫으면 그 방·그 문장만 이 기기에서 숨긴다([DepositHintPrefs]). 서버가 hint 를 바꾸거나 없애면 따라 바뀐다.
 */
@Composable
fun DepositHintStrip(roomId: Int, hint: String) {
    val ctx = LocalContext.current
    var closed by remember(roomId, hint) { mutableStateOf(DepositHintPrefs.isClosed(ctx, roomId, hint)) }
    if (closed) return
    DepositHintLine(hint, onClose = {
        DepositHintPrefs.close(ctx, roomId, hint)
        closed = true
    })
}

/** 그리기만(상태 없음) — 디버그 화면·미리보기도 이것을 쓴다. */
@Composable
fun DepositHintLine(hint: String, onClose: () -> Unit) {
    // 크기 규칙: 높이 최소 44 · 안쪽 여백 좌우 16 위아래 12 · 글자 13 · [닫기] 13 고정 너비.
    Row(
        Modifier.fillMaxWidth().background(MuyeonTone.OR50)
            .heightIn(min = MuyeonSize.hintMinHeight).padding(start = MuyeonSize.hintPadH).testTag("dealbar.hint"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            hint, color = MuyeonTone.OR800, modifier = Modifier.weight(1f).padding(vertical = MuyeonSize.hintPadV),
            fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = MuyeonSize.hintText, lineHeight = 18.sp,
        )
        Box(
            Modifier.width(MuyeonSize.hintCloseWidth + MuyeonSize.hintPadH).heightIn(min = MuyeonSize.hintMinHeight)
                .clickable(onClick = onClose).padding(end = MuyeonSize.hintPadH).testTag("dealbar.hint.close"),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Text(
                stringResource(R.string.deposit_hint_close), color = MuyeonTone.OR600, maxLines = 1,
                fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = MuyeonSize.hintText, lineHeight = 16.sp,
            )
        }
    }
}

/** 닫은 안내 — 방마다 마지막으로 닫은 문장 하나(문장이 바뀌면 다시 보인다). */
object DepositHintPrefs {
    private const val FILE = "chat_deposit_hint"
    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    fun isClosed(ctx: Context, roomId: Int, hint: String): Boolean = prefs(ctx).getString("room:$roomId", null) == hint
    fun close(ctx: Context, roomId: Int, hint: String) { prefs(ctx).edit().putString("room:$roomId", hint).apply() }
}
