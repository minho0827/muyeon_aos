package com.muyeon.app.ui.style

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.R
import com.muyeon.app.auth.onAccountChanged
import com.muyeon.app.navigation.AppResults
import com.muyeon.app.navigation.Screen
import com.muyeon.app.navigation.collectAppResults
import com.muyeon.app.ui.community.ReportTarget
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.CursorPage
import com.muyeon.domain.common.CursorState
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.common.fetchCursorPages
import com.muyeon.domain.common.mergeCursorPage
import com.muyeon.domain.model.style.StyleCard
import com.muyeon.domain.model.style.StyleUserPage
import com.muyeon.domain.model.style.StyleUserProduct
import com.muyeon.domain.usecase.safety.BlockUserUseCase
import com.muyeon.domain.usecase.safety.BlockedUsersUseCase
import com.muyeon.domain.usecase.safety.ReportUseCase
import com.muyeon.domain.usecase.style.StyleUserPageUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 아래 목록 종류 — 숫자 두 칸(게시물 · 태그 상품). */
enum class StyleUserTab { POSTS, PRODUCTS }

/** 커서 목록 한 칸(게시물·태그 상품 따로). */
data class StyleUserList<T>(
    val items: List<T> = emptyList(),
    val cursor: CursorState = CursorState.Initial,
    val loading: Boolean = false,
    val error: String? = null,
) {
    /** 처음 받는 중(빈 목록 문구 대신 아무것도 안 보인다). */
    val firstLoading: Boolean get() = items.isEmpty() && (loading || !cursor.loaded && error == null)
}

data class StyleUserUiState(
    val page: StyleUserPage? = null,
    val loading: Boolean = true,
    val failed: Boolean = false,
    /** 404 — 나를 차단·탈퇴·없는 사람. */
    val notFound: Boolean = false,
    val tab: StyleUserTab = StyleUserTab.POSTS,
    val posts: StyleUserList<StyleCard> = StyleUserList(),
    val products: StyleUserList<StyleUserProduct> = StyleUserList(),
    val menu: Boolean = false,
    val confirmBlock: Boolean = false,
    val report: ReportTarget? = null,
    val busy: Boolean = false,
)

sealed interface StyleUserEvent {
    data class Toast(val text: String) : StyleUserEvent
    data class ToastRes(val res: Int, val arg: String? = null) : StyleUserEvent
    data object LoginRequired : StyleUserEvent
    data class OpenUrl(val url: String) : StyleUserEvent
    data class ReportDone(val ok: Boolean, val message: String?) : StyleUserEvent
}

/**
 * ★ 2026-12-05 상대 스타일 페이지 — GET /style/users/:id(머리) · /style/posts?authorId=(게시물) · /style/users/:id/products(태그 상품).
 *   보기는 비회원도. 차단·신고·차단 해제는 로그인. 내가 차단한 사람은 머리만(목록을 부르지 않는다), 404 는 "볼 수 없는 페이지".
 */
