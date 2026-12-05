package com.muyeon.app.ui.chat

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.shopdm.ChatRoomOrigin

/**
 * ★ 2026-12-06 상대 사진 한 칸 — 브랜드 간판이면 브랜드 로고(흰 바탕 둥근 사각, StyleBrandLogo), 아니면 기존 동그란 사진(QuoteAvatar).
 *  브랜드인데 로고가 없으면 동그란 칸에 브랜드 이름 첫 글자.
 */
@Composable
fun ChatPartyAvatar(image: String?, name: String, size: androidx.compose.ui.unit.Dp, isBrand: Boolean, modifier: Modifier = Modifier) {
    if (isBrand && image != null) com.muyeon.app.ui.style.components.StyleBrandLogo(image, size, modifier)
    else com.muyeon.app.ui.quote.QuoteAvatar(image, name, size, modifier)
}

/**
 * ★ 2026-12-05 대화방 맨 위 상대 묶음(ChatRoomIntroHeader) — 위로 끝까지 올리면 보인다.
 *   사진 · 이름 · [프로필 보기] · 출처 줄 "스타일 글에서 시작된 대화예요 [글 보기]".
 */
@Composable
fun ChatRoomIntroHeader(
    name: String,
    image: String?,
    origin: ChatRoomOrigin?,
    /** ★ 12-06 브랜드 간판 방이면 로고 칸으로 그린다. */
    isBrand: Boolean = false,
    onOpenProfile: (() -> Unit)?,
    onOpenPost: ((Long) -> Unit)?,
) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp).testTag("chatRoomIntroHeader"), horizontalAlignment = Alignment.CenterHorizontally) {
        ChatPartyAvatar(image, name, 72.dp, isBrand)
        Spacer(Modifier.height(10.dp))
        Text(name, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = MuyeonColors.textHead, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (onOpenProfile != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.shopdm_intro_profile), fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                color = MuyeonColors.textHead,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFFEDEDF0)).clickable(onClick = onOpenProfile)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        if (origin?.isStyle == true) {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.shopdm_intro_origin_style), fontFamily = customFontFamily, fontSize = 12.sp, color = MuyeonColors.secondary)
                val pid = origin.postId
                if (pid != null && onOpenPost != null) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.shopdm_intro_view_post), fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp,
                        color = MuyeonColors.textHead,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { onOpenPost(pid) }.padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

/** 입력칸 위 안전 안내(ChatSafetyNotice) — 굵은 제목 한 줄 + 회색 두 줄, 오른쪽 위 [X]. 닫으면 방마다 기억한다. */
@Composable
fun ChatSafetyNotice(onClose: () -> Unit) {
    Box(Modifier.fillMaxWidth().background(MuyeonColors.surface).testTag("chatSafetyNotice")) {
        HorizontalDivider(color = MuyeonColors.border)
        Column(Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, top = 12.dp, bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                stringResource(R.string.shopdm_safety_title), fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                color = MuyeonColors.textHead, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                stringResource(R.string.shopdm_safety_body), fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 16.sp,
                color = MuyeonColors.textSub, textAlign = TextAlign.Center,
            )
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(4.dp).size(32.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Close, stringResource(R.string.shopdm_safety_close), tint = MuyeonColors.secondary, modifier = Modifier.size(16.dp))
        }
    }
}

/** 안전 안내를 닫은 방 — 기기에 방마다 기억한다. */
object ChatSafetyNoticePref {
    private const val PREFS = "chat_safety_notice"
    fun isClosed(ctx: Context, roomId: Int): Boolean = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("closed_$roomId", false)
    fun close(ctx: Context, roomId: Int) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("closed_$roomId", true).apply()
}

/** 요청 받은 방 — 입력칸 대신 안내 한 줄 + [수락]·[삭제]·[차단]. */
@Composable
fun ChatRequestActionBar(name: String, busy: Boolean, onAccept: () -> Unit, onDelete: () -> Unit, onBlock: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(MuyeonColors.surface).navigationBarsPadding().testTag("chatRequestBar")) {
        HorizontalDivider(color = MuyeonColors.border)
        Text(
            stringResource(R.string.shopdm_request_notice, name), fontFamily = customFontFamily, fontSize = 13.sp, lineHeight = 18.sp,
            color = MuyeonColors.textSub, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RequestButton(stringResource(R.string.shopdm_request_block), MuyeonColors.danger, filled = false, enabled = !busy, tag = "block", onClick = onBlock)
            RequestButton(stringResource(R.string.shopdm_request_delete), MuyeonColors.textHead, filled = false, enabled = !busy, tag = "delete", onClick = onDelete)
            RequestButton(stringResource(R.string.shopdm_request_accept), Color.White, filled = true, enabled = !busy, tag = "accept", onClick = onAccept)
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.RequestButton(
    label: String, color: Color, filled: Boolean, enabled: Boolean, tag: String, onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.weight(1f).height(44.dp).clip(shape)
            .then(if (filled) Modifier.background(MuyeonColors.primary) else Modifier.border(1.dp, MuyeonColors.border, shape))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("chatRequestBar.$tag"),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = if (enabled) color else color.copy(alpha = 0.5f))
    }
}
