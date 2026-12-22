package com.muyeon.app.ui.shop

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.shop.ShopBrandDetail
import com.muyeon.domain.model.shop.ShopBrandLang
import com.muyeon.domain.model.shop.ShopBrandRef
import com.muyeon.domain.model.shop.ShopBrandRow
import com.muyeon.domain.model.shop.ShopBrandTabKind
import com.muyeon.domain.model.shop.ShopBrandTabRef
import com.muyeon.domain.model.shop.ShopCategory
import com.muyeon.domain.model.shop.ShopCategoryHome
import com.muyeon.domain.model.shop.ShopCategoryPath
import com.muyeon.domain.model.shop.ShopFilterOptions
import com.muyeon.domain.model.shop.ShopGender
import com.muyeon.domain.model.shop.ShopIndexLetter
import com.muyeon.domain.model.shop.ShopPage
import com.muyeon.domain.model.shop.ShopPriceRange
import com.muyeon.domain.model.shop.ShopProductCard
import com.muyeon.domain.model.shop.ShopProductDetail
import com.muyeon.domain.model.shop.ShopQuery
import com.muyeon.domain.model.shop.ShopScrapResult
import com.muyeon.domain.model.shop.ShopSize
import com.muyeon.domain.model.shop.ShopSort
import com.muyeon.domain.repository.ShopRepository
import kotlinx.coroutines.delay

/** 디버그 빌드 — 가짜 쇼핑 데이터(운영 서버에 쇼핑 API 가 생기기 전 실기기 확인용). */
object ShopDebugData {
    fun create(): ShopRepository? = FakeShopRepository()
    fun createManage(): com.muyeon.domain.repository.ShopManageRepository? = FakeShopManageRepository()
    fun createBrandProfile(): com.muyeon.domain.repository.ShopBrandProfileRepository? = FakeShopBrandProfileRepository()
}

/**
 * 서버 계약(SHOP_CONTRACT.md)대로 거르고·세고·정렬하는 메모리 저장소. 이름·사진은 지어낸 것(실제 브랜드 아님).
 *   응답 지연은 네트워크처럼(목록 0.35초, 개수 0.25초) — 자리표시·버튼 꺼짐을 눈으로 확인하려는 것.
 */
class FakeShopRepository : ShopRepository {
    private data class P(
        val id: Long, val brandId: Long, val cat: Long, val name: String, val price: Int, val sale: Int?,
        val genders: Set<ShopGender>, val colors: List<String>, val sizes: List<String>, val soldOut: Boolean,
        var scrapCount: Int, var scrapped: Boolean, val popularity: Int, val created: Int,
    )

    private val tops = listOf(
        "레오타드" to listOf("민소매", "반팔", "긴팔", "캐미솔"),
        "스커트" to listOf("랩스커트", "풀온스커트", "튜튜"),
        "타이츠" to listOf("컨버터블", "풋티드", "풋리스", "스터럽"),
        "슈즈" to listOf("토슈즈", "발레슈즈", "재즈슈즈", "캐릭터슈즈"),
        "워머" to listOf("레그워머", "니트 워머", "부티", "암워머"),
        "상의" to listOf("크롭탑", "랩 가디건", "볼레로", "티셔츠", "후디"),
        "하의" to listOf("워밍업 팬츠", "쇼츠", "조거"),
        "아우터" to listOf("패딩 점프수트", "바람막이", "집업"),
        "가방" to listOf("토트백", "백팩", "슈즈 파우치"),
        "액세서리" to listOf("헤어 액세서리", "토패드", "리본 · 고무줄", "밴드"),
    )
    private val categories: List<ShopCategory> = tops.mapIndexed { i, (name, kids) ->
        val id = (i + 1).toLong()
        ShopCategory(id, name, null, kids.mapIndexed { j, k -> ShopCategory(id * 100 + j + 1, k, img(id * 100 + j + 1)) })
    }

