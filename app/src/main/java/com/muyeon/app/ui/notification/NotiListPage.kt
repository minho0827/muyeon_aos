package com.muyeon.app.ui.notification

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.ListFilter
import com.muyeon.app.ui.common.ListFilterEmpty
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.components.EmptyView

/**
 * ★ 2026-12-14 알림 칩 한 장 — 장마다 목록·스크롤·당겨서 새로고침이 따로다(좌우로 넘겨도 그대로).
 *  4상태: 로딩(첫 장) · 목록 · 빈 목록(필터 있음/없음) · 실패(다시 시도).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NotiListPage(
    s: NotiListState,
    cat: String,
    listState: LazyListState,
    onRowClick: (AppNotification) -> Unit,
) {
    // 장이 보이게 됐는데(옆 장 포함) 아직 안 받았거나, 필터·새 알림으로 버려졌으면 받는다.
    val present = cat in s.pages
    LaunchedEffect(present) { if (!present) s.ensure(cat) }
    val p = s.page(cat)

    when {
        p.items.isEmpty() && p.loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
            CircularProgressIndicator(color = MuyeonColors.primary)
        }
        p.items.isEmpty() && p.failed -> Box(Modifier.fillMaxSize()) {
            EmptyView(
                stringResource(R.string.noti_list_failed),
                buttonText = stringResource(R.string.common_retry),
                onButton = { s.reload(cat) },
            )
        }
        p.items.isEmpty() && s.filter.isActive -> Box(Modifier.fillMaxSize()) {
            ListFilterEmpty({ s.applyFilter(ListFilter()) })
        }
        p.items.isEmpty() -> Box(Modifier.fillMaxSize()) {
            EmptyView(
                if (cat == NotiCategory.ALL) stringResource(R.string.notification_list_empty)
                else stringResource(
                    R.string.notification_list_empty_category,
                    s.chips.firstOrNull { it.key == cat }?.label ?: stringResource(R.string.notification_list_empty_kind),
                ),
                content = stringResource(R.string.notification_list_empty_desc),
            )
        }
        else -> PullToRefreshBox(
            isRefreshing = p.refreshing,
            onRefresh = { s.reload(cat, pull = true) },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(p.items, key = { _, n -> n.id }) { idx, n ->
                    // 들어오고·빠지고·자리 바뀜이 움직임으로 보이게(새 알림 = 위에서 밀려 내려옴).
                    NotificationRow(
                        n, isFresh = n.id in s.freshIds, onFreshShown = { s.freshIds = s.freshIds - n.id },
                        selecting = s.selecting, selected = n.id in s.selectedIds,
                        onLongClick = { if (!s.acting) s.selectedIds = s.selectedIds + n.id },
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(220),
                            placementSpec = tween(260, easing = FastOutSlowInEasing),
                            fadeOutSpec = tween(180),
                        ),
                    ) { onRowClick(n) }
                    // 마지막 행 → 다음 쪽(커서 = 마지막 id).
                    if (idx == p.items.lastIndex && !p.reachedEnd) LaunchedEffect(n.id) { s.loadMore(cat) }
                }
            }
        }
    }
}
