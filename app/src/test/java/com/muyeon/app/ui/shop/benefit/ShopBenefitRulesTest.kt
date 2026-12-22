package com.muyeon.app.ui.shop.benefit

import androidx.lifecycle.SavedStateHandle
import com.muyeon.app.ui.shop.ShopProductDetailViewModel
import com.muyeon.app.ui.shop.ShopToast
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.shop.ShopBenefit
import com.muyeon.domain.model.shop.ShopBenefitClaim
import com.muyeon.domain.model.shop.ShopBenefitEventKind
import com.muyeon.domain.model.shop.ShopBenefitType
import com.muyeon.domain.model.shop.ShopBrandDetail
import com.muyeon.domain.model.shop.ShopBrandLang
import com.muyeon.domain.model.shop.ShopBrandRef
import com.muyeon.domain.model.shop.ShopBrandTabKind
import com.muyeon.domain.model.shop.ShopMall
import com.muyeon.domain.model.shop.ShopMallContext
import com.muyeon.domain.model.shop.ShopProductCard
import com.muyeon.domain.model.shop.ShopProductDetail
import com.muyeon.domain.model.shop.ShopQuery
import com.muyeon.domain.repository.ShopBenefitRepository
import com.muyeon.domain.repository.ShopRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** ★ 2026-12-22 혜택 배너 모양 고르기 · [공식몰 열기] 자동 복사 판단 · CODE_POOL 받기(연타 · 다 나감). */
@OptIn(ExperimentalCoroutinesApi::class)
class ShopBenefitRulesTest {
    private val dispatcher = StandardTestDispatcher()
    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun b(type: ShopBenefitType, locked: Boolean = false, code: String? = null, url: String? = null, memo: String? = null, guide: String? = null) =
        ShopBenefit(id = 1, type = type, title = "무용연 회원 7% 할인", guide = guide, label = "7%", locked = locked, code = code, landingUrl = url, memo = memo)

    private val mall = ShopMall(2, "leanomse.com", "린옴즈", couponHint = "쿠폰 칸")

    // === 배너 모양 ===
    @Test fun `혜택 없음 · 제목 없음이면 배너 없음`() {
        assertNull(ShopBenefitRules.variant(null, mall))
        assertNull(ShopBenefitRules.variant(b(ShopBenefitType.CODE, code = "X").copy(title = " "), mall))
    }

    @Test fun `CODE — 코드 · 안내는 혜택 안내 › 쇼핑몰 안내 › 기본(null)`() {
        assertEquals(ShopBenefitVariant.Code("무용연 회원 7% 할인", "7%", "MUYEON7", "쿠폰 칸"), ShopBenefitRules.variant(b(ShopBenefitType.CODE, code = "MUYEON7"), mall))
        assertEquals("직접 안내", (ShopBenefitRules.variant(b(ShopBenefitType.CODE, code = "M", guide = "직접 안내"), mall) as ShopBenefitVariant.Code).guide)
        assertNull((ShopBenefitRules.variant(b(ShopBenefitType.CODE, code = "M"), null) as ShopBenefitVariant.Code).guide)
        assertNull(ShopBenefitRules.variant(b(ShopBenefitType.CODE, code = null), mall)) // 코드가 없으면 보여 줄 게 없다
    }

    @Test fun `잠김이면 어떤 종류든 Locked`() {
        ShopBenefitType.entries.forEach { t -> assertTrue(ShopBenefitRules.variant(b(t, locked = true), mall) is ShopBenefitVariant.Locked) }
    }

    @Test fun `COUPON_URL · MEMO · AUTO`() {
        assertEquals("https://c", (ShopBenefitRules.variant(b(ShopBenefitType.COUPON_URL, url = "https://c"), mall) as ShopBenefitVariant.CouponLink).url)
        assertNull(ShopBenefitRules.variant(b(ShopBenefitType.COUPON_URL), mall))
        assertEquals("메모", (ShopBenefitRules.variant(b(ShopBenefitType.MEMO, memo = "메모"), mall) as ShopBenefitVariant.Memo).memo)
        assertTrue(ShopBenefitRules.variant(b(ShopBenefitType.AUTO), mall) is ShopBenefitVariant.Auto)
    }

