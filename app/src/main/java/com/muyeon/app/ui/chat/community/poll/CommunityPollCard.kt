package com.muyeon.app.ui.chat.community.poll

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors

/**
 * ★ 2026-12-05 투표 카드 말풍선(PACERA ChatPollCard) — 아이콘 · 제목 · 여러 개 고르기 · 번호 항목(최대 5, 내 표 ✓) · [투표하러 가기].
 *  폭은 채팅 줄이 정한다(최대 260). 누르면 상세. 투표 정보가 아직 없으면(옛 서버) 제목 자리에 "투표"만.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CommunityPollCard(poll: CommunityPoll?, onOpen: () -> Unit, onLongPress: () -> Unit) {
    Column(
        Modifier.widthIn(max = 260.dp).clip(RoundedCornerShape(18.dp)).background(MuyeonColors.surface)
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress).testTag("community.pollCard"),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(painterResource(R.drawable.ic_chat_poll), null, tint = MuyeonColors.primary, modifier = Modifier.size(26.dp))
            Text(
                poll?.question?.ifBlank { null } ?: stringResource(R.string.community_poll_title),
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = MuyeonColors.textHead,
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (poll?.multiple == true) {
                Text(stringResource(R.string.community_poll_multiple), fontFamily = customFontFamily, fontSize = 13.sp, color = MuyeonColors.textSub)
            }
        }
        if (poll != null && poll.options.isNotEmpty()) {
            HorizontalDivider(color = MuyeonColors.border)
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                poll.options.take(CommunityPollRules.CARD_SHOWN).forEachIndexed { i, o ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("${i + 1}", fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = MuyeonColors.hint, modifier = Modifier.width(16.dp))
                        Text(
                            pollOptionLabel(o, poll.kind, long = false), fontFamily = customFontFamily, fontSize = 15.sp, color = MuyeonColors.textHead,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                        )
                        // 내 표 표시는 늘 자리를 잡고 투명도만(말줄임이 바뀌지 않게).
                        Text(
                            "✓", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MuyeonColors.primary,
                            modifier = Modifier.fadeAlpha(if (o.id in poll.myOptionIds) 1f else 0f),
                        )
                    }
                }
                if (poll.options.size > CommunityPollRules.CARD_SHOWN) {
                    Text(
                        stringResource(R.string.community_poll_card_more, poll.options.size - CommunityPollRules.CARD_SHOWN),
                        fontFamily = customFontFamily, fontSize = 13.sp, color = MuyeonColors.hint,
                    )
                }
            }
        }
        Box(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp).height(44.dp)
                .clip(RoundedCornerShape(10.dp)).background(MuyeonColors.groupedBg),
            Alignment.Center,
        ) {
            Text(
                stringResource(if (poll?.closed == true) R.string.community_poll_closed_button else R.string.community_poll_card_go),
                fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                color = if (poll?.closed == true) MuyeonColors.hint else MuyeonColors.textHead,
            )
        }
    }
}

/** 항목 이름 — 날짜 투표면 날짜 글("2026년 12월 5일 (토)"), 아니면 글. */
fun pollOptionLabel(o: CommunityPollOption, kind: CommunityPollKind, long: Boolean = true): String = when (kind) {
    CommunityPollKind.DATE -> pollDayLabel(o.date, long) ?: o.text
    else -> o.text
}

/** YYYY-MM-DD → 기기 언어 날짜(길게 = 요일 전부, 짧게 = 요일 한 글자). */
fun pollDayLabel(key: String?, long: Boolean = true): String? {
    // minSdk 24 — java.time 대신 SimpleDateFormat.
    val d = CommunityPollDates.parseDay(key) ?: return null
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(java.util.Locale.getDefault(), if (long) "yMMMMdEEEE" else "yMMMdEEE")
    return java.text.SimpleDateFormat(pattern, java.util.Locale.getDefault()).format(d)
}
