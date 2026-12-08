package com.muyeon.app.ui.gift

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.muyeon.app.ui.style.realtime.StyleRealtimeEvent
import com.muyeon.app.ui.style.realtime.StyleRealtimeSource
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.SessionEvents
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.gift.GiftEventBest
import com.muyeon.domain.model.gift.GiftEventState
import com.muyeon.domain.model.gift.GiftEventStatus
import com.muyeon.domain.model.gift.GiftGoalSignal
import com.muyeon.domain.model.gift.GiftRequestResult
import com.muyeon.domain.repository.GiftEventsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-08 스타일탭 오픈 이벤트(좋아요 10개 → 기프티콘) — 앱에 하나(Koin single).
 *   · [status]: GET /gift-events/style-open 마지막 값(비회원은 /info → 진행 중 · 글 없음). 피드 카드가 본다.
 *   · 실시간: 로그인 · 앱이 앞 · 진행 중일 때만 `/style` 소켓을 [OWNER] 이름으로 잡고 `gift:goal-reached` 를 듣는다(작성자에게만 옴).
 *     받는 순간 [popup] 을 연다 — 앱 루트(MainActivity, GiftGoalHost)가 어느 화면 위에든 그린다. 지연·타이머·이벤트 버스 없음(StateFlow).
 *   · 놓친 신호 대비: 앱이 앞으로 올 때 · 스타일 탭이 보일 때 [refresh] — popup=true 면 한 번 띄운다.
 *   · 두 번 안 띄움: 띄우는 즉시 POST popup-seen + 이 계정 메모리 표시([shown]).
 *   · 로그아웃·계정 바뀜이면 들고 있던 값을 버리고 다시 받는다.
 */
