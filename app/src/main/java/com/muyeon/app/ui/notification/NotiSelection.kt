package com.muyeon.app.ui.notification

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors

/**
 * ★ 2026-12-14 알림 길게 눌러 고르기 — 고르는 동안 위 제목줄 대신 나오는 줄.
 *   [✕ N개 선택 ········ 전체 선택 | 읽음 | 삭제]. ✕ · 시스템 뒤로 = 고르기 끝내기.
 *   읽음은 고른 것 중 안 읽은 게 있을 때만 켠다(누르는 중엔 꺼 둔다 — 연타 방지).
 */
@Composable
internal fun NotiSelectionHeader(
    count: Int,
    allSelected: Boolean,
    canRead: Boolean,
    canDelete: Boolean,
    onClose: () -> Unit,
    onToggleAll: () -> Unit,
    onRead: () -> Unit,
    onDelete: () -> Unit,
) {
    com.muyeon.app.ui.common.MuyeonListHeader(
        stringResource(R.string.noti_select_count, count), onClose = onClose, backTag = "noti.select.close",
    ) {
        NotiHeaderText(stringResource(if (allSelected) R.string.noti_select_none else R.string.noti_select_all), true, "noti.select.all", onToggleAll)
        NotiHeaderText(stringResource(R.string.noti_select_read), canRead, "noti.select.read", onRead, bold = true)
        NotiHeaderText(stringResource(R.string.noti_select_delete), canDelete, "noti.select.delete", onDelete, bold = true)
    }
}

@Composable
private fun NotiHeaderText(text: String, enabled: Boolean, tag: String, onClick: () -> Unit, bold: Boolean = false) {
    Text(
        text,
        fontFamily = customFontFamily, fontSize = 15.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
        color = when {
            !enabled -> MuyeonColors.textSub.copy(alpha = 0.5f)
            bold -> MuyeonColors.primary
            else -> MuyeonColors.textHead
        },
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick).padding(horizontal = 12.dp, vertical = 12.dp).testTag(tag),
    )
}

/**
 * 고르기 표시 — 동그라미 안 체크(직접 그린 벡터 · 시스템 아이콘 안 씀).
 *   고르면 동그라미가 채워지며 체크가 0.15초에 걸쳐 그려진다(Gmail 아바타 뒤집힘 자리).
 */
@Composable
internal fun NotiSelectCheck(selected: Boolean, modifier: Modifier = Modifier) {
    val p by animateFloatAsState(if (selected) 1f else 0f, tween(150), label = "notiCheck")
    val primary = MuyeonColors.primary
    val line = MuyeonColors.textSub.copy(alpha = 0.45f)
    Canvas(modifier.size(22.dp)) {
        val r = size.minDimension / 2
        drawCircle(line, r - 1.dp.toPx(), style = Stroke(1.5.dp.toPx()))
        if (p > 0f) {
            drawCircle(primary.copy(alpha = p), r)
            val path = Path().apply {
                moveTo(size.width * 0.28f, size.height * 0.52f)
                lineTo(size.width * 0.44f, size.height * 0.67f)
                lineTo(size.width * 0.73f, size.height * 0.36f)
            }
            clipRect(right = size.width * (0.28f + 0.45f * p)) {
                drawPath(path, Color.White, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/**
 * 처리 뒤 아래에 뜨는 띠 — "N개 읽음 · 실행취소". 아래에서 밀려 올라오고 사라질 때 내려간다.
 *   얼마나 떠 있을지는 부르는 쪽이 정한다(visible).
 */
@Composable
internal fun NotiUndoBar(visible: Boolean, text: String, onUndo: () -> Unit, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible, modifier,
        enter = slideInVertically(tween(220)) { it } + fadeIn(tween(220)),
        exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(180)),
    ) {
        Box(Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF2B2B2B)).padding(start = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text, fontFamily = customFontFamily, fontSize = 15.sp, color = Color.White, modifier = Modifier.weight(1f))
                Text(
                    stringResource(R.string.noti_undo),
                    fontFamily = customFontFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MuyeonColors.primary,
                    modifier = Modifier.clickable(onClick = onUndo).padding(horizontal = 18.dp, vertical = 14.dp).testTag("noti.undo"),
                )
            }
        }
    }
}