    private val brandSeeds = listOf(
        "Adagio" to "아다지오", "Allegro Lab" to "알레그로 랩", "Arabesque Studio" to "아라베스크 스튜디오", "Attitude" to null,
        "Ballon" to "발롱", "Barre Lab" to "바레 랩", "Bourree" to "부레", "Brise" to "브리제",
        "Cabriole" to "카브리올", "Chaine" to "셰네", "Coda" to "코다", "Croise" to null,
        "Demi Pointe" to "드미 푸앵트", "Developpe" to "데블로페", "Echappe" to "에샤페", "Entrechat" to "앙트르샤",
        "Fondu" to "퐁듀", "Fouette" to "푸에테", "Frappe" to null, "Glissade" to "글리사드", "Grand Jete" to "그랑 제테",
        "Jete Atelier" to "제테 아틀리에", "Kick Line" to "킥라인", "Leve" to "르베", "Mime" to "마임",
        "Nocturne" to "녹턴", "Ouvert" to "우베르", "Pas de Deux" to "파드되", "Pirouette" to "피루엣", "Plie" to "플리에",
        "Port de Bras" to "포르 드 브라", "Releve" to "를르베", "Rond" to "롱", "Sissonne" to "시손", "Soutenu" to "수트뉘",
        "Tendu" to "탕뒤", "Tour Lent" to "투르 랑", "Variation" to "바리아시옹", "Waltz" to "왈츠", "Zephyr" to "제피르",
        "1st Position" to "퍼스트 포지션",
        "Extraordinarily Long Brand Name For Layout Testing Purposes Studio Collection Edition" to "아주 긴 이름 시험용 브랜드 스튜디오 컬렉션 에디션",
        "5th Avenue Dance" to null,
    )
    private val brands: MutableList<ShopBrandRow> = brandSeeds.mapIndexed { i, (en, ko) ->
        ShopBrandRow((i + 1).toLong(), en, ko, if (i % 2 == 0) "https://picsum.photos/seed/muyeonbrand$i/120/120" else null, // 반은 로고 있음 · 반은 글자 자리표시
             verified = i % 4 == 0, scrapCount = (i * 37) % 500, scrapped = false, productCount = 0)
    }.toMutableList()

    private val products: List<P>
    init {
        val colors = ShopColors.ALL.map { it.code }
        val apparel = listOf("XXS", "XS", "S", "M", "L", "XL")
        val shoes = listOf("220", "225", "230", "235", "240", "245", "250")
        val list = ArrayList<P>()
        var id = 1L
        categories.forEach { top ->
            top.children.forEach { sub ->
                repeat(9) { k ->
                    val b = brands[((id - 1) % (brands.size - 1)).toInt()] // 마지막 브랜드(5th Avenue Dance)는 상품 없음 — 빈 화면 확인
                    val price = 18_000 + ((id * 7919) % 30).toInt() * 4_000
                    val sale = if (id % 3 == 0L) price - price * ((id % 5).toInt() * 8 + 10) / 100 else null
                    val longName = id == 5L
                    list += P(
                        id = id, brandId = b.id, cat = sub.id,
                        name = if (longName) "아주 긴 상품 이름 시험 " + "발레 연습복 레오타드 소프트 스트레치 ".repeat(8) + "끝" else "${b.name} ${sub.name} ${k + 1}",
                        price = price, sale = sale,
                        genders = when ((id % 4).toInt()) { 0 -> setOf(ShopGender.F); 1 -> setOf(ShopGender.F, ShopGender.K); 2 -> setOf(ShopGender.M); else -> setOf(ShopGender.F, ShopGender.M) },
                        colors = listOf(colors[(id % colors.size).toInt()], colors[((id * 3) % colors.size).toInt()]).distinct(),
                        sizes = if (top.name == "슈즈") shoes.filterIndexed { i, _ -> (i + id) % 2 == 0L } else apparel.filterIndexed { i, _ -> (i + id) % 3 != 0L },
                        soldOut = id % 11 == 0L,
                        scrapCount = ((id * 13) % 900).toInt(), scrapped = false,
                        popularity = ((id * 31) % 1000).toInt(), created = id.toInt(),
                    )
                    id++
                }
            }
        }
        products = list
        brands.replaceAll { b -> b.copy(productCount = products.count { it.brandId == b.id }) }
    }

