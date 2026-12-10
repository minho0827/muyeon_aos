package com.muyeon.app.ui.style

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.R
import com.muyeon.app.auth.onAccountChanged
import com.muyeon.app.navigation.AppResults
import com.muyeon.app.navigation.Screen
import com.muyeon.app.navigation.collectAppResults
import com.muyeon.app.ui.community.BlockTarget
import com.muyeon.app.ui.community.ReportTarget
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.community.CommunityAuthor
import com.muyeon.domain.model.community.CommunityComment
import com.muyeon.domain.model.scrap.ScrapTarget
import com.muyeon.domain.model.style.StyleCard
import com.muyeon.domain.model.style.StylePost
import com.muyeon.domain.model.style.StyleTag
import com.muyeon.domain.usecase.safety.BlockUserUseCase
import com.muyeon.domain.usecase.safety.ReportUseCase
import com.muyeon.domain.usecase.scrap.ToggleScrapResult
import com.muyeon.domain.usecase.scrap.ToggleScrapUseCase
import com.muyeon.domain.usecase.style.GetStyleFeedUseCase
import com.muyeon.domain.usecase.style.StyleCommentUseCase
import com.muyeon.domain.usecase.style.StylePostUseCase
import com.muyeon.domain.usecase.style.StyleUserPageUseCase
import com.muyeon.app.ui.style.comments.StyleCommentsModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StylePostUiState(
    val post: StylePost? = null,
    val loading: Boolean = true,
    val failed: Boolean = false,
    /** 사진 위 칩 보이기 — ★ 12-05 3차 기본 보이기, 사진(또는 왼쪽 아래 태그 버튼)을 누르면 토글(iOS 같음). */
    val showTags: Boolean = true,
    val others: List<StyleCard> = emptyList(),
    val busy: Boolean = false,
    val postSheet: Boolean = false,
    val confirmDeletePost: Boolean = false,
    val report: ReportTarget? = null,
    val block: BlockTarget? = null,
)

sealed interface StylePostEvent {
    data class Toast(val text: String) : StylePostEvent
    data class ToastRes(val res: Int) : StylePostEvent
    data object LoginRequired : StylePostEvent
    /** 없어짐·지움·작성자 차단 — 뒤로. */
    data object Leave : StylePostEvent
    data class Edit(val id: Long) : StylePostEvent
    data class Insights(val id: Long) : StylePostEvent
    /** 칩 누름 — 앱 안 브라우저로 그 주소. */
    data class OpenUrl(val url: String, val postId: Long? = null, val tagId: Long? = null) : StylePostEvent
    data class ReportDone(val ok: Boolean, val message: String?) : StylePostEvent
    /** ★ 2026-12-08 5초 보기 확인 — 받을 포인트 +n P 알림. */
    data class PointsPending(val amount: Long) : StylePostEvent
}

/**
 * ★ 2026-12-05 스타일 상세 — CommunityPostViewModel 과 같은 흐름(신고·차단), 스타일 API 로.
 *   보기는 공개, 좋아요·관심·댓글·신고·차단은 로그인. 칩 누름은 클릭 기록을 보내고(기다리지 않음) 바로 브라우저.
 *   ★ 12-05 댓글 시트(iOS 2ffbb4c) — 댓글 목록·입력은 [StyleCommentsModel] 로 옮겼다. 여기는 그 모델을 들고(시트를 닫아도·상대 페이지에
 *   갔다 와도 상태 유지) 댓글 수만 맞추고, 댓글 신고·차단은 기존 신고 시트·차단 확인창을 그대로 쓴다(끝나면 시트에서 바로 숨김).
 */
