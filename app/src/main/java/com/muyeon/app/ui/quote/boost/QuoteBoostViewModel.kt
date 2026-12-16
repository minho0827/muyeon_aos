package com.muyeon.app.ui.quote.boost

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.domain.model.points.PointShortage
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [재알림 100P] 버튼 상태. */
enum class RemindState { READY, SENDING, DONE_TODAY, HIDDEN }

/** 다시 보내기 시트 — 미리 세기는 4상태(세는 중 · 내용 · 빈 화면 = 넓힐 조건 없음 · 오류). */
data class ResendSheetUi(
    val options: ResendOptions = ResendOptions(),
    val preview: PointsUiState<ResendPreview> = PointsUiState.Empty,
    val sending: Boolean = false,
    /** ★ 12-17 조건을 고른 채 닫으려 함 — 나가기 팝업 3버튼(나가기 = 조건 남김 · 삭제하고 나가기 · 취소). */
    val confirmExit: Boolean = false,
)

/**
 * 화면 상태 하나.
 *   [section] 4상태 — 불러오는 중 · 내용 · 빈 화면(스위치 꺼짐 404 · 요청 닫힘 = 칸 숨김) · 오류(다시 시도).
 */
data class QuoteBoostUi(
    val section: PointsUiState<QuoteBoostInfo> = PointsUiState.Loading,
    val remind: RemindState = RemindState.READY,
    val sheet: ResendSheetUi? = null,
)

sealed interface BoostEvent {
    data class RemindSent(val sent: Int) : BoostEvent
    data object RemindNone : BoostEvent
    data class Sent(val sent: Int, val left: Int) : BoostEvent
    /** 보내 보니 0명(안 빠짐) — 서버 문구 또는 "조건에 맞는 새 강사님 없음". */
    data class NoneSent(val message: String?) : BoostEvent
    data class Shortage(val shortage: PointShortage) : BoostEvent
    data class Message(val text: String) : BoostEvent
    data object Failed : BoostEvent
}

/**
 * ★ 2026-12-17 포인트 3차 — 내 레슨 요청 상세의 [재알림 100P] · [조건 넓혀 다시 보내기 500P]. 요청마다 하나(Koin parametersOf(quoteId)).
 *   포인트 부족 뒤 이어 갈 일(재알림 · 다시 보내기 + 고른 조건)과 열린 시트의 조건은 SavedStateHandle.
 */
