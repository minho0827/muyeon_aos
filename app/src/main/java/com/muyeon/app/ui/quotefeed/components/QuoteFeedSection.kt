package com.muyeon.app.ui.quotefeed.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.home.components.HomeSectionHeader
import com.muyeon.domain.model.quotefeed.QuoteFeedItem

/**
 * 홈 [레슨] '레슨을 찾는 회원들' — 레슨 섹션([com.muyeon.app.ui.home.components.LessonSection])과 같은 머리·간격·카드 폭(150) 가로 줄.
 *   비면 그리지 않는다(비회원은 서버 공개 목록이 없어 늘 빈다).
 *
 * @param sentOf 이미 제안을 보낸 요청인지(강사·학원 활동 중일 때만 의미)
 */
@Composable
fun QuoteFeedSection(
    items: List<QuoteFeedItem>,
    sentOf: (QuoteFeedItem) -> Boolean,
    onOpen: (QuoteFeedItem) -> Unit,
    onAll: () -> Unit,
    modifier: Modifier = Modifier,
    /** 강사 · 학원(견적을 보낼 수 있는 회원) — 새 카드 버튼 글이 [견적 보내기]. */
    pro: Boolean = false,
) {
    if (items.isEmpty()) return
    val now = androidx.compose.runtime.remember(items) { System.currentTimeMillis() }
    Column(modifier.fillMaxWidth().padding(top = 28.dp)) {
        HomeSectionHeader(stringResource(R.string.quote_feed_title), stringResource(R.string.quote_feed_desc), onAll)
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items, key = { it.id }) { q ->
                val card = q.card
                if (card != null) {
                    // ★ 2026-12-18 새 목록과 같은 카드(채용 공고 카드 뼈대 · 전공 색 + 물결). 숨기기 버튼은 없다(웹 홈과 같다).
                    val sent = card.mySent || sentOf(q)
                    // iOS QuoteFeedSection 과 같은 글 — 내 요청 · 비회원/일반 회원은 '요청 보기', 강사 · 학원은 카드 기본 글([견적 보내기] · [보낸 견적]).
                    val label = when {
                        q.isMine -> stringResource(R.string.reqlist_home_mine)
                        !pro -> stringResource(R.string.reqlist_home_view)
                        else -> null
                    }
                    val open = { _: com.muyeon.domain.model.reqlist.ReqListItem -> onOpen(q) }
                    com.muyeon.app.ui.reqlist.components.ReqJobCard(
                        card.copy(mySent = sent), now, big = false, hiddenList = false,
                        actions = com.muyeon.app.ui.reqlist.components.ReqCardActions(open, open, {}, {}),
                        modifier = Modifier.width(HOME_CARD_W), showHide = false, label = label,
                    )
                } else {
                    QuoteFeedCard(q, sentOf(q), onClick = { onOpen(q) }, modifier = Modifier.width(150.dp))
                }
            }
        }
    }
}

/** 홈 가로 줄 새 카드 폭 — 목록 2열 카드보다 조금 넓게(웹 홈과 같은 비율). */
private val HOME_CARD_W = 200.dp
