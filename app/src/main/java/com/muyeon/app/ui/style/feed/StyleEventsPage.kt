package com.muyeon.app.ui.style.feed

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.gift.GiftRules
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.gift.GiftEventCard
import com.muyeon.domain.model.gift.GiftEventCardState

/*
 * ★ 2026-12-09 스타일 탭 '이벤트' 칩 페이지 — 글 목록 대신 이벤트 카드(한 줄에 하나).
 *   상태 4가지를 따로 된 부품으로: [StyleEventsSkeleton](로딩) · [StyleEventsList](내용) · [StylePageEmpty](빈 화면) · [StylePageError](오류).
 *   카드: 그림(1000:620, 카드용으로 자른 공지 그림) + 이름 + 기간 + 상태(진행 중 · 준비 중 · 종료). 누르면 이벤트 주소.
 */

/** 카드 그림 비율(가로/세로) — 웹 public/images/events 의 카드 그림 1000×620. */
/** ★ 12-09 세로형 4:5(글 카드와 같은 결) — 웹 .style-event-img 125%. */
private const val CARD_RATIO = 4f / 5f
private val ListSide = 16.dp
private val CardGap = 20.dp
private val ColumnGap = 12.dp
private val ImageShape = RoundedCornerShape(12.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StyleEventsPageView(
    state: StyleEventsPageState,
    listState: LazyListState,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onOpen: (GiftEventCard) -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = onRefresh, modifier = modifier.fillMaxSize()) {
        when (val ui = state.ui) {
            StyleEventsUiState.Loading -> StyleEventsSkeleton(bottomPadding)
            is StyleEventsUiState.Content -> StyleEventsList(ui.items, listState, onOpen, bottomPadding)
            StyleEventsUiState.Empty -> StylePageEmpty(StylePageEmptyText(stringResource(R.string.style_events_empty)))
            is StyleEventsUiState.Error -> StylePageError(stringResource(R.string.style_events_failed), null, onRetry)
        }
    }
}

/** 내용 — ★ 12-09 스타일 피드처럼 한 줄에 2장(절반 폭). 홀수면 오른쪽 칸은 비운다. */
@Composable
fun StyleEventsList(items: List<GiftEventCard>, listState: LazyListState, onOpen: (GiftEventCard) -> Unit, bottomPadding: Dp) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().testTag("style.events.list"),
        contentPadding = PaddingValues(start = ListSide, end = ListSide, top = 12.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(CardGap),
    ) {
        items(items.chunked(2), key = { row -> row.joinToString("|") { it.code } }) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(ColumnGap)) {
                row.forEach { card -> StyleEventCard(card, onClick = { onOpen(card) }, modifier = Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** 카드 — 그림 + 이름 + 기간 + 상태. 종료는 그림을 흐리게. */
@Composable
fun StyleEventCard(card: GiftEventCard, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val stateText = stringResource(stateRes(card.state))
    val a11y = "${card.title} · $stateText"
    Column(
        modifier.fillMaxWidth().clickable(onClick = onClick).semantics { contentDescription = a11y }.testTag("style.event.${card.code}"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(CARD_RATIO).clip(ImageShape).background(AppColors.ImagePlaceholder)) {
            RemoteImage(
                url = card.imageUrl,
                modifier = Modifier.fillMaxSize().fadeAlpha(if (card.state == GiftEventCardState.ENDED) 0.5f else 1f),
                contentScale = ContentScale.Crop,
                crossfadeMillis = 200,
            )
        }
        Text(
            card.title, style = AppTypography.Body14SemiBold, color = AppColors.TextHead,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp),
        )
        // 절반 폭이라 기간과 상태를 두 줄로(기간이 잘리지 않게).
        Column(Modifier.padding(horizontal = 2.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            GiftRules.period(card.startsAtIso, card.endsAtIso)?.let { p ->
                Text(stringResource(R.string.gift_card_period, p.start, p.end), style = AppTypography.Sub13, color = AppColors.TextSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            StyleEventStatePill(card.state, stateText)
        }
    }
}

/** 상태 알약 — 진행 중은 주황, 준비 중 · 종료는 회색. */
@Composable
private fun StyleEventStatePill(state: GiftEventCardState, text: String) {
    val on = state == GiftEventCardState.PROGRESS
    Text(
        text,
        style = AppTypography.Badge12,
        color = when (state) {
            GiftEventCardState.PROGRESS -> AppColors.Primary
            GiftEventCardState.OFF -> AppColors.TextSub
            GiftEventCardState.ENDED -> AppColors.TextHint
        },
        maxLines = 1,
        modifier = Modifier.clip(CircleShape).background(if (on) AppColors.PrimaryTint else AppColors.SurfaceMuted).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

private fun stateRes(s: GiftEventCardState): Int = when (s) {
    GiftEventCardState.PROGRESS -> R.string.style_event_state_progress
    GiftEventCardState.OFF -> R.string.style_event_state_off
    GiftEventCardState.ENDED -> R.string.style_event_state_ended
}

/** 로딩 — 카드 자리 2장(회색 그림 + 줄 2개). 스크롤 없음. */
@Composable
fun StyleEventsSkeleton(bottomPadding: Dp) {
    val a11y = stringResource(R.string.style_events_loading)
    Column(
        Modifier.fillMaxSize().padding(start = ListSide, end = ListSide, top = 12.dp, bottom = bottomPadding).semantics { contentDescription = a11y },
        verticalArrangement = Arrangement.spacedBy(CardGap),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(ColumnGap)) { repeat(2) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth().aspectRatio(CARD_RATIO).clip(ImageShape).background(AppColors.ImagePlaceholder))
                Box(Modifier.fillMaxWidth(0.6f).height(14.dp).clip(RoundedCornerShape(4.dp)).background(AppColors.Placeholder))
                Box(Modifier.fillMaxWidth(0.4f).height(12.dp).clip(RoundedCornerShape(4.dp)).background(AppColors.Placeholder))
            }
        } }
    }
}
