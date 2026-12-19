package com.muyeon.app.ui.jobposting.power

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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

/** 공고 200P + (파워 켬이면) 파워 300P — 합계 · 등록 뒤 남는 포인트. [balance] 모르면 null. */
data class PowerBill(val post: Long, val power: Long, val on: Boolean, val balance: Long?) {
    val total: Long get() = post + if (on) power else 0
    val after: Long? get() = balance?.minus(total)
    /** 보유를 알고 모자랄 때만 true(모르면 서버가 402 로 알려 준다). */
    val short: Boolean get() = (after ?: 0) < 0
    val shortfall: Long get() = (-(after ?: 0)).coerceAtLeast(0)

    /** 모자랄 때 앱이 띄우는 '모으기 먼저' 시트 값(빠른 미션은 서버 402 때만). */
    /** [breakdown] = "공고 200P + 파워 공고 300P ·" — 합계임이 보이게(숫자는 서버 값). */
    fun shortage(breakdown: String? = null): PointShortage? =
        balance?.takeIf { short }?.let { PointShortage("POSTING_POWER", total, it, shortfall, emptyList(), null, breakdown = breakdown) }
}

/**
 * 공고 쓰기의 파워 칸 상태 — 4상태 [guide]: 불러오는 중 · 내용(켜짐, 값 = 안내 본 적) · 빈 화면(스위치 꺼짐 404 → 칸 숨김) · 오류(칸 숨김).
 *   [guidePage] null 이면 안내 닫힘. [confirm] 등록 확인 시트.
 */
data class PowerWriteUi(
    val guide: PointsUiState<Boolean> = PointsUiState.Loading,
    val on: Boolean = false,
    val style: PowerStyle = PowerStyle.DEFAULT,
    val guidePage: Int? = null,
    val confirm: Boolean = false,
    val balance: PointsUiState<Long> = PointsUiState.Loading,
) {
    val available: Boolean get() = guide is PointsUiState.Content
    val seen: Boolean get() = (guide as? PointsUiState.Content)?.data == true
    /** 보낼 때 실을 파워 — 칸이 있고 켰을 때만. */
    val sendStyle: PowerStyle? get() = style.takeIf { available && on }

    fun bill(post: Long, power: Long) = PowerBill(post, power, available && on, (balance as? PointsUiState.Content)?.data)

    companion object { const val PAGES = 3 }
}

sealed interface PowerWriteEvent {
    /** [다시 보지 않기] — 다시 보는 길 안내 토스트. */
    data object Skipped : PowerWriteEvent
}

/**
 * ★ 2026-12-18 채용 공고 쓰기 — [파워 공고로 올리기 +300P] 칸(Koin). 새 공고에서만 쓴다(수정 · 임시저장은 서버가 power 를 버림).
 *   처음 체크할 때만 안내 3장. [다시 보지 않기] 또는 끝까지 [확인] → 서버에 본 적 저장. 끝까지 안 보고 닫으면 저장 안 함.
 *   켬 · 고른 모양 · 열린 안내 장은 SavedStateHandle(회전 · 프로세스 종료 뒤에도 그대로).
 */
