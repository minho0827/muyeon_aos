package com.muyeon.app.ui.likes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.KeyValueStore
import com.muyeon.domain.model.scrap.LikedItem
import com.muyeon.domain.model.scrap.ScrapTarget
import com.muyeon.domain.usecase.scrap.GetLikedItemsUseCase
import com.muyeon.domain.usecase.scrap.ToggleScrapResult
import com.muyeon.domain.usecase.scrap.ToggleScrapUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.muyeon.app.auth.onAccountChanged
import com.muyeon.app.ui.portfolio.VideoScrapSource
import com.muyeon.domain.model.video.VideoScrap

data class LikesUiState(
    /** [LikesViewModel.ALL] 또는 ScrapTarget.serverType. */
    val tab: String = LikesViewModel.ALL,
    val grid: Boolean = true,
    val items: List<LikedItem> = emptyList(),
    val videos: List<VideoScrap> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
)

sealed interface LikesEvent {
    data class Message(val text: String) : LikesEvent
    data object Removed : LikesEvent
    /** ★ 11-17 로그인이 풀린 채 찜을 풀려 했다 — 로그인으로. */
    data object LoginRequired : LikesEvent
}

/**
 * 찜/관심 — 웹 pages/muyeon/my/Likes.js. 종류 칩(전체·레슨·강사·공연·커뮤니티·브랜드·상품) · 그리드/목록 · 하트 누르면 해제(목록에서 빠짐).
 *   칩·보기 방식은 기억한다(웹 likes.tab · likes.view). 상세에서 찜을 바꾸고 돌아오면 [reload].
 */
class LikesViewModel(
    private val getItems: GetLikedItemsUseCase,
    private val toggleScrap: ToggleScrapUseCase,
    private val prefs: KeyValueStore,
    /** ★ 2026-12-23 찜한 영상 — '영상' 칩에서만 읽는다('전체'에는 섞지 않는다). */
    private val videoScraps: VideoScrapSource? = null,
) : ViewModel() {
    val tabs: List<String> = listOf(ALL, VIDEO, ScrapTarget.LESSON.serverType, ScrapTarget.TEACHER.serverType, ScrapTarget.PERFORMANCE.serverType, ScrapTarget.POST.serverType,
        // ★ 2026-12-07 쇼핑 관심(브랜드·상품) 칩.
        ScrapTarget.BRAND.serverType, ScrapTarget.SHOP_PRODUCT.serverType)

    private val _state = MutableStateFlow(
        LikesUiState(tab = prefs.getString(K_TAB)?.takeIf { it in tabs } ?: ALL, grid = prefs.getString(K_VIEW) != "basic"),
    )
    val state: StateFlow<LikesUiState> = _state.asStateFlow()
    private val _events = MutableSharedFlow<LikesEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<LikesEvent> = _events.asSharedFlow()
    private var job: Job? = null

    init {
        reload()
        // ★ 2026-11-09 계정 바뀜 — 앞 계정 찜 목록을 비우고 다시.
        onAccountChanged { _state.update { it.copy(items = emptyList(), videos = emptyList()) }; reload() }
    }

    fun selectTab(tab: String) {
        if (tab == _state.value.tab) return
        prefs.putString(K_TAB, tab)
        _state.update { it.copy(tab = tab, items = emptyList(), videos = emptyList(), isLoading = true) }
        reload()
    }

    fun setGrid(grid: Boolean) {
        prefs.putString(K_VIEW, if (grid) "half" else "basic")
        _state.update { it.copy(grid = grid) }
    }

    /** 탭 전환·복귀 — 복귀 때는 목록을 비우지 않고 응답으로 바꾼다(웹 silentRef). */
    fun reload(pull: Boolean = false) {
        job?.cancel()
        _state.update { it.copy(isRefreshing = pull, errorMessage = null) }
        val tab = _state.value.tab
        job = viewModelScope.launch {
            if (tab == VIDEO) {
                videoScraps?.list()
                    ?.onSuccess { v -> _state.update { it.copy(videos = v, isLoading = false, isRefreshing = false) } }
                    ?.onFailure { e -> _state.update { it.copy(isLoading = false, isRefreshing = false, errorMessage = e.message) } }
                return@launch
            }
            when (val r = getItems(ScrapTarget.entries.firstOrNull { it.serverType == tab })) {
                is ApiResult.Success -> _state.update { it.copy(items = r.data, isLoading = false, isRefreshing = false) }
                is ApiResult.Error -> _state.update { it.copy(isLoading = false, isRefreshing = false, errorMessage = r.message) }
            }
        }
    }

    /** 하트 — 찜 해제. 먼저 목록에서 빼고(웹과 같다), 실패하면 되돌린다. */
    fun unlike(item: LikedItem) {
        val target = item.target ?: return
        val before = _state.value.items
        _state.update { s -> s.copy(items = s.items.filterNot { it.targetType == item.targetType && it.targetId == item.targetId }) }
        viewModelScope.launch {
            when (val r = toggleScrap(target, item.targetId, currentlyLiked = true)) {
                is ToggleScrapResult.Done -> _events.tryEmit(LikesEvent.Removed)
                is ToggleScrapResult.Failed -> { _state.update { it.copy(items = before) }; _events.tryEmit(LikesEvent.Message(r.message)) }
                ToggleScrapResult.LoginRequired -> { _state.update { it.copy(items = before) }; _events.tryEmit(LikesEvent.LoginRequired) }
            }
        }
    }

    /** 영상 찜 풀기 — 먼저 빼고, 실패하면 되돌린다. */
    fun unlikeVideo(v: VideoScrap) {
        val before = _state.value.videos
        _state.update { s -> s.copy(videos = s.videos.filterNot { it.ownerId == v.ownerId && it.videoId == v.videoId }) }
        viewModelScope.launch {
            videoScraps?.set(v.ownerId, v.videoId, false)
                ?.onSuccess { _events.tryEmit(LikesEvent.Removed) }
                ?.onFailure { e -> _state.update { it.copy(videos = before) }; _events.tryEmit(LikesEvent.Message(e.message ?: "요청에 실패했습니다.")) }
        }
    }

    companion object {
        const val ALL = "ALL"
        const val VIDEO = "VIDEO"
        private const val K_TAB = "likes.tab"
        private const val K_VIEW = "likes.view"
    }
}
