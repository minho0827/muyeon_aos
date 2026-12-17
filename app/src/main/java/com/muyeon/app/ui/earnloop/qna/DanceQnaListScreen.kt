package com.muyeon.app.ui.earnloop.qna

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.components.ChipOption
import com.muyeon.app.ui.components.ChipRow
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.components.MdButton
import com.muyeon.app.ui.earnloop.QnaFilter
import com.muyeon.app.ui.earnloop.QnaQuestionItem
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.app.ui.points.components.PointsEmpty
import com.muyeon.app.ui.points.components.PointsError
import com.muyeon.app.ui.points.components.PointsLoading
import com.muyeon.app.ui.quote.QuoteUi
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/**
 * ★ 2026-12-17 무용 질문 목록 — 칩(전체 · 답변 대기 · 채택 완료 · 내 질문) + 좌우 밀기(같이 움직임) · 당겨서 새로 고침 · 더 보기 · [질문 올리기].
 *   기능이 꺼져 있으면(404 DANCE_QNA_OFF) 빈 화면 안내 하나.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DanceQnaListScreen(vm: DanceQnaListViewModel, onBack: () -> Unit, onOpen: (Int) -> Unit, onWrite: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    val filters = QnaFilter.entries
    val pager = rememberPagerState(initialPage = s.filter.ordinal) { filters.size }
    val onSelect by rememberUpdatedState(vm::select)
    LaunchedEffect(s.filter) { if (pager.currentPage != s.filter.ordinal) pager.animateScrollToPage(s.filter.ordinal) }
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { onSelect(filters[it]) } }
    Column(Modifier.fillMaxSize().background(AppColors.Surface).navigationBarsPadding().testTag("qna.list")) {
        MainTopBar(title = stringResource(R.string.qna_title), primary = false, onBack = onBack)
        if (s.off) {
            PointsEmpty(stringResource(R.string.qna_off))
            return@Column
        }
        ChipRow(
            options = filters.map { ChipOption(it.code, stringResource(filterLabel(it))) }, selected = s.filter.code,
            onSelect = { c -> vm.select(filters.first { it.code == c }) }, modifier = Modifier.padding(vertical = Dimensions.spacingS),
        )
        HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth().weight(1f), key = { filters[it].code }) { page ->
            val f = filters[page]
            LaunchedEffect(f) { vm.ensure(f) }
            PullToRefreshBox(isRefreshing = s.refreshing && s.filter == f, onRefresh = vm::refresh, modifier = Modifier.fillMaxSize()) {
                when (val p = s.pages[f] ?: PointsUiState.Loading) {
                    PointsUiState.Loading -> PointsLoading(header = false, rows = 5)
                    PointsUiState.Empty -> PointsEmpty(stringResource(if (f == QnaFilter.MINE) R.string.qna_empty_mine else R.string.qna_empty))
                    is PointsUiState.Error -> PointsError(stringResource(R.string.qna_error), p.message, { vm.retry(f) })
                    is PointsUiState.Content -> QnaListContent(p.data, onOpen, { vm.loadMore(f) })
                }
            }
        }
        MdButton(stringResource(R.string.qna_write), onWrite, Modifier.padding(Dimensions.gutter), tag = "qna.write")
    }
}

private fun filterLabel(f: QnaFilter) = when (f) {
    QnaFilter.ALL -> R.string.qna_filter_all
    QnaFilter.OPEN -> R.string.qna_filter_open
    QnaFilter.ADOPTED -> R.string.qna_filter_adopted
    QnaFilter.MINE -> R.string.qna_filter_mine
}

@Composable
private fun QnaListContent(list: QnaList, onOpen: (Int) -> Unit, onMore: () -> Unit) {
    // 칸마다 스크롤 자리는 칸 화면이 들고 있다(상세에 다녀와도 그대로).
    val listState = rememberLazyListState()
    LazyColumn(Modifier.fillMaxSize().testTag("qna.items"), state = listState) {
        items(list.items, key = { it.id }) { q ->
            QnaRow(q) { onOpen(q.id) }
            HorizontalDivider(thickness = 1.dp, color = AppColors.Divider)
        }
        if (list.nextCursor != null) item(key = "more") {
            LaunchedEffect(list.items.size) { onMore() }
            Box(Modifier.fillMaxWidth().padding(Dimensions.spacingL), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.qna_more), style = AppTypography.Sub13, color = AppColors.TextHint)
            }
        }
    }
}

@Composable
private fun QnaRow(q: QnaQuestionItem, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingM).testTag("qna.row.${q.id}"),
        verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingXS)) {
            qnaGenreLabel(q.genre)?.let { QnaPill(it, MuyeonTone.OR50, MuyeonTone.OR800) }
            QnaStatusPill(q.status)
        }
        Text(q.title, style = AppTypography.CardTitle16, color = AppColors.TextHead, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (q.preview.isNotBlank()) Text(q.preview, style = AppTypography.Sub13, color = AppColors.TextSub, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            listOf(stringResource(R.string.qna_answers, q.answerCount), q.author.name, QuoteUi.relativeTime(q.createdAt)).filter { it.isNotBlank() }.joinToString(" · "),
            style = AppTypography.Caption12, color = AppColors.TextHint, maxLines = 1,
        )
    }
}
