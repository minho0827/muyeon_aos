package com.muyeon.app.ui.points

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.points.PointsSummary
import com.muyeon.domain.repository.PointsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import androidx.lifecycle.viewModelScope

/**
 * ★★ 2026-12-19 포인트 잔액 저장소 — 앱 한 벌(Koin single). 잔액은 여기 한 곳에서만 든다(사용자 결정, 다시 흩어지지 않게).
 *
 *   - 모든 화면(혜택 · 포인트 · 구매 · 부족 시트 · 견적 보내기 · 끌어올리기 · 파워 · 홈 P 동전 · MY · 프로필)은
 *     [balance] / [summary] 를 구독하거나 [refresh] 로 다시 받는다. GET /points/me 를 따로 부르는 저장소를 새로 만들지 말 것
 *     (예전엔 구매 쪽 PointPurchaseApi.balance() 가 따로 /points/me 를 읽었다).
 *   - Koin 에서 [PointsRepository] 자리도 이 객체가 맡는다(PointsRepository by 원래 저장소) — 어느 화면이 points.me() 를 불러도
 *     결과가 여기에 들어간다. 이력 · 규칙(history · rules)은 그대로 원래 저장소로 넘긴다.
 *   - 포인트를 쓰거나 받는 응답 뒤에는 응답의 잔액을 [put] 하거나(있을 때) [refresh] 한다.
 *   - 로그아웃 · 다른 계정 로그인 때 [clear](SessionResets) — 앞 계정 잔액이 보이지 않게. 계정이 바뀐 것을 늦게 알아도
 *     [sameAccount] 가 들고 있던 값을 버린다.
 *   - 금액표(PointCosts)는 이미 한 곳이라 여기 넣지 않는다.
 */
class PointBalanceStore(
    private val remote: PointsRepository,
    private val tokens: TokenStore,
) : PointsRepository by remote, com.muyeon.domain.common.PointsChangeSink {
    private val _summary = MutableStateFlow<PointsSummary?>(null)
    /** 마지막 GET /points/me 전체(잔액 · 누적 · 소멸 예정). 못 읽었거나 비회원이면 null. */
    val summary: StateFlow<PointsSummary?> = _summary.asStateFlow()

    private val _balance = MutableStateFlow<Long?>(null)
    /** 지금 잔액. 모르면 null. */
    val balance: StateFlow<Long?> = _balance.asStateFlow()

    /** 값을 든 계정(회원 번호). */
    @Volatile private var owner: Long? = null

    /** GET /points/me — 성공하면 저장소를 바꾼다. 실패는 보이던 값을 그대로 둔다. */
    override suspend fun me(): ApiResult<PointsSummary> {
        if (!sameAccount()) return remote.me()
        val r = remote.me()
        if (r is ApiResult.Success && sameAccount()) {
            _summary.value = r.data
            _balance.value = r.data.balance
        }
        return r
    }

    /** 다시 받기 — [me] 와 같다(읽기 쉬운 이름). */
    suspend fun refresh(): ApiResult<PointsSummary> = me()

    /** 쓰기 · 받기 응답에 실려 온 새 잔액. */
    fun put(balance: Long) {
        if (!sameAccount()) return
        _balance.value = balance
        _summary.value = _summary.value?.copy(balance = balance)
    }

    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
    private var pending: kotlinx.coroutines.Job? = null

    /**
     * 포인트를 쓰거나 받은 응답이 왔다(네트워크 층이 부른다) — 잠깐 모았다가 한 번만 다시 받는다
     *  (한 화면에서 여러 요청이 연달아 와도 GET /points/me 는 한 번).
     */
    override fun pointsMayHaveChanged() {
        if (!tokens.isLoggedIn) return
        synchronized(this) {
            pending?.cancel()
            pending = scope.launch {
                kotlinx.coroutines.delay(REFRESH_DELAY_MS)
                refresh()
            }
        }
    }

    /** 로그아웃 · 계정 바뀜. */
    fun clear() {
        owner = null
        _summary.value = null
        _balance.value = null
    }

    private fun sameAccount(): Boolean {
        val now = if (tokens.isLoggedIn) tokens.myUserId() ?: ANONYMOUS_MEMBER else null
        if (now != owner) {
            owner = now
            _summary.value = null
            _balance.value = null
        }
        return now != null
    }

    private companion object {
        const val ANONYMOUS_MEMBER = -1L
        const val REFRESH_DELAY_MS = 300L
    }
}

/**
 * ★ 2026-12-19 화면(ViewModel)이 잔액을 구독하는 길 — Koin 에서는 PointsRepository 가 곧 [PointBalanceStore] 라 그 흐름을 준다.
 *  시험용 가짜 저장소면 null(구독 없이 받은 값만). 화면은 잔액을 따로 들지 말고 이 흐름이 바뀔 때마다 상태를 맞춘다.
 */
fun PointsRepository.balanceFlow(): StateFlow<Long?>? = (this as? PointBalanceStore)?.balance

/** [balanceFlow] 의 전체 값(/points/me) 판. */
fun PointsRepository.summaryFlow(): StateFlow<PointsSummary?>? = (this as? PointBalanceStore)?.summary

/** ViewModel 에서 — 저장소 잔액이 바뀔 때마다(모를 때 null 은 건너뜀) [onBalance]. */
fun followBalance(vm: androidx.lifecycle.ViewModel, points: PointsRepository, onBalance: (Long) -> Unit) {
    val flow = points.balanceFlow() ?: return
    vm.viewModelScope.launch { flow.collect { b -> if (b != null) onBalance(b) } }
}
