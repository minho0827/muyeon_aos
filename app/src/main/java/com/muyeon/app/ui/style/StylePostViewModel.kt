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
import com.muyeon.app.ui.community.RepliesState
import com.muyeon.app.ui.community.ReportTarget
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.CursorState
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.common.fetchCursorPages
import com.muyeon.domain.common.mergeCursorPage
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
    /** 사진 위 칩 보이기 — 기본 숨김, 사진을 누르면 토글(iOS 같음). */
    val showTags: Boolean = false,
    val others: List<StyleCard> = emptyList(),
    val comments: List<CommunityComment> = emptyList(),
    val commentCursor: CursorState = CursorState.Initial,
    val commentsLoading: Boolean = false,
    val commentsError: String? = null,
    val replies: Map<Long, RepliesState> = emptyMap(),
    val text: String = "",
    val replyTo: Long? = null,
    val replyText: String = "",
    val editId: Long? = null,
    val editText: String = "",
    val busy: Boolean = false,
    val postSheet: Boolean = false,
    val myCommentSheet: CommunityComment? = null,
    val otherCommentSheet: CommunityComment? = null,
    val confirmDeleteComment: Long? = null,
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
    data class OpenUrl(val url: String) : StylePostEvent
    data class ReportDone(val ok: Boolean, val message: String?) : StylePostEvent
}

/**
 * ★ 2026-12-05 스타일 상세 — CommunityPostViewModel 과 같은 흐름(댓글·답글·신고·차단), 스타일 API 로.
 *   보기는 공개, 좋아요·관심·댓글·신고·차단은 로그인. 칩 누름은 클릭 기록을 보내고(기다리지 않음) 바로 브라우저.
 */
