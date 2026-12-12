package com.muyeon.app.ui.chat.community

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.quote.QuoteAvatar
import com.muyeon.app.ui.quote.QuoteUi

/**
 * ★ 2026-12-04 커뮤니티 방 사람 얼굴 — iOS `CommunityAvatarView.swift`.
 *  익명은 동물 캐릭터(c1~c8, 시안 B 12-04 확정), 프로필은 회원 사진(없으면 첫 글자 — 기존 QuoteAvatar).
 *  방 표지는 주제 색 바탕 + 첫 글자(커버 사진이 있으면 사진).
 */

@DrawableRes
fun communityAvatarRes(key: String?): Int = when (CommunityAvatarKey.normalized(key)) {
    "c2" -> R.drawable.anon_c2
    "c3" -> R.drawable.anon_c3
    "c4" -> R.drawable.anon_c4
    "c5" -> R.drawable.anon_c5
    "c6" -> R.drawable.anon_c6
    "c7" -> R.drawable.anon_c7
    "c8" -> R.drawable.anon_c8
    else -> R.drawable.anon_c1
}

@Composable
fun CommunityAvatar(member: CommunityMember?, size: Dp = 40.dp, unknownName: String = "") {
    if (member != null && !member.isAnon) {
        QuoteAvatar(member.profileImage, member.name.ifBlank { unknownName }, size)
    } else {
        CommunityAnonFace(member?.avatar, size, Modifier.clip(CircleShape))
    }
}

/** 익명 캐릭터 한 개(입장 시트 고르기용). */
@Composable
fun CommunityAnonFace(key: String?, size: Dp = 40.dp, modifier: Modifier = Modifier) {
    Image(
        painterResource(communityAvatarRes(key)), contentDescription = null,
        contentScale = ContentScale.Fit, modifier = modifier.size(size),
    )
}

/** 방 표지 — 커버 사진, 없으면 주제 색 + 첫 글자. */
@Composable
fun CommunityRoomCover(name: String, topic: CommunityTopic, coverUrl: String?, size: Dp = 52.dp) {
    val shape = RoundedCornerShape(size * 0.3f)
    val color = communityTopicColor(topic)
    Box(
        Modifier.size(size).clip(shape).background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.trim().take(1), fontFamily = customFontFamily, fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.42f).sp, color = color,
        )
        val url = QuoteUi.imageUrl(coverUrl)
        if (url != null) {
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(size))
        }
    }
}

/** 주제별 표지 색 — 캐릭터 8색(시안 B)과 같은 값. */
fun communityTopicColor(t: CommunityTopic): Color = when (t) {
    CommunityTopic.BALLET -> Color(0xFFF06C8B)
    CommunityTopic.KOREAN -> Color(0xFFF58232)
    CommunityTopic.CONTEMPORARY -> Color(0xFF9B7BF0)
    CommunityTopic.STREET -> Color(0xFF5B9BF5)
    CommunityTopic.PILATES -> Color(0xFF1F9E8F)
    CommunityTopic.EXAM -> Color(0xFF2EC4B6)
    CommunityTopic.CONTEST -> Color(0xFFE0A800)
    CommunityTopic.STAGE -> Color(0xFF5CC46A)
    CommunityTopic.FREE -> Color(0xFF8E9AAF)
}

/** 작은 알약 꼬리표(주제·방장·나·참여 중). */
@Composable
fun CommunityTag(text: String, color: Color) {
    Text(
        text, fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 13.sp,
        color = color, maxLines = 1,
        modifier = Modifier.clip(CircleShape).background(color.copy(alpha = 0.12f)).padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/** 회색 꼬리표 색(가득 참·입장 방식·나). */
val CommunityTagGray: Color get() = MuyeonColors.textSub
