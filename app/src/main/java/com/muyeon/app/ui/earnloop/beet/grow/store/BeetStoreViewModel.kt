package com.muyeon.app.ui.earnloop.beet.grow.store

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.MissionTargets
import com.muyeon.app.ui.benefits.ProofImageUploader
import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.app.ui.earnloop.BeetBuyResult
import com.muyeon.app.ui.earnloop.BeetGood
import com.muyeon.app.ui.earnloop.BeetPack
import com.muyeon.app.ui.earnloop.BeetStore
import com.muyeon.app.ui.earnloop.EarnLoopRepository
import com.muyeon.app.ui.earnloop.beet.BeetOrders
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.app.ui.points.shortage.PointShortageState
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.points.PointShortage
import com.muyeon.domain.repository.BenefitsRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 비트 스토어 화면 상태 하나. */
data class BeetStoreUi(
    val content: PointsUiState<BeetStore> = PointsUiState.Loading,
    val refreshing: Boolean = false,
    /** 참여 시트에 띄운 간식. */
    val joining: BeetGood? = null,
    /** 참여할 곳의 주소(미션 코드 → 주소). */
    val links: Map<String, String> = emptyMap(),
    /** 고른 캡처(content uri) — 있으면 시트가 미리 보기로 바뀐다. */
    val picked: String? = null,
    val uploading: Boolean = false,
    /** 사려고 고른 묶음(확인 시트). */
    val buying: BeetPack? = null,
    val paying: Boolean = false,
    /** 내 포인트 — 아직 모르면 null. */
    val balance: Long? = null,
) { val link: String? get() = joining?.missionCode?.let(links::get) }

sealed interface BeetStoreEvent {
    class Say(@StringRes val res: Int, vararg val args: Any) : BeetStoreEvent
    /** 포인트가 모자람 → 모으기 · 충전 시트. */
    class Short(val shortage: PointShortage) : BeetStoreEvent
    data object Invite : BeetStoreEvent
}

/**
 * ★ 2026-12-25 비트 스토어 — 참여한 만큼 간식을 받는다. 캡처 올리기는 SNS 미션과 같은 길(사진 올리기 → /benefits/sns/{code}/proof).
 *   간식 개수는 늘 서버가 센 값이다 — 앱이 먼저 더하지 않는다.

 *   ★ 12-26 포인트로 간식 사기 — 주문 번호([BeetOrders])로 같은 구매는 한 번만.
 */
class BeetStoreViewModel(private val earn: EarnLoopRepository, private val benefits: BenefitsRepository, private val uploader: ProofImageUploader) : ViewModel() {
    private val _state = MutableStateFlow(BeetStoreUi())
    val state: StateFlow<BeetStoreUi> = _state.asStateFlow()
    private val _events = MutableSharedFlow<BeetStoreEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<BeetStoreEvent> = _events.asSharedFlow()
    private var wentOut = false
    private var gen = 0
    private val orders = BeetOrders()
    /** 포인트를 모으러 갔다 오면 이어서 살 묶음. */
    private var wanted: Int? = null

    init { load() }