class StylePostViewModel(
    savedState: SavedStateHandle,
    private val posts: StylePostUseCase,
    private val feed: GetStyleFeedUseCase,
    private val comment: StyleCommentUseCase,
    private val userPage: StyleUserPageUseCase,
    private val toggleScrap: ToggleScrapUseCase,
    private val report: ReportUseCase,
    private val blockUser: BlockUserUseCase,
    private val tokens: TokenStore,
    /** ★ 12-05 3차 검색 첫 화면 "최근 본 스타일"(기기 저장). */
    private val history: com.muyeon.app.ui.style.search.StyleSearchHistory,
    /** ★ 2026-12-08 5초 보기 확인 — 적립 켜짐 확인(마지막 값 · 계정마다 한 번) · POST view-confirm. */
    private val benefitsAccess: com.muyeon.app.ui.benefits.BenefitsAccess,
    private val benefits: com.muyeon.domain.repository.BenefitsRepository,
) : ViewModel() {
    val postId: Long = savedState.get<String>(Screen.StylePost.ARG_ID)?.toLongOrNull() ?: 0L
    /** 알림으로 들어온 댓글 — 글을 받은 뒤 한 번 시트를 연다(iOS focusCommentId). */
    private var focusCommentId: Long? = savedState.get<String>(Screen.StylePost.ARG_COMMENT)?.toLongOrNull()

    /** ★ 12-05 댓글 시트 상태(목록·펼친 답글·쓰던 글·열림) — 상세 화면이 살아 있는 동안 남는다. */
    val comments = StyleCommentsModel(postId, comment, userPage, tokens, viewModelScope)

    private val _state = MutableStateFlow(StylePostUiState())
    val state: StateFlow<StylePostUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<StylePostEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<StylePostEvent> = _events.asSharedFlow()

    /** ★ 2026-12-08 5초 보기 — 화면이 보이는 동안만 잰다(onVisible·onHidden), 이 열림에 한 번. */
    private val dwell = com.muyeon.app.ui.benefits.StyleViewDwell(viewModelScope) { confirmView() }
    private var visible = false

    init {
        reload()
        onAccountChanged { reload() }
        // 고치고 돌아오면 다시 읽는다.
        viewModelScope.collectAppResults(StyleGridViewModel.RESULT_STYLE) { reload() }
    }

    fun reload() {
        _state.update { it.copy(loading = it.post == null, failed = false) }
        viewModelScope.launch {
            when (val r = posts.get(postId)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(post = r.data, loading = false) }
                    maybeStartDwell()
                    history.addViewed(com.muyeon.app.ui.style.search.StyleViewed(r.data.id, r.data.images.firstOrNull()?.photo?.url))
                    comments.postAuthor = r.data.author.toCommentAuthor()
                    loadOthers(r.data)
                    focusCommentId?.let { cid -> focusCommentId = null; openComments(commentId = cid) }
                }
                is ApiResult.Error -> {
                    if (r.statusCode == 404) { _events.tryEmit(StylePostEvent.Leave); return@launch }
                    _state.update { it.copy(loading = false, failed = it.post == null) }
                    if (_state.value.post == null) return@launch
                }
            }
            comments.reloadIfStarted()
        }
    }

    /** ★ 2026-12-08 화면이 보임(앞으로 나옴) — 5초 보기 재기 시작. */
    fun onVisible() {
        visible = true
        maybeStartDwell()
    }

    /** 화면을 떠남·앱이 뒤로 감 — 잰 시간을 버린다. */
    fun onHidden() {
        visible = false
        dwell.cancel()
    }

    /** 로그인 · 글을 받음 · 남의 글 · 보이는 중일 때만. */
    private fun maybeStartDwell() {
        val post = _state.value.post ?: return
        if (!visible || post.isMine || !tokens.isLoggedIn) return
        dwell.start()
    }

    /** 5초를 채웠다 — 적립이 켜져 있을 때만 보내고, 받을 포인트가 생겼을 때만 알린다. 실패는 조용히. */
    private suspend fun confirmView() {
        if (!tokens.isLoggedIn || !benefitsAccess.earnOn()) return
        val r = benefits.confirmStyleView(postId).getOrNull() ?: return
        val amount = r.amount
        if (r.status == com.muyeon.domain.model.points.StyleViewConfirmStatus.PENDING && amount != null && amount > 0) {
            _events.tryEmit(StylePostEvent.PointsPending(amount))
        }
    }

    /** ★ 12-05 댓글 시트 열기 — focus 면 입력칸에 커서, commentId 면 그 댓글로 내려가 칠한다(알림). */
    fun openComments(focus: Boolean = false, commentId: Long? = null) {
        // 비로그인이 "첫 댓글을 남겨 보세요" 를 누르면 시트 대신 로그인부터.
        if (focus && !tokens.isLoggedIn) { _events.tryEmit(StylePostEvent.LoginRequired); return }
        _state.value.post?.let { comments.postAuthor = it.author.toCommentAuthor() }
        comments.start(scrollTo = commentId)
        if (focus) comments.focusRequest = true
        comments.open = true
    }

    /** 댓글을 보내거나 지웠을 때 상세의 댓글 수. */
    fun bumpCommentCount(d: Int) = _state.update { s -> s.copy(post = s.post?.let { it.copy(commentCount = maxOf(0, it.commentCount + d)) }) }

    /** ★ 12-05 댓글 시트 메뉴 → 신고·차단 — 기존 신고 시트·차단 확인창. 끝나면 시트에서 바로 숨긴다(submitReport·confirmBlock). */
    fun reportComment(c: CommunityComment) = openReport(ReportTarget(REPORT_COMMENT, c.id))
    fun blockCommentAuthor(c: CommunityComment) {
        val uid = c.author.id ?: return
        openBlock(BlockTarget(uid, c.author.name, leaveAfter = false))
    }

    private fun loadOthers(p: StylePost) {
        val authorId = p.author.id ?: return
        viewModelScope.launch {
            feed.byAuthor(authorId, p.id).onSuccess { page -> _state.update { it.copy(others = page.items.filter { c -> c.id != p.id }) } }
        }
    }

    fun toggleTags() = _state.update { it.copy(showTags = !it.showTags) }

    /** 칩·상품 줄 누름 — 클릭 기록은 기다리지 않고(실패 무시) 바로 앱 안 브라우저.
     *  ★ 12-05 서버 나가기 주소(goUrl)로 연다 — 쇼핑몰에 이름표(utm·클릭번호)가 붙는다. 없으면 원래 주소. */
    fun openTag(tag: StyleTag) {
        tag.id?.let { id -> viewModelScope.launch { runCatching { posts.tagClick(id) } } }
        // ★ 12-05 글·태그 번호를 같이 넘긴다 — 쇼핑몰 화면 아래 글쓴이 줄(메시지 보내기).
        _events.tryEmit(tag.openUrl?.let { StylePostEvent.OpenUrl(it, postId, tag.id) } ?: StylePostEvent.ToastRes(R.string.style_tag_no_shop))
    }

    private inline fun requireLogin(block: () -> Unit) {
        if (!tokens.isLoggedIn) { _events.tryEmit(StylePostEvent.LoginRequired); return }
        block()
    }

    // ── 좋아요·관심 ──
    fun likePost() = requireLogin {
        if (_state.value.busy) return@requireLogin
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val r = posts.like(postId)
            _state.update { s ->
                val p = s.post
                if (r is ApiResult.Success && p != null) s.copy(busy = false, post = p.copy(likedByMe = r.data.liked, likeCount = r.data.likeCount))
                else s.copy(busy = false)
            }
        }
    }

    fun toggleScrap() = requireLogin {
        val p = _state.value.post ?: return@requireLogin
        val was = p.scrappedByMe
        _state.update { it.copy(post = p.copy(scrappedByMe = !was)) }
        viewModelScope.launch {
            when (val r = toggleScrap(ScrapTarget.STYLE, postId, was)) {
                is ToggleScrapResult.Done -> _events.tryEmit(StylePostEvent.ToastRes(if (r.liked) R.string.style_scrap_added else R.string.style_scrap_removed))
                is ToggleScrapResult.Failed -> {
                    _state.update { s -> s.copy(post = s.post?.copy(scrappedByMe = was)) }
                    _events.tryEmit(StylePostEvent.Toast(r.message))
                }
                ToggleScrapResult.LoginRequired -> _events.tryEmit(StylePostEvent.LoginRequired)
            }
        }
    }

    // ── 시트·확인창 ──
    fun openPostSheet(open: Boolean) {
        if (open && _state.value.post?.isMine != true && !tokens.isLoggedIn) { _events.tryEmit(StylePostEvent.LoginRequired); return }
        _state.update { it.copy(postSheet = open) }
    }
    fun askDeletePost(ask: Boolean) = _state.update { it.copy(postSheet = false, confirmDeletePost = ask) }
    fun editPost() { _state.update { it.copy(postSheet = false) }; _events.tryEmit(StylePostEvent.Edit(postId)) }
    fun openInsights() { _state.update { it.copy(postSheet = false) }; _events.tryEmit(StylePostEvent.Insights(postId)) }

    /**
     * ★ 12-05 보관·보관 해제 — 확인창 없이 바로. 상세는 그대로 두고(작성자는 계속 본다) 메뉴 글자·보관 띠만 바뀐다.
     *   목록 갱신 신호는 삭제와 같은 RESULT_STYLE — 스타일 탭·내 스타일·보관함이 다시 받아 그 글을 빼거나 넣는다.
     */
    fun toggleArchive() = requireLogin {
        val p = _state.value.post ?: return@requireLogin
        if (_state.value.busy || !p.isMine) return@requireLogin
        val target = !p.archived
        _state.update { it.copy(busy = true, postSheet = false) }
        viewModelScope.launch {
            when (val r = posts.setArchived(postId, target)) {
                is ApiResult.Success -> {
                    _state.update { s -> s.copy(busy = false, post = s.post?.copy(archived = r.data)) }
                    // ★ 12-05 3차 보관 = 목록에서 그 칸 빼기, 보관 해제 = 새 글처럼 다시 넣기
                    if (r.data) StyleResults.publishRemoved(postId) else StyleResults.publishCreated(postId)
                    _events.tryEmit(StylePostEvent.ToastRes(if (r.data) R.string.style_archived_done else R.string.style_unarchived_done))
                }
                is ApiResult.Error -> {
                    _state.update { it.copy(busy = false) }
                    _events.tryEmit(StylePostEvent.Toast(r.message))
                }
            }
        }
    }

    fun deletePost() = requireLogin {
        _state.update { it.copy(confirmDeletePost = false) }
        viewModelScope.launch {
            when (val r = posts.delete(postId)) {
                is ApiResult.Success -> {
                    StyleResults.publishRemoved(postId) // ★ 12-05 3차 목록은 그 칸만 뺀다
                    _events.tryEmit(StylePostEvent.ToastRes(R.string.style_deleted))
                    _events.tryEmit(StylePostEvent.Leave)
                }
                is ApiResult.Error -> _events.tryEmit(StylePostEvent.Toast(r.message))
            }
        }
    }

    fun openReport(target: ReportTarget?) {
        if (target == null) { _state.update { it.copy(report = null) }; return }
        requireLogin { _state.update { it.copy(report = target, postSheet = false) } }
    }

    fun submitReport(reason: String, detail: String) {
        val t = _state.value.report ?: return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val r = report(t.type, t.id, reason, detail)
            _state.update { it.copy(busy = false, report = null) }
            // ★ 12-05 댓글 시트 — 신고한 댓글은 바로 숨긴다.
            if (r is ApiResult.Success && t.type == REPORT_COMMENT) comments.hideComment(t.id)
            _events.tryEmit(StylePostEvent.ReportDone(r is ApiResult.Success, (r as? ApiResult.Error)?.message))
        }
    }

    fun openBlock(target: BlockTarget?) {
        if (target == null) { _state.update { it.copy(block = null) }; return }
        requireLogin { _state.update { it.copy(block = target, postSheet = false) } }
    }

    fun confirmBlock() {
        val t = _state.value.block ?: return
        _state.update { it.copy(block = null) }
        viewModelScope.launch {
            when (val r = blockUser(t.userId)) {
                is ApiResult.Success -> {
                    // ★ 12-05 댓글 시트 — 차단한 사람의 댓글은 바로 숨긴다.
                    comments.hideAuthor(t.userId)
                    _events.tryEmit(StylePostEvent.ToastRes(R.string.block_done))
                    AppResults.publish(setOf(StyleGridViewModel.RESULT_STYLE))
                    if (t.leaveAfter) _events.tryEmit(StylePostEvent.Leave) else reload()
                }
                is ApiResult.Error -> _events.tryEmit(StylePostEvent.Toast(r.message))
            }
        }
    }

    private fun com.muyeon.domain.model.style.StyleAuthor.toCommentAuthor() = CommunityAuthor(id, name, image, false)

    companion object {
        /** 신고 대상 이름 — 서버 reports targetType. */
        const val REPORT_POST = "STYLE_POST"
        const val REPORT_COMMENT = "STYLE_COMMENT"
    }
}
