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
                QuoteFeedReqCard(q, sentOf(q), pro, now, onOpen = { onOpen(q) }, modifier = Modifier.width(HOME_CARD_W), oldWidth = 150.dp)
            }
        }
    }
}

/**
 * ★ 2026-12-19 '레슨을 찾는 회원' 카드 한 장 — 홈 가로 줄과 전체보기(일반 회원 · 비회원 [QuoteFeedScreen])가 같이 쓴다.
 *   새 목록 카드([com.muyeon.app.ui.reqlist.components.ReqJobCard]) · 숨기기 없음. 서버가 새 카드 칸을 안 주면(예전 서버) 예전 카드.
 *   버튼 글 — 내 요청 '내 요청 보기' · 일반 회원/비회원 '요청 보기' · 강사 · 학원은 카드 기본 글([견적 보내기] · [보낸 견적]).
 *
 * @param sent 이미 제안을 보낸 요청인지(강사 · 학원만 의미)
 * @param big 한 줄에 한 장(넓은 카드 — 위 색 칸 2:1)
 * @param oldWidth 예전 카드로 그릴 때 폭(홈 가로 줄은 150 고정, 전체보기는 칸에 맞춤 = null)
 */
@Composable
fun QuoteFeedReqCard(
    q: QuoteFeedItem,
    sent: Boolean,
    pro: Boolean,
    now: Long,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    big: Boolean = false,
    oldWidth: androidx.compose.ui.unit.Dp? = null,
    /** ★ 12-19 줄 보기(강사 목록 '줄' 카드와 같은 모양). */
    compact: Boolean = false,
) {
    val card = q.card
    if (card == null) {
        QuoteFeedCard(q, sent, onClick = onOpen, modifier = if (oldWidth != null) Modifier.width(oldWidth) else modifier)
        return
    }
    val label = when (quoteFeedButton(q, pro)) {
        QuoteFeedButton.MINE -> stringResource(R.string.reqlist_home_mine)
        QuoteFeedButton.VIEW -> stringResource(R.string.reqlist_home_view)
        QuoteFeedButton.CARD_DEFAULT -> null
    }
    val open = { _: com.muyeon.domain.model.reqlist.ReqListItem -> onOpen() }
    if (compact) {
        com.muyeon.app.ui.reqlist.components.ReqCompactCard(
            card.copy(mySent = card.mySent || sent), now, hiddenList = false,
            actions = com.muyeon.app.ui.reqlist.components.ReqCardActions(open, open, {}, {}), modifier = modifier, showHide = false,
        )
        return
    }
    com.muyeon.app.ui.reqlist.components.ReqJobCard(
        card.copy(mySent = card.mySent || sent), now, big = big, hiddenList = false,
        actions = com.muyeon.app.ui.reqlist.components.ReqCardActions(open, open, {}, {}),
        modifier = modifier, showHide = false, label = label,
    )
}

/** 새 카드 버튼 글 종류 — 화면 밖에서 시험할 수 있게 고른 것만 돌려준다. */
enum class QuoteFeedButton { MINE, VIEW, CARD_DEFAULT }

/** 내 요청 → MINE · 일반 회원/비회원 → VIEW('요청 보기') · 강사 · 학원 → 카드 기본 글. */
fun quoteFeedButton(q: QuoteFeedItem, pro: Boolean): QuoteFeedButton = when {
    q.isMine -> QuoteFeedButton.MINE
    !pro -> QuoteFeedButton.VIEW
    else -> QuoteFeedButton.CARD_DEFAULT
}

/** 홈 가로 줄 새 카드 폭 — 목록 2열 카드보다 조금 넓게(웹 홈과 같은 비율). */
private val HOME_CARD_W = 200.dp
