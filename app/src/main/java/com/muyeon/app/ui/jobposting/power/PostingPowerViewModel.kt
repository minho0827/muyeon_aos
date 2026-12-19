package com.muyeon.app.ui.jobposting.power

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.points.PointShortage
import com.muyeon.domain.model.recruit.PowerStyle
import com.muyeon.domain.repository.PointsRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 스타일 시트 하나 — 보유 포인트는 4상태(다시 올리기만 받는다). */
data class PowerSheetUi(
    val target: PowerTarget,
    val style: PowerStyle = target.powerStyle,
    val balance: PointsUiState<Long> = PointsUiState.Loading,
    val sending: Boolean = false,
)

data class PostingPowerUi(val sheet: PowerSheetUi? = null)

sealed interface PostingPowerEvent {
    /** 저장 · 다시 올리기 완료 — 그 줄만 바꾼다(스크롤 그대로). */
    data class Done(val target: PowerTarget, val result: PowerResult) : PostingPowerEvent
    data class Shortage(val shortage: PointShortage) : PostingPowerEvent
    /** 409 POWER_ACTIVE — 이미 파워 중. 목록을 조용히 다시 받는다. */
    data object Active : PostingPowerEvent
    /** 서버 문구 그대로(마감 · 숨김 · 반려 등). */
    data class Refused(val message: String) : PostingPowerEvent
    data object Failed : PostingPowerEvent
}

/**
 * ★ 2026-12-18 내 공고 — 파워 중 [스타일 바꾸기](무료) · 끝나면 [다시 올리기 300P]. 내 공고 화면 하나에 하나(Koin).
 *   열린 시트 · 포인트 부족 뒤 이어 갈 대상은 SavedStateHandle.
 */
class PostingPowerViewModel(
    private val saved: SavedStateHandle,
    private val repo: PowerRepository,
    private val points: PointsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(PostingPowerUi())
    val state: StateFlow<PostingPowerUi> = _state.asStateFlow()
    private val _events = Channel<PostingPowerEvent>(Channel.BUFFERED)
    val events: Flow<PostingPowerEvent> = _events.receiveAsFlow()

    init {
        saved.get<PowerTarget>(KEY_SHEET)?.let { open(it) }
        // ★ 2026-12-19 잔액은 앱 한 벌 저장소(PointBalanceStore)를 구독 — 이 화면은 따로 들지 않고 저장소가 바뀔 때마다 맞춘다.
        com.muyeon.app.ui.points.followBalance(this, points) { b ->
            // 잔액을 보여 주는 시트(다시 올리기)만 — Empty(잔액 안 씀)는 그대로.
            _state.update { s -> s.sheet?.takeIf { it.target.repost }?.let { s.copy(sheet = it.copy(balance = PointsUiState.Content(b))) } ?: s }
        }
    }

    /** 연타 = 한 번(열려 있으면 무시). */
    fun open(target: PowerTarget) {
        if (_state.value.sheet != null) return
        saved[KEY_SHEET] = target
        _state.value = PostingPowerUi(PowerSheetUi(target, balance = if (target.repost) PointsUiState.Loading else PointsUiState.Empty))
        if (target.repost) loadBalance()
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

    fun setStyle(style: PowerStyle) {
        val sheet = _state.value.sheet ?: return
        if (sheet.sending) return
        saved[KEY_SHEET] = sheet.target.copy(style = HashMap(style.toFullMap()))
        _state.update { it.copy(sheet = sheet.copy(style = style)) }
    }

    fun dismiss() {
        if (_state.value.sheet?.sending == true) return
        saved.remove<PowerTarget>(KEY_SHEET)
        _state.value = PostingPowerUi()
    }

    /** [저장] 또는 [300P 쓰고 올리기]. 보내는 중이면 무시. */
    fun confirm() {
        val sheet = _state.value.sheet ?: return
        if (sheet.sending) return
        _state.update { it.copy(sheet = sheet.copy(sending = true)) }
        val target = sheet.target.copy(style = HashMap(sheet.style.toFullMap()))
        viewModelScope.launch {
            val r = if (target.repost) repo.repost(target.id, sheet.style) else repo.changeStyle(target.id, sheet.style)
            saved.remove<PowerTarget>(KEY_SHEET)
            _state.value = PostingPowerUi()
            r.onSuccess { _events.send(PostingPowerEvent.Done(target, it)) }
                .onFailure { e -> _events.send(failure(target, e)) }
        }
    }

    private fun failure(target: PowerTarget, e: Throwable): PostingPowerEvent {
        val err = e as? ApiMessageError ?: return PostingPowerEvent.Failed
        err.shortage?.let { saved[KEY_PENDING] = target; return PostingPowerEvent.Shortage(it) }
        return when {
            err.code == "POWER_ACTIVE" -> PostingPowerEvent.Active
            err.status in 400..499 && !err.message.isNullOrBlank() -> PostingPowerEvent.Refused(err.message!!)
            else -> PostingPowerEvent.Failed
        }
    }

    /** 모으기 · 충전에서 목표를 채우고 돌아옴 — 하던 공고의 시트를 다시 연다(고른 모양 그대로). */
    fun continueAfterCollect() {
        val t = saved.get<PowerTarget>(KEY_PENDING) ?: return
        saved.remove<PowerTarget>(KEY_PENDING)
        open(t)
    }

    private companion object {
        const val KEY_SHEET = "power.sheet"
        const val KEY_PENDING = "power.pending"
    }
}
