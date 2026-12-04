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
                var after = CommunityMessageMerge.lastSeq(messages)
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
            runCatching { api.roomState(roomId) }.onSuccess { room = it }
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
            pendingSeq--, roomId, text, me, java.util.UUID.randomUUID().toString().lowercase(), nowIso(),
        )
        messages = messages + pending
        bottomTick++
        deliver(pending)
    }

    fun resend(m: CommunityMessage) {
        if (m.id !in failedIds) return
        failedIds = failedIds - m.id
        deliver(m)
    }

    fun discard(m: CommunityMessage) {
        failedIds = failedIds - m.id
        messages = messages.filterNot { it.id == m.id }
    }

    private fun deliver(pending: CommunityMessage) {
        val cid = pending.clientMsgId ?: run { failedIds = failedIds + pending.id; return }
        viewModelScope.launch {
            when (val r = ChatSocketManager.sendCommunityMessage(roomId, pending.content, cid)) {
                is CommunitySendResult.Sent -> r.message?.let { merge(listOf(it)) }
                is CommunitySendResult.Rejected -> {
                    failedIds = failedIds + pending.id
                    if (r.code == CommunityError.NOT_MEMBER) removed("NOT_MEMBER")
                    else toast = CommunityError(if (r.code == "RATE_LIMITED") "RATE_LIMITED" else "SEND_FAILED")
                }
                CommunitySendResult.TimedOut, CommunitySendResult.NotConnected -> {
                    // 저장됐을 수도 있다 — 같은 clientMsgId 에코가 오면 merge 가 실패 표시를 지운다.
                    if (messages.any { it.id == pending.id }) failedIds = failedIds + pending.id
                }
            }
        }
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

    /** 방 없애기(방장). */
    fun close() = run({ api.close(roomId) }) { removed("LEFT") }

    /** 내보내기(방장) — 끝나면 참여자 목록을 다시 읽게 [onDone]. */
    fun kick(member: CommunityMember, onDone: () -> Unit) = run({ api.kick(roomId, member.memberId) }) { onDone() }

    fun setNotice(m: CommunityMessage?) = run({ api.setNotice(roomId, m?.id) }) { room = room?.copy(notice = m) }

    fun toggleMute() {
        val want = !muted
        run({ api.setMute(roomId, want) }) { muted = want }
    }

    fun applyEdited(s: CommunityRoomState) { room = s }

    private fun nowIso(): String =
        java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US)
            .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
            .format(java.util.Date())
}
