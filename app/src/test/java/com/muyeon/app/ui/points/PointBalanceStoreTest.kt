package com.muyeon.app.ui.points

import com.muyeon.app.ui.benefits.BenefitsAccess
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.PointsChangeSink
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.points.PointsHistoryPage
import com.muyeon.domain.model.points.PointsHistoryType
import com.muyeon.domain.model.points.PointsRules
import com.muyeon.domain.model.points.PointsSummary
import com.muyeon.domain.repository.PointsRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-19 포인트 잔액 한 곳 — 받기 · 넣기 · 계정 바뀜 · 혜택 진입점이 같은 값을 봄 · 포인트 응답 알아보기. */
class PointBalanceStoreTest {
    private class Remote(var bal: Long = 100) : PointsRepository {
        var calls = 0
        override suspend fun me(): ApiResult<PointsSummary> { calls++; return ApiResult.Success(PointsSummary(balance = bal)) }
        override suspend fun history(type: PointsHistoryType, cursor: String?, limit: Int): ApiResult<PointsHistoryPage> = error("x")
        override suspend fun rules(): ApiResult<PointsRules> = error("x")
    }

    private class Tokens(var id: Long? = 7) : TokenStore {
        override fun accessToken(): String? = if (id != null) "t" else null
        override fun myUserId(): Long? = id
    }

    @Test fun refresh_and_put_update_single_balance() = runTest {
        val store = PointBalanceStore(Remote(100), Tokens())
        assertNull(store.balance.value)
        store.refresh()
        assertEquals(100L, store.balance.value)
        store.put(70)
        assertEquals(70L, store.balance.value)
        assertEquals(70L, store.summary.value?.balance)
    }

    @Test fun account_change_drops_value() = runTest {
        val tokens = Tokens(7)
        val store = PointBalanceStore(Remote(100), tokens)
        store.refresh()
        tokens.id = 8
        store.put(5) // 다른 계정 — 앞 값을 버리고 새 값만
        assertEquals(5L, store.balance.value)
        store.clear()
        assertNull(store.balance.value)
    }

    @Test fun benefits_access_reads_same_store() = runTest {
        val tokens = Tokens()
        val store = PointBalanceStore(Remote(300), tokens)
        val access = BenefitsAccess(store, com.muyeon.app.ui.benefits.FakeBenefitsRepo(), tokens)
        access.refreshMe()
        assertSame(store.summary, access.me)
        assertEquals(300L, access.me.value?.balance)
        access.putBalance(250)
        assertEquals(250L, store.balance.value)
    }

    @Test fun detects_points_responses_only_on_writes() {
        assertTrue(PointsChangeSink.looksLikePointsChange("POST", "/api/postings/1/bump", """{"ok":true,"charged":200}"""))
        assertFalse(PointsChangeSink.looksLikePointsChange("GET", "/api/benefits", """{"balance":1}"""))
        assertFalse(PointsChangeSink.looksLikePointsChange("POST", "/api/points/me", """{"balance":1}"""))
        assertFalse(PointsChangeSink.looksLikePointsChange("POST", "/api/likes", """{"ok":true}"""))
    }
}
