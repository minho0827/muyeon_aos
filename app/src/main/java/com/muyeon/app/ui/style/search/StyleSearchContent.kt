package com.muyeon.app.ui.style.search

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.common_components.dialog.ContentAlignment
import com.muyeon.app.common_components.dialog.CustomDialog
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.style.components.styleThumb
import com.muyeon.app.ui.style.feed.StyleChipPageView
import com.muyeon.app.ui.style.feed.StylePageEmptyText
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.style.StyleCard
import com.muyeon.domain.model.style.StylePopularSearch

/*
 * ★ 2026-12-05 3차 검색 덮개의 아래 내용 — 검색어를 넣기 전엔 [StyleSearchHome](최근 검색어 · 지금 뜨는 스타일 · 인기 검색어 · 최근 본 스타일),
 *   검색하면 [StyleSearchResults](스타일 탭과 같은 칩 페이지 부품). 위 바는 스타일 탭 위 바가 검색 모드로 바뀐 것(StyleTopBar).
 */

/** 검색 결과 — 스타일 탭 칩 페이지와 같은 부품(뼈대·빈·오류·당겨서 새로 고침·이어 받기). */
@Composable
fun StyleSearchResults(
    state: StyleSearchUiState,
    gridState: LazyStaggeredGridState,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenPost: (Long) -> Unit,
    onAuthor: (Long) -> Unit,
    bottomPadding: Dp,
) {
    StyleChipPageView(
        page = state.results,
        gridState = gridState,
        empty = StylePageEmptyText(stringResource(R.string.style_search_empty), stringResource(R.string.style_search_empty_sub)),
        errorTitle = stringResource(R.string.style_search_failed),
        onRefresh = onRefresh,
        onRetry = onRetry,
        onLoadMore = onLoadMore,
        onOpen = onOpenPost,
        onAuthor = onAuthor,
        bottomPadding = bottomPadding,
    )
}

/** 검색 첫 화면 — 스크롤하면 키보드를 내린다. */
@Composable
fun StyleSearchHome(
    state: StyleSearchUiState,
    onQuery: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
    onClearViewed: () -> Unit,
    onOpenPost: (Long) -> Unit,
    bottomPadding: Dp,
) {
    val list = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    LaunchedEffect(list.isScrollInProgress) { if (list.isScrollInProgress) { keyboard?.hide(); focusManager.clearFocus() } }
    var askClear by remember { mutableStateOf(false) }
    LazyColumn(
        Modifier.fillMaxSize().background(AppColors.Surface).testTag("style.search.home"),
        state = list,
        contentPadding = PaddingValues(top = Dimensions.spacingS, bottom = bottomPadding),
    ) {
        item(key = "recent") {
            SectionHeader(stringResource(R.string.style_search_recent), action = stringResource(R.string.style_search_clear_all).takeIf { state.recent.isNotEmpty() }) { askClear = true }
            RecentQueries(state.recent, onQuery, onRemoveRecent)
        }
        item(key = "trending") {
            SectionHeader(stringResource(R.string.style_search_trending))
            Trending(state.trending, onOpenPost)
        }
        item(key = "popular") {
            SectionHeader(stringResource(R.string.style_search_popular), sub = popularBaseLabel(state.popular.baseAt)?.let { stringResource(R.string.style_search_popular_base, it) })
            PopularQueries(state.popular.items, state.popularLoading, onQuery)
        }
        item(key = "viewed") {
            SectionHeader(stringResource(R.string.style_search_viewed), action = stringResource(R.string.style_search_clear_all).takeIf { state.viewed.isNotEmpty() }, onAction = onClearViewed)
            RecentViewed(state.viewed, onOpenPost)
        }
    }
    CustomDialog(
        title = stringResource(R.string.style_search_clear_title),
        content = stringResource(R.string.style_search_clear_body),
        leftButtonText = stringResource(R.string.common_cancel),
        rightButtonText = stringResource(R.string.common_confirm),
        buttonCount = 2, alignment = ContentAlignment.Middle,
        onDismiss = { askClear = false }, onLeftButtonClick = { askClear = false },
        onRightButtonClick = { askClear = false; onClearRecent() }, showPopup = askClear,
    )
}

/** 섹션 머리 — 제목 굵게 · 오른쪽 회색 [지우기] 또는 기준 시각. 높이 고정. */
@Composable
private fun SectionHeader(title: String, action: String? = null, sub: String? = null, onAction: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = Dimensions.gutter, end = Dimensions.gutter, top = 20.dp, bottom = 10.dp).heightIn(min = 28.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = AppTypography.Section16.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold), color = AppColors.TextHead, modifier = Modifier.weight(1f), maxLines = 1)
        when {
            action != null -> Text(action, style = AppTypography.Body14, color = AppColors.TextHint, modifier = Modifier.clickable(onClick = onAction).padding(4.dp))
            sub != null -> Text(sub, style = AppTypography.Body14, color = AppColors.TextHint, maxLines = 1)
        }
    }
}