    @Test fun `CODE_POOL — 받기 전 Pool(받는 중 표시), 받으면 Code`() {
        val pool = b(ShopBenefitType.CODE_POOL)
        assertEquals(ShopBenefitVariant.Pool("무용연 회원 7% 할인", "7%", "쿠폰 칸", busy = true), ShopBenefitRules.variant(pool, mall, ShopBenefitClaimState(claimBusy = true)))
        assertEquals("P-1", (ShopBenefitRules.variant(pool, mall, ShopBenefitClaimState("P-1")) as ShopBenefitVariant.Code).code)
        assertEquals("OLD", (ShopBenefitRules.variant(pool.copy(code = "OLD"), mall) as ShopBenefitVariant.Code).code) // 서버가 이미 받은 코드를 주면
    }

    // === 자동 복사 판단 ===
    @Test fun `자동 복사 — 쓸 수 있는 코드가 있을 때만`() {
        assertEquals("MUYEON7", ShopBenefitRules.autoCopyCode(b(ShopBenefitType.CODE, code = "MUYEON7")))
        assertNull(ShopBenefitRules.autoCopyCode(null))
        assertNull(ShopBenefitRules.autoCopyCode(b(ShopBenefitType.CODE, locked = true, code = "MUYEON7")))
        assertNull(ShopBenefitRules.autoCopyCode(b(ShopBenefitType.CODE_POOL)))
        assertEquals("P-1", ShopBenefitRules.autoCopyCode(b(ShopBenefitType.CODE_POOL), ShopBenefitClaimState("P-1")))
        assertNull(ShopBenefitRules.autoCopyCode(b(ShopBenefitType.MEMO, memo = "m")))
        assertNull(ShopBenefitRules.autoCopyCode(b(ShopBenefitType.COUPON_URL, url = "https://c")))
        assertNull(ShopBenefitRules.autoCopyCode(b(ShopBenefitType.AUTO)))
    }

    // === 상품 상세 ViewModel ===
    private class Tokens(var token: String? = "t") : TokenStore {
        override fun accessToken(): String? = token
        override fun myUserId(): Long? = 1
    }

    private class OneProduct(val benefit: ShopBenefit?) : ShopRepository {
        private fun no(): Nothing = throw UnsupportedOperationException()
        override suspend fun categories() = no()
        override suspend fun categoryHome(id: Long) = no()
        override suspend fun products(query: ShopQuery, cursor: String?, limit: Int, brandId: Long?) = no()
        override suspend fun productCount(query: ShopQuery, brandId: Long?) = no()
        override suspend fun filters(category: Long?, sub: Long?, brandId: Long?) = no()
        override suspend fun product(id: Long, from: String?): ApiResult<ShopProductDetail> = ApiResult.Success(
            ShopProductDetail(ShopProductCard(id, "P", null, ShopBrandRef(1, "B"), 1000), emptyList(), emptyList(), emptyList(), emptyList(), "https://x", null, benefit = benefit),
        )
        override suspend fun brands(tab: ShopBrandTabKind, lang: ShopBrandLang, q: String?, cursor: String?, limit: Int) = no()
        override suspend fun brandIndex(tab: ShopBrandTabKind, lang: ShopBrandLang, q: String?) = no()
        override suspend fun brand(id: Long, from: String?): ApiResult<ShopBrandDetail> = no()
        override suspend fun scrapBrand(id: Long, on: Boolean) = no()
        override suspend fun scrapProduct(id: Long, on: Boolean) = no()
    }

    private class Benefits : ShopBenefitRepository {
        val events = mutableListOf<Triple<ShopBenefitEventKind, Long?, String?>>()
        var claims = 0
        var gate = CompletableDeferred<ShopBenefitClaim>()
        override suspend fun mallContext(url: String) = ApiResult.Success(ShopMallContext())
        override suspend fun recordEvent(benefitId: Long, kind: ShopBenefitEventKind, productId: Long?, from: String?) { events += Triple(kind, productId, from) }
        override suspend fun claim(benefitId: Long): ShopBenefitClaim { claims++; return gate.await() }
    }

