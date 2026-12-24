package com.muyeon.app.ui.bitconsult.room.items

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bitconsult.common.ConsultColors
import com.muyeon.app.ui.bitconsult.common.ConsultIcon
import com.muyeon.app.ui.bitconsult.common.KeepText
import com.muyeon.app.ui.bitconsult.common.consultText
import com.muyeon.app.ui.bitconsult.model.ConsultItem

/** 서버가 받은 내 말 — 오른쪽 주황, 하트 배지, 마지막 말이면 '방금 읽음'. */
@Composable
fun UserItemView(item: ConsultItem.User, maxWidth: Dp, justRead: Boolean) {
    MineColumn {
        Box {
            UserBubble(item.text, maxWidth, alpha = 1f)
            if (item.heart) HeartBadge(Modifier.align(Alignment.BottomStart))
        }
        if (justRead) StatusLine(stringResource(R.string.bitc_read))
    }
}

/** 보내는 중 — 흐린 말풍선. */
@Composable
fun SendingItemView(text: String, maxWidth: Dp) {
    MineColumn {
        UserBubble(text, maxWidth, alpha = SENDING_ALPHA)
        StatusLine(stringResource(R.string.bitc_sending))
    }
}

/** 전송 실패 — [다시 보내기]. */
@Composable
fun FailedItemView(text: String, maxWidth: Dp, enabled: Boolean, onResend: () -> Unit) {
    MineColumn {
        UserBubble(text, maxWidth, alpha = 1f)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.bitc_send_failed), style = consultText(11f, 14f, ConsultColors.failed))
            Text(
                stringResource(R.string.bitc_resend),
                style = consultText(11f, 14f, ConsultColors.failed, FontWeight.SemiBold).copy(textDecoration = TextDecoration.Underline),
                modifier = Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onResend).padding(start = 6.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            )
        }
    }
}

/** 마감된 요청 — 다시 보낼 수 없으니 안내만. */
@Composable
fun ClosedItemView(text: String, notice: String?, maxWidth: Dp) {
    MineColumn {
        UserBubble(text, maxWidth, alpha = 1f)
        StatusLine(notice ?: stringResource(R.string.bitc_send_failed))
    }
}

@Composable
private fun MineColumn(content: @Composable () -> Unit) =
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) { content() }

@Composable
private fun UserBubble(text: String, maxWidth: Dp, alpha: Float) {
    val shown by animateFloatAsState(alpha, tween(200), label = "sent")
    Box(
        Modifier.widthIn(max = maxWidth).graphicsLayer { this.alpha = shown }.clip(RoundedCornerShape(20.dp))
            .background(ConsultColors.orange).padding(horizontal = 16.dp, vertical = 12.dp),
    ) { KeepText(text, consultText(16f, 20f)) }
}

@Composable
private fun StatusLine(text: String) =
    KeepText(text, consultText(11f, 14f, ConsultColors.muted), modifier = Modifier.padding(top = 10.dp, end = 6.dp))

@Composable
private fun HeartBadge(modifier: Modifier) {
    Box(
        modifier.offset((-8).dp, 8.dp).shadow(3.dp, CircleShape).size(22.dp).background(ConsultColors.bg, CircleShape)
            .border(1.5.dp, ConsultColors.bg, CircleShape),
        contentAlignment = Alignment.Center,
    ) { ConsultIcon(R.drawable.ic_bitc_heart, 12.dp, ConsultColors.heart, stringResource(R.string.bitc_a11y_heart)) }
}

private const val SENDING_ALPHA = .55f