    private fun img(seed: Long) = "https://picsum.photos/seed/muyeon$seed/400/400"
    private fun brandOf(id: Long) = brands.first { it.id == id }
    private fun topOf(sub: Long): ShopCategory = categories.first { c -> c.children.any { it.id == sub } }
    private fun card(p: P): ShopProductCard {
        val b = brandOf(p.brandId)
        return ShopProductCard(
            p.id, p.name, img(p.id), ShopBrandRef(b.id, b.name, b.nameKo, b.logoUrl, b.verified), p.price, p.sale,
            ShopRules.discountRate(p.price, p.sale), p.soldOut, p.scrapCount, p.scrapped,
            // ★ 12-11 카드를 누르면 바로 쇼핑몰 + 안내(가짜 상품이라 서버는 404 를 준다)
            goUrl = "https://muyeon.co.kr/api/shop/go/${p.id}?mall=" + java.net.URLEncoder.encode("무신사 공식몰", "UTF-8"),
        )
    }

    private fun filtered(q: ShopQuery, brandId: Long? = null): List<P> = products.filter { p ->
        (q.category == null || topOf(p.cat).id == q.category) &&
            (q.sub == null || p.cat == q.sub) &&
            (brandId == null || p.brandId == brandId) &&
            (q.genders.isEmpty() || p.genders.any { it in q.genders }) &&
            (q.colors.isEmpty() || p.colors.any { it in q.colors }) &&
            (q.brands.isEmpty() || p.brandId in q.brands) &&
            (q.sizes.isEmpty() || p.sizes.any { it in q.sizes }) &&
            (q.priceMin?.let { (p.sale ?: p.price) >= it } ?: true) &&
            (q.priceMax?.let { (p.sale ?: p.price) <= it } ?: true) &&
            (!q.onSale || p.sale != null) &&
            (!q.inStock || !p.soldOut)
    }

    private fun sorted(list: List<P>, sort: ShopSort): List<P> = when (sort) {
        ShopSort.RECOMMEND -> list.sortedWith(compareByDescending<P> { it.popularity }.thenByDescending { it.created })
        ShopSort.POPULAR -> list.sortedByDescending { it.scrapCount }
        ShopSort.NEWEST -> list.sortedByDescending { it.created }
        ShopSort.PRICE_ASC -> list.sortedBy { it.sale ?: it.price }
        ShopSort.PRICE_DESC -> list.sortedByDescending { it.sale ?: it.price }
        ShopSort.DISCOUNT -> list.sortedByDescending { ShopRules.discountRate(it.price, it.sale) }
    }

    override suspend fun categories(): ApiResult<List<ShopCategory>> { delay(300); return ApiResult.Success(categories) }

    override suspend fun categoryHome(id: Long): ApiResult<ShopCategoryHome> {
        delay(450)
        val top = categories.firstOrNull { it.id == id } ?: return ApiResult.Error(IllegalStateException("404"), "없는 카테고리예요", 404)
        val inTop = products.filter { topOf(it.cat).id == id }
        val brandIds = inTop.groupingBy { it.brandId }.eachCount().entries.sortedByDescending { it.value }.take(9).map { it.key }
        return ApiResult.Success(
            ShopCategoryHome(top, top.children, brandIds.map { brandOf(it) }, sorted(inTop, ShopSort.RECOMMEND).take(9).map(::card)),
        )
    }