class QuoteBoostViewModel(
    private val quoteId: Int,
    private val saved: SavedStateHandle,
    private val repo: QuoteBoostRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(QuoteBoostUi())
    val state: StateFlow<QuoteBoostUi> = _state.asStateFlow()
    private val _events = Channel<BoostEvent>(Channel.BUFFERED)
    val events: Flow<BoostEvent> = _events.receiveAsFlow()
    private var previewJob: Job? = null
    private var loadJob: Job? = null

    private var started = false

    init {
        saved.get<ResendOptions>(KEY_SHEET)?.let { openSheet(it) }
    }

    /** 화면이 '여러 강사님께 보낸 · 모집 중' 요청일 때만 부른다(1:1 요청 · 마감은 칸 없음 — 서버를 부르지 않는다). */
    fun start() {
        if (started) return
        started = true
        load()
    }

    /** 처음 · [다시 시도] · 당겨서 새로 고침 — 조건 없이 세어 남은 횟수만 받는다. */
    fun load() {
        if (loadJob?.isActive == true) return
        if (_state.value.section !is PointsUiState.Content) _state.update { it.copy(section = PointsUiState.Loading) }
        loadJob = viewModelScope.launch {
            val r = repo.preview(quoteId, ResendOptions())
            val section: PointsUiState<QuoteBoostInfo> = r.fold(
                { PointsUiState.Content(QuoteBoostInfo(it.left, it.nextAt, it.cost, it.stats)) },
                { e ->
                    val err = e as? ApiMessageError
                    when {
                        err?.status == 404 || err?.code == "RESEND_CLOSED" || err?.code == "QUOTE_NOT_OPEN" -> PointsUiState.Empty
                        err?.code == "RESEND_LIMIT" -> PointsUiState.Content(QuoteBoostInfo(0, null, COST))
                        err?.code == "RESEND_TODAY" -> PointsUiState.Content(QuoteBoostInfo(1, nextAtOf(err), COST))
                        else -> PointsUiState.Error(e.message)
                    }
                },
            )
            _state.update { it.copy(section = section) }
        }
    }

    // ───────────── 재알림 100P ─────────────

    fun remind() {
        if (_state.value.remind != RemindState.READY) return
        _state.update { it.copy(remind = RemindState.SENDING) }
        viewModelScope.launch {
            repo.remind(quoteId).onSuccess { r ->
                // 하루 한 번 — 보냈으면 오늘은 끝. 받을 사람 0명(안 빠짐)이면 다시 누를 수 있다.
                _state.update { it.copy(remind = if (r.sent > 0) RemindState.DONE_TODAY else RemindState.READY) }
                _events.send(if (r.sent > 0) BoostEvent.RemindSent(r.sent) else BoostEvent.RemindNone)
            }.onFailure { e ->
                val err = e as? ApiMessageError
                val next = when {
                    err?.status == 404 -> RemindState.HIDDEN
                    err?.code == "REMIND_DONE_TODAY" -> RemindState.DONE_TODAY
                    else -> RemindState.READY
                }
                _state.update { it.copy(remind = next) }
                when {
                    err?.shortage != null -> { saved[KEY_PENDING] = PENDING_REMIND; _events.send(BoostEvent.Shortage(err.shortage)) }
                    err?.status == 404 -> Unit
                    err != null && err.status in 400..499 -> _events.send(BoostEvent.Message(err.message.orEmpty()))
                    else -> _events.send(BoostEvent.Failed)
                }
            }
        }
    }

    // ───────────── 조건 넓혀 다시 보내기 500P ─────────────

    /** [options] 가 없으면 나가기로 남겨 둔 조건(없으면 빈 조건). */
    fun openSheet(options: ResendOptions? = null) {
        if (_state.value.sheet != null) return
        @Suppress("NAME_SHADOWING") val options = options ?: saved.get<ResendOptions>(KEY_DRAFT) ?: ResendOptions()
        saved[KEY_SHEET] = options
        _state.update { it.copy(sheet = ResendSheetUi(options)) }
        if (options.widened) count(options, wait = false)
    }

    /** 닫기 요청(뒤로 · 바깥 · 내려 밀기 · [취소]) — 고른 조건이 있으면 나가기 팝업, 없으면 바로 닫음. */
    fun requestClose() {
        val sheet = _state.value.sheet ?: return
        if (sheet.sending) return
        if (sheet.options.widened) _state.update { it.copy(sheet = sheet.copy(confirmExit = true)) } else {
            saved.remove<ResendOptions>(KEY_DRAFT)
            dismissSheet()
        }
    }

    /** 팝업 [나가기] — 고른 조건을 남기고 닫음(다시 열면 그대로). */
    fun keepAndClose() {
        _state.value.sheet?.let { saved[KEY_DRAFT] = it.options }
        dismissSheet()
    }

    /** 팝업 [삭제하고 나가기] — 조건을 버리고 닫음. */
    fun discardAndClose() {
        saved.remove<ResendOptions>(KEY_DRAFT)
        dismissSheet()
    }

    /** 팝업 [취소] — 시트에 머무름. */
    fun cancelExit() { _state.update { s -> s.copy(sheet = s.sheet?.copy(confirmExit = false)) } }

    fun dismissSheet() {
        if (_state.value.sheet?.sending == true) return
        previewJob?.cancel()
        saved.remove<ResendOptions>(KEY_SHEET)
        _state.update { it.copy(sheet = null) }
    }

    fun change(options: ResendOptions) {
        val sheet = _state.value.sheet ?: return
        if (sheet.sending) return
        saved[KEY_SHEET] = options
        _state.update { it.copy(sheet = sheet.copy(options = options, preview = if (options.widened) PointsUiState.Loading else PointsUiState.Empty)) }
        previewJob?.cancel()
        if (options.widened) count(options, wait = true)
    }

    fun retryPreview() { _state.value.sheet?.options?.let { if (it.widened) change(it) } }

    /** 칩·스위치를 바꿀 때마다 바로 센다 — 빠르게 여러 번 바꾸면 마지막 것만(0.25초 기다림). */
    private fun count(options: ResendOptions, wait: Boolean) {
        previewJob?.cancel()
        _state.update { s -> s.copy(sheet = s.sheet?.copy(preview = PointsUiState.Loading)) }
        previewJob = viewModelScope.launch {
            if (wait) delay(250)
            val r = repo.preview(quoteId, options)
            _state.update { s ->
                val sh = s.sheet ?: return@update s
                if (sh.options != options) return@update s
                s.copy(sheet = sh.copy(preview = r.fold({ PointsUiState.Content(it) }, { PointsUiState.Error(it.message) })))
            }
        }
    }

    /** [500P로 보내기] — 보내는 중 · 0명이면 무시(연타 = 한 번). */
    fun send() {
        val sheet = _state.value.sheet ?: return
        val p = (sheet.preview as? PointsUiState.Content)?.data ?: return
        if (sheet.sending || p.newRecipients <= 0) return
        _state.update { it.copy(sheet = sheet.copy(sending = true)) }
        viewModelScope.launch {
            repo.resend(quoteId, sheet.options).onSuccess { r ->
                saved.remove<ResendOptions>(KEY_SHEET)
                saved.remove<ResendOptions>(KEY_DRAFT)
                if (r.sent <= 0) {
                    // 0명 — 포인트 · 횟수 그대로. 시트만 닫는다.
                    _state.update { it.copy(sheet = null) }
                    _events.send(BoostEvent.NoneSent(r.message))
                    return@onSuccess
                }
                val left = r.left ?: (((_state.value.section as? PointsUiState.Content)?.data?.left ?: 1) - 1).coerceAtLeast(0)
                _state.update { s ->
                    val info = (s.section as? PointsUiState.Content)?.data
                    s.copy(sheet = null, section = PointsUiState.Content(QuoteBoostInfo(left, QuoteBoostInfo.nextSeoulMidnight(), info?.cost ?: COST, info?.stats)))
                }
                _events.send(BoostEvent.Sent(r.sent, left))
            }.onFailure { e ->
                val err = e as? ApiMessageError
                if (err?.shortage != null) {
                    // 시트를 닫고 모으기 먼저 — 돌아오면 같은 조건으로 시트를 다시 연다.
                    saved[KEY_PENDING] = PENDING_RESEND
                    saved[KEY_PENDING_OPTIONS] = sheet.options
                    saved.remove<ResendOptions>(KEY_SHEET)
                    _state.update { it.copy(sheet = null) }
                    _events.send(BoostEvent.Shortage(err.shortage))
                    return@onFailure
                }
                _state.update { s -> s.copy(sheet = s.sheet?.copy(sending = false)) }
                when (err?.code) {
                    "RESEND_TODAY", "RESEND_LIMIT", "RESEND_CLOSED" -> {
                        saved.remove<ResendOptions>(KEY_SHEET)
                        _state.update { it.copy(sheet = null) }
                        _events.send(BoostEvent.Message(err.message.orEmpty()))
                        loadJob?.cancel(); load()
                    }
                    else -> _events.send(if (err != null && err.status in 400..499) BoostEvent.Message(err.message.orEmpty()) else BoostEvent.Failed)
                }
            }
        }
    }

    /** 모으기에서 목표를 채우고 돌아옴 — 하던 일 그대로(재알림 다시 · 같은 조건 시트 다시). */
    fun continueAfterCollect() {
        val what = saved.get<String>(KEY_PENDING) ?: return
        saved.remove<String>(KEY_PENDING)
        when (what) {
            PENDING_REMIND -> remind()
            PENDING_RESEND -> openSheet(saved.get<ResendOptions>(KEY_PENDING_OPTIONS) ?: ResendOptions())
        }
    }

    private fun nextAtOf(e: ApiMessageError?) =
        QuoteBoostApi.instant(e?.data, "nextAt") ?: QuoteBoostInfo.nextSeoulMidnight()

    private companion object {
        /** 다시 보내기 금액 — 관리자 값(GET /points/costs LESSON_REQUEST_BROADCAST). 서버가 cost 를 주면 그 값. */
        val COST: Long get() = com.muyeon.app.ui.points.PointCosts.cost(com.muyeon.app.ui.points.PointCostTable.LESSON_REQUEST_BROADCAST)
        const val KEY_SHEET = "boost.sheet"
        const val KEY_DRAFT = "boost.draft"
        const val KEY_PENDING = "boost.pending"
        const val KEY_PENDING_OPTIONS = "boost.pendingOptions"
        const val PENDING_REMIND = "remind"
        const val PENDING_RESEND = "resend"
    }
}
