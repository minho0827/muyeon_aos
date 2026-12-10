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

/**
 * ★ 12-07 내 페이지인가 — 머리를 받기 전에도 로그인한 내 번호로 바로 안다.
 *   받기 전 false 였다가 받은 뒤 true 로 바뀌면 버튼 줄이 [빈 자리][프로필 공유] 반칸 → [프로필 공유] 한 칸으로 바뀌어
 *   [프로필 공유]가 들어오자마자 움직였다. 받은 뒤에는 서버 값.
 */
fun styleUserIsMe(page: StyleUserPage?, userId: Long, myUserId: Long?): Boolean =
    page?.isMe ?: (myUserId != null && myUserId > 0 && myUserId == userId)

data class StyleUserUiState(
    val page: StyleUserPage? = null,
    /** 내 페이지인가 — [styleUserIsMe]. 버튼 줄 모양이 받기 전후로 같도록. */
    val isMe: Boolean = false,
    val loading: Boolean = true,
    val failed: Boolean = false,
    /** 404 — 나를 차단·탈퇴·없는 사람. */
    val notFound: Boolean = false,
    val tab: StyleUserTab = StyleUserTab.POSTS,
    val posts: StyleUserList<StyleCard> = StyleUserList(),
    /** ★ 12-05 [태그 상품] — 종류 칩마다 따로 된 목록. */
    val products: StyleUserProducts = StyleUserProducts(),
    /** 당겨서 새로 고치는 중. */
    val refreshing: Boolean = false,
    val menu: Boolean = false,
    val confirmBlock: Boolean = false,
    val report: ReportTarget? = null,
    val busy: Boolean = false,
)

sealed interface StyleUserEvent {
    data class Toast(val text: String) : StyleUserEvent
    data class ToastRes(val res: Int, val arg: String? = null) : StyleUserEvent
    data object LoginRequired : StyleUserEvent
    data class OpenUrl(val url: String, val postId: Long? = null, val tagId: Long? = null) : StyleUserEvent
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

    private val _state = MutableStateFlow(StyleUserUiState(isMe = styleUserIsMe(null, userId, tokens.myUserId())))
    val state: StateFlow<StyleUserUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<StyleUserEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<StyleUserEvent> = _events.asSharedFlow()

    private var postsJob: Job? = null
    private val productJobs = HashMap<String, Job>()

    init {
        reload()
        onAccountChanged { reload() }
        // 글을 쓰고·고치고·지우고·보관하고 돌아오면 숫자·목록을 다시 받는다.
        viewModelScope.collectAppResults(StyleGridViewModel.RESULT_STYLE) { reload() }
    }

    fun reload() {
        viewModelScope.launch { reloadNow(pull = false) }
    }

