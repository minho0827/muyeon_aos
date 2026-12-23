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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.muyeon.app.ui.components.ReportSheet
import com.muyeon.app.ui.likes.components.LikedVideoCard
import com.muyeon.app.ui.likes.components.LikedVideoRow
import com.muyeon.app.ui.portfolio.PlayItem
import com.muyeon.app.ui.portfolio.PortfolioVideoApi
import com.muyeon.app.ui.portfolio.VideoPlayerActions
import com.muyeon.app.ui.portfolio.VideoPlayerScreen
import com.muyeon.app.ui.portfolio.profileShareUrl
import com.muyeon.app.ui.quote.LessonInquiry
import com.muyeon.app.ui.resume.RecruitMode
import com.muyeon.app.ui.style.components.StyleShare
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.video.VideoScrap
import com.muyeon.domain.usecase.safety.ReportUseCase
import kotlinx.coroutines.launch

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
    // ★ 2026-12-23 찜한 영상 재생 — 여는 순간의 목록을 붙잡아 둔다(재생 중 찜을 풀어도 화면이 밀리지 않게).
    var play by remember { mutableStateOf<Pair<List<VideoScrap>, Int>?>(null) }
    val hiddenText = stringResource(R.string.likes_video_hidden)
    val openVideo: (VideoScrap) -> Unit = { v ->
        if (v.hidden || v.video == null) Toast.makeText(context, hiddenText, Toast.LENGTH_SHORT).show()
        else s.videos.filter { !it.hidden && it.video != null }.let { l -> play = l to l.indexOf(v) }
    }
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
                    s.errorMessage != null && s.items.isEmpty() && s.videos.isEmpty() -> item(key = "error", span = { GridItemSpan(maxLineSpan) }) {
                        EmptyView(stringResource(R.string.common_list_failed), content = s.errorMessage,
                            buttonText = stringResource(R.string.common_retry), onButton = { viewModel.reload() })
                    }
                    s.videos.isNotEmpty() && s.grid -> itemsIndexed(s.videos, key = { _, v -> "VIDEO-${v.ownerId}-${v.videoId}" }) { idx, v ->
                        val left = idx % 2 == 0
                        LikedVideoCard(
                            v.video, v.video?.posterUrl.orEmpty(), v.ownerName, v.genre, v.region, v.hidden,
                            onClick = { openVideo(v) }, onUnlike = { viewModel.unlikeVideo(v) },
                            modifier = Modifier.padding(start = if (left) 20.dp else 5.dp, end = if (left) 5.dp else 20.dp, bottom = 22.dp),
                        )
                    }
                    s.videos.isNotEmpty() -> itemsIndexed(s.videos, key = { _, v -> "VIDEO-${v.ownerId}-${v.videoId}" }) { _, v ->
                        LikedVideoRow(v.video, v.ownerName, v.genre, v.region, v.hidden, onClick = { openVideo(v) }, onUnlike = { viewModel.unlikeVideo(v) })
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
    play?.let { (list, start) ->
        LikedVideoPlayer(
            list, start, onClose = { play = null; viewModel.reload() },
            onOpenProfile = { v -> play = null; onOpenPath(if (v.ownerRole == "DANCER") "/dancers/${v.ownerId}" else "/teachers/${v.ownerId}") },
        )
    }
}

private fun videoSub(v: VideoScrap) = listOfNotNull(v.genre, v.region).filter { it.isNotBlank() }.joinToString(" · ")

/** 찜한 영상 재생 — 레슨 문의는 강사에게만(무용수는 레슨을 받는지 여기서 알 수 없다). 신고는 그 사람 프로필과 같은 신고. */
@Composable
private fun LikedVideoPlayer(list: List<VideoScrap>, start: Int, onClose: () -> Unit, onOpenProfile: (VideoScrap) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val api = remember { PortfolioVideoApi(context) }
    val report = org.koin.compose.koinInject<ReportUseCase>()
    val hiring = RecruitMode.of(false, com.muyeon.app.ui.common.rememberActiveType())
    val items = remember(list) { list.map { PlayItem(it.ownerId, it.ownerName, it.ownerImage, videoSub(it), it.video!!) } }
    fun scrapOf(p: PlayItem) = list.first { it.ownerId == p.ownerId && it.videoId == p.video.id }
    var reporting by remember { mutableStateOf<VideoScrap?>(null) }
    var busy by remember { mutableStateOf(false) }
    VideoPlayerScreen(
        items, start, onClose = onClose, covered = reporting != null, scraps = api,
        actions = VideoPlayerActions(
            onReport = { reporting = scrapOf(it) },
            onShare = { StyleShare.send(context, profileShareUrl(it.ownerId, scrapOf(it).ownerRole == "DANCER"), it.ownerName) },
            onOwner = { onOpenProfile(scrapOf(it)) },
            inquiry = { p ->
                val v = scrapOf(p)
                if (v.ownerRole != "TEACHER" || hiring) null
                else ({ scope.launch { LessonInquiry.start(context, v.ownerId.toInt(), LessonInquiry.categoryOf(listOfNotNull(v.genre))) } })
            },
            onLogin = { com.muyeon.app.ui.auth.LoginActivity.start(context, "/likes") },
        ),
    )
    reporting?.let { v ->
        ReportSheet(busy, onDismiss = { reporting = null }, onSubmit = { reason, detail ->
            busy = true
            scope.launch {
                when (val r = report(if (v.ownerRole == "DANCER") "DANCER" else "TEACHER", v.ownerId, reason, detail)) {
                    is ApiResult.Success -> { reporting = null; Toast.makeText(context, "신고가 접수됐어요.", Toast.LENGTH_SHORT).show() }
                    is ApiResult.Error -> Toast.makeText(context, r.message, Toast.LENGTH_SHORT).show()
                }
                busy = false
            }
        })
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
