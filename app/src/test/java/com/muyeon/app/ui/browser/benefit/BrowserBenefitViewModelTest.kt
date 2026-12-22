package com.muyeon.app.ui.browser.benefit

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.shop.ShopBenefit
import com.muyeon.domain.model.shop.ShopBenefitClaim
import com.muyeon.domain.model.shop.ShopBenefitEventKind
import com.muyeon.domain.model.shop.ShopBenefitType
import com.muyeon.domain.model.shop.ShopMallContext
import com.muyeon.domain.repository.ShopBenefitRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** ★ 2026-12-22 앱 안 브라우저 떠 있는 복사 버튼 — 보이는 조건 · 호스트마다 한 번 묻기 · 복사 → 체크 → 흐림. */
@OptIn(ExperimentalCoroutinesApi::class)
class BrowserBenefitViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private val code = ShopBenefit(id = 3, type = ShopBenefitType.CODE, title = "무용연 회원 7% 할인", label = "7%", code = "MUYEON7")

    private class Repo(val byHost: Map<String, ShopBenefit?>, val fail: Boolean = false) : ShopBenefitRepository {
        val asked = mutableListOf<String>()
        val events = mutableListOf<Pair<ShopBenefitEventKind, String?>>()
        override suspend fun mallContext(url: String): ApiResult<ShopMallContext> {
            asked += url
            if (fail) return ApiResult.Error(IllegalStateException("x"))
            val host = BrowserBenefitRules.hostOf(url)
            return ApiResult.Success(ShopMallContext(benefit = byHost[host]))
        }
        override suspend fun recordEvent(benefitId: Long, kind: ShopBenefitEventKind, productId: Long?, from: String?) { events += kind to from }
        override suspend fun claim(benefitId: Long) = ShopBenefitClaim.SoldOut
    }

    // === 보이는 조건(순수 함수) ===
    @Test fun `결제 화면이 아니면 숨김`() {
        assertNull(BrowserBenefitRules.fabCode("https://leanomse.com/product/detail.html?product_no=1", code))
        assertEquals("MUYEON7", BrowserBenefitRules.fabCode("https://leanomse.com/order/basket.html", code))
        assertEquals("MUYEON7", BrowserBenefitRules.fabCode("https://m.leanomse.com/order/orderform.html", code))
    }

    @Test fun `잠김 · 코드 없음 · 혜택 없음이면 숨김`() {
        val checkout = "https://leanomse.com/order/orderform.html"
        assertNull(BrowserBenefitRules.fabCode(checkout, null))
        assertNull(BrowserBenefitRules.fabCode(checkout, code.copy(locked = true, code = null)))
        assertNull(BrowserBenefitRules.fabCode(checkout, code.copy(code = null)))
        assertNull(BrowserBenefitRules.fabCode(checkout, code.copy(type = ShopBenefitType.MEMO, code = null, memo = "m")))
        assertNull(BrowserBenefitRules.fabCode(checkout, code.copy(type = ShopBenefitType.CODE_POOL, code = null)))
    }

    @Test fun `흐림은 작고 옅게 · 배지 숨김, 누름은 체크`() {
        assertEquals(BenefitFabLook(1f, 1f, showBadge = true, done = false), BrowserBenefitRules.look(BenefitFabPhase.READY))
        assertTrue(BrowserBenefitRules.look(BenefitFabPhase.DONE).done)
        assertEquals(BenefitFabLook(0.35f, 0.8f, showBadge = false, done = false), BrowserBenefitRules.look(BenefitFabPhase.DIM))
    }

    @Test fun `호스트 — http(s) 만, www 뺌`() {
        assertEquals("leanomse.com", BrowserBenefitRules.hostOf("https://www.LeanOMSe.com/a"))
        assertNull(BrowserBenefitRules.hostOf("intent://x"))
        assertNull(BrowserBenefitRules.hostOf(""))
    }

    // === ViewModel ===
    @Test fun `호스트가 바뀔 때만 묻고(0_4초 뒤), 같은 호스트는 기억한다`() = runTest(dispatcher) {
        val repo = Repo(mapOf("leanomse.com" to code))
        val vm = BrowserBenefitViewModel(repo)
        vm.onUrl("https://leanomse.com/product/1")
        vm.onUrl("https://leanomse.com/order/basket.html") // 같은 호스트 — 다시 안 묻는다
        runCurrent()
        assertTrue(repo.asked.isEmpty())
        advanceTimeBy(BrowserBenefitRules.LOOKUP_DEBOUNCE_MS + 1)
        assertEquals(1, repo.asked.size)
        assertEquals(code, vm.state.value.benefit)
        vm.onUrl("https://pg.inicis.com/pay"); advanceUntilIdle()
        assertNull(vm.state.value.benefit)
        vm.onUrl("https://leanomse.com/order/orderform.html"); runCurrent()
        assertEquals(code, vm.state.value.benefit) // 기억한 값 — 바로
        advanceUntilIdle()
        assertEquals(2, repo.asked.size)
    }

    @Test fun `빠르게 지나간 호스트는 묻지 않는다(debounce)`() = runTest(dispatcher) {
        val repo = Repo(mapOf("b.com" to code))
        val vm = BrowserBenefitViewModel(repo)
        vm.onUrl("https://a.com/"); advanceTimeBy(100)
        vm.onUrl("https://b.com/cart"); advanceUntilIdle()
        assertEquals(listOf("https://b.com/cart"), repo.asked)
    }

    @Test fun `오류는 조용히 — 버튼 없음`() = runTest(dispatcher) {
        val vm = BrowserBenefitViewModel(Repo(emptyMap(), fail = true))
        vm.onUrl("https://leanomse.com/order/basket.html"); advanceUntilIdle()
        assertNull(vm.state.value.benefit)
        assertNull(vm.tap())
    }

    @Test fun `누름 → 체크 2초 → 흐림 → 다시 누르면 같은 순서, 누를 때마다 COPY 기록 · 새 알림`() = runTest(dispatcher) {
        val repo = Repo(mapOf("leanomse.com" to code))
        val vm = BrowserBenefitViewModel(repo)
        vm.onUrl("https://leanomse.com/order/basket.html"); advanceUntilIdle()
        assertEquals(BenefitFabPhase.READY, vm.state.value.phase)

        assertEquals("MUYEON7", vm.tap())
        assertEquals(BenefitFabPhase.DONE, vm.state.value.phase)
        assertEquals(1L, vm.state.value.toastSeq)
        assertEquals("MUYEON7", vm.state.value.toastCode)
        advanceTimeBy(BrowserBenefitRules.DONE_MS - 1)
        assertEquals(BenefitFabPhase.DONE, vm.state.value.phase)
        advanceTimeBy(2)
        assertEquals(BenefitFabPhase.DIM, vm.state.value.phase)

        assertEquals("MUYEON7", vm.tap())
        assertEquals(BenefitFabPhase.DONE, vm.state.value.phase)
        assertEquals(2L, vm.state.value.toastSeq)
        advanceUntilIdle()
        assertEquals(BenefitFabPhase.DIM, vm.state.value.phase)
        assertEquals(listOf(ShopBenefitEventKind.COPY to "browser", ShopBenefitEventKind.COPY to "browser"), repo.events)
    }

    @Test fun `체크 중 다시 누르면 2초를 처음부터`() = runTest(dispatcher) {
        val vm = BrowserBenefitViewModel(Repo(mapOf("leanomse.com" to code)))
        vm.onUrl("https://leanomse.com/order/basket.html"); advanceUntilIdle()
        vm.tap(); advanceTimeBy(1_500)
        vm.tap(); advanceTimeBy(1_500)
        assertEquals(BenefitFabPhase.DONE, vm.state.value.phase)
        advanceTimeBy(600)
        assertEquals(BenefitFabPhase.DIM, vm.state.value.phase)
    }

    @Test fun `잠긴 혜택은 눌러도 아무것도 안 한다`() = runTest(dispatcher) {
        val repo = Repo(mapOf("leanomse.com" to code.copy(locked = true, code = null)))
        val vm = BrowserBenefitViewModel(repo)
        vm.onUrl("https://leanomse.com/order/basket.html"); advanceUntilIdle()
        assertNull(vm.tap())
        assertEquals(BenefitFabPhase.READY, vm.state.value.phase)
        assertFalse(repo.events.isNotEmpty())
    }
}
