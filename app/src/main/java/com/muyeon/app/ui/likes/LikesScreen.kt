package com.muyeon.app.ui.likes

import com.muyeon.app.ui.common.fadeAlpha

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.components.ChipOption
import com.muyeon.app.ui.components.ChipRow
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.components.HeartButton
import com.muyeon.app.ui.components.ListRow
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.components.ViewModeToggle
import com.muyeon.app.ui.likes.components.LikedBrandRow
import com.muyeon.app.ui.likes.components.LikedCard
import com.muyeon.app.ui.likes.components.LikedProductCard
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.scrap.LikedItem
import com.muyeon.domain.model.shop.shopGoUrl
import org.koin.androidx.compose.koinViewModel

/**
 * 찜/관심 — 웹 /likes. 누르면 그 상세(앱 화면이 있으면 앱 — [onOpenPath] 가 NativeRoutes 로 연다).
 *   찜이 없으면 빈 화면에 [둘러보기](→ 홈).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LikesScreen(onBack: () -> Unit, onOpenPath: (String) -> Unit, onOpenUrl: (String) -> Unit, onBrowse: () -> Unit, viewModel: LikesViewModel = koinViewModel()) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // rememberSaveable — 상세가 위에 쌓이면 이 화면은 컴포지션에서 빠져 remember 는 잊는다(찜을 풀고 와도 그대로 남던 것).
    val seen = rememberSaveable { java.util.concurrent.atomic.AtomicBoolean(false) }
    LifecycleResumeEffect(Unit) {
        // 상세에서 찜을 풀고 돌아왔을 수 있다 — 처음 한 번은 ViewModel 이 읽었다.
        if (seen.getAndSet(true)) viewModel.reload()
        onPauseOrDispose { }
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { e ->
            when (e) {
                LikesEvent.Removed -> Toast.makeText(context, R.string.common_scrap_removed, Toast.LENGTH_SHORT).show()
                is LikesEvent.Message -> Toast.makeText(context, e.text, Toast.LENGTH_SHORT).show()
                LikesEvent.LoginRequired -> com.muyeon.app.ui.auth.LoginActivity.start(context, "/likes")
            }
        }
    }
    val chips = viewModel.tabs.map { ChipOption(it, stringResource(LikesLabels.tab(it))) }
    val closed = stringResource(R.string.likes_closed)
    val withdrawn = stringResource(R.string.likes_withdrawn)
    val deleted = stringResource(R.string.likes_deleted_item)
    // ★ 12-11 관심 상품은 바로 쇼핑몰로(나가기 주소를 모르면 상품 상세).
    val open: (LikedItem) -> Unit = { i -> i.goUrl?.let { onOpenUrl(shopGoUrl(it, "saved")) } ?: LikesLabels.path(i)?.let(onOpenPath) }
    val columns = remember(s.items) { LikesLabels.gridColumns(s.items) }

    Column(Modifier.fillMaxSize().background(AppColors.Surface).navigationBarsPadding()) {
        MainTopBar(title = stringResource(R.string.likes_title), primary = false, onBack = onBack)
        PullToRefreshBox(s.isRefreshing, onRefresh = { viewModel.reload(pull = true) }, modifier = Modifier.fillMaxSize()) {
            LazyVerticalGrid(GridCells.Fixed(if (s.grid) 2 else 1), Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Dimensions.spacing3XL)) {
                item(key = "chips", span = { GridItemSpan(maxLineSpan) }) {
                    ChipRow(chips, s.tab, viewModel::selectTab, Modifier.padding(top = Dimensions.spacingM))
                }
                item(key = "toggle", span = { GridItemSpan(maxLineSpan) }) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingM), horizontalArrangement = Arrangement.End) {
                        ViewModeToggle(s.grid, viewModel::setGrid)
                    }
                }
                when {
                    s.isLoading -> Unit
                    s.errorMessage != null && s.items.isEmpty() -> item(key = "error", span = { GridItemSpan(maxLineSpan) }) {
                        EmptyView(stringResource(R.string.common_list_failed), content = s.errorMessage,
                            buttonText = stringResource(R.string.common_retry), onButton = { viewModel.reload() })
                    }
                    s.items.isEmpty() -> item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                        EmptyView(stringResource(R.string.likes_empty), content = stringResource(R.string.likes_empty_desc),
                            buttonText = stringResource(R.string.likes_browse), onButton = onBrowse)
                    }
                    // ★ 2026-12-07 관심 브랜드는 한 줄 전체(로고 원 줄), 관심 상품은 쇼핑 상품 카드. 좌우 칸은 gridColumns 로.
                    s.grid -> itemsIndexed(
                        s.items, key = { _, i -> "${i.targetType}-${i.targetId}" },
                        span = { _, i -> GridItemSpan(if (LikesLabels.fullSpan(i)) maxLineSpan else 1) },
                    ) { idx, i ->
                        val left = columns.getOrNull(idx) != 1
                        val cellPad = Modifier.padding(start = if (left) 20.dp else 5.dp, end = if (left) 5.dp else 20.dp, bottom = 22.dp)
                        when (i.targetType) {
                            "BRAND" -> LikedBrandRow(i, onOpen = { open(i) }, onUnlike = { viewModel.unlike(i) })
                            "SHOP_PRODUCT" -> LikedProductCard(i, onOpen = { open(i) }, onUnlike = { viewModel.unlike(i) }, modifier = cellPad)
                            else -> LikedCard(
                                title = i.title.ifBlank { deleted }, sub = i.region, corner = LikesLabels.corner(i, context),
                                image = i.image.takeUnless { i.withdrawn }, fallbackRes = fallback(i),
                                // ★ 2026-11-19 탈퇴한 강사·무용수는 '마감' 자리에 '탈퇴' 배지 + 흐리게
                                closedLabel = when { i.withdrawn -> withdrawn; i.closed -> closed; else -> null },
                                onClick = { open(i) }, onUnlike = { viewModel.unlike(i) },
                                modifier = cellPad.fadeAlpha(if (i.withdrawn) 0.5f else 1f),
                            )
                        }
                    }
                    else -> itemsIndexed(s.items, key = { _, i -> "${i.targetType}-${i.targetId}" }) { idx, i ->
                        if (i.targetType == "BRAND") LikedBrandRow(i, onOpen = { open(i) }, onUnlike = { viewModel.unlike(i) })
                        else ListRow(
                            title = i.title.ifBlank { deleted }, onClick = { open(i) },
                            sub = listOfNotNull(withdrawn.takeIf { i.withdrawn }, i.region, LikesLabels.corner(i, context).ifBlank { null }).joinToString(" · "),
                            thumbUrl = i.image.takeUnless { i.withdrawn }, thumbFallbackRes = fallback(i),
                            modifier = Modifier.fadeAlpha(if (i.withdrawn) 0.5f else 1f),
                            trailing = { HeartButton(true, { viewModel.unlike(i) }) },
                            showDivider = idx < s.items.lastIndex,
                        )
                    }
                }
            }
        }
    }
}

private fun fallback(i: LikedItem): Int = when (i.targetType) {
    "PERFORMANCE" -> R.drawable.img_noimage_performance
    "CASTING" -> R.drawable.stage_noimage_casting
    "TEACHER", "DANCER" -> R.drawable.img_noimage_teacher
    "JOB" -> com.muyeon.app.ui.recruit.RecruitLabels.jobThumb(null)
    "SUB" -> com.muyeon.app.ui.recruit.RecruitLabels.subThumb(null)
    else -> R.drawable.img_noimage
}