/** 최근 검색어 — 가로 알약(테두리 · 글자 15 · 오른쪽 x). 없으면 안내 한 줄(같은 높이). */
@Composable
private fun RecentQueries(items: List<String>, onQuery: (String) -> Unit, onRemove: (String) -> Unit) {
    Box(Modifier.fillMaxWidth().height(40.dp), contentAlignment = Alignment.CenterStart) {
        if (items.isEmpty()) {
            Text(stringResource(R.string.style_search_recent_empty), style = AppTypography.Body14, color = AppColors.TextHint, modifier = Modifier.padding(horizontal = Dimensions.gutter))
        } else {
            LazyRow(contentPadding = PaddingValues(horizontal = Dimensions.gutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items, key = { it }) { q ->
                    Row(
                        Modifier.height(40.dp).clip(CircleShape).border(BorderStroke(1.dp, AppColors.DividerStrong), CircleShape)
                            .clickable { onQuery(q) }.padding(start = 16.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(q, style = AppTypography.Body15, color = AppColors.TextBody, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 200.dp))
                        Box(Modifier.size(28.dp).clip(CircleShape).clickable { onRemove(q) }, contentAlignment = Alignment.Center) {
                            Icon(painterResource(R.drawable.ic_web_close), stringResource(R.string.style_search_remove_one, q), tint = AppColors.TextHint, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
    }
}


/** 지금 뜨는 스타일 — 동그란 표지 5개 + 아래 2줄 글. 없으면 안내 한 줄. */
@Composable
private fun Trending(cards: List<StyleCard>, onOpen: (Long) -> Unit) {
    if (cards.isEmpty()) {
        Text(stringResource(R.string.style_search_trending_empty), style = AppTypography.Body14, color = AppColors.TextHint,
            modifier = Modifier.padding(horizontal = Dimensions.gutter).height(40.dp))
        return
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(TRENDING_SLOTS) { i ->
            val c = cards.getOrNull(i)
            Column(
                Modifier.weight(1f).then(if (c != null) Modifier.clickable { onOpen(c.id) } else Modifier),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (c != null) {
                    RemoteImage(styleThumb(c.cover?.url), Modifier.fillMaxWidth().aspectRatio(1f).clip(CircleShape).background(AppColors.ImagePlaceholder))
                    Spacer(Modifier.height(8.dp))
                    Text(
                        c.bodyPreview.ifBlank { c.author.name.orEmpty() }, style = AppTypography.Sub13, color = AppColors.TextBody,
                        maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

private const val TRENDING_SLOTS = 5
private const val POPULAR_ROWS = 5

/** 인기 검색어 — 2열 × 5줄(왼쪽 1~5, 오른쪽 6~10). 못 받거나 비면 안내 한 줄. */
@Composable
private fun PopularQueries(items: List<StylePopularSearch>, loading: Boolean, onQuery: (String) -> Unit) {
    if (items.isEmpty()) {
        Box(Modifier.fillMaxWidth().height(40.dp).padding(horizontal = Dimensions.gutter), contentAlignment = Alignment.CenterStart) {
            if (!loading) Text(stringResource(R.string.style_search_popular_empty), style = AppTypography.Body14, color = AppColors.TextHint)
        }
        return
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(items.take(POPULAR_ROWS), items.drop(POPULAR_ROWS).take(POPULAR_ROWS)).forEach { col ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                col.forEach { p -> PopularRow(p, onQuery) }
            }
        }
    }
}

@Composable
private fun PopularRow(p: StylePopularSearch, onQuery: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(10.dp)).background(AppColors.SurfaceMuted)
            .clickable { onQuery(p.query) }.padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("${p.rank}", style = AppTypography.Body15.copy(fontWeight = FontWeight.Bold), color = AppColors.TextHead)
        Text(p.query, style = AppTypography.Body15, color = AppColors.TextBody, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        val change = p.change ?: 0
        when {
            p.isNew -> Text(stringResource(R.string.style_search_rank_new), style = AppTypography.Caption12.copy(fontWeight = FontWeight.Bold), color = AppColors.Danger)
            change > 0 -> Text(stringResource(R.string.style_search_rank_up, change), style = AppTypography.Caption12, color = AppColors.Danger)
            change < 0 -> Text(stringResource(R.string.style_search_rank_down, -change), style = AppTypography.Caption12, color = AppColors.NewDot)
        }
    }
}

/** 최근 본 스타일 — 가로 작은 사각 썸네일. 없으면 안내 한 줄. */
@Composable
private fun RecentViewed(items: List<StyleViewed>, onOpen: (Long) -> Unit) {
    Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.CenterStart) {
        if (items.isEmpty()) {
            Text(stringResource(R.string.style_search_viewed_empty), style = AppTypography.Body14, color = AppColors.TextHint, modifier = Modifier.padding(horizontal = Dimensions.gutter))
        } else {
            LazyRow(contentPadding = PaddingValues(horizontal = Dimensions.gutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items, key = { it.id }) { v ->
                    RemoteImage(
                        styleThumb(v.cover), Modifier.size(80.dp).clip(RoundedCornerShape(8.dp)).background(AppColors.ImagePlaceholder).clickable { onOpen(v.id) },
                    )
                }
            }
        }
    }
}

/** 인기 검색어 기준 시각 "12.05 13:00" — ISO 를 기기 시간대로. 읽지 못하거나 오래된 기기(API 26 아래)면 null(숨김). */
fun popularBaseLabel(iso: String?): String? {
    if (iso.isNullOrBlank() || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
    return runCatching {
        val t = java.time.OffsetDateTime.parse(iso).atZoneSameInstant(java.time.ZoneId.systemDefault())
        java.time.format.DateTimeFormatter.ofPattern("MM.dd HH:mm").format(t)
    }.getOrNull()
}
