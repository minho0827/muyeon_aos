package com.muyeon.app.ui.style.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.Avatar
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.style.StyleCard

/** 썸네일 주소 — 서버 약속대로 cover.url 뒤에 &variant=thumb(이미 붙어 있으면 그대로). */
fun styleThumb(url: String?): String? {
    if (url.isNullOrBlank()) return null
    // ★ 12-06 기기 안 사진(file://·content://)은 썸네일 변형이 없다
    if (url.startsWith("file:") || url.startsWith("content:")) return url
    if (url.contains("variant=")) return url
    return url + (if (url.contains('?')) "&" else "?") + "variant=thumb"
}

/**
 * ★ 2026-12-05 스타일 격자 카드 — PACERA StyleCard 를 무용연 토큰으로.
 *   표지(틀 비율 = StyleFrame) · 오른쪽 위 여러 장 · 왼쪽 위 태그 · 아래 작성자 사진·이름·좋아요 수.
 *   [compact] 는 상세 아래 작은 격자(작성자 줄 없음).
 */
@Composable
fun StyleCardView(
    card: StyleCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    /** ★ 12-05 작성자(사진·이름)를 누르면 상대 스타일 페이지 — null 이면 카드 전체가 상세(예전 그대로). */
    onAuthor: ((Long) -> Unit)? = null,
    /** ★ 12-05 3차 받은 사진이 0.2초 동안 부드럽게 나타난다(스타일 탭·검색 결과). */
    fadeIn: Boolean = false,
) {
    Column(modifier.clickable(onClick = onClick), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(StyleFrame.card(card.cover))
                .clip(RoundedCornerShape(if (compact) 8.dp else 14.dp)).background(AppColors.ImagePlaceholder),
        ) {
            RemoteImage(styleThumb(card.cover?.url), Modifier.fillMaxSize(), crossfadeMillis = if (fadeIn) PHOTO_FADE_MS else 0)
            if (card.photoCount > 1) {
                Icon(
                    Icons.Outlined.Collections, stringResource(R.string.style_photos_many), tint = Color.White,
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(if (compact) 16.dp else 20.dp),
                )
            }
            if (card.tagCount > 0) {
                Icon(
                    Icons.Filled.LocalOffer, stringResource(R.string.style_has_tags), tint = Color.White,
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp).size(if (compact) 14.dp else 18.dp),
                )
            }
            // ★ 12-06 왼쪽 아래 — 숨김 표시 위에 체형 이름표 "172cm/78kg"(참고 영상 격자 카드와 같은 자리)
            Column(Modifier.align(Alignment.BottomStart).padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                card.bodyLabel?.let { StyleBodyBadge(it) }
                if (card.status == "HIDDEN") {
                    Text(
                        stringResource(R.string.style_hidden_badge), style = AppTypography.Pill11, color = Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
        if (!compact) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 2.dp)) {
                // ★ 12-05 사진은 상세, 작성자 줄(아바타·이름)은 상대 스타일 페이지 — 안쪽 clickable 이 먼저 받는다.
                val authorId = card.author.id
                val toAuthor = if (onAuthor != null && authorId != null) Modifier.clickable { onAuthor(authorId) } else Modifier
                Row(Modifier.weight(1f)) {
                    // 누르는 자리는 사진·이름 폭만큼(빈 곳은 카드 = 상세)
                    Row(toAuthor, verticalAlignment = Alignment.CenterVertically) {
                        Avatar(card.author.image, 22.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            card.author.name.orEmpty(), style = AppTypography.Sub13, color = AppColors.TextHead,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
                Icon(
                    if (card.likedByMe) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, null,
                    tint = if (card.likedByMe) AppColors.Primary else AppColors.TextHint, modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(3.dp))
                Text("${card.likeCount}", style = AppTypography.Caption12, color = AppColors.TextHint)
            }
            // ★ 12-06 제목이 있으면 본문 위(굵게) · ★ 12-10 두 줄까지
            card.title?.let {
                Text(it, style = AppTypography.Sub13SemiBold, color = AppColors.TextHead, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 2.dp).testTag("style.card.title"))
            }
            if (card.bodyPreview.isNotBlank()) {
                Text(
                    card.bodyPreview, style = AppTypography.Sub13, color = AppColors.TextBody, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 2.dp),
                )
            }
        }
    }
}

/** ★ 12-05 3차 사진 나타나기(투명 → 보임) 시간. */
const val PHOTO_FADE_MS = 200