class StyleUserViewModel(
    savedState: SavedStateHandle,
    private val useCase: StyleUserPageUseCase,
    private val blockUser: BlockUserUseCase,
    private val blocked: BlockedUsersUseCase,
    private val report: ReportUseCase,
    private val tokens: TokenStore,
) : ViewModel() {
    val userId: Long = savedState.get<String>(Screen.StyleUser.ARG_ID)?.toLongOrNull() ?: 0L

    private val _state = MutableStateFlow(StyleUserUiState())
    val state: StateFlow<StyleUserUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<StyleUserEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<StyleUserEvent> = _events.asSharedFlow()

    private var postsJob: Job? = null
    private var productsJob: Job? = null

    init {
        reload()
        onAccountChanged { reload() }
        // 글을 쓰고·고치고·지우고·보관하고 돌아오면 숫자·목록을 다시 받는다.
        viewModelScope.collectAppResults(StyleGridViewModel.RESULT_STYLE) { reload() }
    }

    fun reload() {
        _state.update { it.copy(loading = it.page == null, failed = false) }
        viewModelScope.launch {
            when (val r = useCase.page(userId)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(page = r.data, loading = false, notFound = false) }
                    if (r.data.blockedByMe) {
                        postsJob?.cancel(); productsJob?.cancel()
                        _state.update { it.copy(posts = StyleUserList(), products = StyleUserList()) }
                    } else {
                        // 지금 칸은 다시 받고, 다른 칸은 비워 둔다(고를 때 받는다).
                        val tab = _state.value.tab
                        _state.update {
                            if (tab == StyleUserTab.POSTS) it.copy(products = StyleUserList()) else it.copy(posts = StyleUserList())
                        }
                        load(tab, reset = true)
                    }
                }
                is ApiResult.Error -> {
                    if (r.statusCode == 404) {
                        _state.update { it.copy(loading = false, notFound = true, page = null) }
                        return@launch
                    }
                    _state.update { it.copy(loading = false, failed = it.page == null) }
                }
            }
        }
    }

    fun selectTab(tab: StyleUserTab) {
        val s = _state.value
        if (s.tab == tab) return
        _state.update { it.copy(tab = tab) }
        val part = if (tab == StyleUserTab.POSTS) s.posts else s.products
        if (!part.cursor.loaded && !part.loading && s.page?.blockedByMe == false) load(tab, reset = true)
    }

    fun loadMore() = load(_state.value.tab, reset = false)

    fun load(tab: StyleUserTab, reset: Boolean) {
        if (_state.value.page?.blockedByMe != false) return
        when (tab) {
            StyleUserTab.POSTS -> {
                if (reset) postsJob?.cancel()
                postsJob = loadPart(reset, { it.posts }, { s, v -> s.copy(posts = v) }, { it.id }) { c -> useCase.posts(userId, c) } ?: postsJob
            }
            StyleUserTab.PRODUCTS -> {
                if (reset) productsJob?.cancel()
                productsJob = loadPart(reset, { it.products }, { s, v -> s.copy(products = v) }, { it.tagId }) { c -> useCase.products(userId, c) } ?: productsJob
            }
        }
    }

    /** 게시물·태그 상품 공용 커서 받기 — 시작하지 않았으면 null. */
    private fun <T> loadPart(
        reset: Boolean,
        get: (StyleUserUiState) -> StyleUserList<T>,
        set: (StyleUserUiState, StyleUserList<T>) -> StyleUserUiState,
        idOf: (T) -> Long,
        fetch: suspend (String?) -> ApiResult<CursorPage<T>>,
    ): Job? {
        val cur = get(_state.value)
        if (!reset && (cur.loading || !cur.cursor.hasMore)) return null
        _state.update { set(it, get(it).copy(loading = true, error = null, cursor = if (reset) get(it).cursor else get(it).cursor.retrying())) }
        val start = if (reset) null else cur.cursor.nextCursor
        val existing = if (reset) emptySet() else cur.items.mapTo(HashSet(), idOf)
        return viewModelScope.launch {
            val f = fetchCursorPages(start, existing, idOf) { c -> fetch(c) }
            _state.update {
                val p = get(it)
                set(it, p.copy(
                    items = if (reset) (if (f.pages > 0) f.items else p.items) else mergeCursorPage(p.items, f.items, replace = false, idOf),
                    cursor = (if (reset) CursorState.Initial else p.cursor).applied(f),
                    loading = false,
                    error = f.error,
                ))
            }
        }
    }

    /** 태그 상품 줄 — 클릭 기록은 기다리지 않고(실패 무시) 바로 앱 안 브라우저. */
    fun openProduct(p: StyleUserProduct) {
        viewModelScope.launch { runCatching { useCase.tagClick(p.tagId) } }
        _events.tryEmit(StyleUserEvent.OpenUrl(p.url))
    }

    private inline fun requireLogin(block: () -> Unit) {
        if (!tokens.isLoggedIn) { _events.tryEmit(StyleUserEvent.LoginRequired); return }
        block()
    }

    // ── 메뉴·차단·신고 ──
    fun openMenu(open: Boolean) = _state.update { it.copy(menu = open) }

    fun askBlock(ask: Boolean) {
        if (!ask) { _state.update { it.copy(confirmBlock = false) }; return }
        requireLogin { _state.update { it.copy(confirmBlock = true, menu = false) } }
    }

    fun confirmBlock() {
        _state.update { it.copy(confirmBlock = false) }
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val r = blockUser(userId)
            _state.update { it.copy(busy = false) }
            when (r) {
                is ApiResult.Success -> {
                    _events.tryEmit(StyleUserEvent.ToastRes(R.string.block_done))
                    AppResults.publish(setOf(StyleGridViewModel.RESULT_STYLE)) // 목록에서 그 사람 글을 뺀다(이 화면도 다시 받는다)
                }
                is ApiResult.Error -> _events.tryEmit(StyleUserEvent.Toast(r.message))
            }
        }
    }

    /** 차단 해제(기존 API DELETE 차단) — 다시 받아 숫자·목록을 보인다. */
    fun unblock() = requireLogin {
        if (_state.value.busy) return@requireLogin
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val r = blocked.unblock(userId)
            _state.update { it.copy(busy = false) }
            when (r) {
                is ApiResult.Success -> {
                    _events.tryEmit(StyleUserEvent.ToastRes(R.string.blocked_unblocked, _state.value.page?.user?.name.orEmpty()))
                    AppResults.publish(setOf(StyleGridViewModel.RESULT_STYLE))
                }
                is ApiResult.Error -> _events.tryEmit(StyleUserEvent.Toast(r.message))
            }
        }
    }

    fun openReport(open: Boolean) {
        if (!open) { _state.update { it.copy(report = null) }; return }
        requireLogin { _state.update { it.copy(report = ReportTarget(REPORT_USER, userId), menu = false) } }
    }

    fun submitReport(reason: String, detail: String) {
        val t = _state.value.report ?: return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val r = report(t.type, t.id, reason, detail)
            _state.update { it.copy(busy = false, report = null) }
            _events.tryEmit(StyleUserEvent.ReportDone(r is ApiResult.Success, (r as? ApiResult.Error)?.message))
        }
    }

    companion object {
        /** 서버 reports targetType — 회원. */
        const val REPORT_USER = "USER"
    }
}
