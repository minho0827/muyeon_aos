package com.muyeon.app.ui.shop

import androidx.lifecycle.SavedStateHandle
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.shop.ShopBrandDetail
import com.muyeon.domain.model.shop.ShopBrandLang
import com.muyeon.domain.model.shop.ShopBrandRef
import com.muyeon.domain.model.shop.ShopBrandRow
import com.muyeon.domain.model.shop.ShopBrandTabKind
import com.muyeon.domain.model.shop.ShopCategory
import com.muyeon.domain.model.shop.ShopCategoryHome
import com.muyeon.domain.model.shop.ShopFilterOptions
import com.muyeon.domain.model.shop.ShopGender
import com.muyeon.domain.model.shop.ShopIndexLetter
import com.muyeon.domain.model.shop.ShopPage
import com.muyeon.domain.model.shop.ShopProductCard
import com.muyeon.domain.model.shop.ShopProductDetail
import com.muyeon.domain.model.shop.ShopQuery
import com.muyeon.domain.model.shop.ShopScrapResult
import com.muyeon.domain.repository.ShopRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** ★ 2026-12-06 쇼핑 ViewModel — 가짜 저장소 + 가상 시간(debounce·지연). */
@OptIn(ExperimentalCoroutinesApi::class)
class ShopViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private class Tokens(var token: String? = "t") : TokenStore {
        override fun accessToken(): String? = token
        override fun myUserId(): Long? = 1
    }

    /** ★ 2026-12-22 혜택 저장소 — 이 테스트들은 혜택을 쓰지 않는다. */
    private object NoBenefits : com.muyeon.domain.repository.ShopBenefitRepository {
        override suspend fun mallContext(url: String) = ApiResult.Success(com.muyeon.domain.model.shop.ShopMallContext())
        override suspend fun recordEvent(benefitId: Long, kind: com.muyeon.domain.model.shop.ShopBenefitEventKind, productId: Long?, from: String?) = Unit
        override suspend fun claim(benefitId: Long) = com.muyeon.domain.model.shop.ShopBenefitClaim.SoldOut
    }

    /** 상품 45개(1단 1, 2단 11·12) · 브랜드 70개. 요청을 기록한다. */
    private class FakeRepo : ShopRepository {
        val countCalls = mutableListOf<ShopQuery>()
        val productCalls = mutableListOf<Pair<ShopQuery, String?>>()
        val brandCalls = mutableListOf<Triple<ShopBrandTabKind, String?, String?>>()
        var failScrap = false
        var latency = 100L
        val all = (1L..45L).map { card(it) }
        val brandRows = (1L..70L).map { ShopBrandRow(it, "Brand %02d".format(it), null, scrapCount = 3) }

        override suspend fun categories() = ApiResult.Success(
            listOf(
                ShopCategory(1, "레오타드", null, listOf(ShopCategory(11, "민소매"), ShopCategory(12, "반팔"))),
                ShopCategory(2, "슈즈", null, listOf(ShopCategory(21, "토슈즈"))),
                ShopCategory(3, "가방"),
            ),
        )

        override suspend fun categoryHome(id: Long): ApiResult<ShopCategoryHome> {
            delay(latency)
            return ApiResult.Success(ShopCategoryHome(ShopCategory(id, "c$id"), emptyList(), emptyList(), all.take(3)))
        }

        override suspend fun products(query: ShopQuery, cursor: String?, limit: Int, brandId: Long?): ApiResult<ShopPage<ShopProductCard>> {
            productCalls += query to cursor
            delay(latency)
            val list = if (query.onSale) all.filter { it.id % 2 == 0L } else all
            val from = cursor?.toInt() ?: 0
            val page = list.drop(from).take(limit)
            return ApiResult.Success(ShopPage(page, (from + page.size).takeIf { it < list.size }?.toString(), list.size))
        }

        override suspend fun productCount(query: ShopQuery, brandId: Long?): ApiResult<Int> {
            countCalls += query
            countBrands += brandId
            delay(latency)
            return ApiResult.Success(if (query.genders.isEmpty()) 45 else 10 * query.genders.size)
        }

        val filterCalls = mutableListOf<Triple<Long?, Long?, Long?>>()
        val countBrands = mutableListOf<Long?>()
        override suspend fun filters(category: Long?, sub: Long?, brandId: Long?): ApiResult<ShopFilterOptions> {
            filterCalls += Triple(category, sub, brandId)
            return ApiResult.Success(ShopFilterOptions(sizes = listOf("S", "M")))
        }
        override suspend fun product(id: Long, from: String?): ApiResult<ShopProductDetail> =
            ApiResult.Success(ShopProductDetail(card(id), emptyList(), emptyList(), emptyList(), emptyList(), "https://x", null))

        override suspend fun brands(tab: ShopBrandTabKind, lang: ShopBrandLang, q: String?, cursor: String?, limit: Int): ApiResult<ShopPage<ShopBrandRow>> {
            brandCalls += Triple(tab, q, cursor)
            delay(latency)
            val from = cursor?.toInt() ?: 0
            val page = brandRows.drop(from).take(limit)
            return ApiResult.Success(ShopPage(page, (from + page.size).takeIf { it < brandRows.size }?.toString(), brandRows.size))
        }

        override suspend fun brandIndex(tab: ShopBrandTabKind, lang: ShopBrandLang, q: String?) =
            ApiResult.Success(listOf(ShopIndexLetter("B", 0), ShopIndexLetter("K", 50)))

        override suspend fun brand(id: Long, from: String?) = ApiResult.Success(ShopBrandDetail(ShopBrandRow(id, "B")))

        override suspend fun scrapBrand(id: Long, on: Boolean): ApiResult<ShopScrapResult> {
            delay(latency)
            return if (failScrap) ApiResult.Error(IllegalStateException("x")) else ApiResult.Success(ShopScrapResult(on, if (on) 4 else 2))
        }

        override suspend fun scrapProduct(id: Long, on: Boolean): ApiResult<ShopScrapResult> {
            delay(latency)
            return if (failScrap) ApiResult.Error(IllegalStateException("x")) else ApiResult.Success(ShopScrapResult(on, if (on) 11 else 9))
        }

        companion object {
            fun card(id: Long) = ShopProductCard(id, "p$id", "https://img/$id.jpg", ShopBrandRef(1, "B"), 10_000, null, scrapCount = 10)
        }
    }

    private fun listVm(repo: FakeRepo, tokens: Tokens = Tokens(), sub: String? = null) =
        ShopProductListViewModel(SavedStateHandle(mapOf(ShopProductListViewModel.ARG_CATEGORY to "1", ShopProductListViewModel.ARG_SUB to sub)), repo, tokens)

    // === 상품 목록 ===
    @Test fun `첫 장은 뼈대, 받으면 내용 · 하위 목록과 제목`() = runTest(dispatcher) {
        val repo = FakeRepo()
        val vm = listVm(repo)
        assertEquals(ShopUiState.Loading, vm.lists.page(ShopProductListUi.ALL).ui)
        advanceUntilIdle()
        assertEquals(20, (vm.lists.page(ShopProductListUi.ALL).ui as ShopUiState.Content).data.size)
        assertEquals("레오타드", vm.state.value.title)
        assertEquals(listOf(0L, 11L, 12L), vm.state.value.subKeys)
    }

    @Test fun `링크로 연 2단은 그대로 고른 칸`() = runTest(dispatcher) {
        val vm = listVm(FakeRepo(), sub = "12")
        advanceUntilIdle()
        assertEquals(12L, vm.state.value.sub)
    }

    @Test fun `이어 받기 — 끝까지 받고 더 부르지 않는다, 두 번 불러도 한 번`() = runTest(dispatcher) {
        val repo = FakeRepo()
        val vm = listVm(repo)
        advanceUntilIdle()
        vm.loadMore(ShopProductListUi.ALL)
        vm.loadMore(ShopProductListUi.ALL) // 중복 요청 막기
        advanceUntilIdle()
        assertEquals(40, vm.lists.page(0).items.size)
        vm.loadMore(0); advanceUntilIdle()
        assertEquals(45, vm.lists.page(0).items.size)
        assertFalse(vm.lists.page(0).cursor.hasMore)
        val before = repo.productCalls.size
        vm.loadMore(0); advanceUntilIdle()
        assertEquals(before, repo.productCalls.size)
    }

    @Test fun `당겨서 새로 고치면 1페이지부터`() = runTest(dispatcher) {
        val repo = FakeRepo()
        val vm = listVm(repo)
        advanceUntilIdle()
        vm.loadMore(0); advanceUntilIdle()
        vm.refresh(0)
        assertTrue(vm.lists.page(0).refreshing)
        advanceUntilIdle()
        assertNull(repo.productCalls.last().second)
        assertEquals(20, vm.lists.page(0).items.size)
        assertFalse(vm.lists.page(0).refreshing)
    }

    @Test fun `필터 시트 숫자 — 0점3초 debounce, 세는 동안 꺼짐, 연타는 한 번만 센다`() = runTest(dispatcher) {
        val repo = FakeRepo()
        val vm = listVm(repo)
        advanceUntilIdle()
        vm.openSheet(ShopRules.FilterTab.GENDER)
        advanceUntilIdle()
        repo.countCalls.clear()
        vm.editDraft { it.copy(genders = setOf(ShopGender.F)) }
        assertTrue(vm.filter.sheet.value!!.count.loading)
        advanceTimeBy(100)
        vm.editDraft { it.copy(genders = it.genders + ShopGender.M) }
        advanceTimeBy(250)
        assertTrue(repo.countCalls.isEmpty()) // 아직 0.3초 안 지남
        assertTrue(vm.filter.sheet.value!!.count.loading)
        advanceUntilIdle()
        assertEquals(1, repo.countCalls.size)
        assertEquals(setOf(ShopGender.F, ShopGender.M), repo.countCalls.single().genders)
        assertFalse(vm.filter.sheet.value!!.count.loading)
        assertEquals(20, vm.filter.sheet.value!!.count.total)
    }

    @Test fun `적용하면 조건이 바뀌고 목록을 처음부터, 닫으면 고르던 것은 버린다`() = runTest(dispatcher) {
        val repo = FakeRepo()
        val vm = listVm(repo)
        advanceUntilIdle()
        vm.openSheet(ShopRules.FilterTab.SIZE)
        vm.editDraft { it.copy(sizes = setOf("S")) }
        vm.closeSheet()
        assertNull(vm.filter.sheet.value)
        assertTrue(vm.state.value.query.sizes.isEmpty())
        vm.openSheet(ShopRules.FilterTab.SIZE)
        vm.editDraft { it.copy(sizes = setOf("S")) }
        vm.applyDraft()
        assertEquals(setOf("S"), vm.state.value.query.sizes)
        advanceUntilIdle()
        assertEquals(setOf("S"), repo.productCalls.last().first.sizes)
        assertNull(repo.productCalls.last().second)
        vm.resetFilters(); advanceUntilIdle()
        assertFalse(vm.state.value.query.hasSheetFilters)
    }

    @Test fun `체크 줄 정가 이하는 바로 다시 받는다`() = runTest(dispatcher) {
        val repo = FakeRepo()
        val vm = listVm(repo)
        advanceUntilIdle()
        vm.toggleOnSale(); advanceUntilIdle()
        assertTrue(repo.productCalls.last().first.onSale)
        assertTrue(vm.lists.page(0).items.all { it.id % 2 == 0L })
    }

    @Test fun `관심 — 바로 바뀌고 서버 값으로, 실패하면 되돌림, 비회원은 false`() = runTest(dispatcher) {
        val repo = FakeRepo()
        val vm = listVm(repo)
        advanceUntilIdle()
        val c = vm.lists.page(0).items.first()
        val other = vm.lists.page(0).items[1]
        assertTrue(vm.toggleScrap(c))
        assertTrue(vm.lists.page(0).items.first().scrapped)
        assertEquals(11, vm.lists.page(0).items.first().scrapCount)
        advanceUntilIdle()
        assertEquals(11, vm.lists.page(0).items.first().scrapCount)
        assertSame(other, vm.lists.page(0).items[1]) // 다른 줄은 그대로
        assertEquals(ShopToast.Kind.PRODUCT_SAVED, vm.state.value.toast?.kind)
        assertEquals("https://img/1.jpg", vm.state.value.toast?.imageUrl) // 알림 왼쪽 작은 사진 = 상품 사진
        assertFalse(vm.state.value.toast!!.round)

        repo.failScrap = true
        val now = vm.lists.page(0).items.first()
        vm.toggleScrap(now)
        assertFalse(vm.lists.page(0).items.first().scrapped)
        advanceUntilIdle()
        assertTrue(vm.lists.page(0).items.first().scrapped)
        assertEquals(ShopToast.Kind.FAILED, vm.state.value.toast?.kind)
        assertNull(vm.state.value.toast?.imageUrl) // 실패 알림은 사진 없음

        val guest = listVm(FakeRepo(), Tokens(null))
        advanceUntilIdle()
        assertFalse(guest.toggleScrap(c))
    }

    @Test fun `상세에서 돌아온 결과는 그 줄만`() = runTest(dispatcher) {
        val vm = listVm(FakeRepo())
        advanceUntilIdle()
        val before = vm.lists.page(0).items
        vm.applyChange(ShopScrapChange(ShopScrapChange.Kind.PRODUCT, 3, true, 77))
        val after = vm.lists.page(0).items
        assertEquals(77, after[2].scrapCount)
        assertSame(before[0], after[0])
        vm.applyChange(ShopScrapChange(ShopScrapChange.Kind.BRAND, 3, false, 0)) // 브랜드 결과는 무시
        assertEquals(77, vm.lists.page(0).items[2].scrapCount)
    }

    // === 카테고리 ===
    @Test fun `카테고리 — 레일 탭은 바로, 당기기는 방향, 끝에서는 안 넘어간다`() = runTest(dispatcher) {
        val vm = ShopBrowseViewModel(SavedStateHandle(), FakeRepo(), Tokens())
        advanceUntilIdle()
        assertEquals(3, vm.state.value.categoryList.size)
        assertTrue(vm.state.value.homeOf(1) is ShopUiState.Content)
        vm.prev()
        assertEquals(0, vm.state.value.selected)
        vm.next()
        assertEquals(1, vm.state.value.selected)
        assertEquals(ShopPageMove.NEXT, vm.state.value.move)
        assertEquals(ShopUiState.Loading, vm.state.value.homeOf(2))
        advanceUntilIdle()
        assertTrue(vm.state.value.homeOf(2) is ShopUiState.Content)
        vm.select(2)
        assertEquals(ShopPageMove.NONE, vm.state.value.move)
        vm.next()
        assertEquals(2, vm.state.value.selected)
    }

    @Test fun `카테고리 인기 상품 결과는 그 줄만`() = runTest(dispatcher) {
        val vm = ShopBrowseViewModel(SavedStateHandle(), FakeRepo(), Tokens())
        advanceUntilIdle()
        vm.applyChange(ShopScrapChange(ShopScrapChange.Kind.PRODUCT, 2, true, 50))
        val home = vm.state.value.homeOf(1) as ShopUiState.Content
        assertEquals(50, home.data.popular[1].scrapCount)
        assertTrue(home.data.popular[1].scrapped)
    }

    // === 브랜드 탭 ===
    @Test fun `브랜드 — 색인 글자를 누르면 그 offset 부터 받는다`() = runTest(dispatcher) {
        val repo = FakeRepo()
        val vm = ShopBrandTabViewModel(SavedStateHandle(), repo, Tokens())
        vm.start(); advanceUntilIdle()
        assertEquals(ShopUiState.Content(70), vm.state.value.list)
        assertEquals(30, vm.state.value.rows.size)
        vm.jumpTo("K")
        assertEquals(50, vm.state.value.jump?.index)
        assertEquals("K", vm.state.value.selectedLetter)
        advanceUntilIdle()
        assertEquals("50", repo.brandCalls.last().third)
        assertNotNull(vm.state.value.rows[50])
        assertNull(vm.state.value.rows[40]) // 사이 줄은 보일 때 받는다
        vm.onVisible(38, 45); advanceUntilIdle()
        assertEquals("38", repo.brandCalls.last().third) // 보이는 첫 빈 줄부터(cursor = offset)
        assertNotNull(vm.state.value.rows[40])
    }

    @Test fun `브랜드 검색은 0점3초 멈추면 한 번`() = runTest(dispatcher) {
        val repo = FakeRepo()
        val vm = ShopBrandTabViewModel(SavedStateHandle(), repo, Tokens())
        vm.start(); advanceUntilIdle()
        repo.brandCalls.clear()
        vm.onInput("b"); advanceTimeBy(100)
        vm.onInput("br"); advanceTimeBy(100)
        vm.onInput("bra"); advanceTimeBy(200)
        assertTrue(repo.brandCalls.isEmpty())
        advanceUntilIdle()
        assertEquals(1, repo.brandCalls.size)
        assertEquals("bra", repo.brandCalls.single().second)
    }

    @Test fun `관심 브랜드 칩 — 비회원은 빈 화면 + 로그인`() = runTest(dispatcher) {
        val vm = ShopBrandTabViewModel(SavedStateHandle(), FakeRepo(), Tokens(null))
        vm.selectTab(ShopBrandTabKind.SAVED); advanceUntilIdle()
        assertEquals(ShopUiState.Empty, vm.state.value.list)
        assertTrue(vm.state.value.loginNeeded)
    }

    @Test fun `브랜드 관심 — 알림은 다시 누를 때마다 새 번호`() = runTest(dispatcher) {
        val vm = ShopBrandTabViewModel(SavedStateHandle(), FakeRepo(), Tokens())
        vm.start(); advanceUntilIdle()
        val row = vm.state.value.rows[0]!!
        vm.toggleScrap(row)
        assertTrue(vm.state.value.rows[0]!!.scrapped)
        vm.toggleScrap(vm.state.value.rows[0]!!) // 요청 중 연타는 무시
        advanceUntilIdle()
        val first = vm.state.value.toast!!
        assertEquals(ShopToast.Kind.BRAND_SAVED, first.kind)
        assertEquals(4, vm.state.value.rows[0]!!.scrapCount)
        vm.toggleScrap(vm.state.value.rows[0]!!); advanceUntilIdle()
        assertEquals(ShopToast.Kind.UNSAVED, vm.state.value.toast!!.kind)
        assertTrue(vm.state.value.toast!!.seq > first.seq)
    }

    // === 상세 ===
    @Test fun `상품 상세 관심은 앞 화면에 남길 결과를 만든다`() = runTest(dispatcher) {
        val vm = ShopProductDetailViewModel(SavedStateHandle(mapOf("id" to "5")), FakeRepo(), Tokens(), NoBenefits)
        advanceUntilIdle()
        vm.toggleScrap()
        assertTrue(vm.state.value.scrapBusy)
        advanceUntilIdle()
        assertEquals(ShopScrapChange(ShopScrapChange.Kind.PRODUCT, 5, true, 11), vm.state.value.change)
        assertFalse(vm.state.value.scrapBusy)
    }

    @Test fun `브랜드 상세 관심 — 요청 중 버튼 꺼짐, 결과`() = runTest(dispatcher) {
        val vm = ShopBrandDetailViewModel(SavedStateHandle(mapOf("id" to "9")), FakeRepo(), Tokens(), NoBenefits)
        advanceUntilIdle()
        vm.toggleBrandScrap()
        assertTrue(vm.state.value.scrapBusy)
        vm.toggleBrandScrap() // 무시
        advanceUntilIdle()
        assertEquals(ShopScrapChange(ShopScrapChange.Kind.BRAND, 9, true, 4), vm.state.value.change)
    }

    @Test fun `브랜드 상세 필터 — 보기와 숫자는 그 브랜드 + 연 탭 카테고리로`() = runTest(dispatcher) {
        val repo = FakeRepo()
        val vm = ShopBrandDetailViewModel(SavedStateHandle(mapOf("id" to "9")), repo, Tokens(), NoBenefits)
        advanceUntilIdle()
        val tab = ShopBrandTabKey.Category(2, "슈즈")
        vm.openSheet(ShopRules.FilterTab.SIZE, tab)
        advanceUntilIdle()
        assertEquals(Triple(2L, null, 9L), repo.filterCalls.last())
        assertEquals(9L, repo.countBrands.last())
        assertEquals(2L, repo.countCalls.last().category)
        vm.editDraft { it.copy(sizes = setOf("S")) }
        vm.applyDraft(vm.activeKey)
        advanceUntilIdle()
        assertEquals(setOf("S"), vm.state.value.query.sizes)
        assertEquals(setOf("S"), repo.productCalls.last().first.sizes)
        assertEquals(2L, repo.productCalls.last().first.category)
    }
}