class GiftGoalObserver(
    private val repo: GiftEventsRepository,
    private val realtime: StyleRealtimeSource,
    private val tokens: TokenStore,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {
    private val _status = MutableStateFlow<GiftEventStatus?>(null)
    val status: StateFlow<GiftEventStatus?> = _status.asStateFlow()

    private val _popup = MutableStateFlow<GiftPopupUiState>(GiftPopupUiState.Hidden)
    val popup: StateFlow<GiftPopupUiState> = _popup.asStateFlow()

    private val _toast = MutableStateFlow<GiftToast?>(null)
    val toast: StateFlow<GiftToast?> = _toast.asStateFlow()

    private var foreground = false
    /** 이 계정에서 팝업을 이미 띄웠나(popup-seen 이 실패해도 다시 안 띄운다). */
    private var shown = false
    private var loadJob: Job? = null
    private var requestJob: Job? = null
    private var toastSeq = 0L
    private var installed = false

    /** 앱 시작 때 한 번(MuyeonApplication). */
    fun install() {
        if (installed) return
        installed = true
        scope.launch { realtime.events.collect(::onRealtime) }
        scope.launch { SessionEvents.state.drop(1).collect { onAccountChanged() } }
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = onForeground(true)
            override fun onStop(owner: LifecycleOwner) = onForeground(false)
        })
    }

    fun onForeground(front: Boolean) {
        foreground = front
        if (front) refresh() else syncSocket()
    }

    /** 상태를 다시 받는다 — 이미 받는 중이면 그것을 쓴다(앱 앞으로 · 스타일 탭 보임이 겹쳐도 한 번). */
    fun refresh() {
        if (loadJob?.isActive == true) return
        loadJob = scope.launch { load() }
    }

    private suspend fun load() {
        val epoch = SessionEvents.state.value.epoch
        val r = if (tokens.isLoggedIn) repo.styleOpen() else repo.styleOpenInfo()
        if (epoch != SessionEvents.state.value.epoch) return
        if (r is ApiResult.Success) {
            _status.value = r.data
            if (tokens.isLoggedIn && GiftRules.showsPopup(r.data, shown)) open(r.data.goal, r.data.phoneMasked)
        }
        syncSocket()
    }

    private fun syncSocket() {
        if (GiftRules.listens(tokens.isLoggedIn, foreground, _status.value)) realtime.start(OWNER) else realtime.stop(OWNER)
    }

    /** 소켓 신호 — [install] 이 모아 넘긴다(시험은 바로 부른다). */
    internal fun onRealtime(e: StyleRealtimeEvent) {
        when (e) {
            is StyleRealtimeEvent.GiftProgress -> onProgress(e.signal)
            is StyleRealtimeEvent.GiftReached -> onReached(e.signal)
            is StyleRealtimeEvent.New, is StyleRealtimeEvent.Removed -> Unit
        }
    }

    /** 좋아요 수가 바뀜 — 가장 많은 글 값만 맞춘다(화면은 지금 진행 막대가 없다). */
    private fun onProgress(sig: GiftGoalSignal) {
        if (sig.code != GiftEventStatus.CODE_STYLE_OPEN) return
        val s = _status.value ?: return
        if (s.state != GiftEventState.PROGRESS) return
        val best = s.best
        if (best == null || best.postId == sig.postId || sig.likes > best.likes) {
            _status.value = s.copy(best = GiftEventBest(sig.postId, sig.likes))
        }
    }

    /** 달성한 순간 — 바로 팝업, 그다음 상태를 다시 받는다(받는 번호·카드 글자). */
    private fun onReached(sig: GiftGoalSignal) {
        if (sig.code != GiftEventStatus.CODE_STYLE_OPEN || !tokens.isLoggedIn) return
        _status.value?.let { _status.value = it.copy(state = GiftEventState.REACHED, best = GiftEventBest(sig.postId, sig.likes)) }
        if (!shown) open(sig.goal, _status.value?.phoneMasked)
        loadJob?.cancel()
        loadJob = scope.launch { load() }
    }

    private fun open(goal: Int, phoneMasked: String?) {
        shown = true
        _popup.value = GiftPopupUiState.Open(goal, phoneMasked)
        scope.launch { repo.popupSeen() }
    }

    /** [나중에] · 바깥 누름 · 뒤로 — 요청 중이면 닫지 않는다. */
    fun dismiss() {
        val p = _popup.value as? GiftPopupUiState.Open ?: return
        if (p.requesting) return
        _popup.value = GiftPopupUiState.Hidden
    }

    /** [기프티콘 요청 보내기] — 요청 중에는 버튼이 잠기고, 두 번 눌러도 한 번만. */
    fun request() {
        val p = _popup.value as? GiftPopupUiState.Open ?: return
        if (p.requesting || requestJob?.isActive == true) return
        _popup.value = p.copy(requesting = true)
        requestJob = scope.launch {
            when (val r = repo.request()) {
                is ApiResult.Success -> {
                    _popup.value = GiftPopupUiState.Hidden
                    when (r.data) {
                        GiftRequestResult.Requested -> toast(GiftToast.Kind.REQUESTED)
                        GiftRequestResult.PhoneRequired -> toast(GiftToast.Kind.PHONE_REQUIRED)
                        GiftRequestResult.Closed -> toast(GiftToast.Kind.CLOSED)
                        GiftRequestResult.NotReached -> toast(GiftToast.Kind.FAILED)
                    }
                    loadJob?.cancel()
                    load()
                }
                is ApiResult.Error -> {
                    // 연결 실패 등 — 팝업은 그대로 두고 다시 누를 수 있게.
                    _popup.value = (_popup.value as? GiftPopupUiState.Open)?.copy(requesting = false) ?: GiftPopupUiState.Hidden
                    toast(GiftToast.Kind.FAILED, r.message)
                }
            }
        }
    }

    private fun toast(kind: GiftToast.Kind, message: String? = null) {
        _toast.value = GiftToast(++toastSeq, kind, message)
    }

    private fun onAccountChanged() {
        loadJob?.cancel()
        requestJob?.cancel()
        _status.value = null
        _popup.value = GiftPopupUiState.Hidden
        shown = false
        realtime.stop(OWNER)
        if (foreground) refresh()
    }

    companion object {
        /** 소켓을 잡는 이름 — 스타일 탭 화면 · [스타일] 칸 점과 따로. */
        const val OWNER = "giftGoal"
    }
}
