package com.muyeon.app.ui.shop

import com.muyeon.app.ui.shop.manage.ShopManageRules
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.shop.ShopManageBrand
import com.muyeon.domain.model.shop.ShopManageProduct
import com.muyeon.domain.model.shop.ShopManageRow
import com.muyeon.domain.model.shop.ShopManageSaveResult
import com.muyeon.domain.model.shop.ShopManageStatus
import com.muyeon.domain.model.shop.ShopPage
import com.muyeon.domain.model.shop.ShopSize
import com.muyeon.domain.repository.ShopManageRepository
import kotlinx.coroutines.delay

/**
 * 디버그 빌드 — 내 브랜드 상품 관리 가짜(SHOP_MANAGE_CONTRACT.md 규칙 그대로, 메모리에만 저장).
 *   브랜드 1·2(가짜 쇼핑 데이터의 첫 두 브랜드)를 관리하는 회원으로 본다. 카테고리 id 는 가짜 쇼핑 데이터의 2단 id(101…).
 *   상품 이름에 "서버오류"(또는 servererror)를 넣으면 이름 칸 400 을 돌려준다(칸 오류 확인용).
 */
class FakeShopManageRepository : ShopManageRepository {
    private val brands = listOf(
        ShopManageBrand(1, "Adagio", "아다지오", "https://picsum.photos/seed/muyeonbrand0/120/120"),
        ShopManageBrand(2, "Allegro Lab", "알레그로 랩", null),
    )
    private val cats = mapOf(
        101L to ("민소매" to "레오타드"), 102L to ("반팔" to "레오타드"), 201L to ("랩스커트" to "스커트"),
        301L to ("컨버터블" to "타이츠"), 401L to ("토슈즈" to "슈즈"), 501L to ("레그워머" to "워머"),
    )
    private var seq = 9000L
    private var clock = 0
    private data class Item(val p: ShopManageProduct, val updated: Int)
    private val items = LinkedHashMap<Long, Item>()

    init {
        val catIds = cats.keys.toList()
        repeat(14) { i ->
            val id = ++seq
            val price = 29_000 + i * 3_000
            items[id] = Item(
                ShopManageProduct(
                    id = id, brandId = if (i % 4 == 3) 2 else 1, categoryId = catIds[i % catIds.size],
                    name = "연습용 레오타드 ${i + 1}", price = price, salePrice = if (i % 3 == 0) price - 5_000 else null,
                    gender = listOf("F"), colors = listOf(ShopColors.ALL[i % ShopColors.ALL.size].code),
                    sizes = listOf(ShopSize("S"), ShopSize("M", soldOut = i % 2 == 0), ShopSize("L")),
                    images = listOf("https://picsum.photos/seed/muyeonmanage$i/400/400", "https://picsum.photos/seed/muyeonmanage${i}b/400/400"),
                    url = "https://example.com/products/${i + 1}",
                    status = when (i % 5) { 3 -> ShopManageStatus.SOLD_OUT; 4 -> ShopManageStatus.HIDDEN; else -> ShopManageStatus.ON_SALE },
                ),
                updated = ++clock,
            )
        }
    }

    override suspend fun brands(): ApiResult<List<ShopManageBrand>> { delay(200); return ApiResult.Success(brands) }

    override suspend fun products(brandId: Long?, status: ShopManageStatus?, q: String?, cursor: String?, limit: Int): ApiResult<ShopPage<ShopManageRow>> {
        delay(350)
        val all = items.values.filter { (brandId == null || it.p.brandId == brandId) && (status == null || it.p.status == status) && (q.isNullOrBlank() || it.p.name.contains(q.trim(), ignoreCase = true)) }
            .sortedWith(compareByDescending<Item> { it.updated }.thenByDescending { it.p.id })
        val from = cursor?.toIntOrNull() ?: 0
        val page = all.drop(from).take(limit)
        val next = (from + page.size).takeIf { it < all.size }?.toString()
        return ApiResult.Success(ShopPage(page.map { row(it.p) }, next, all.size))
    }

    private fun row(p: ShopManageProduct): ShopManageRow {
        val c = cats[p.categoryId]
        val b = brands.first { it.id == p.brandId }
        return ShopManageRow(p.id!!, p.name, p.images.firstOrNull(), b.id, b.name, c?.first, c?.second, p.price, p.salePrice, p.status)
    }

    override suspend fun product(id: Long): ApiResult<ShopManageProduct> {
        delay(300)
        return items[id]?.let { ApiResult.Success(it.p) } ?: ApiResult.Error(IllegalStateException("404"), "없는 상품이에요", 404, "SHOP_PRODUCT_NOT_FOUND")
    }

    override suspend fun save(p: ShopManageProduct): ShopManageSaveResult {
        delay(700)
        if (brands.none { it.id == p.brandId }) return ShopManageSaveResult.Forbidden("이 브랜드 상품을 관리할 권한이 없어요")
        if (p.id != null && items[p.id] == null) return ShopManageSaveResult.Failed("없는 상품이에요")
        if (p.name.contains("서버오류") || p.name.contains("servererror", ignoreCase = true)) return ShopManageSaveResult.Invalid("name", "서버가 거절한 이름이에요(시험)")
        if (p.categoryId !in cats.keys && p.categoryId < 100) return ShopManageSaveResult.Invalid("categoryId", "2단 카테고리를 골라 주세요")
        if (p.images.isEmpty() || p.images.size > ShopManageRules.IMAGES_MAX) return ShopManageSaveResult.Invalid("images", "사진은 1~10장이에요")
        val id = p.id ?: ++seq
        items[id] = Item(p.copy(id = id), ++clock)
        return ShopManageSaveResult.Saved(id)
    }

    override suspend fun setStatus(id: Long, status: ShopManageStatus): ApiResult<Unit> {
        delay(300)
        val it = items[id] ?: return ApiResult.Error(IllegalStateException("404"), "없는 상품이에요", 404, "SHOP_PRODUCT_NOT_FOUND")
        items[id] = Item(it.p.copy(status = status), ++clock)
        return ApiResult.Success(Unit)
    }
}