    override suspend fun products(query: ShopQuery, cursor: String?, limit: Int, brandId: Long?): ApiResult<ShopPage<ShopProductCard>> {
        delay(350)
        val all = sorted(filtered(query, brandId), query.sort)
        val from = cursor?.toIntOrNull() ?: 0
        val page = all.drop(from).take(limit)
        val next = (from + page.size).takeIf { it < all.size }?.toString()
        return ApiResult.Success(ShopPage(page.map(::card), next, all.size))
    }

    override suspend fun productCount(query: ShopQuery, brandId: Long?): ApiResult<Int> { delay(250); return ApiResult.Success(filtered(query, brandId).size) }

    override suspend fun filters(category: Long?, sub: Long?, brandId: Long?): ApiResult<ShopFilterOptions> {
        delay(200)
        val inScope = filtered(ShopQuery(category = category, sub = sub), brandId)
        val order = listOf("XXS", "XS", "S", "M", "L", "XL", "XXL", "XXXL")
        val sizes = inScope.flatMap { it.sizes }.distinct().sortedWith(compareBy<String>({ if (it in order) 0 else if (it.toIntOrNull() != null) 1 else 2 }, { order.indexOf(it) }, { it.toIntOrNull() ?: 0 }, { it }))
        val prices = inScope.map { it.sale ?: it.price }
        return ApiResult.Success(
            ShopFilterOptions(
                sizes = sizes,
                brands = inScope.map { it.brandId }.distinct().map { brandOf(it) },
                price = if (prices.isEmpty()) ShopPriceRange(0, 0) else ShopPriceRange(prices.min(), prices.max()),
                colors = inScope.flatMap { it.colors }.distinct(),
            ),
        )
    }

    private val fakeMall = com.muyeon.domain.model.shop.ShopMall(1, "example.com", "예시몰")
    private val fakeBenefit = com.muyeon.domain.model.shop.ShopBenefit(
        id = 1, type = com.muyeon.domain.model.shop.ShopBenefitType.CODE, title = "무용연 회원 7% 할인", label = "7%", code = "MUYEON7",
    )

    override suspend fun product(id: Long, from: String?): ApiResult<ShopProductDetail> {
        delay(300)
        val p = products.firstOrNull { it.id == id } ?: return ApiResult.Error(IllegalStateException("404"), "없는 상품이에요", 404)
        val top = topOf(p.cat)
        val sub = top.children.first { it.id == p.cat }
        return ApiResult.Success(
            ShopProductDetail(
                card(p), listOf(img(p.id), img(p.id + 10_000), img(p.id + 20_000)), p.colors,
                p.sizes.mapIndexed { i, s -> ShopSize(s, soldOut = i == 0 && p.id % 2 == 0L) },
                p.genders.map { it.code }, "https://example.com/products/${p.id}",
                ShopCategoryPath(sub.id, sub.name, ShopCategoryPath(top.id, top.name)),
                // ★ 2026-12-22 혜택 배너 확인용 — 3의 배수 상품만 할인 코드(MUYEON7 · 7%).
                mall = if (p.id % 3 == 0L) fakeMall else null,
                benefit = if (p.id % 3 == 0L) fakeBenefit else null,
            ),
        )
    }

    private fun brandList(tab: ShopBrandTabKind, lang: ShopBrandLang, q: String?): List<ShopBrandRow> {
        val base = brands.filter {
            when (tab) {
                ShopBrandTabKind.ALL -> it.productCount > 0
                ShopBrandTabKind.SAVED -> it.scrapped
                ShopBrandTabKind.PARTNER -> it.verified && it.productCount > 0
            }
        }.filter { q.isNullOrBlank() || it.name.contains(q, true) || it.nameKo?.contains(q) == true }
        return when (lang) {
            ShopBrandLang.EN -> base.sortedWith(compareBy<ShopBrandRow>({ if (ShopRules.indexLetterOf(it.name, lang) == "#") 1 else 0 }, { it.name.lowercase() }))
            ShopBrandLang.KO -> base.sortedWith(compareBy<ShopBrandRow>({ if (it.nameKo == null) 2 else if (ShopRules.indexLetterOf(it.nameKo!!, lang) == "#") 1 else 0 }, { it.nameKo ?: it.name }))
        }
    }

