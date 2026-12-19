package com.muyeon.app.ui.benefits

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.points.BenefitsInfo
import com.muyeon.domain.model.points.PointsSummary
import com.muyeon.domain.repository.BenefitsRepository
import com.muyeon.domain.repository.PointsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * ★ 2026-12-08 포인트·혜택 진입점이 함께 보는 마지막 값(앱 한 벌, ShopManageAccess 와 같은 자리).
 *   - [me]: GET /points/me — 잔액(★ 12-18 포인트 상시: 진입점은 이 값과 상관없이 늘 보인다).
 *   - [benefits]: GET /benefits — 스타일 탭 위 바 칩.
 *   - [earnOn]: 스타일 상세 5초 보기 확인 전 — ★ 12-18 로그인이면 늘 true(적립 여부는 서버가 view-confirm 답으로 정한다).
 *   로그아웃이거나 계정이 바뀌면 들고 있던 값을 버린다. 실패는 조용히(보이던 값은 그대로).
 * ★★ 2026-12-19 잔액([me])은 따로 들지 않고 앱 한 벌 잔액 저장소([com.muyeon.app.ui.points.PointBalanceStore])를 그대로 보여 준다.
 */
class BenefitsAccess(
    points: PointsRepository,
    private val repo: BenefitsRepository,
    private val tokens: TokenStore,
) {
    /** Koin 에서는 [points] 자리가 곧 잔액 저장소다. 시험처럼 다른 저장소를 넘기면 감싸서 쓴다. */
    private val balances: com.muyeon.app.ui.points.PointBalanceStore =
        points as? com.muyeon.app.ui.points.PointBalanceStore ?: com.muyeon.app.ui.points.PointBalanceStore(points, tokens)

    val me: StateFlow<PointsSummary?> = balances.summary

    private val _benefits = MutableStateFlow<BenefitsInfo?>(null)
    val benefits: StateFlow<BenefitsInfo?> = _benefits.asStateFlow()

    /** 값을 든 계정(회원 번호). 바뀌면 다 버린다. */
    private var owner: Long? = null

    suspend fun refreshMe() {
        if (!sameAccount()) return
        balances.refresh()
    }

    suspend fun refreshBenefits() {
        if (!sameAccount()) return
        val r = repo.benefits()
        if (r is ApiResult.Success && sameAccount()) put(r.data)
    }

    /** 혜택 화면이 받은 값 — 칩·MY 가 같은 값을 보게 한다(잔액도 맞춘다). */
    fun put(info: BenefitsInfo) {
        if (!sameAccount()) return
        _benefits.value = info
        balances.put(info.balance)
    }

    /** 받기 뒤 새 잔액. */
    fun putBalance(balance: Long) {
        if (!sameAccount()) return
        _benefits.value = _benefits.value?.copy(balance = balance)
        balances.put(balance)
    }

    /** 5초 보기 확인을 보낼까 — ★ 12-18 포인트 상시: 로그인 회원이면 늘 보낸다(적립 꺼짐은 서버 답으로). */
    fun earnOn(): Boolean = sameAccount()

    /** 로그인 회원이고 값을 든 계정과 같은가 — 다르면(로그아웃·다른 계정) 들고 있던 값을 버린다. */
    private fun sameAccount(): Boolean {
        val now = if (tokens.isLoggedIn) tokens.myUserId() ?: ANONYMOUS_MEMBER else null
        if (now != owner) {
            owner = now
            _benefits.value = null
        }
        return now != null
    }

    private companion object {
        /** 토큰은 있는데 회원 번호를 못 읽은 경우. */
        const val ANONYMOUS_MEMBER = -1L
    }
}