    fun load() { _state.update { it.copy(content = PointsUiState.Loading) }; viewModelScope.launch { fetch() } }

    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch { fetch(); _state.update { it.copy(refreshing = false) } }
    }

    /** 참여하러 나갔다 돌아왔다 — 조용히 다시 받는다. */
    fun onResumed() { if (wentOut) { wentOut = false; viewModelScope.launch { fetch() } } }
    fun left() { wentOut = true }

    fun join(good: BeetGood) {
        if (good.state != BeetGood.State.OPEN && good.state != BeetGood.State.REJECTED) return
        if (good.how == BeetGood.How.FRIENDS) { left(); _events.tryEmit(BeetStoreEvent.Invite) } else _state.update { it.copy(joining = it.joining ?: good) }
    }
    fun closeJoin() = _state.update { if (it.uploading) it else it.copy(joining = null, picked = null) }
    fun pick(uri: String) = _state.update { if (it.joining == null || it.uploading) it else it.copy(picked = uri) }

    /** 미리 보기 [확인] — 실패하면 고른 사진을 그대로 둔다. */
    fun upload() {
        val s = _state.value; val good = s.joining ?: return; val code = good.missionCode ?: return; val uri = s.picked ?: return
        if (s.uploading) return
        _state.update { it.copy(uploading = true) }
        viewModelScope.launch {
            val sent = when (val url = uploader.upload(uri)) { is ApiResult.Success -> benefits.snsProof(code, url.data); is ApiResult.Error -> url }
            when (sent) {
                is ApiResult.Success -> {
                    val before = count(good.code)
                    _state.update { it.copy(uploading = false, joining = null, picked = null) }
                    fetch()
                    val got = count(good.code) - before
                    _events.tryEmit(if (got > 0) BeetStoreEvent.Say(R.string.beet_store_got, good.name, got) else BeetStoreEvent.Say(R.string.benefits_sns_sent))
                }
                is ApiResult.Error -> { _state.update { it.copy(uploading = false) }; _events.tryEmit(BeetStoreEvent.Say(R.string.benefits_sns_send_failed)) }
            }
        }
    }

    // ── 포인트로 사기 ──

    fun buy(pack: BeetPack) = _state.update { if (it.paying || it.joining != null) it else it.copy(buying = it.buying ?: pack) }
    fun closeBuy() = _state.update { if (it.paying) it else it.copy(buying = null) }

    /** 확인 시트 [사기] — 답을 듣지 못하면 시트를 그대로 두고, 다시 누르면 같은 주문으로 보낸다. */
    fun pay() {
        val s = _state.value; val pack = s.buying ?: return
        if (s.paying) return
        _state.update { it.copy(paying = true) }
        viewModelScope.launch {
            val what = pack.id.toString(); val order = orders.of(what).order
            earn.beetBuy(pack.id, pack.price, order).onSuccess { answered(pack, it) }.onFailure { e -> orders.failed(what, order, e); refused(pack, e) }
        }
    }

    private suspend fun answered(pack: BeetPack, r: BeetBuyResult) {
        // 값이 바뀌었다는 답은 앞서 답을 못 들은 주문이 되었는지 말해 주지 않는다 → 그 번호는 그대로 둔다.
        if (r.status != CHANGED) orders.heard(pack.id.toString())
        _state.update { s ->
            val c = s.content
            s.copy(buying = null, paying = false, balance = r.balance ?: s.balance, content = if (c is PointsUiState.Content && r.snacks != null) PointsUiState.Content(c.data.copy(snacks = r.snacks)) else c)
        }
        _events.tryEmit(when (r.status) {
            "ok" -> BeetStoreEvent.Say(R.string.beet_store_bought, pack.name, pack.count)
            CHANGED -> BeetStoreEvent.Say(R.string.beet_store_changed)
            "ineligible" -> BeetStoreEvent.Say(R.string.earn_beet_identity)
            else -> BeetStoreEvent.Say(R.string.beet_store_closed)
        })
        fetch()
    }

    private suspend fun refused(pack: BeetPack, e: Throwable) {
        val shortage = PointShortageState.shortageOf(e); val closed = (e as? ApiMessageError)?.status == 404
        _state.update { it.copy(paying = false, buying = it.buying.takeIf { shortage == null && !closed }) }
        when {
            shortage != null -> { wanted = pack.id; _events.tryEmit(BeetStoreEvent.Short(shortage)) }
            closed -> { _events.tryEmit(BeetStoreEvent.Say(R.string.beet_store_closed)); fetch() }
            else -> _events.tryEmit(BeetStoreEvent.Say(R.string.beet_store_buy_failed))
        }
    }

    /** 포인트를 다 모아 왔다 — 사려던 묶음을 다시 연다. */
    fun continueBuying() {
        val id = wanted ?: return
        wanted = null
        viewModelScope.launch { fetch(); stock()?.packs?.firstOrNull { it.id == id }?.let(::buy) }
    }

    private fun stock(): BeetStore? = (_state.value.content as? PointsUiState.Content)?.data
    private fun count(code: String): Int = stock()?.snacks?.items?.firstOrNull { it.code == code }?.count ?: 0

    private suspend fun fetch() {
        val g = ++gen
        val r = earn.beetStore()
        if (g != gen) return
        _state.update { s ->
            r.fold({ s.copy(content = PointsUiState.Content(it)) }, { e -> if (s.content is PointsUiState.Content) s else s.copy(content = PointsUiState.Error(e.message.orEmpty())) })
        }
        if (r.isSuccess) viewModelScope.launch { loadBenefits() }
    }

    /** 내 포인트와 참여할 곳의 주소는 혜택이 알고 있다. */
    private suspend fun loadBenefits() {
        val info = (benefits.benefits() as? ApiResult.Success)?.data ?: return
        _state.update { s -> s.copy(balance = info.balance, links = info.missions.mapNotNull { m -> MissionTargets.pathOf(m.go)?.let { m.code to it } }.toMap()) }
    }

    private companion object { const val CHANGED = "changed" }
}
