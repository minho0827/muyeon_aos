package com.muyeon.app.ui.jobposting.bump

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.points.PointShortage
import com.muyeon.domain.repository.PointsRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 확인 시트 하나 — 보유 포인트는 4상태(불러오는 중 · 내용 · 빈 화면 = 포인트 꺼짐 · 오류). */
data class BumpSheetUi(
    val target: BumpTarget,
    val balance: PointsUiState<Long> = PointsUiState.Loading,
    /** 서버에 보내는 중 — [끌어올리기] 를 막는다(연타). */
    val sending: Boolean = false,
)

/** 화면 상태 하나 — 시트가 null 이면 닫힘. */
data class PostingBumpUi(val sheet: BumpSheetUi? = null)

sealed interface BumpEvent {
    /** 끌어올리기 완료 — 그 줄만 바꾼다(목록을 다시 받지 않아 스크롤 그대로). */
    data class Done(val target: BumpTarget, val result: BumpResult) : BumpEvent
    /** 오늘 이미 끌어올림(409 BUMP_TODAY) — 그 줄을 '내일 다시'로. */
    data class Used(val target: BumpTarget) : BumpEvent
    /** 402 — 모으기 먼저 시트. */
    data class Shortage(val shortage: PointShortage) : BumpEvent
    /** 서버 문구 그대로(공개 중 아님 · 막 올린 공고 등) — 목록을 조용히 다시 받는다. */
    data class Refused(val message: String) : BumpEvent
    data object Failed : BumpEvent
}

/**
 * ★ 2026-12-17 포인트 3차 공고 끌어올리기 300P — 내 공고 화면 하나에 하나(Koin).
 *   열린 시트 · 포인트 부족 뒤 이어 갈 공고는 SavedStateHandle(회전 · 프로세스 종료 뒤에도 그대로).
 */
class PostingBumpViewModel(
    private val saved: SavedStateHandle,
    private val repo: PostingBumpRepository,
    private val points: PointsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(PostingBumpUi())
    val state: StateFlow<PostingBumpUi> = _state.asStateFlow()
    private val _events = Channel<BumpEvent>(Channel.BUFFERED)
    val events: Flow<BumpEvent> = _events.receiveAsFlow()

    init {
        saved.get<BumpTarget>(KEY_SHEET)?.let { open(it) }
        // ★ 2026-12-19 잔액은 앱 한 벌 저장소(PointBalanceStore)를 구독 — 이 화면은 따로 들지 않고 저장소가 바뀔 때마다 맞춘다.
        com.muyeon.app.ui.points.followBalance(this, points) { b ->
            _state.update { s -> s.sheet?.let { s.copy(sheet = it.copy(balance = PointsUiState.Content(b))) } ?: s }
        }
    }

    /** [끌어올리기 300P] — 시트를 열고 보유 포인트를 받는다. 이미 열려 있으면 무시(연타). */
    fun open(target: BumpTarget) {
        if (_state.value.sheet != null) return
        saved[KEY_SHEET] = target
        _state.value = PostingBumpUi(BumpSheetUi(target))
        loadBalance()
    }

    fun retryBalance() = loadBalance()

    private fun loadBalance() {
        val t = _state.value.sheet?.target ?: return
        viewModelScope.launch {
            val ui: PointsUiState<Long> = when (val r = points.me()) {
                is ApiResult.Success -> PointsUiState.Content(r.data.balance)
                is ApiResult.Error -> PointsUiState.Error(r.message)
            }
            _state.update { s -> if (s.sheet?.target == t) s.copy(sheet = s.sheet.copy(balance = ui)) else s }
        }
    }

    fun dismiss() {
        if (_state.value.sheet?.sending == true) return
        saved.remove<BumpTarget>(KEY_SHEET)
        _state.value = PostingBumpUi()
    }

    /** 시트의 [끌어올리기]. 보내는 중이면 무시(연타 = 한 번). */
    fun confirm() {
        val sheet = _state.value.sheet ?: return
        if (sheet.sending) return
        _state.update { it.copy(sheet = sheet.copy(sending = true)) }
        viewModelScope.launch {
            val r = repo.bump(sheet.target)
            saved.remove<BumpTarget>(KEY_SHEET)
            _state.value = PostingBumpUi()
            r.onSuccess { _events.send(BumpEvent.Done(sheet.target, it)) }
                .onFailure { e -> _events.send(failure(sheet.target, e)) }
        }
    }

    private fun failure(target: BumpTarget, e: Throwable): BumpEvent {
        val err = e as? ApiMessageError ?: return BumpEvent.Failed
        err.shortage?.let { saved[KEY_PENDING] = target; return BumpEvent.Shortage(it) }
        return when (err.code) {
            "BUMP_TODAY" -> BumpEvent.Used(target)
            "BUMP_NOT_OPEN", "BUMP_TOO_SOON" -> BumpEvent.Refused(err.message.orEmpty())
            else -> if (err.status in 400..499 && !err.message.isNullOrBlank()) BumpEvent.Refused(err.message!!) else BumpEvent.Failed
        }
    }

    /** 모으기에서 목표를 채우고 돌아옴 — 하던 공고의 시트를 다시 연다(쓰던 화면 그대로). */
    fun continueAfterCollect() {
        val t = saved.get<BumpTarget>(KEY_PENDING) ?: return
        saved.remove<BumpTarget>(KEY_PENDING)
        open(t)
    }

    private companion object {
        const val KEY_SHEET = "bump.sheet"
        const val KEY_PENDING = "bump.pending"
    }
}
