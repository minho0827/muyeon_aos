package com.muyeon.app.ui.chat.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.muyeon.app.R
import com.muyeon.app.ui.common.ImageViewerActivity
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.quote.QuoteUi
import kotlinx.coroutines.flow.distinctUntilChanged
import org.json.JSONArray

/**
 * ★ 2026-12-05 사진 모아보기(PACERA ChatPhotoGallerySheet) — 3열 격자(간격 3) · 최근 사진부터 30개씩 · 당겨서 새로고침.
 *  칸을 누르면 그 사진의 메시지 묶음을 뷰어로 연다. 보낸 사람은 보이지 않는다(서버도 주지 않는다).
 */
class CommunityMediaViewModel(val roomId: Int, private val api: CommunityChatApi) : CommunityPagedViewModel<CommunityPhoto, Int>() {
    var total by mutableStateOf<Int?>(null)
        private set

    override suspend fun fetch(cursor: Int?): Triple<List<CommunityPhoto>, Int?, Boolean> {
        val page = api.media(roomId, cursor)
        if (cursor == null) total = page.total
        return Triple(CommunityPhoto.flatten(page.items), page.nextBefore, page.hasOlder)
    }

    override fun keyOf(item: CommunityPhoto): Any = item.key

    /** 서랍 줄 썸네일(최근 4장). */
    val recent: List<CommunityPhoto>
        get() = (state as? CommunityListUiState.Content)?.items?.take(4).orEmpty()
}

/** 사진 한 장 → 뷰어(옆으로 넘기기·확대·저장은 ImageViewerActivity). */
fun openCommunityViewer(context: android.content.Context, urls: List<String>, index: Int) {
    if (urls.isEmpty()) return
    ImageViewerActivity.start(context, JSONArray(urls).toString(), index.coerceIn(0, urls.size - 1), true)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityMediaGallery(vm: CommunityMediaViewModel, onBack: () -> Unit) {
    LaunchedEffect(Unit) { vm.start() }
    val context = LocalContext.current
    val guard = remember { CommunityTapGuard() }
    CommunitySubScreen(stringResource(R.string.community_drawer_photos), onBack, "community.media") {
        CommunityListStateHost(vm.state, stringResource(R.string.community_media_empty), vm::retry) { photos ->
            PullToRefreshBox(vm.refreshing, onRefresh = { vm.refresh(pull = true) }, modifier = Modifier.fillMaxSize()) {
                val grid = rememberLazyGridState()
                LaunchedEffect(grid) {
                    snapshotFlow {
                        val info = grid.layoutInfo
                        (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 6
                    }.distinctUntilChanged().collect { near -> if (near) vm.loadMore() }
                }
                LazyVerticalGrid(
                    GridCells.Fixed(3), Modifier.fillMaxSize().testTag("community.media.grid"), state = grid,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp), verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    items(photos, key = { it.key }) { p ->
                        CommunityPhotoCell(p.url, Modifier.fillMaxWidth().aspectRatio(1f)) {
                            if (guard.pass()) openCommunityViewer(context, p.messageUrls, p.indexInMessage)
                        }
                    }
                    if (vm.loadingMore || vm.pageFailed) {
                        item(key = "footer", span = { GridItemSpan(3) }) { CommunityPageFooter(vm.loadingMore, vm::loadMore) }
                    }
                }
            }
        }
    }
}

/** 격자 한 칸 — 받는 동안 회색, 못 받으면 사진 아이콘(PACERA "못 불러옴"). */
@Composable
fun CommunityPhotoCell(url: String, modifier: Modifier, onClick: () -> Unit) {
    var failed by remember(url) { mutableStateOf(false) }
    Box(modifier.background(MuyeonColors.groupedBg).clickable(onClick = onClick), Alignment.Center) {
        AsyncImage(
            QuoteUi.imageUrl(url), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            onError = { failed = true }, onSuccess = { failed = false },
        )
        if (failed) {
            Icon(
                painterResource(R.drawable.ic_chat_photos), stringResource(R.string.community_photo_failed),
                tint = MuyeonColors.textSub, modifier = Modifier.size(22.dp).padding(0.dp),
            )
        }
    }
}