class StylePostViewModel(
    savedState: SavedStateHandle,
    private val posts: StylePostUseCase,
    private val feed: GetStyleFeedUseCase,
    private val comment: StyleCommentUseCase,
    private val toggleScrap: ToggleScrapUseCase,
    private val report: ReportUseCase,
    private val blockUser: BlockUserUseCase,
    private val tokens: TokenStore,
) : ViewModel() {
    val postId: Long = savedState.get<String>(Screen.StylePost.ARG_ID)?.toLongOrNull() ?: 0L

    private val _state = MutableStateFlow(StylePostUiState())
    val state: StateFlow<StylePostUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<StylePostEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<StylePostEvent> = _events.asSharedFlow()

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
                    loadOthers(r.data)
                }
                is ApiResult.Error -> {
                    if (r.statusCode == 404) { _events.tryEmit(StylePostEvent.Leave); return@launch }
                    _state.update { it.copy(loading = false, failed = it.post == null) }
                    if (_state.value.post == null) return@launch
                }
            }
            loadComments(reset = true)
            _state.value.replies.filterValues { it.open }.keys.forEach { loadReplies(it, reset = true) }
        }
    }

    private fun loadOthers(p: StylePost) {
        val authorId = p.author.id ?: return
        viewModelScope.launch {
            feed.byAuthor(authorId, p.id).onSuccess { page -> _state.update { it.copy(others = page.items.filter { c -> c.id != p.id }) } }
        }
    }

    fun toggleTags() = _state.update { it.copy(showTags = !it.showTags) }

    /** 칩·상품 줄 누름 — 클릭 기록은 기다리지 않고(실패 무시) 바로 앱 안 브라우저. */
    fun openTag(tag: StyleTag) {
        tag.id?.let { id -> viewModelScope.launch { runCatching { posts.tagClick(id) } } }
        _events.tryEmit(StylePostEvent.OpenUrl(tag.url))
    }

    // ── 댓글 ──
    fun loadComments(reset: Boolean = false) {
        val s = _state.value
        if (s.commentsLoading || (!reset && !s.commentCursor.hasMore)) return
        _state.update { it.copy(commentsLoading = true, commentsError = null, commentCursor = if (reset) CursorState.Initial else it.commentCursor.retrying()) }
        viewModelScope.launch {
            val start = if (reset) null else s.commentCursor.nextCursor
            val existing = if (reset) emptySet() else s.comments.mapTo(HashSet()) { it.id }
            val fetch = fetchCursorPages(start, existing, { it.id }) { c -> comment.list(postId, null, c) }
            _state.update {
                it.copy(
                    comments = if (reset && fetch.pages > 0) fetch.items else mergeCursorPage(it.comments, fetch.items, replace = false) { c -> c.id },
                    commentCursor = (if (reset) CursorState.Initial else it.commentCursor).applied(fetch),
                    commentsLoading = false,
                    commentsError = fetch.error,
                )
            }
        }
    }

    fun toggleReplies(parentId: Long) {
        val cur = _state.value.replies[parentId] ?: RepliesState()
        val open = !cur.open
        _state.update { it.copy(replies = it.replies + (parentId to cur.copy(open = open))) }
        if (open && !cur.cursor.loaded) loadReplies(parentId, reset = true)
    }

    fun loadReplies(parentId: Long, reset: Boolean = false) {
        val cur = _state.value.replies[parentId] ?: RepliesState(open = true)
        if (cur.loading || (!reset && !cur.cursor.hasMore)) return
        _state.update { it.copy(replies = it.replies + (parentId to cur.copy(loading = true))) }
        viewModelScope.launch {
            val start = if (reset) null else cur.cursor.nextCursor
            val existing = if (reset) emptySet() else cur.items.mapTo(HashSet()) { it.id }
            val fetch = fetchCursorPages(start, existing, { it.id }) { c -> comment.list(postId, parentId, c) }
            _state.update {
                val r = it.replies[parentId] ?: cur
                it.copy(replies = it.replies + (parentId to r.copy(
                    items = if (reset && fetch.pages > 0) fetch.items else mergeCursorPage(r.items, fetch.items, replace = false) { c -> c.id },
                    cursor = (if (reset) CursorState.Initial else r.cursor).applied(fetch),
                    loading = false,
                )))
            }
        }
    }

    fun onText(v: String) = _state.update { it.copy(text = v) }
    fun onReplyText(v: String) = _state.update { it.copy(replyText = v) }
    fun onEditText(v: String) = _state.update { it.copy(editText = v) }

    /** 답글은 1단 — 답글에 답하면 같은 줄기(최상위 댓글)에 "@이름 " 을 미리 넣어 단다. */
    fun openReply(c: CommunityComment, isReply: Boolean) {
        if (_state.value.replyTo == c.id) { _state.update { it.copy(replyTo = null, replyText = "") }; return }
        _state.update { it.copy(replyTo = c.id, replyText = if (isReply && c.author.name != null) "@${c.author.name} " else "") }
    }

    fun startEdit(c: CommunityComment) = _state.update { it.copy(editId = c.id, editText = c.body, myCommentSheet = null) }
    fun cancelEdit() = _state.update { it.copy(editId = null, editText = "") }

    private inline fun requireLogin(block: () -> Unit) {
        if (!tokens.isLoggedIn) { _events.tryEmit(StylePostEvent.LoginRequired); return }
        block()
    }

    fun addComment() = requireLogin {
        val body = _state.value.text
        mutate { comment.add(postId, body, null)?.onSuccess { _state.update { it.copy(text = "") } } }
    }

    /** 답글 — 답글에 답해도 그 답글 id 를 보낸다(서버가 최상위 댓글 아래로 평탄화하고, 답한 사람에게도 알린다). */
    fun addReply(targetId: Long) = requireLogin {
        val body = _state.value.replyText
        mutate { comment.add(postId, body, targetId)?.onSuccess { _state.update { it.copy(replyText = "", replyTo = null) } } }
    }

    fun saveEdit(c: CommunityComment) = requireLogin {
        val body = _state.value.editText
        mutate { comment.update(c.id, body)?.onSuccess { _state.update { it.copy(editId = null, editText = "") } } }
    }

    fun confirmDeleteComment() = requireLogin {
        val id = _state.value.confirmDeleteComment ?: return@requireLogin
        _state.update { it.copy(confirmDeleteComment = null) }
        mutate { comment.delete(id) }
    }

    private fun mutate(call: suspend () -> ApiResult<Unit>?) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val r = call()
            _state.update { it.copy(busy = false) }
            when (r) {
                null -> Unit
                is ApiResult.Error -> _events.tryEmit(StylePostEvent.Toast(r.message))
                is ApiResult.Success -> reload()
            }
        }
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

    fun likeComment(c: CommunityComment) = requireLogin {
        if (_state.value.busy) return@requireLogin
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val r = comment.like(c.id)
            _state.update { s ->
                if (r !is ApiResult.Success) return@update s.copy(busy = false)
                fun upd(x: CommunityComment) = if (x.id == c.id) x.copy(likedByMe = r.data.liked, likeCount = r.data.likeCount) else x
                s.copy(busy = false, comments = s.comments.map(::upd), replies = s.replies.mapValues { (_, v) -> v.copy(items = v.items.map(::upd)) })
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
    fun openCommentSheet(c: CommunityComment?) = _state.update {
        if (c == null) it.copy(myCommentSheet = null, otherCommentSheet = null)
        else if (c.isMine) it.copy(myCommentSheet = c) else it.copy(otherCommentSheet = c)
    }
    fun askDeleteComment(c: CommunityComment) = _state.update { it.copy(myCommentSheet = null, confirmDeleteComment = c.id) }
    fun dismissDeleteComment() = _state.update { it.copy(confirmDeleteComment = null) }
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
                    AppResults.publish(setOf(StyleGridViewModel.RESULT_STYLE))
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
                    AppResults.publish(setOf(StyleGridViewModel.RESULT_STYLE))
                    _events.tryEmit(StylePostEvent.ToastRes(R.string.style_deleted))
                    _events.tryEmit(StylePostEvent.Leave)
                }
                is ApiResult.Error -> _events.tryEmit(StylePostEvent.Toast(r.message))
            }
        }
    }

    fun openReport(target: ReportTarget?) {
        if (target == null) { _state.update { it.copy(report = null) }; return }
        requireLogin { _state.update { it.copy(report = target, otherCommentSheet = null, postSheet = false) } }
    }

    fun submitReport(reason: String, detail: String) {
        val t = _state.value.report ?: return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val r = report(t.type, t.id, reason, detail)
            _state.update { it.copy(busy = false, report = null) }
            _events.tryEmit(StylePostEvent.ReportDone(r is ApiResult.Success, (r as? ApiResult.Error)?.message))
        }
    }

    fun openBlock(target: BlockTarget?) {
        if (target == null) { _state.update { it.copy(block = null) }; return }
        requireLogin { _state.update { it.copy(block = target, otherCommentSheet = null, postSheet = false) } }
    }

    fun confirmBlock() {
        val t = _state.value.block ?: return
        _state.update { it.copy(block = null) }
        viewModelScope.launch {
            when (val r = blockUser(t.userId)) {
                is ApiResult.Success -> {
                    _events.tryEmit(StylePostEvent.ToastRes(R.string.block_done))
                    AppResults.publish(setOf(StyleGridViewModel.RESULT_STYLE))
                    if (t.leaveAfter) _events.tryEmit(StylePostEvent.Leave) else reload()
                }
                is ApiResult.Error -> _events.tryEmit(StylePostEvent.Toast(r.message))
            }
        }
    }

    companion object {
        /** 신고 대상 이름 — 서버 reports targetType. */
        const val REPORT_POST = "STYLE_POST"
        const val REPORT_COMMENT = "STYLE_COMMENT"
    }
}
