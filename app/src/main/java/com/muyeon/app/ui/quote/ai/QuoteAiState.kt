package com.muyeon.app.ui.quote.ai

import com.muyeon.domain.model.points.PointShortage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 시트 정보 읽기 — 읽는 중 · 켜짐 · 꺼짐(실패 포함, 버튼은 자리만). */
sealed interface QuoteAiLoad {
    data object Loading : QuoteAiLoad
    data class Ready(val info: QuoteAiInfo) : QuoteAiLoad
    data object Off : QuoteAiLoad
}

/** 시트에 보이는 화면. */
enum class QuoteAiView { CLOSED, PICK, LOADING, RESULT }

data class QuoteAiUiState(
    val load: QuoteAiLoad = QuoteAiLoad.Loading,
    val bundle: QuoteAiBundle? = null,
    /** ★ 12-25 말투마다 따로 — 탭을 옮기면 그 말투의 글이 보이고, 넣기도 그 글로 한다. 같은 말투로 다시 만들면 새 글로 바뀐다. */
    val drafts: Map<QuoteAiTone, QuoteAiDraft> = emptyMap(),
    val view: QuoteAiView = QuoteAiView.CLOSED,
    val tone: QuoteAiTone = QuoteAiTone.POLITE,
    val exclude: Set<String> = emptySet(),
    /** 지금 만드는 것이 다시 만들기인가(만드는 중 문구). */
    val again: Boolean = false,
    /** [메시지에 넣기] 바꾸기 확인 팝업. */
    val replaceAsk: Boolean = false,
) {
    val info: QuoteAiInfo? get() = (load as? QuoteAiLoad.Ready)?.info
    val enabled: Boolean get() = info?.enabled == true
    val cost: Long get() = info?.cost ?: 0
    /** 고른 말투의 글. 아직 안 만들었으면 null */
    val draft: QuoteAiDraft? get() = drafts[tone]
}

/** 화면이 할 일(알림 · 메시지 채우기 · 팝업). */
sealed interface QuoteAiEffect {
    /** AI 생성 실패 — [message] 는 서버 문구(없으면 화면 기본 문구, [again] 이면 횟수 미차감). */
    data class Failed(val message: String?, val again: Boolean) : QuoteAiEffect
    data class Toast(val message: String) : QuoteAiEffect
    /** [메시지에 넣기] — 메시지 칸을 이 글로, 보낼 때 aiRunId. */
    data class Fill(val text: String, val runId: Int?) : QuoteAiEffect
    data class Shortage(val shortage: PointShortage) : QuoteAiEffect
    data class Profile(val error: Throwable) : QuoteAiEffect
    /** 만들기 성공 뒤 서버가 알려 준 잔액. */
    data class Balance(val balance: Long) : QuoteAiEffect
}

/**
 * ★ 2026-12-20 견적 메시지 AI로 쓰기 — 작성 화면 한 장의 상태(웹 useQuoteAi 와 같은 흐름).
 *  시트 하나에 고르기(PICK) · 만드는 중(LOADING) · 결과(RESULT). 열린 묶음이 있으면 버튼은 [AI 메시지 · 남은 N번] — 결과를 다시 연다.
 *  포인트는 서버가 성공했을 때만 뺀다 — 앱은 결과의 left · balance 만 따른다(실패면 묶음 · 남은 번은 그대로).
 */
