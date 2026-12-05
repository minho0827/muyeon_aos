package com.muyeon.app.ui.style.comments

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.muyeon.app.R
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.CursorState
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.common.fetchCursorPages
import com.muyeon.domain.common.mergeCursorPage
import com.muyeon.domain.model.community.CommentMention
import com.muyeon.domain.model.community.CommentMentions
import com.muyeon.domain.model.community.CommunityAuthor
import com.muyeon.domain.model.community.CommunityComment
import com.muyeon.domain.usecase.style.StyleCommentUseCase
import com.muyeon.domain.usecase.style.StyleUserPageUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-05 스타일 댓글 시트 상태 — 무용연 iOS Shell/Style/Comments/StyleCommentsModel.swift(커밋 2ffbb4c)를 줄 단위로 옮겼다.
 *   상세 화면 ViewModel(StylePostViewModel)이 들고 있어서 시트를 닫았다 다시 열어도, 시트 위로 상대 스타일 페이지를 쌓았다 돌아와도
 *   목록·펼친 답글·쓰던 글이 그대로 남는다. 화면 값(높이·간격·글자)은 StyleCommentsSheet.kt 머리 주석과 [StyleCommentsMetrics].
 *
 *   서버(바꾸지 않음): GET /style/posts/{id}/comments(본댓글) · GET …/comments/{parentId}/replies(오래된 순)
 *   POST /style/posts/{id}/comments { body, parentId? } → 만든 댓글(답글의 답글은 서버가 본댓글 아래로 평탄화, 1단)
 *   PATCH·DELETE /style/comments/{id} · POST /style/comments/{id}/like → { liked, likeCount }
 *
 *   ★ 12-05 태그(@): 보낼 때 고른 사람을 mentions:[{id,name}] 로 함께(본문에 "@이름" 이 남은 것만, [CommentMentions.keep]),
 *   응답 댓글의 mentions 를 그대로 저장. 후보는 기존(글쓴이+댓글 단 사람) 아래에 GET /style/mention-search 결과를 붙인다
 *   (1글자부터 · 0.25초 디바운스 · 비로그인은 부르지 않음 · 실패면 기존 후보만).
 *
 *   상태는 Compose 스냅숏 상태(mutableStateOf)라 iOS @Observable 처럼 읽는 화면이 바로 다시 그린다.
 */
