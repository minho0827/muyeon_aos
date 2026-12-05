package com.muyeon.app.ui.chat.community

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.chat.socket.ChatEvent
import com.muyeon.app.chat.socket.ChatEventBus
import com.muyeon.app.chat.socket.ChatSocketManager
import com.muyeon.app.chat.socket.ChatSocketManager.CommunitySendResult
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-04 커뮤니티 방 상태 하나 — iOS `CommunityRoomViewModel.swift`.
 *  방 정보(내 모습·공지·인원) + 메시지(순번) + 보내기(낙관적).
 *   - 입장 = 방 정보 → 마지막 50개(cursor=seq) → 소켓 입장(ack). 입장 ack 마다(재연결 포함) afterSeq 로 빈 곳만 채운다.
 *   - 내 글 판단 = sender.memberId == me.memberId(익명은 회원 id 가 오지 않는다).
 *   - 내보내짐·방 없어짐은 화면을 막고(removedReason) 보내기를 멈춘다.
 *  화면(NavBackStackEntry)에 붙어 방을 떠나면 onCleared → 소켓 방 나가기.
 */
class CommunityRoomViewModel(
    val roomId: Int,
    val title: String,
    initialMuted: Boolean,
    private val api: CommunityChatApi,
    /** 사진 줄이기(ChatImageCompressor)에만 — 앱 Context. */
    private val appContext: android.content.Context,
) : ViewModel() {

    var state by mutableStateOf<CommunityUiState>(CommunityUiState.Loading)
        private set
    var room by mutableStateOf<CommunityRoomState?>(null)
        private set
    var messages by mutableStateOf<List<CommunityMessage>>(emptyList())
        private set
    var hasOlder by mutableStateOf(false)
        private set
    var loadingOlder by mutableStateOf(false)
        private set
    var failedIds by mutableStateOf<Set<Int>>(emptySet())
        private set

    /** 내보내짐·방 없어짐·나감 — 값이 있으면 화면을 막는다(KICKED | CLOSED | LEFT | NOT_MEMBER). */
    var removedReason by mutableStateOf<String?>(null)
        private set
    var input by mutableStateOf("")
    var muted by mutableStateOf(initialMuted)
        private set

    /** 한 번 보일 안내(토스트) — 리소스 id 또는 서버 문구. 화면이 보이고 나면 [consumeToast]. */
    var toast by mutableStateOf<CommunityError?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    /** 새 글이 오면 바닥으로 — 화면이 이 값의 변화를 본다. */
    var bottomTick by mutableIntStateOf(0)
        private set

    /** ★ 12-05 참여자별 읽은 순번(memberId → seq) — 읽음 숫자. 방 상태가 시작값, community-read 로 올라간다. */
    var reads by mutableStateOf<Map<Int, Int>>(emptyMap())
        private set

    /** ★ 12-05 답장할 원문 — 입력창 위 답장 바. */
    var replyTarget by mutableStateOf<CommunityMessage?>(null)
        private set

    /** ★ 12-05 보내는 중 사진 말풍선의 진행(0~1, 올린 장 수 / 전체). */
    var uploadProgress by mutableStateOf<Map<Int, Float>>(emptyMap())
        private set

    private var pendingSeq = -1
    private var filling = false
    private var joinedSocket = false
    private var started = false

    val me: CommunityMember? get() = room?.me
    val amOwner: Boolean get() = room?.amOwner ?: false
    val canSend: Boolean get() = removedReason == null && room != null && input.isNotBlank()

    fun isMine(m: CommunityMessage): Boolean {
        val mid = me?.memberId?.takeIf { it > 0 } ?: return false
        return m.sender?.memberId == mid
    }

    init {
        viewModelScope.launch {
            ChatEventBus.events.collect { e -> onEvent(e) }
        }
    }

    private fun onEvent(e: ChatEvent) {
        when (e) {
            is ChatEvent.CommunityJoinResult -> if (e.roomId == roomId) {
                if (e.ok) fillGap() else removed("NOT_MEMBER")
            }
            is ChatEvent.CommunityMessageEvent -> if (e.roomId == roomId) {
                if (e.changed) replace(e.message) else receive(e.message)
            }
            is ChatEvent.CommunityNotice -> if (e.roomId == roomId) room = room?.copy(notice = e.notice)
            is ChatEvent.CommunityMembersChanged -> if (e.roomId == roomId) reloadRoom()
            is ChatEvent.CommunityRoomInfo -> if (e.roomId == roomId) reloadRoom()
            is ChatEvent.CommunityRoomRemoved -> if (e.roomId == roomId) removed(e.reason)
            is ChatEvent.CommunityRead -> if (e.roomId == roomId) reads = CommunityReadRules.apply(reads, e.memberId, e.seq)
            is ChatEvent.CommunityPollUpdated -> if (e.roomId == roomId) {
                CommunityPollMerge.apply(messages, e.poll).let { if (it !== messages) messages = it }
            }
            is ChatEvent.MessageReaction -> if (e.roomId == roomId) refreshMessage(e.messageId)
            else -> Unit
        }
    }

    // ───────── 시작·끝 ─────────

    fun start() {
        if (started) return
        started = true
        load()
    }

    fun retry() {
        state = CommunityUiState.Loading
        load()
    }

    private fun load() {
        viewModelScope.launch {
            state = CommunityUiState.Loading
            runCatching {
                val s = api.roomState(roomId)
                val page = api.messages(roomId)
                s to page
            }.onSuccess { (s, page) ->
                room = s
                reads = s.reads
                messages = page.messages.sortedWith(CommunityMessage.displayOrder)
                hasOlder = page.hasMore
                state = CommunityUiState.Content
                bottomTick++
                connect()
            }.onFailure { e ->
                val err = e.asCommunityError()
                when (err.code) {
                    CommunityError.NOT_MEMBER -> { state = CommunityUiState.Content; removedReason = "NOT_MEMBER" }
                    CommunityError.NOT_FOUND -> { state = CommunityUiState.Content; removedReason = "CLOSED" }
                    else -> state = CommunityUiState.Error(err)
                }
            }
        }
    }

    private fun connect() {
        if (joinedSocket) return
        joinedSocket = true
        ChatSocketManager.joinCommunityRoom(roomId)
    }

    private fun disconnect() {
        if (!joinedSocket) return
        joinedSocket = false
        ChatSocketManager.leaveCommunityRoom(roomId)
    }

    override fun onCleared() {
        disconnect()
        super.onCleared()
    }

    /** 끊긴 동안 온 글 채우기 — 한 번에 하나, 최대 500개. 끝나면 읽음. */
    fun fillGap() {
        if (room == null || removedReason != null || filling) return
        filling = true
        viewModelScope.launch {
            try {
                // 처음 들어온 방은 받은 글이 없을 수 있다 — 입장 경계(visibleFromSeq)부터 채워 "들어왔어요"를 본다.
                var after = maxOf(CommunityMessageMerge.lastSeq(messages), room?.visibleFromSeq ?: 0)
                repeat(10) {
                    val page = runCatching { api.messages(roomId, afterSeq = after) }.getOrNull() ?: return@launch
                    merge(page.messages)
                    val next = page.messages.mapNotNull { m -> m.seq }.maxOrNull()
                    if (!page.hasMore || next == null || next <= after) return@launch
                    after = next
                }
            } finally {
                filling = false
                if (removedReason == null) ChatSocketManager.markRead(roomId)
            }
        }
    }

    private fun reloadRoom() {
        if (removedReason != null) return
        viewModelScope.launch {
            runCatching { api.roomState(roomId) }.onSuccess { room = it; reads = it.reads }
        }
    }

    /** 반응 신호({roomId, messageId}) — 집계가 없어 그 글 둘레를 다시 받아 보이는 글만 바꾼다. */
    private fun refreshMessage(messageId: Int) {
        val seq = messages.firstOrNull { it.id == messageId }?.seq ?: return
        viewModelScope.launch {
            runCatching { api.messages(roomId, afterSeq = seq - 1) }.onSuccess { page ->
                val shown = messages.mapTo(HashSet()) { it.id }
                merge(page.messages.filter { it.id in shown })
            }
        }
    }

    fun loadOlder() {
        val first = CommunityMessageMerge.firstSeq(messages) ?: return
        if (!hasOlder || loadingOlder) return
        loadingOlder = true
        viewModelScope.launch {
            runCatching { api.messages(roomId, beforeSeq = first) }.onSuccess { page ->
                hasOlder = page.hasMore
                merge(page.messages)
            }
            loadingOlder = false
        }
    }

    // ───────── 받기 ─────────

    private fun receive(m: CommunityMessage) {
        merge(listOf(m))
        bottomTick++
        ChatSocketManager.markRead(roomId)
    }

    private fun replace(m: CommunityMessage) {
        CommunityMessageMerge.replace(messages, m)?.let { messages = it }
        if (room?.notice?.id == m.id) room = room?.copy(notice = if (m.deleted) null else m)
    }

    private fun merge(incoming: List<CommunityMessage>) {
        val r = CommunityMessageMerge.merge(messages, incoming)
        if (r.resolvedPendingIds.isNotEmpty()) failedIds = failedIds - r.resolvedPendingIds
        if (r.messages != messages) messages = r.messages
    }

    // ───────── 보내기 ─────────

    fun send() {
        val text = input.trim()
        val me = me ?: return
        if (text.isEmpty() || removedReason != null) return
        input = ""
        val pending = CommunityMessage.pending(
            pendingSeq--, roomId, text, me, newClientId(), nowIso(), replyTo = replyTarget?.let { CommunityReplyRef.of(it) },
        )
        replyTarget = null
        messages = messages + pending
        bottomTick++
        deliver(pending)
    }

    /**
     * ★ 12-05 사진 보내기(최대 10장) — 내 사진으로 말풍선을 먼저 그리고(진행 링) → 긴 변 1200·JPEG 80 으로 줄여 올린 뒤 →
     *  IMAGE(쉼표 주소)로 보낸다. 실패하면 [다시 보내기 / 삭제].
     */
    fun sendImages(uris: List<android.net.Uri>) {
        val me = me ?: return
        if (uris.isEmpty() || removedReason != null) return
        val pending = CommunityMessage.pending(
            pendingSeq--, roomId, "", me, newClientId(), nowIso(),
            type = "IMAGE", localUris = uris.take(CommunityAttach.MAX_IMAGES).map { it.toString() },
            replyTo = replyTarget?.let { CommunityReplyRef.of(it) },
        )
        replyTarget = null
        messages = messages + pending
        bottomTick++
        deliver(pending)
    }

    fun startReply(m: CommunityMessage) {
        if (CommunityReplyRules.canReply(m)) replyTarget = m
    }

    fun cancelReply() { replyTarget = null }

    fun resend(m: CommunityMessage) {
        if (m.id !in failedIds) return
        failedIds = failedIds - m.id
        val cur = messages.firstOrNull { it.id == m.id } ?: m
        deliver(cur)
    }

    fun discard(m: CommunityMessage) {
        failedIds = failedIds - m.id
        uploadProgress = uploadProgress - m.id
        messages = messages.filterNot { it.id == m.id }
    }

    /** 사진 말풍선 — 아직 올리지 않았으면 올리고(주소는 말풍선에 남겨 다시 보내기 때 다시 올리지 않는다). 실패면 null. */
    private suspend fun uploadIfNeeded(pending: CommunityMessage): CommunityMessage? {
        if (!pending.isImage || !pending.imageUrl.isNullOrBlank()) return pending
        val uris = pending.localUris
        if (uris.isEmpty()) return null
        val urls = ArrayList<String>()
        uploadProgress = uploadProgress + (pending.id to 0f)
        for ((i, raw) in uris.withIndex()) {
            val uri = android.net.Uri.parse(raw)
            val bytes = com.muyeon.app.ui.chat.ChatImageCompressor.compress(appContext, uri, IMAGE_MAX_PIXEL, IMAGE_QUALITY)
                ?: return null
            val url = runCatching { api.uploadImage(bytes) }.getOrNull() ?: return null
            urls += url
            uploadProgress = uploadProgress + (pending.id to (i + 1f) / uris.size)
        }
        val uploaded = pending.copy(imageUrl = urls.joinToString(","))
        messages = messages.map { if (it.id == pending.id) uploaded else it }
        return uploaded
    }

    private fun deliver(original: CommunityMessage) {
        val cid = original.clientMsgId ?: run { failedIds = failedIds + original.id; return }
        viewModelScope.launch {
            val pending = uploadIfNeeded(original)
            uploadProgress = uploadProgress - original.id
            if (pending == null) {
                if (messages.any { it.id == original.id }) failedIds = failedIds + original.id
                toast = CommunityError("SEND_FAILED")
                return@launch
            }
            val r = ChatSocketManager.sendCommunityMessage(
                roomId, if (pending.isImage) "" else pending.content, cid,
                type = pending.type, imageUrl = pending.imageUrl, replyToId = pending.replyTo?.id,
            )
            when (r) {
                is CommunitySendResult.Sent -> r.message?.let { merge(listOf(it)) }
                is CommunitySendResult.Rejected -> {
                    failedIds = failedIds + pending.id
                    if (r.code == CommunityError.NOT_MEMBER) removed("NOT_MEMBER")
                    // 사진 거절(COMMUNITY_IMAGE_INVALID)은 ack 로 온다 — 실패 말풍선 + 사유 안내.
                    else toast = CommunityError(
                        when (r.code) {
                            "RATE_LIMITED", CommunityError.IMAGE_INVALID -> r.code
                            else -> "SEND_FAILED"
                        },
                    )
                }
                CommunitySendResult.TimedOut, CommunitySendResult.NotConnected -> {
                    // 저장됐을 수도 있다 — 같은 clientMsgId 에코가 오면 merge 가 실패 표시를 지운다.
                    if (messages.any { it.id == pending.id }) failedIds = failedIds + pending.id
                }
            }
        }
    }

    /** ★ 12-05 반응 켜고 끄기(한 사람 하나 — 1:1 ChatReactionRules 와 같은 규칙). 먼저 칩을 바꾸고, 실패하면 서버 기준으로 다시. */
    fun toggleReaction(m: CommunityMessage, emoji: String) {
        if (m.id <= 0 || removedReason != null) return
        val cur = messages.firstOrNull { it.id == m.id } ?: return
        val (next, calls) = com.muyeon.app.ui.chat.ChatReactionRules.toggle(cur.reactions, emoji)
        messages = messages.map { if (it.id == m.id) it.copy(reactions = next) else it }
        viewModelScope.launch {
            val failed = runCatching { calls.forEach { api.toggleReaction(roomId, m.id, it) } }.isFailure
            if (failed) refreshMessage(m.id)
        }
    }

    /** ★ 12-05 투표 상세에서 투표함(SavedStateHandle 결과) — 카드의 내 표만 바꾼다. */
    fun applyMyVotes(pollId: Int, mine: List<Int>) {
        CommunityPollMerge.applyMine(messages, pollId, mine).let { if (it !== messages) messages = it }
    }

    fun delete(m: CommunityMessage) {
        if (!isMine(m) || m.id <= 0) return
        ChatSocketManager.deleteMessage(roomId, m.id)
    }

    fun consumeToast() { toast = null }

    // ───────── 방 관리 ─────────

    private fun removed(reason: String) {
        if (removedReason != null) return
        removedReason = reason
        disconnect()
    }

    /** 공통 실행 — 누르는 중에는 다시 보내지 않는다(busy) + 실패 문구. */
    private fun run(work: suspend () -> Unit, onOk: () -> Unit = {}) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            runCatching { work() }
                .onSuccess { onOk() }
                .onFailure { toast = it.asCommunityError() }
            busy = false
        }
    }

    /** 나가기 — 성공하면 removedReason=LEFT(화면이 목록에 알리고 닫는다). */
    fun leave() = run({ api.leave(roomId) }) { removed("LEFT") }

    /** 채팅방 삭제(방장). */
    fun close() = run({ api.close(roomId) }) { removed("LEFT") }

    /** 내보내기(방장) — 끝나면 참여자 목록을 다시 읽게 [onDone]. */
    fun kick(member: CommunityMember, onDone: () -> Unit) = run({ api.kick(roomId, member.memberId) }) { onDone() }

    fun setNotice(m: CommunityMessage?) = run({ api.setNotice(roomId, m?.id) }) { room = room?.copy(notice = m) }

    fun toggleMute() {
        val want = !muted
        run({ api.setMute(roomId, want) }) { muted = want }
    }

    fun applyEdited(s: CommunityRoomState) { room = s }

    private fun newClientId(): String = java.util.UUID.randomUUID().toString().lowercase()

    private companion object {
        /** 계획: 긴 변 1200px, JPEG 0.8. */
        const val IMAGE_MAX_PIXEL = 1200
        const val IMAGE_QUALITY = 80
    }

    private fun nowIso(): String =
        java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US)
            .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
            .format(java.util.Date())
}
