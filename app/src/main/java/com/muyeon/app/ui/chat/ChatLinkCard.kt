package com.muyeon.app.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.shopdm.ChatLinkCardContent

/** 카드 폭 — 글 말풍선 최대 폭(260)보다 조금 좁게. */
const val CHAT_LINK_CARD_WIDTH_DP = 240

/**
 * ★ 2026-12-05 상품 링크 카드(LINK_CARD) — 위에 사진(가로 꽉, 4:3), 제목 1줄, 지구 아이콘 + 도메인, 모서리 16.
 *   누르면 [onOpen](나가기 주소 · 글 번호 · 태그 번호) → 앱 안 브라우저(출처가 있으면 글쓴이 줄도 다시 보인다).
 *   길게 누르면 다른 말풍선과 같은 메뉴. 파싱에 실패한 카드는 부르는 쪽이 글로 보여 준다.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatLinkCard(
    card: ChatLinkCardContent,
    onOpen: (ChatLinkCardContent) -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    val desc = stringResource(R.string.shopdm_link_card_desc, card.title ?: card.domain)
    val openLabel = stringResource(R.string.shopdm_link_open)
    Column(
        modifier
            .width(CHAT_LINK_CARD_WIDTH_DP.dp)
            .clip(shape)
            .background(Color(0xFFF2F2F7))
            .combinedClickable(onClickLabel = openLabel, onClick = { onOpen(card) }, onLongClick = onLongPress)
            .semantics { contentDescription = desc }
            .testTag("chatLinkCard"),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f).background(MuyeonColors.placeholder), contentAlignment = Alignment.Center) {
            if (card.image != null) {
                AsyncImage(
                    com.muyeon.app.ui.quote.QuoteUi.imageUrl(card.image), null, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    placeholder = com.muyeon.app.ui.components.imageLoadingPainter(),
                )
            } else {
                Icon(Icons.Outlined.Language, null, tint = MuyeonColors.chevron, modifier = Modifier.size(36.dp))
            }
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                card.title ?: card.domain, fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp,
                color = MuyeonColors.textHead, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Language, null, tint = MuyeonColors.secondary, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    card.domain, fontFamily = customFontFamily, fontSize = 12.sp, color = MuyeonColors.secondary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
