package com.muyeon.app.ui.benefits

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.points.BenefitsInfo
import com.muyeon.domain.repository.BenefitsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * ★ 2026-12-08 혜택 진입점이 함께 보는 마지막 값(앱 한 벌, ShopManageAccess 와 같은 자리).
 *   - [benefits]: GET /benefits — 스타일 탭 위 바 칩.
 *   포인트는 늘 켜져 있다(2026-12-08 확정) — MY '혜택' 칸·5초 보기 확인은 이 값을 보지 않는다.
 *   로그아웃이거나 계정이 바뀌면 들고 있던 값을 버린다. 실패는 조용히(보이던 값은 그대로).
 */
class BenefitsAccess(
    private val repo: BenefitsRepository,
    private val tokens: TokenStore,
) {
    private val _benefits = MutableStateFlow<BenefitsInfo?>(null)
    val benefits: StateFlow<BenefitsInfo?> = _benefits.asStateFlow()

    /** 값을 든 계정(회원 번호). 바뀌면 다 버린다. */
    private var owner: Long? = null

    suspend fun refreshBenefits() {
        if (!sameAccount()) return
        val r = repo.benefits()
        if (r is ApiResult.Success && sameAccount()) put(r.data)
    }

    /** 혜택 화면이 받은 값 — 칩이 같은 값을 보게 한다. */
    fun put(info: BenefitsInfo) {
        if (!sameAccount()) return
        _benefits.value = info
    }

    /** 받기 뒤 새 잔액. */
    fun putBalance(balance: Long) {
        if (!sameAccount()) return
        _benefits.value = _benefits.value?.copy(balance = balance)
    }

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
