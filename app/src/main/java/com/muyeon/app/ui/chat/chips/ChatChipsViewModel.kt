package com.muyeon.app.ui.chat.chips

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.chat.socket.ChatEvent
import com.muyeon.app.chat.socket.ChatEventBus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-19 채팅방 AI 추천 칩 줄 — 방 하나에 하나(Koin, roomId 파라미터).
 *   새 서버: 방 정보의 hints 와 소켓 'chat:hints' 로만 바뀐다(앱이 따로 묻지 않음). 누르면 tap 기록 한 번.
 *   옛 서버(방 정보에 hints 칸 없음): 상대 새 글이 오면 0.6초 묶어 POST /assistant/chat-replies 한 번,
 *   칩으로 채운 글을 보내면 /chat-replies/used(예전과 같음).
 */
class ChatChipsViewModel(
    private val roomId: Int,
    private val repo: ChatChipsRepository,
) : ViewModel() {

    var state by mutableStateOf<ChatChipsUiState>(ChatChipsUiState.Loading)
        private set

    /** 서버가 hints 를 주는가 — 방 정보를 읽기 전엔 null(묻지 않고 기다린다). */
    var hintsSupported by mutableStateOf<Boolean?>(null)
        private set

    /** 방 정보의 hints(null = 칩이 생길 수 없는 방 · 스위치 꺼짐) — 칩 줄 자리를 둘지 정한다. */
    var roomHints by mutableStateOf<ChatHints?>(null)
        private set

    private var lastHintsMessageId: Int? = null

    /** 옛 서버 — 입력창 글이 칩에서 왔는지(보내면 /used 로 기억, 고쳐서 보내도). */
    private var legacyPicked: ChatChip? = null

    private var legacyJob: Job? = null
    private var legacyForMessageId: Int? = null

    init {
        viewModelScope.launch {
            ChatEventBus.events.collect { e ->
                if (e is ChatEvent.RoomHints && e.roomId == roomId) {
                    hintsSupported = true
                    apply(e.hints, fromSocket = true)
                }
            }
        }
    }

    /**
     * 방 정보(GET /chat/rooms/:id)를 읽었다 — [supported] = 응답에 hints 칸이 있었나.
     *  방 정보는 지금 상태라 순서 검사 없이 그대로 쓴다(소켓이 다시 붙은 뒤 다시 읽을 때 포함).
     */
    fun onRoomHints(supported: Boolean, hints: ChatHints?) {
        hintsSupported = supported
        if (!supported) return
        roomHints = hints
        lastHintsMessageId = null
        apply(hints ?: ChatHints.EMPTY, fromSocket = false)
    }

    /** 상대 마지막 글 번호가 바뀜(화면이 넣어 준다) — 옛 서버만 여기서 묻는다. */
    fun onLastOtherMessage(messageId: Int?) {
        if (hintsSupported != false) return
        if (messageId == null) { legacyJob?.cancel(); legacyForMessageId = null; state = ChatChipsUiState.Empty; return }
        if (messageId == legacyForMessageId) return
        legacyForMessageId = messageId
        legacyJob?.cancel()
        legacyJob = viewModelScope.launch {
            delay(LEGACY_BATCH_MS) // 연달아 오는 글을 묶어서 한 번만
            state = ChatChipsUiState.Loading
            repo.legacyReplies(roomId)
                .onSuccess { apply(it, fromSocket = false) }
                .onFailure { state = ChatChipsUiState.Error; Log.w(TAG, "legacy chat-replies 실패 room=$roomId: ${it.message}") }
        }
    }

    private fun apply(h: ChatHints, fromSocket: Boolean) {
        val id = h.lastMessageId
        // 늦게 도착한 옛 칩(기준 글 번호가 이미 받은 것보다 작음)은 버린다 — 곧 새 chat:hints 가 온다.
        if (fromSocket && id != null && (lastHintsMessageId ?: 0) > id) return
        if (id != null) lastHintsMessageId = id
        state = if (h.enabled && h.chips.isNotEmpty()) ChatChipsUiState.Content(h.chips) else ChatChipsUiState.Empty
    }

    /** 칩을 누름 — 글 칩은 입력창에 채울 글을 돌려준다(바로 보내지 않음). 기능 칩은 null. */
    fun pick(chip: ChatChip): String? {
        if (hintsSupported == true) {
            chip.id?.let { cid ->
                viewModelScope.launch { repo.tap(roomId, cid).onFailure { Log.w(TAG, "칩 누름 기록 실패: ${it.message}") } }
            }
        } else if (chip.kind == ChatChipKind.TEXT) {
            legacyPicked = chip
        }
        return if (chip.kind == ChatChipKind.TEXT) chip.text else null
    }

    /** 글을 보냄(화면이 넣어 준다) — 옛 서버만 /used 로 알린다. 새 서버는 다음 글을 보고 스스로 기록한다. */
    fun onSent(text: String) {
        val p = legacyPicked ?: return
        legacyPicked = null
        viewModelScope.launch {
            repo.legacyUsed(roomId, p.intent, text).onFailure { Log.w(TAG, "chat-replies/used 실패: ${it.message}") }
        }
    }

    /** 입력창을 비웠다 — 칩에서 온 글이 아니게 된다. */
    fun onInputCleared() { legacyPicked = null }

    private companion object {
        const val TAG = "ChatChips"
        const val LEGACY_BATCH_MS = 600L
    }
}
