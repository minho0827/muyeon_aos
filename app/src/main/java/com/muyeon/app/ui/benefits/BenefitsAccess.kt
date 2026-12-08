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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * ★ 2026-12-08 포인트·혜택 진입점이 함께 보는 마지막 값(앱 한 벌, ShopManageAccess 와 같은 자리).
 *   - [me]: GET /points/me — MY '혜택' 칸(enabled 일 때만).
 *   - [benefits]: GET /benefits — 스타일 탭 위 바 칩.
 *   - [earnOn]: 스타일 상세 5초 보기 확인 전 — 들고 있는 값을 쓰고, 없으면 /points/me 를 계정마다 한 번만 받는다(실패는 꺼짐으로).
 *   로그아웃이거나 계정이 바뀌면 들고 있던 값을 버린다. 실패는 조용히(보이던 값은 그대로).
 */
class BenefitsAccess(
    private val points: PointsRepository,
    private val repo: BenefitsRepository,
    private val tokens: TokenStore,
) {
    private val _me = MutableStateFlow<PointsSummary?>(null)
    val me: StateFlow<PointsSummary?> = _me.asStateFlow()

    private val _benefits = MutableStateFlow<BenefitsInfo?>(null)
    val benefits: StateFlow<BenefitsInfo?> = _benefits.asStateFlow()

    private val mutex = Mutex()
    /** 값을 든 계정(회원 번호). 바뀌면 다 버린다. */
    private var owner: Long? = null
    /** 이 계정으로 /points/me 를 이미 받아 봤나(5초 보기 확인용 — 한 번만). */
    private var meTried = false

    suspend fun refreshMe() {
        if (!sameAccount()) return
        val r = points.me()
        if (r is ApiResult.Success && sameAccount()) { _me.value = r.data; meTried = true }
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
        _me.value = _me.value?.copy(enabled = info.enabled, earn = info.earn, spend = info.spend, balance = info.balance)
    }

    /** 받기 뒤 새 잔액. */
    fun putBalance(balance: Long) {
        if (!sameAccount()) return
        _benefits.value = _benefits.value?.copy(balance = balance)
        _me.value = _me.value?.copy(balance = balance)
    }

    /** 적립이 켜져 있나 — 5초 보기 확인 전. 들고 있는 값이 없으면 계정마다 /points/me 한 번. */
    suspend fun earnOn(): Boolean {
        if (!sameAccount()) return false
        mutex.withLock {
            _me.value?.let { return it.enabled && it.earn }
            _benefits.value?.let { return it.enabled && it.earn }
            if (meTried) return false
            meTried = true
        }
        refreshMe()
        return _me.value?.let { it.enabled && it.earn } == true
    }

    /** 로그인 회원이고 값을 든 계정과 같은가 — 다르면(로그아웃·다른 계정) 들고 있던 값을 버린다. */
    private fun sameAccount(): Boolean {
        val now = if (tokens.isLoggedIn) tokens.myUserId() ?: ANONYMOUS_MEMBER else null
        if (now != owner) {
            owner = now
            _me.value = null
            _benefits.value = null
            meTried = false
        }
        return now != null
    }

    private companion object {
        /** 토큰은 있는데 회원 번호를 못 읽은 경우. */
        const val ANONYMOUS_MEMBER = -1L
    }
}