class QuoteAiState(private val quoteId: Int, private val source: QuoteAiSource, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow(QuoteAiUiState())
    val state: StateFlow<QuoteAiUiState> = _state.asStateFlow()
    private val _effects = MutableSharedFlow<QuoteAiEffect>(extraBufferCapacity = 16)
    val effects: SharedFlow<QuoteAiEffect> = _effects.asSharedFlow()
    private var busy = false

    fun load() {
        scope.launch {
            val info = source.info(quoteId).getOrNull()
            _state.update { s ->
                if (info == null || !info.enabled) s.copy(load = QuoteAiLoad.Off, bundle = null)
                else s.copy(load = QuoteAiLoad.Ready(info), bundle = info.bundle, drafts = draftsOf(info.bundle), tone = info.bundle?.tone ?: s.tone)
            }
        }
    }

    /** 메시지 칸 옆 버튼. [balance] = 내 포인트(모르면 null). */
    fun open(balance: Long?) {
        val s = _state.value
        if (!s.enabled || busy) return
        if (s.bundle != null) { _state.update { it.copy(view = QuoteAiView.RESULT) }; return }
        QuoteAi.precheckShortage(s.cost, balance, s.bundle)?.let { _effects.tryEmit(QuoteAiEffect.Shortage(it)); return }
        _state.update { it.copy(view = QuoteAiView.PICK) }
    }

    /** 닫기 — 만드는 중에는 닫지 않는다. */
    fun close() {
        if (_state.value.view == QuoteAiView.LOADING) return
        _state.update { it.copy(view = QuoteAiView.CLOSED, replaceAsk = false) }
    }

    fun setTone(t: QuoteAiTone) = _state.update { it.copy(tone = t) }

    private fun draftsOf(b: QuoteAiBundle?): Map<QuoteAiTone, QuoteAiDraft> = b?.text?.let { mapOf(b.tone to QuoteAiDraft(it, b.runId)) }.orEmpty()

    fun toggleProfile(key: String) = _state.update { s -> s.copy(exclude = if (key in s.exclude) s.exclude - key else s.exclude + key) }

    fun make() = run(again = false)
    fun remake() = run(again = true)

    private fun run(again: Boolean) {
        if (busy) return
        val s = _state.value
        val bundle = s.bundle
        if (again && (bundle == null || bundle.left <= 0)) return
        busy = true
        val prev = s.view
        val tone = s.tone
        // 프로필 순서를 지켜 보낸다.
        val exclude = s.info?.profile?.map { it.key }?.filter { it in s.exclude } ?: s.exclude.toList()
        _state.update { it.copy(view = QuoteAiView.LOADING, again = again) }
        scope.launch {
            try {
                source.make(quoteId, tone, exclude, if (again) bundle?.bundleId else null).fold(
                    onSuccess = { r ->
                        val b = QuoteAi.bundleOf(r, tone)
                        if (b == null) {
                            _state.update { it.copy(view = if (again) QuoteAiView.RESULT else QuoteAiView.CLOSED) }
                            _effects.tryEmit(QuoteAiEffect.Failed(null, again))
                        } else {
                            _state.update { it.copy(bundle = b, drafts = (if (again) it.drafts else emptyMap()) + draftsOf(b), tone = tone, view = QuoteAiView.RESULT) }
                            r?.balance?.let { _effects.tryEmit(QuoteAiEffect.Balance(it)) }
                        }
                    },
                    onFailure = { e -> onError(QuoteAi.errorOf(e), again, prev) },
                )
            } finally {
                busy = false
            }
        }
    }

    private fun onError(x: QuoteAiError, again: Boolean, prev: QuoteAiView) {
        when (x) {
            QuoteAiError.Busy -> _state.update { it.copy(view = prev) }
            is QuoteAiError.Failed -> {
                _state.update { it.copy(view = if (again) QuoteAiView.RESULT else QuoteAiView.CLOSED) }
                _effects.tryEmit(QuoteAiEffect.Failed(x.message, again))
            }
            is QuoteAiError.NoLeft -> {
                _state.update { it.copy(bundle = null, drafts = emptyMap(), view = QuoteAiView.CLOSED) }
                x.message?.let { _effects.tryEmit(QuoteAiEffect.Toast(it)) }
            }
            is QuoteAiError.Shortage -> {
                _state.update { it.copy(view = QuoteAiView.CLOSED) }
                _effects.tryEmit(QuoteAiEffect.Shortage(x.shortage))
            }
            is QuoteAiError.Profile -> {
                _state.update { it.copy(view = QuoteAiView.CLOSED) }
                _effects.tryEmit(QuoteAiEffect.Profile(x.error))
            }
            QuoteAiError.Disabled -> _state.update { it.copy(view = QuoteAiView.CLOSED, bundle = null, load = QuoteAiLoad.Off) }
            is QuoteAiError.Other -> {
                _state.update { it.copy(view = if (prev == QuoteAiView.LOADING) QuoteAiView.CLOSED else prev) }
                _effects.tryEmit(QuoteAiEffect.Failed(x.message, again))
            }
        }
    }

    /** [메시지에 넣기] — 지금 쓴 다른 글이 있으면 바꾸기 확인부터. */
    fun put(currentMessage: String) {
        val text = _state.value.draft?.text ?: return
        if (QuoteAi.needsReplaceConfirm(currentMessage, text)) { _state.update { it.copy(replaceAsk = true) }; return }
        fill()
    }

    fun cancelReplace() = _state.update { it.copy(replaceAsk = false) }

    /** 바꾸기 확인 [바꾸기] · 빈 메시지에 넣기. */
    fun fill() {
        val b = _state.value.bundle ?: return
        val draft = _state.value.draft ?: return
        val open = QuoteAi.bundleAfterPut(b)
        _state.update { it.copy(replaceAsk = false, view = QuoteAiView.CLOSED, bundle = open, drafts = if (open == null) emptyMap() else it.drafts) }
        _effects.tryEmit(QuoteAiEffect.Fill(draft.text, draft.runId))
        draft.runId?.let { id -> scope.launch { source.inserted(quoteId, id) } }
    }
}