class PowerWriteViewModel(
    private val saved: SavedStateHandle,
    private val repo: PowerRepository,
    private val points: PointsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(
        PowerWriteUi(
            on = saved[K_ON] ?: false,
            style = saved.get<HashMap<String, String?>>(K_STYLE)?.let { PowerStyle.fromMap(it) } ?: PowerStyle.DEFAULT,
            guidePage = saved[K_PAGE],
            confirm = saved[K_CONFIRM] ?: false,
        ),
    )
    val state: StateFlow<PowerWriteUi> = _state.asStateFlow()

    init {
        // ★ 2026-12-19 잔액은 앱 한 벌 저장소(PointBalanceStore)를 구독 — 이 화면은 따로 들지 않고 저장소가 바뀔 때마다 맞춘다.
        com.muyeon.app.ui.points.followBalance(this, points) { b -> _state.update { it.copy(balance = PointsUiState.Content(b)) } }
    }
    private val _events = Channel<PowerWriteEvent>(Channel.BUFFERED)
    val events: Flow<PowerWriteEvent> = _events.receiveAsFlow()
    private var started = false

    /** 새 공고 화면이 열릴 때 한 번 — 칸을 보일지(404 = 꺼짐) · 안내 본 적 · 보유 포인트. */
    fun start() {
        if (started) return
        started = true
        loadGuide()
        loadBalance()
    }

    private fun loadGuide() {
        viewModelScope.launch {
            val ui: PointsUiState<Boolean> = repo.guideSeen().fold(
                onSuccess = { PointsUiState.Content(it) },
                onFailure = { e -> if (e.httpStatus == 404) PointsUiState.Empty else PointsUiState.Error(e.message) },
            )
            _state.update { s ->
                // 꺼져 있으면 켜 둔 값도 버린다(서버도 버림).
                if (ui is PointsUiState.Content) s.copy(guide = ui) else s.copy(guide = ui, on = false, guidePage = null).also { saved[K_ON] = false; saved[K_PAGE] = null }
            }
        }
    }

    /** 보유 포인트 — 모으기 · 충전에서 돌아왔을 때도 다시. */
    fun loadBalance() {
        viewModelScope.launch {
            val ui: PointsUiState<Long> = when (val r = points.me()) {
                is ApiResult.Success -> PointsUiState.Content(r.data.balance)
                is ApiResult.Error -> PointsUiState.Error(r.message)
            }
            _state.update { it.copy(balance = ui) }
        }
    }

    /** 체크 칸. 처음 켤 때 안내를 본 적이 없으면 안내 1장. */
    fun toggle() {
        val s = _state.value
        if (!s.available) return
        val on = !s.on
        saved[K_ON] = on
        _state.update { it.copy(on = on) }
        if (on && !s.seen) openGuide()
    }

    fun setStyle(style: PowerStyle) {
        saved[K_STYLE] = HashMap(style.toFullMap())
        _state.update { it.copy(style = style) }
    }

    /** [파워 공고가 뭐예요? · 안내 다시 보기] — 언제든 1장부터. */
    fun openGuide() = setPage(0)

    fun guideNext() {
        val p = _state.value.guidePage ?: return
        if (p < PowerWriteUi.PAGES - 1) setPage(p + 1) else { setPage(null); markSeen() }
    }

    fun guidePrev() {
        val p = _state.value.guidePage ?: return
        if (p > 0) setPage(p - 1)
    }

    /** 1장 [다시 보지 않기]. */
    fun guideSkip() {
        setPage(null)
        markSeen()
        _events.trySend(PowerWriteEvent.Skipped)
    }

    /** 끝까지 안 보고 닫음(바깥 누름 · 뒤로) — 본 적 저장 안 함. */
    fun guideDismiss() = setPage(null)

    private fun setPage(p: Int?) {
        saved[K_PAGE] = p
        _state.update { it.copy(guidePage = p) }
    }

    private fun markSeen() {
        _state.update { s -> if (s.guide is PointsUiState.Content) s.copy(guide = PointsUiState.Content(true)) else s }
        viewModelScope.launch { repo.markGuideSeen() }
    }

    fun openConfirm() { saved[K_CONFIRM] = true; _state.update { it.copy(confirm = true) } }
    fun closeConfirm() { saved[K_CONFIRM] = false; _state.update { it.copy(confirm = false) } }

    private companion object {
        const val K_ON = "power.on"
        const val K_STYLE = "power.style"
        const val K_PAGE = "power.page"
        const val K_CONFIRM = "power.confirm"
    }
}

/** 저장용 — C 가 아니어도 테두리 · 글자 색을 기억한다(C 로 다시 바꾸면 그대로). */
internal fun PowerStyle.toFullMap(): Map<String, String> =
    mapOf("anim" to anim.key, "color" to color.key, "icon" to icon.key, "outline" to outline.key, "text" to text.key)