    override suspend fun brands(tab: ShopBrandTabKind, lang: ShopBrandLang, q: String?, cursor: String?, limit: Int): ApiResult<ShopPage<ShopBrandRow>> {
        delay(350)
        val all = brandList(tab, lang, q)
        val from = cursor?.toIntOrNull() ?: 0
        val page = all.drop(from).take(limit)
        return ApiResult.Success(ShopPage(page, (from + page.size).takeIf { it < all.size }?.toString(), all.size))
    }

    override suspend fun brandIndex(tab: ShopBrandTabKind, lang: ShopBrandLang, q: String?): ApiResult<List<ShopIndexLetter>> {
        delay(150)
        val all = brandList(tab, lang, q)
        val out = LinkedHashMap<String, Int>()
        all.forEachIndexed { i, b -> out.putIfAbsent(ShopRules.indexLetterOf(ShopRules.indexName(b, lang), lang), i) }
        return ApiResult.Success(out.map { ShopIndexLetter(it.key, it.value) })
    }

    override suspend fun brand(id: Long, from: String?): ApiResult<ShopBrandDetail> {
        delay(300)
        val b = brands.firstOrNull { it.id == id } ?: return ApiResult.Error(IllegalStateException("404"), "없는 브랜드예요", 404)
        val tabs = products.filter { it.brandId == id }.map { topOf(it.cat) }.distinct().sortedBy { it.id }.map { ShopBrandTabRef(it.id, it.name) }
        return ApiResult.Success(
            ShopBrandDetail(
                b, story = "무대 위 움직임을 먼저 생각해 만들어요. 땀이 잘 마르고 오래 입어도 편한 소재를 골라요.",
                bannerUrl = img(id + 50_000), styleCount = (id * 3 % 40).toInt(), tabs = tabs,
                // ★ 12-07 자사몰 · 인스타그램 — 짝수 브랜드만 둘 다, 3의 배수는 인스타그램만(버튼 숨김 확인용).
                shopUrl = if (id % 2 == 0L) "https://brand$id.example.com" else null,
                instagram = if (id % 2 == 0L || id % 3 == 0L) "muyeon.brand$id" else null,
                // ★ 2026-12-22 혜택 배너 확인용 — 짝수 브랜드만.
                mall = if (id % 2 == 0L) fakeMall else null,
                benefit = if (id % 2 == 0L) fakeBenefit else null,
            ),
        )
    }

    override suspend fun scrapBrand(id: Long, on: Boolean): ApiResult<ShopScrapResult> {
        delay(250)
        val i = brands.indexOfFirst { it.id == id }
        if (i < 0) return ApiResult.Error(IllegalStateException("404"), "없는 브랜드예요", 404)
        val b = brands[i]
        val count = if (b.scrapped == on) b.scrapCount else if (on) b.scrapCount + 1 else (b.scrapCount - 1).coerceAtLeast(0)
        brands[i] = b.copy(scrapped = on, scrapCount = count)
        return ApiResult.Success(ShopScrapResult(on, count))
    }

    override suspend fun scrapProduct(id: Long, on: Boolean): ApiResult<ShopScrapResult> {
        delay(250)
        val p = products.firstOrNull { it.id == id } ?: return ApiResult.Error(IllegalStateException("404"), "없는 상품이에요", 404)
        if (p.scrapped != on) { p.scrapCount = if (on) p.scrapCount + 1 else (p.scrapCount - 1).coerceAtLeast(0); p.scrapped = on }
        return ApiResult.Success(ShopScrapResult(p.scrapped, p.scrapCount))
    }
}
