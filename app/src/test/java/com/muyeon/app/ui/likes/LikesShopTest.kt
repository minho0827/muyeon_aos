package com.muyeon.app.ui.likes

import com.muyeon.app.R
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.KeyValueStore
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.scrap.LikedItem
import com.muyeon.domain.model.scrap.ScrapTarget
import com.muyeon.domain.repository.ScrapChange
import com.muyeon.domain.repository.ScrapRepository
import com.muyeon.domain.usecase.scrap.GetLikedItemsUseCase
import com.muyeon.domain.usecase.scrap.ToggleScrapUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** ★ 2026-12-07 찜/관심 — 브랜드·상품 칩 · 주소 · 그리드 칸 · 해제 경로. */
@OptIn(ExperimentalCoroutinesApi::class)
class LikesShopTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun item(type: String, id: Long) = LikedItem(
        targetType = type, targetId = id, title = "t$id", image = null, region = null, genre = null, venue = null,
        price = null, pricePerHour = null, fields = emptyList(), genres = emptyList(), career = null, salary = null,
        category = null, status = null,
    )

    @Test fun `칩 이름 — 브랜드·상품`() {
        assertEquals(R.string.likes_tab_brand, LikesLabels.tab("BRAND"))
        assertEquals(R.string.likes_tab_product, LikesLabels.tab("SHOP_PRODUCT"))
        assertEquals(R.string.common_all, LikesLabels.tab("ALL"))
    }

    @Test fun `누르면 앱 브랜드·상품 상세 주소`() {
        assertEquals("/style/shop/brand/5", LikesLabels.path(item("BRAND", 5)))
        assertEquals("/style/shop/product/11", LikesLabels.path(item("SHOP_PRODUCT", 11)))
    }

    @Test fun `그리드 칸 — 브랜드는 한 줄 전체, 다음은 왼쪽부터`() {
        val items = listOf(item("LESSON", 1), item("BRAND", 2), item("SHOP_PRODUCT", 3), item("SHOP_PRODUCT", 4), item("POST", 5))
        assertEquals(listOf(0, null, 0, 1, 0), LikesLabels.gridColumns(items))
        assertTrue(LikesLabels.fullSpan(item("BRAND", 1)))
        assertFalse(LikesLabels.fullSpan(item("SHOP_PRODUCT", 1)))
    }

    private class Store : KeyValueStore {
        val map = mutableMapOf<String, String?>()
        override fun getString(key: String) = map[key]
        override fun putString(key: String, value: String?) { map[key] = value }
    }

    private class Tokens : TokenStore {
        override fun accessToken() = "t"
        override fun myUserId(): Long? = 1
    }

    private inner class Repo : ScrapRepository {
        val asked = mutableListOf<ScrapTarget?>()
        val removed = mutableListOf<Pair<ScrapTarget, Long>>()
        override val changes: Flow<ScrapChange> = emptyFlow()
        override suspend fun likedIds(target: ScrapTarget) = ApiResult.Success(emptySet<Long>())
        override suspend fun likedItems(target: ScrapTarget?): ApiResult<List<LikedItem>> {
            asked += target
            return ApiResult.Success(listOf(item("BRAND", 2), item("SHOP_PRODUCT", 3)).filter { target == null || it.targetType == target.serverType })
        }
        override suspend fun setLiked(target: ScrapTarget, id: Long, liked: Boolean): ApiResult<Unit> {
            if (!liked) removed += target to id
            return ApiResult.Success(Unit)
        }
        override fun savePending(target: ScrapTarget, id: Long) = Unit
        override fun takePending(target: ScrapTarget): Long? = null
    }

    @Test fun `브랜드 칩 — BRAND 로 다시 읽고, 해제는 shop 경로`() = runTest(dispatcher) {
        val repo = Repo()
        val vm = LikesViewModel(GetLikedItemsUseCase(repo), ToggleScrapUseCase(repo, Tokens()), Store())
        advanceUntilIdle()
        assertTrue("BRAND" in vm.tabs && "SHOP_PRODUCT" in vm.tabs)
        assertEquals(listOf("BRAND", "SHOP_PRODUCT"), vm.tabs.takeLast(2))
        assertEquals(2, vm.state.value.items.size)

        vm.selectTab("BRAND")
        advanceUntilIdle()
        assertEquals(ScrapTarget.BRAND, repo.asked.last())
        assertEquals(listOf("BRAND"), vm.state.value.items.map { it.targetType })

        vm.unlike(vm.state.value.items.first())
        advanceUntilIdle()
        assertEquals(listOf(ScrapTarget.BRAND to 2L), repo.removed)
        assertEquals("shop/brands", ScrapTarget.BRAND.pathSegment)
        assertEquals("shop/products", ScrapTarget.SHOP_PRODUCT.pathSegment)
        assertTrue(vm.state.value.items.isEmpty())
    }
}