class StyleCommentsModel(
    val postId: Long,
    private val comment: StyleCommentUseCase,
    private val userPage: StyleUserPageUseCase,
    private val tokens: TokenStore,
    private val scope: CoroutineScope,
) {
    data class Replies(val items: List<CommunityComment> = emptyList(), val cursor: CursorState = CursorState.Initial, val loading: Boolean = false)

    sealed interface Event {
        data class Toast(val text: String) : Event
        data class ToastRes(val res: Int) : Event
        data object LoginRequired : Event
        /** 상세 화면의 댓글 수를 이만큼 바꾼다(+1 보냄 · -1 지움). */
        data class CountDelta(val delta: Int) : Event
        /** 남의 댓글 메뉴 → 신고·차단(상세 화면의 기존 신고 시트·차단 확인창을 쓴다). */
        data class Report(val comment: CommunityComment) : Event
        data class Block(val comment: CommunityComment) : Event
    }

    // 목록
    var comments by mutableStateOf<List<CommunityComment>>(emptyList()); private set
    var cursor by mutableStateOf(CursorState.Initial); private set
    var loading by mutableStateOf(false); private set
    /** 첫 쪽을 한 번이라도 다 받았나 — 받기 전엔 뼈대 줄(빈 목록 문구가 번쩍이지 않게). */
    var loadedOnce by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var replies by mutableStateOf<Map<Long, Replies>>(emptyMap()); private set
    /** 답글을 펼친 본댓글 — 처음엔 모두 접혀 "—— (사진) · 답글 N개" 한 줄. */
    var expanded by mutableStateOf<Set<Long>>(emptySet()); private set
    /** 신고한 댓글·차단한 사람 — 내 화면에서 바로 숨긴다(서버도 다음 조회부터 안 준다). */
    var hiddenCommentIds by mutableStateOf<Set<Long>>(emptySet()); private set
    var hiddenAuthorIds by mutableStateOf<Set<Long>>(emptySet()); private set

    // 입력
    /** 쓰던 글 — 시트를 닫아도 이 글(postId) 안에서는 남는다(임시저장). */
    var text by mutableStateOf("")
    var replyingTo by mutableStateOf<CommunityComment?>(null); private set
    var editing by mutableStateOf<CommunityComment?>(null); private set
    var sending by mutableStateOf(false); private set
    /** 입력칸 커서 요청(답글 달기·"첫 댓글을 남겨 보세요") — 입력칸이 받아 키보드를 띄우고 false 로 내린다. */
    var focusRequest by mutableStateOf(false)
    /** ★ 12-05 이번 글에 고른 태그(답글이면 그 사람, 수정이면 그 댓글의 mentions 로 시작). 보낼 때 본문에 남은 것만 간다. */
    var picked by mutableStateOf<List<CommentMention>>(emptyList()); private set
    /** ★ 12-05 서버 태그 찾기 결과 — [mentionRemoteQuery] 글자에 대한 것. 받는 중이면 [mentionSearching]. */
    var mentionRemote by mutableStateOf<List<CommunityAuthor>>(emptyList()); private set
    var mentionRemoteQuery by mutableStateOf<String?>(null); private set
    var mentionSearching by mutableStateOf(false); private set
    private var mentionJob: Job? = null
    /** 입력줄 내 사진(로그인이면 한 번 받는다). */
    var myImage by mutableStateOf<String?>(null); private set

    // 메뉴·확인창
    var menuTarget by mutableStateOf<CommunityComment?>(null)
    var deleteTarget by mutableStateOf<CommunityComment?>(null)

    // 알림으로 들어온 댓글
    private var scrollTarget: Long? = null
    var highlightedId by mutableStateOf<Long?>(null); private set
    /** 그 자리로 내려갈 id(보낸 직후·알림 댓글). 목록이 받아 스크롤하고 null 로 내린다. */
    var scrollRequest by mutableStateOf<Long?>(null)

    /** 시트가 열려 있나 — 상세 화면이 살아 있는 동안 남는다(상대 스타일 페이지에서 돌아와도 시트 그대로). */
    var open by mutableStateOf(false)

    /** 이 글 작성자(멘션 후보 맨 앞). */
    var postAuthor by mutableStateOf<CommunityAuthor?>(null)

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 16)
    val events: SharedFlow<Event> = _events.asSharedFlow()

    private var started = false
    private val likeBusy = HashSet<Long>()
    private val deleteBusy = HashSet<Long>()

    val isLoggedIn: Boolean get() = tokens.isLoggedIn
    private val myUserId: Long? get() = tokens.myUserId()

    // ── 열기 ──

    /** 시트가 처음 열릴 때 한 번 — 위 화면에서 돌아와도 다시 받지 않는다. */
    fun start(scrollTo: Long?) {
        if (scrollTo != null) scrollTarget = scrollTo
        if (started) { if (scrollTo != null) resolveScrollTarget(); return }
        started = true
        scope.launch { load(reset = true) }
        loadMyImage()
    }

    /** 당겨서 새로고침·스타일 바뀜 — 시트를 한 번이라도 열었을 때만(안 열었으면 열 때 받는다). */
    suspend fun reloadIfStarted() {
        if (!started) return
        load(reset = true)
        for (id in expanded) loadReplies(id, reset = true)
    }

    private fun loadMyImage() {
        val me = myUserId
        if (myImage != null || !isLoggedIn || me == null) return
        scope.launch { (userPage.page(me) as? ApiResult.Success)?.let { myImage = it.data.user.image } }
    }

    // ── 목록 ──

    suspend fun load(reset: Boolean = false) {
        if (loading || !(reset || cursor.hasMore)) return
        loading = true; error = null
        val start = if (reset) null else cursor.nextCursor
        val existing: Set<Long> = if (reset) emptySet() else comments.mapTo(HashSet()) { it.id }
        if (!reset) cursor = cursor.retrying()
        val f = fetchCursorPages(start, existing, { it.id }) { c -> comment.list(postId, null, c) }
        comments = if (reset && f.pages > 0) f.items else mergeCursorPage(comments, f.items, replace = false) { it.id }
        cursor = (if (reset) CursorState.Initial else cursor).applied(f)
        loading = false; error = f.error
        if (f.pages > 0 || f.error != null) loadedOnce = true
        resolveScrollTarget()
    }

    fun loadMore() { scope.launch { load() } }

    suspend fun loadReplies(parent: Long, reset: Boolean = false) {
        val cur = replies[parent] ?: Replies()
        if (cur.loading || !(reset || cur.cursor.hasMore)) return
        replies = replies + (parent to cur.copy(loading = true))
        val start = if (reset) null else cur.cursor.nextCursor
        val existing: Set<Long> = if (reset) emptySet() else cur.items.mapTo(HashSet()) { it.id }
        val f = fetchCursorPages(start, existing, { it.id }) { c -> comment.list(postId, parent, c) }
        val r = replies[parent] ?: cur
        replies = replies + (parent to r.copy(
            items = if (reset && f.pages > 0) f.items else mergeCursorPage(r.items, f.items, replace = false) { it.id },
            cursor = (if (reset) CursorState.Initial else r.cursor).applied(f),
            loading = false,
        ))
        resolveScrollTarget()
    }

    fun loadMoreReplies(parent: Long) { scope.launch { loadReplies(parent) } }

    fun isVisible(c: CommunityComment): Boolean =
        c.id !in hiddenCommentIds && !(c.author.id?.let { it in hiddenAuthorIds } ?: false)

    val visibleParents: List<CommunityComment> get() = comments.filter { it.parentId == null && isVisible(it) }
    fun visibleReplies(parent: Long): List<CommunityComment> = (replies[parent]?.items ?: emptyList()).filter(::isVisible)

    /** 접힘 줄에 쓸 답글 수 — 받은 답글을 끝까지 받았으면 그 수(숨김 뺌), 아니면 서버 replyCount. */
    fun replyCount(c: CommunityComment): Int {
        val r = replies[c.id]
        if (r != null && r.cursor.loaded && !r.cursor.hasMore) return visibleReplies(c.id).size
        return maxOf(c.replyCount, visibleReplies(c.id).size)
    }

    fun toggleReplies(parent: Long) {
        if (parent in expanded) { expanded = expanded - parent; return }
        expanded = expanded + parent
        if (replies[parent]?.cursor?.loaded != true) scope.launch { loadReplies(parent, reset = true) }
    }

    /** 머리 "댓글 N" — 상세 글의 댓글 수(서버). 글이 아직 없으면 받은 본댓글+답글 수. */
    fun headerCount(postCount: Int?): Int = postCount ?: comments.sumOf { 1 + it.replyCount }

    // ── 멘션 후보 — 이 글 작성자 + 이 글에 댓글 단 사람(나 빼고, 이름 겹침 없이) ──

    val mentionPeople: List<CommunityAuthor>
        get() {
            val seen = HashSet<String>()
            val me = myUserId
            val all = listOfNotNull(postAuthor) + comments.map { it.author } + replies.values.flatMap { r -> r.items.map { it.author } }
            return all.filter { a -> val n = a.name; !n.isNullOrEmpty() && (me == null || a.id != me) && seen.add(n) }
        }

    /**
     * ★ 12-05 지금 "@글자" 에 보여 줄 후보 — 기존 후보(이름 부분 일치) 아래에 서버 결과(같은 글자로 받은 것만)를 붙인다.
     *   같은 id·나 자신은 빼고, 이름이 같은 사람은 기존 후보 쪽을 남긴다.
     */
    fun mentionOptions(q: String): List<CommunityAuthor> {
        val local = mentionCandidates(mentionPeople, q)
        val remote = if (q.isNotBlank() && mentionRemoteQuery == q.trim()) mentionRemote else emptyList()
        return mergeMentionCandidates(local, remote, myUserId)
    }

    /**
     * ★ 12-05 서버 태그 찾기 — 입력 끝 "@글자"(null = 후보 닫힘)가 바뀔 때마다 부른다. 0.25초 안에 또 바뀌면 앞의 것은 버린다.
     *   빈 글자·비로그인은 부르지 않는다. 실패하면 서버 결과 없음(기존 후보만).
     */
    fun searchMentions(q: String?) {
        val k = q?.trim().orEmpty()
        mentionJob?.cancel()
        if (k.isEmpty() || !isLoggedIn) {
            mentionJob = null; mentionSearching = false
            if (k.isEmpty()) { mentionRemote = emptyList(); mentionRemoteQuery = null }
            return
        }
        if (k == mentionRemoteQuery) { mentionSearching = false; return }
        mentionSearching = true
        mentionJob = scope.launch {
            delay(MENTION_DEBOUNCE_MILLIS)
            val found = comment.searchMentions(k, postId)
            if (!isActive) return@launch
            mentionRemote = found.orEmpty()
            mentionRemoteQuery = k
            mentionSearching = false
        }
    }

    /** ★ 12-05 후보 하나 고르기 — 입력 끝 "@글자" 를 "@이름 " 으로 바꾸고 태그 목록에 넣는다. */
    fun pick(a: CommunityAuthor) {
        text = pickMention(text, a)
        val id = a.id; val name = a.name
        if (id != null && id > 0 && !name.isNullOrBlank() && picked.none { it.id == id }) picked = picked + CommentMention(id, name)
    }

    // ── 입력 — 답글 · 수정 · 보내기 ──

    fun startReply(to: CommunityComment) {
        if (!requireLogin()) return
        replyingTo = to; editing = null
        text = to.author.name?.let { "@$it " } ?: ""
        // 답글은 그 사람을 태그한 것으로 둔다(서버가 답글 알림과 겹치면 하나만 보낸다).
        picked = to.author.id?.let { id -> to.author.name?.takeIf { it.isNotBlank() }?.let { listOf(CommentMention(id, it)) } } ?: emptyList()
        focusRequest = true
    }
    fun cancelReply() { replyingTo = null; text = ""; picked = emptyList() }

    fun startEdit(c: CommunityComment) {
        if (c.deleted || !c.isMine) return
        menuTarget = null
        editing = c; replyingTo = null; text = c.body; picked = c.mentions; focusRequest = true
    }
    fun cancelEdit() { editing = null; text = ""; picked = emptyList() }

    /** 보내기 — 연타 막기(sending). 성공하면 본댓글은 맨 위·답글은 그 본댓글 답글 끝에 넣고 그 자리로 내려간다. */
    fun submit() {
        if (!requireLogin()) return
        val body = text.trim()
        if (body.isEmpty() || sending) return
        sending = true
        val editingNow = editing
        val replyNow = replyingTo
        val pickedNow = picked
        scope.launch {
            try {
                if (editingNow != null) {
                    when (val r = comment.update(editingNow.id, body, pickedNow)) {
                        null -> Unit
                        is ApiResult.Error -> fail(r)
                        is ApiResult.Success -> {
                            val b = body.take(StyleCommentUseCaseMax)
                            // 서버가 고친 댓글을 주면 그 mentions, 못 읽으면 보낸 것(본문에 남은 것만).
                            val ms = r.data?.mentions ?: CommentMentions.keep(b, pickedNow)
                            replace(editingNow.id) { it.copy(body = r.data?.body?.takeIf { s -> s.isNotEmpty() } ?: b, mentions = ms) }
                            editing = null; text = ""; picked = emptyList()
                        }
                    }
                    return@launch
                }
                val parent = replyNow?.let { it.parentId ?: it.id }
                when (val r = comment.add(postId, body, parent, pickedNow)) {
                    null -> Unit
                    is ApiResult.Error -> fail(r)
                    is ApiResult.Success -> {
                        text = ""; replyingTo = null; picked = emptyList()
                        _events.tryEmit(Event.CountDelta(1))
                        val made = r.data
                        if (made == null) { load(reset = true); return@launch }
                        if (parent != null) {
                            val cur = replies[parent] ?: Replies()
                            if (cur.items.none { it.id == made.id }) replies = replies + (parent to cur.copy(items = cur.items + made))
                            replace(parent) { it.copy(replyCount = it.replyCount + 1) }
                            expanded = expanded + parent
                        } else if (comments.none { it.id == made.id }) {
                            comments = listOf(made) + comments
                        }
                        scrollRequest = made.id
                    }
                }
            } finally {
                sending = false
            }
        }
    }

    // ── 하트 — 바로 바꾸고(낙관적) 실패하면 되돌린다 ──

    fun toggleLike(c: CommunityComment) {
        if (!requireLogin() || c.id in likeBusy) return
        likeBusy += c.id
        val before = c
        val on = !c.likedByMe
        replace(c.id) { it.copy(likeCount = maxOf(0, it.likeCount + if (on) 1 else -1), likedByMe = on) }
        scope.launch {
            try {
                when (val r = comment.like(c.id)) {
                    is ApiResult.Success -> replace(c.id) { it.copy(likeCount = r.data.likeCount, likedByMe = r.data.liked) }
                    is ApiResult.Error -> {
                        replace(c.id) { before }
                        if (r.statusCode == 401) _events.tryEmit(Event.LoginRequired) else fail(r)
                    }
                }
            } finally {
                likeBusy -= c.id
            }
        }
    }

    // ── 메뉴 — 내 댓글: 수정·삭제 / 남의 댓글: 신고·차단 ──

    fun openMenu(c: CommunityComment) {
        if (c.deleted) return
        if (!requireLogin()) return
        menuTarget = c
    }

    fun report(c: CommunityComment) { menuTarget = null; _events.tryEmit(Event.Report(c)) }
    fun block(c: CommunityComment) { menuTarget = null; _events.tryEmit(Event.Block(c)) }
    fun askDelete(c: CommunityComment) { menuTarget = null; deleteTarget = c }
    fun edit(c: CommunityComment) { menuTarget = null; startEdit(c) }

    fun confirmDelete() {
        val c = deleteTarget ?: return
        deleteTarget = null
        // 연타 막기 — 같은 댓글을 지우는 중이면 다시 보내지 않는다.
        if (!deleteBusy.add(c.id)) return
        scope.launch {
            try { deleteNow(c) } finally { deleteBusy -= c.id }
        }
    }

    private suspend fun deleteNow(c: CommunityComment) {
        run {
            when (val r = comment.delete(c.id)) {
                is ApiResult.Error -> fail(r)
                is ApiResult.Success -> {
                    val p = c.parentId
                    if (p != null) {
                        val cur = replies[p] ?: Replies()
                        replies = replies + (p to cur.copy(items = cur.items.filter { it.id != c.id }))
                        replace(p) { it.copy(replyCount = maxOf(0, it.replyCount - 1)) }
                    } else if (c.replyCount > 0) {
                        // 답글이 달린 본댓글은 자리를 남긴다(서버도 "삭제된 댓글" 줄로 준다). 글은 화면이 R.string.style_cmt_gone 으로.
                        replace(c.id) { it.copy(author = CommunityAuthor(null, null, null, false), body = "", likeCount = 0, likedByMe = false, isMine = false, deleted = true) }
                    } else {
                        comments = comments.filter { it.id != c.id }
                    }
                    if (editing?.id == c.id) cancelEdit()
                    if (replyingTo?.id == c.id) cancelReply()
                    _events.tryEmit(Event.CountDelta(-1))
                    _events.tryEmit(Event.ToastRes(R.string.style_cmt_deleted))
                }
            }
        }
    }

    fun hideComment(id: Long) { hiddenCommentIds = hiddenCommentIds + id }
    fun hideAuthor(id: Long) { hiddenAuthorIds = hiddenAuthorIds + id }

    // ── 알림으로 들어온 댓글 — 찾아 내려가 1.5초 칠하기 ──

    /**
     * 찾을 댓글이 접힌 답글이면 본댓글을 먼저 편다. 목록에 없으면 다음 쪽을 받고, 더 없으면 "삭제된 댓글이에요."
     *   답글 id 는 본댓글 목록에 없어서 — 답글이 있는 본댓글의 첫 쪽을 차례로 받아 본다(받으면 여기로 다시 온다).
     */
    fun resolveScrollTarget() {
        val target = scrollTarget ?: return
        if (!loadedOnce) return
        val parents = visibleParents
        if (parents.any { it.id == target }) { hit(target); return }
        for (p in parents) {
            if (visibleReplies(p.id).any { it.id == target }) { expanded = expanded + p.id; hit(target); return }
        }
        parents.firstOrNull { it.replyCount > 0 && replies[it.id]?.cursor?.loaded != true }?.let { p ->
            if (replies[p.id]?.loading != true) scope.launch { loadReplies(p.id, reset = true) }
            return
        }
        parents.firstOrNull { replies[it.id]?.cursor?.hasMore == true }?.let { p ->
            if (replies[p.id]?.loading != true) scope.launch { loadReplies(p.id) }
            return
        }
        if (cursor.hasMore) {
            if (!loading) scope.launch { load() }
            return
        }
        scrollTarget = null
        _events.tryEmit(Event.ToastRes(R.string.style_cmt_gone))
    }

    private fun hit(id: Long) {
        scrollTarget = null
        scrollRequest = id
        highlightedId = id
        scope.launch {
            delay(StyleCommentsMetrics.HIGHLIGHT_MILLIS)
            if (highlightedId == id) highlightedId = null
        }
    }

    // ── 도움 ──

    /** 비로그인이면 로그인 화면으로 보내고 false. */
    fun requireLogin(): Boolean {
        if (isLoggedIn) return true
        _events.tryEmit(Event.LoginRequired)
        return false
    }

    private fun fail(e: ApiResult.Error) { _events.tryEmit(Event.Toast(e.message)) }

    private fun replace(id: Long, f: (CommunityComment) -> CommunityComment) {
        comments.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let { i -> comments = comments.toMutableList().also { it[i] = f(it[i]) } }
        var changed = false
        val next = replies.mapValues { (_, v) ->
            val i = v.items.indexOfFirst { it.id == id }
            if (i < 0) v else { changed = true; v.copy(items = v.items.toMutableList().also { it[i] = f(it[i]) }) }
        }
        if (changed) replies = next
    }

    private companion object {
        val StyleCommentUseCaseMax = StyleCommentUseCase.COMMENT_MAX
        /** ★ 12-05 태그 찾기 디바운스(PACERA MentionSearchService 와 같은 0.25초). */
        const val MENTION_DEBOUNCE_MILLIS = 250L
    }
}

/** ★ 12-05 후보 합치기 — 기존 후보 그대로 두고, 서버 결과 중 id·이름이 겹치지 않고 내가 아닌 사람만 아래에 붙인다. */
internal fun mergeMentionCandidates(local: List<CommunityAuthor>, remote: List<CommunityAuthor>, me: Long?): List<CommunityAuthor> {
    val ids = local.mapNotNullTo(HashSet()) { it.id }
    val names = local.mapNotNullTo(HashSet()) { it.name }
    val extra = remote.filter { a ->
        val id = a.id; val n = a.name
        id != null && !n.isNullOrEmpty() && id != me && ids.add(id) && names.add(n)
    }
    return local + extra
}