    /** 당겨서 새로 고침 — 머리와 지금 보는 목록(칩)을 다시 받는다. */
    fun pullRefresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch {
            reloadNow(pull = true)?.join()
            _state.update { it.copy(refreshing = false) }
        }
    }

    /** 머리를 받고 지금 칸을 다시 받기 시작한다 — 그 목록 받기 Job(없으면 null). */
    private suspend fun reloadNow(pull: Boolean): Job? {
        _state.update { it.copy(loading = it.page == null, failed = false) }
        when (val r = useCase.page(userId)) {
            is ApiResult.Success -> {
                _state.update { it.copy(page = r.data, isMe = styleUserIsMe(r.data, userId, tokens.myUserId()), loading = false, notFound = false) }
                if (r.data.blockedByMe) {
                    postsJob?.cancel(); productJobs.values.forEach { it.cancel() }; productJobs.clear()
                    _state.update { it.copy(posts = StyleUserList(), products = StyleUserProducts()) }
                    return null
                }
                // 지금 칸은 다시 받고, 다른 칸(다른 칩 포함)은 비워 둔다(고를 때 받는다).
                val tab = _state.value.tab
                return if (tab == StyleUserTab.POSTS) {
                    productJobs.values.forEach { it.cancel() }; productJobs.clear()
                    _state.update { it.copy(products = it.products.copy(pages = emptyMap())) }
                    load(tab, reset = true)
                    postsJob
                } else {
                    val key = _state.value.products.selected
                    productJobs.filterKeys { it != key }.values.forEach { it.cancel() }
                    productJobs.keys.retainAll(setOf(key))
                    _state.update {
                        val cur = it.products.page(key)
                        it.copy(posts = StyleUserList(), products = it.products.copy(pages = mapOf(key to cur)))
                    }
                    refreshProducts(key, pull)
                }
            }
            is ApiResult.Error -> {
                if (r.statusCode == 404) {
                    _state.update { it.copy(loading = false, notFound = true, page = null) }
                    return null
                }
                _state.update { it.copy(loading = false, failed = it.page == null) }
                return null
            }
        }
    }

    fun selectTab(tab: StyleUserTab) {
        val s = _state.value
        if (s.tab == tab) return
        _state.update { it.copy(tab = tab) }
        if (s.page?.blockedByMe != false) return
        if (tab == StyleUserTab.POSTS) {
            if (!s.posts.cursor.loaded && !s.posts.loading) load(tab, reset = true)
        } else {
            ensureProducts(s.products.selected)
        }
    }

    fun loadMore() = load(_state.value.tab, reset = false)

    // ── ★ 12-05 [태그 상품] 종류 칩 ──

    /** 칩 고르기(누르기·밀기 둘 다) — 처음 보는 칩이면 첫 쪽(뼈대). */
    fun selectChip(key: String) {
        if (key !in _state.value.products.keys) return
        if (_state.value.products.selected != key) _state.update { it.copy(products = it.products.copy(selected = key)) }
        ensureProducts(key)
    }

    /** 그 칩을 아직 안 받았으면 받는다(받는 중이면 그대로). */
    fun ensureProducts(key: String) {
        if (_state.value.page?.blockedByMe != false) return
        if (_state.value.products.page(key).ui !is StyleProductUiState.Loading) return
        if (productJobs[key]?.isActive == true) return
        refreshProducts(key, pull = false)
    }

    /** 오류 화면 [다시 시도]. */
    fun retryProducts(key: String) = refreshProducts(key, pull = false)

    /** 첫 쪽부터 — 내용이 있으면 둔 채 받는다. 첫 쪽의 categories 로 칩 줄을 맞춘다. */
    fun refreshProducts(key: String, pull: Boolean): Job? {
        if (_state.value.page?.blockedByMe != false) return null
        productJobs[key]?.cancel()
        val start = StyleProductRules.startFirst(_state.value.products.page(key), pull)
        _state.update { it.copy(products = it.products.with(key, start)) }
        val gen = start.generation
        val job = viewModelScope.launch {
            var categories: List<com.muyeon.domain.model.style.StyleCategory>? = null
            val f = fetchCursorPages(null, emptySet<Long>(), { it.tagId }) { c ->
                useCase.products(userId, StyleUserProducts.categoryOf(key), c).map { page ->
                    if (c == null) categories = page.categories
                    CursorPage(page.items, page.nextCursor)
                }
            }
            _state.update {
                val loaded = it.products.with(key, StyleProductRules.firstLoaded(it.products.page(key), gen, f))
                it.copy(products = if (f.pages > 0) StyleProductRules.applyCategories(loaded, categories) else loaded)
            }
        }
        productJobs[key] = job
        return job
    }

    fun loadMoreProducts(key: String) {
        val p = _state.value.products.page(key)
        if (!StyleProductRules.canLoadMore(p)) return
        val c = p.ui as StyleProductUiState.Content
        val gen = p.generation
        _state.update { it.copy(products = it.products.with(key, StyleProductRules.startMore(it.products.page(key)))) }
        productJobs[key] = viewModelScope.launch {
            val f = fetchCursorPages(c.cursor.nextCursor, c.items.mapTo(HashSet()) { it.tagId }, { it.tagId }) { cur ->
                useCase.products(userId, StyleUserProducts.categoryOf(key), cur).map { CursorPage(it.items, it.nextCursor) }
            }
            _state.update { it.copy(products = it.products.with(key, StyleProductRules.moreLoaded(it.products.page(key), gen, f))) }
        }
    }

    fun load(tab: StyleUserTab, reset: Boolean) {
        if (_state.value.page?.blockedByMe != false) return
        when (tab) {
            StyleUserTab.POSTS -> {
                if (reset) postsJob?.cancel()
                postsJob = loadPart(reset, { it.posts }, { s, v -> s.copy(posts = v) }, { it.id }) { c -> useCase.posts(userId, c) } ?: postsJob
            }
            StyleUserTab.PRODUCTS -> {
                val key = _state.value.products.selected
                if (reset) refreshProducts(key, pull = false) else loadMoreProducts(key)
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

    /** 태그 상품 칸 — 클릭 기록은 기다리지 않고(실패 무시) 바로 앱 안 브라우저. */
    fun openProduct(p: StyleUserProduct) {
        viewModelScope.launch { runCatching { useCase.tagClick(p.tagId) } }
        _events.tryEmit(p.openUrl?.let { StyleUserEvent.OpenUrl(it, p.postId, p.tagId) } ?: StyleUserEvent.ToastRes(R.string.style_tag_no_shop)) // ★ 12-05 나가기 주소(이름표)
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