    @Test fun `공식몰 열기 — 코드가 있으면 돌려주고 AUTO_COPY 기록(상품 id)`() = runTest(dispatcher) {
        val repo = Benefits()
        val vm = ShopProductDetailViewModel(SavedStateHandle(mapOf("id" to "5")), OneProduct(b(ShopBenefitType.CODE, code = "MUYEON7")), Tokens(), repo)
        advanceUntilIdle()
        assertEquals("MUYEON7", vm.mallOpening())
        advanceUntilIdle()
        assertEquals(listOf(Triple(ShopBenefitEventKind.AUTO_COPY, 5L, "product")), repo.events)
    }

    @Test fun `공식몰 열기 — 혜택 없음 · 잠김이면 null, 기록 없음(예전 그대로)`() = runTest(dispatcher) {
        val repo = Benefits()
        val none = ShopProductDetailViewModel(SavedStateHandle(mapOf("id" to "5")), OneProduct(null), Tokens(), repo)
        val locked = ShopProductDetailViewModel(SavedStateHandle(mapOf("id" to "5")), OneProduct(b(ShopBenefitType.CODE, locked = true)), Tokens(), repo)
        advanceUntilIdle()
        assertNull(none.mallOpening()); assertNull(none.state.value.benefitVariant)
        assertNull(locked.mallOpening())
        advanceUntilIdle()
        assertTrue(repo.events.isEmpty())
    }

    @Test fun `배너 복사 — COPY 기록 + 알림`() = runTest(dispatcher) {
        val repo = Benefits()
        val vm = ShopProductDetailViewModel(SavedStateHandle(mapOf("id" to "5")), OneProduct(b(ShopBenefitType.CODE, code = "MUYEON7")), Tokens(), repo)
        advanceUntilIdle()
        vm.benefitCopied("MUYEON7"); advanceUntilIdle()
        assertEquals(ShopBenefitEventKind.COPY, repo.events.single().first)
        assertEquals(ShopToast.Kind.BENEFIT_COPIED, vm.state.value.toast!!.kind)
        assertEquals("MUYEON7", vm.state.value.toast!!.arg)
    }

    @Test fun `코드 받기 — 로그인 전 false · 받는 중 연타 무시 · 받으면 코드 배너`() = runTest(dispatcher) {
        val repo = Benefits()
        val tokens = Tokens(token = null)
        val vm = ShopProductDetailViewModel(SavedStateHandle(mapOf("id" to "5")), OneProduct(b(ShopBenefitType.CODE_POOL)), tokens, repo)
        advanceUntilIdle()
        assertFalse(vm.claimBenefit())
        tokens.token = "t"
        assertTrue(vm.claimBenefit())
        assertTrue(vm.state.value.benefit.claimBusy)
        vm.claimBenefit(); vm.claimBenefit()
        advanceUntilIdle()
        assertEquals(1, repo.claims)
        repo.gate.complete(ShopBenefitClaim.Code("P-1")); advanceUntilIdle()
        assertFalse(vm.state.value.benefit.claimBusy)
        assertEquals("P-1", (vm.state.value.benefitVariant as ShopBenefitVariant.Code).code)
        assertEquals("P-1", vm.mallOpening()) // 받은 코드는 공식몰 열 때도 자동 복사
    }

    @Test fun `코드 받기 — 다 나가면 알림, 다시 누를 수 있다`() = runTest(dispatcher) {
        val repo = Benefits()
        val vm = ShopProductDetailViewModel(SavedStateHandle(mapOf("id" to "5")), OneProduct(b(ShopBenefitType.CODE_POOL)), Tokens(), repo)
        advanceUntilIdle()
        vm.claimBenefit()
        repo.gate.complete(ShopBenefitClaim.SoldOut); advanceUntilIdle()
        assertEquals(ShopToast.Kind.BENEFIT_SOLD_OUT, vm.state.value.toast!!.kind)
        assertFalse(vm.state.value.benefit.claimBusy)
        assertTrue(vm.state.value.benefitVariant is ShopBenefitVariant.Pool)
    }
}
