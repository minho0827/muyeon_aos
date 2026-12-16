package com.muyeon.app.ui.points.purchase

import android.app.Activity
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.ui.points.PointsUiState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 결제 진행 — 스토어 창 · 서버 확인(전체 막음) · 결제됐는데 확인 실패(다시 시도). */
sealed interface PayStep {
    data object Idle : PayStep
    data object Store : PayStep
    data object Verifying : PayStep
    /** 결제창 · 스토어 오류 — 다시 누르면 처음부터. */
    data class Failed(val reason: StoreResult.Reason) : PayStep
    /** 결제는 됐고 서버 확인만 실패 — [다시 시도]는 같은 구매를 다시 보낸다(앱을 다시 열어도 보냄). */
    data class VerifyFailed(val purchase: StorePurchase, val message: String?) : PayStep
}

data class PurchaseContent(val catalog: PurchaseCatalog, val balance: Long?)

data class PointPurchaseUi(
    val ui: PointsUiState<PurchaseContent> = PointsUiState.Loading,
    val selected: String? = null,
    val pay: PayStep = PayStep.Idle,
    /** 부족 시트에서 왔다 — 하던 일 금액 · 이름. 0 이면 그냥 연 것. */
    val required: Long = 0,
    val label: String = "",
    /** 목표를 채웠다 — [이동]/[나중에] 팝업. */
    val enough: Boolean = false,
)

sealed interface PurchaseEvent {
    data class Charged(val points: Long) : PurchaseEvent
    data object Pending : PurchaseEvent
}

/**
 * ★ 2026-12-17 포인트 구매 화면 — 4상태 · 연타 막기 · 고른 상품 유지(SavedStateHandle).
 *   흐름: [n원 결제] → 스토어 결제창 → 서버 확인(전체 막음) → '+nP 충전' 알림 · 보유 숫자 굴림.
 *   취소 = 아무 일 없음. 스토어 실패 = 오류 줄 + [다시 시도]. 결제됐는데 확인 실패 = [다시 시도] · 앱 시작 때 다시 보냄.
 */
class PointPurchaseViewModel(
    private val saved: SavedStateHandle,
    private val repo: PointPurchaseRepository,
    private val billing: PointBilling,
    private val sync: PointPurchaseSync,
) : ViewModel() {
    private val _state = MutableStateFlow(
        PointPurchaseUi(
            selected = saved.get<String>(K_SELECTED),
            required = saved.get<Long>(ARG_REQUIRED) ?: 0L,
            label = saved.get<String>(ARG_LABEL).orEmpty(),
        ),
    )
    val state: StateFlow<PointPurchaseUi> = _state.asStateFlow()
    private val _events = MutableSharedFlow<PurchaseEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<PurchaseEvent> = _events.asSharedFlow()
    private var loading = false

    init { load() }

    fun load() {
        if (loading) return
        loading = true
        if (_state.value.ui !is PointsUiState.Content) _state.update { it.copy(ui = PointsUiState.Loading) }
        viewModelScope.launch {
            // 지난번에 확인 못 한 구매부터 마무리(보유 숫자가 맞게).
            sync.finishAll()
            val c = repo.catalog()
            val bal = repo.balance().getOrNull()
            loading = false
            c.onSuccess { cat ->
                sync.setVisible(cat.enabled)
                _state.update { s ->
                    val keep = s.selected?.takeIf { id -> cat.products.any { it.productId == id } }
                    s.copy(ui = if (!cat.enabled) PointsUiState.Empty else PointsUiState.Content(PurchaseContent(cat, bal)), selected = keep)
                }
            }.onFailure { e -> _state.update { it.copy(ui = PointsUiState.Error(e.message)) } }
        }
    }

    fun select(productId: String) {
        if (_state.value.pay.busy) return
        saved[K_SELECTED] = productId
        _state.update { it.copy(selected = productId, pay = if (it.pay is PayStep.VerifyFailed) it.pay else PayStep.Idle) }
    }

    /** [n원 결제] — 연타 · 진행 중이면 무시. */
    fun pay(activity: Activity) = payWith { id -> billing.buy(activity, id, null) }

    /** 결제창을 여는 방법만 바꿔 끼운다(단위 시험). */
    internal fun payWith(buy: suspend (String) -> StoreResult) {
        val s = _state.value
        if (s.pay.busy) return
        (s.pay as? PayStep.VerifyFailed)?.let { return retryVerify() }
        val id = s.selected ?: return
        _state.update { it.copy(pay = PayStep.Store) }
        viewModelScope.launch {
            when (val r = buy(id)) {
                StoreResult.Cancelled -> _state.update { it.copy(pay = PayStep.Idle) }
                StoreResult.Pending -> { _state.update { it.copy(pay = PayStep.Idle) }; _events.tryEmit(PurchaseEvent.Pending) }
                is StoreResult.Failed -> _state.update { it.copy(pay = PayStep.Failed(r.reason)) }
                is StoreResult.Bought -> verify(r.purchase)
            }
        }
    }

    fun retryVerify() {
        val p = (_state.value.pay as? PayStep.VerifyFailed)?.purchase ?: return
        viewModelScope.launch { verify(p) }
    }

    fun dismissFailure() { _state.update { if (it.pay is PayStep.Failed) it.copy(pay = PayStep.Idle) else it } }

    fun dismissEnough() { _state.update { it.copy(enough = false) } }

    private suspend fun verify(p: StorePurchase) {
        _state.update { it.copy(pay = PayStep.Verifying) }
        when (val f = sync.finish(p)) {
            is PointPurchaseSync.Finish.Done -> {
                _state.update { s ->
                    val ui = (s.ui as? PointsUiState.Content)?.let { PointsUiState.Content(it.data.copy(balance = f.receipt.balance)) } ?: s.ui
                    s.copy(ui = ui, pay = PayStep.Idle, enough = s.required > 0 && f.receipt.balance >= s.required)
                }
                _events.tryEmit(PurchaseEvent.Charged(f.receipt.points))
            }
            PointPurchaseSync.Finish.Pending -> { _state.update { it.copy(pay = PayStep.Idle) }; _events.tryEmit(PurchaseEvent.Pending) }
            is PointPurchaseSync.Finish.Failed -> _state.update { it.copy(pay = PayStep.VerifyFailed(p, f.message)) }
        }
    }

    companion object {
        const val ARG_REQUIRED = "purchase.required"
        const val ARG_LABEL = "purchase.label"
        private const val K_SELECTED = "purchase.selected"
    }
}

val PayStep.busy: Boolean get() = this is PayStep.Store || this is PayStep.Verifying
