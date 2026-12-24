package com.muyeon.app.ui.shopdm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.ui.chat.ChatApi
import com.muyeon.app.ui.common.ApiMessageError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/** 서버 호출 두 개 — 시험에서는 가짜로 바꾼다. */
interface StyleDmService {
    suspend fun target(postId: Long, tagId: Long?): Result<StyleDmTarget>
    suspend fun send(postId: Long, tagId: Long?, pageUrl: String?, text: String, clientMsgId: String): Result<StyleDmSendResult>
}

/** 실제 서버 — 부를 때마다 토큰을 새로 읽는다(화면을 연 뒤 로그인해도 낡은 토큰을 쓰지 않게). */
class ChatApiStyleDmService(private val token: () -> String?) : StyleDmService {
    override suspend fun target(postId: Long, tagId: Long?) = ChatApi(token()).styleDmTarget(postId, tagId)
    override suspend fun send(postId: Long, tagId: Long?, pageUrl: String?, text: String, clientMsgId: String) =
        ChatApi(token()).sendStyleDm(postId, tagId, pageUrl, text, clientMsgId)
}

/** 아래 줄 상태 — 받는 중(같은 크기 뼈대) · 안 그림 · 보임. */
sealed interface StyleDmBarState {
    data object Loading : StyleDmBarState
    data object Hidden : StyleDmBarState
    data class Ready(val target: StyleDmTarget) : StyleDmBarState
}

enum class StyleDmError { FAILED, LIMIT, BLOCKED, LOGIN }

/** StyleDmBar · StyleDmSheet 가 함께 보는 화면 상태 하나. */
data class StyleDmUiState(
    val bar: StyleDmBarState = StyleDmBarState.Loading,
    /** ★ 2026-12-24 X 로 닫음 — 모델이 브라우저 화면마다 새로 생겨, 나갔다 다시 들어오면 다시 보인다. */
    val closed: Boolean = false,
    val sheetOpen: Boolean = false,
    val input: String = "",
    val sending: Boolean = false,
    val error: StyleDmError? = null,
) {
    /** 줄이 자리를 차지하는지(뼈대 포함). */
    val showsBar: Boolean get() = !closed && bar !is StyleDmBarState.Hidden
    val target: StyleDmTarget? get() = (bar as? StyleDmBarState.Ready)?.target
}

sealed interface StyleDmEvent {
    data object LoginRequired : StyleDmEvent
    data class Sent(val result: StyleDmSendResult) : StyleDmEvent
}

/** 상태 바꾸기 규칙 — 모두 순수 함수(단위 시험 StyleDmModelTest). */
object StyleDmRules {
    /** 줄 정보 결과 → 줄 상태. 실패(옛 서버 404 포함)·내 글·차단·탈퇴는 그리지 않는다. */
    fun barFor(r: Result<StyleDmTarget>): StyleDmBarState {
        val t = r.getOrNull() ?: return StyleDmBarState.Hidden
        return if (t.showsBar) StyleDmBarState.Ready(t) else StyleDmBarState.Hidden
    }

    /** 보내기 실패 → 시트 안 한 줄. 429 STYLE_DM_LIMIT · 403 STYLE_DM_BLOCKED, 그 밖은 [다시 시도]. */
    fun errorFor(e: Throwable?): StyleDmError {
        val api = e as? ApiMessageError
        return when {
            api?.code == StyleDmErrors.LIMIT || api?.status == 429 -> StyleDmError.LIMIT
            api?.code == StyleDmErrors.BLOCKED || api?.status == 403 -> StyleDmError.BLOCKED
            api?.status == 401 -> StyleDmError.LOGIN
            else -> StyleDmError.FAILED
        }
    }

    /** 보낼 수 있는 글인지 — 빈 글·보내는 중은 막는다(연타 막기). */
    fun canSend(s: StyleDmUiState, text: String): Boolean = !s.sending && text.isNotBlank() && s.target?.canMessage == true
}

/**
 * ★ 2026-12-05 쇼핑몰 화면 메시지 보내기 흐름 — 줄 정보 받기 → 시트 → 보내기 → (닫힘 + TopBanner).
 *   같은 글을 다시 시도하면 같은 clientMsgId 를 써서 서버가 처음 결과를 그대로 준다(두 번 보내지지 않는다).
 */
class StyleDmModel(
    private val service: StyleDmService,
    private val postId: Long,
    private val tagId: Long?,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(StyleDmUiState())
    val state: StateFlow<StyleDmUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<StyleDmEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<StyleDmEvent> = _events.asSharedFlow()

    /** 마지막으로 보내려던 글과 그 id — [다시 시도]는 같은 id 로. */
    private var lastText: String? = null
    private var lastClientId: String? = null
    private var loadJob: Job? = null

    /** 지금 쇼핑몰 주소 — 서버가 같은 도메인일 때만 카드 제목·사진에 쓴다. */
    var pageUrl: String? = null

    fun load(): Job {
        loadJob?.cancel()
        return scope.launch {
            val r = service.target(postId, tagId)
            _state.update { s ->
                val bar = StyleDmRules.barFor(r)
                // 다시 받았는데 이제 못 그리면(차단 등) 시트도 닫는다.
                s.copy(bar = bar, sheetOpen = s.sheetOpen && bar is StyleDmBarState.Ready)
            }
        }.also { loadJob = it }
    }

    /** [메시지 보내기] — 비로그인이면 로그인으로. */
    fun openSheet() {
        val t = _state.value.target ?: return
        if (t.needsLogin) { _events.tryEmit(StyleDmEvent.LoginRequired); return }
        if (!t.canMessage) return
        _state.update { it.copy(sheetOpen = true, error = null) }
    }

    /** 줄의 X — 로그인하고 돌아와 다시 받아도(load) 닫힌 채로 둔다. */
    fun closeBar() = _state.update { it.copy(closed = true) }

    fun closeSheet() = _state.update { it.copy(sheetOpen = false, error = null) }

    fun onInput(text: String) = _state.update { it.copy(input = text, error = null) }

    /** 추천 칩 — 누르면 바로 보낸다. */
    fun sendSuggestion(text: String): Job? = send(text)

    /** 입력칸 [보내기]. */
    fun sendInput(): Job? = send(_state.value.input.trim())

    /** [다시 시도] — 같은 글, 같은 id. */
    fun retry(): Job? = lastText?.let { send(it, retry = true) }

    private fun send(text: String, retry: Boolean = false): Job? {
        val s = _state.value
        if (!StyleDmRules.canSend(s, text)) return null
        if (!retry || lastClientId == null || lastText != text) {
            lastText = text
            lastClientId = UUID.randomUUID().toString()
        }
        val clientId = lastClientId!!
        _state.update { it.copy(sending = true, error = null) }
        return scope.launch {
            val r = service.send(postId, tagId, pageUrl, text, clientId)
            r.onSuccess { res ->
                lastText = null
                lastClientId = null
                _state.update { it.copy(sending = false, sheetOpen = false, input = "", error = null) }
                _events.tryEmit(StyleDmEvent.Sent(res))
            }.onFailure { e ->
                _state.update { it.copy(sending = false, error = StyleDmRules.errorFor(e)) }
            }
        }
    }
}

/** 브라우저 화면 수명에 붙는 껍데기 — 회전해도 시트·입력이 남는다. */
class StyleDmViewModel(service: StyleDmService, postId: Long, tagId: Long?) : ViewModel() {
    val model = StyleDmModel(service, postId, tagId, viewModelScope)

    init { model.load() }
}
