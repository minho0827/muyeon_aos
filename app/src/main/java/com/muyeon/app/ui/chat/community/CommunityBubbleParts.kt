package com.muyeon.app.ui.chat.community

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.chat.ReactionChips
import com.muyeon.app.ui.chat.ReplyQuote
import com.muyeon.app.ui.chat.ReplyQuoteModel
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.quote.QuoteUi

/**
 * ★ 2026-12-05 PACERA 말풍선 부품(ChatMessageBubble) — 시스템 줄 · 답장 바/인용 · 반응 칩 · 안 읽은 수 · 원문 강조.
 */

/** 시스템 메시지(PACERA 73-87) — 가운데 회색 둥근 상자, 글 12, 안쪽 12·6, 바탕 회색 60%, 모서리 12, 위아래 8. 시각·읽음·길게 누르기 없음. */
@Composable
fun CommunitySystemRow(text: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), Alignment.Center) {
        Text(
            text, fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 17.sp, color = MuyeonColors.textSub, textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(12.dp)).background(MuyeonColors.groupedBg.copy(alpha = 0.6f).compositeOverWhite())
                .padding(horizontal = 12.dp, vertical = 6.dp).testTag("community.system"),
        )
    }
}

private fun Color.compositeOverWhite(): Color = Color(
    red = red * alpha + (1 - alpha), green = green * alpha + (1 - alpha), blue = blue * alpha + (1 - alpha), alpha = 1f,
)

/** 답장·알림 한 줄 문구. */
@Composable
fun communityReplyLabels() = CommunityReplyRules.Labels(
    photo = stringResource(R.string.community_msg_image),
    poll = stringResource(R.string.community_msg_poll),
    message = stringResource(R.string.community_msg_message),
)

/**
 * 입력창 위 답장 바 — 브랜드색 막대 2 · "OO님에게 답장" · 원문 한 줄 · ✕.
 */
@Composable
fun CommunityReplyBar(target: CommunityMessage, onCancel: () -> Unit) {
    val labels = communityReplyLabels()
    val name = target.sender?.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.community_unknown_member)
    Row(
        Modifier.fillMaxWidth().background(MuyeonColors.surface).padding(start = 14.dp, end = 4.dp, top = 8.dp)
            .height(androidx.compose.foundation.layout.IntrinsicSize.Min).testTag("community.replyBar"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(2.dp).fillMaxHeight().background(MuyeonColors.primary))
        Spacer(Modifier.width(8.dp))
        target.imageUrls.firstOrNull()?.let {
            AsyncImage(QuoteUi.imageUrl(it), null, contentScale = ContentScale.Crop, modifier = Modifier.size(32.dp).clip(RoundedCornerShape(4.dp)))
            Spacer(Modifier.width(6.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.community_reply_to, name), fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp, color = MuyeonColors.primary, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                CommunityReplyRules.snippet(target.type, target.content, labels), fontFamily = customFontFamily, fontSize = 12.sp,
                color = MuyeonColors.textSub, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Box(Modifier.size(36.dp).clickable(onClick = onCancel).testTag("community.replyBar.cancel"), Alignment.Center) {
            Icon(painterResource(R.drawable.ic_web_close), stringResource(R.string.community_reply_cancel), tint = MuyeonColors.textSub, modifier = Modifier.size(14.dp))
        }
    }
}

/** 말풍선 안 인용 상자(1:1 ReplyQuote 를 그대로 — PACERA 치수). 누르면 원문으로. */
@Composable
fun CommunityReplyQuote(reply: CommunityReplyRef, onMine: Boolean, onClick: (Int) -> Unit) {
    val labels = communityReplyLabels()
    ReplyQuote(
        ReplyQuoteModel(
            targetId = reply.id,
            senderName = reply.senderName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.community_unknown_member),
            snippet = CommunityReplyRules.snippet(reply.type, reply.content, labels),
            imageUrl = reply.firstImage.takeIf { reply.type == "IMAGE" },
        ),
        onMine = onMine, onClick = onClick,
    )
}

/** 반응 칩(1:1 ReactionChips 와 같은 모양) — 수만, 누른 사람은 보이지 않는다(익명 보호). 누르면 내 반응 켜고 끄기. */
@Composable
fun CommunityReactionChips(message: CommunityMessage, onToggle: (String) -> Unit) {
    if (message.reactions.isEmpty() || message.deleted) return
    Box(Modifier.testTag("community.reactions")) { ReactionChips(message.reactions, onClick = onToggle) }
}

/** 안 읽은 사람 수(PACERA readStatusView) — 10 SemiBold 브랜드색. 0 이면 자리만(투명). */
@Composable
fun CommunityUnreadCount(count: Int) {
    val label = if (count > 0) stringResource(R.string.community_unread_count, count) else ""
    Text(
        if (count > 0) count.toString() else "",
        fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, color = MuyeonColors.primary, maxLines = 1,
        modifier = Modifier.semantics { contentDescription = label }.testTag("community.unread"),
    )
}

/** 원문 강조 — [active] 가 켜지면 1.2초 동안 브랜드색이 떴다 사라진다(지연 없이 애니메이션 하나로). */
@Composable
fun Modifier.communityHighlight(active: Int): Modifier {
    val a = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active == 0) return@LaunchedEffect
        a.snapTo(0f)
        a.animateTo(0f, keyframes {
            durationMillis = 1200
            0.18f at 200
            0.18f at 900
        })
    }
    return this.background(MuyeonColors.primary.copy(alpha = a.value), RoundedCornerShape(12.dp))
}
