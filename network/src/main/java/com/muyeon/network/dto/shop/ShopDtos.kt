package com.muyeon.network.dto.shop

import com.muyeon.domain.model.shop.ShopBrandDetail
import com.muyeon.domain.model.shop.ShopBrandRef
import com.muyeon.domain.model.shop.ShopBrandRow
import com.muyeon.domain.model.shop.ShopBrandTabRef
import com.muyeon.domain.model.shop.ShopCategory
import com.muyeon.domain.model.shop.ShopCategoryHome
import com.muyeon.domain.model.shop.ShopCategoryPath
import com.muyeon.domain.model.shop.ShopFilterOptions
import com.muyeon.domain.model.shop.ShopIndexLetter
import com.muyeon.domain.model.shop.ShopPriceRange
import com.muyeon.domain.model.shop.ShopProductCard
import com.muyeon.domain.model.shop.ShopProductDetail
import com.muyeon.domain.model.shop.ShopScrapResult
import com.muyeon.domain.model.shop.ShopSize
import com.squareup.moshi.JsonClass

/**
 * ★ 2026-12-06 쇼핑 — SHOP_CONTRACT.md 응답 모양. ⚠️ 서버 칸은 전부 `?`(빠져도 앱이 죽지 않게).
 *   id 가 없는 줄은 버린다(mapNotNull).
 */
@JsonClass(generateAdapter = true)
data class ShopBrandRefDto(
    val id: Long? = null,
    val name: String? = null,
    val nameKo: String? = null,
    val logoUrl: String? = null,
    val verified: Boolean? = null,
) {
    fun toDomain(): ShopBrandRef? = id?.let { ShopBrandRef(it, name.orEmpty(), nameKo?.takeIf { n -> n.isNotBlank() }, logoUrl?.takeIf { u -> u.isNotBlank() }, verified == true) }
}

@JsonClass(generateAdapter = true)
data class ShopProductCardDto(
    val id: Long? = null,
    val name: String? = null,
    val thumbnailUrl: String? = null,
    val brand: ShopBrandRefDto? = null,
    val price: Int? = null,
    val salePrice: Int? = null,
    val discountRate: Int? = null,
    val soldOut: Boolean? = null,
    val scrapCount: Int? = null,
    val scrapped: Boolean? = null,
    val goUrl: String? = null, // ★ 12-11
) {
    fun toDomain(): ShopProductCard? {
        val id = id ?: return null
        return ShopProductCard(
            id = id,
            name = name.orEmpty(),
            thumbnailUrl = thumbnailUrl?.takeIf { it.isNotBlank() },
            brand = brand?.toDomain() ?: ShopBrandRef(0, ""),
            price = price ?: 0,
            salePrice = salePrice,
            discountRate = (discountRate ?: 0).coerceIn(0, 99),
            soldOut = soldOut == true,
            scrapCount = scrapCount ?: 0,
            scrapped = scrapped == true,
            goUrl = goUrl?.takeIf { it.isNotBlank() },
        )
    }
}

@JsonClass(generateAdapter = true)
data class ShopBrandRowDto(
    val id: Long? = null,
    val name: String? = null,
    val nameKo: String? = null,
    val logoUrl: String? = null,
    val verified: Boolean? = null,
    val scrapCount: Int? = null,
    val scrapped: Boolean? = null,
    val productCount: Int? = null,
) {
    fun toDomain(): ShopBrandRow? = id?.let {
        ShopBrandRow(it, name.orEmpty(), nameKo?.takeIf { n -> n.isNotBlank() }, logoUrl?.takeIf { u -> u.isNotBlank() }, verified == true, scrapCount ?: 0, scrapped == true, productCount ?: 0)
    }
}

@JsonClass(generateAdapter = true)
data class ShopCategoryDto(
    val id: Long? = null,
    val name: String? = null,
    val imageUrl: String? = null,
    val children: List<ShopCategoryDto>? = null,
) {
    fun toDomain(): ShopCategory? = id?.let { ShopCategory(it, name.orEmpty(), imageUrl?.takeIf { u -> u.isNotBlank() }, children.orEmpty().mapNotNull { c -> c.toDomain() }) }
}

@JsonClass(generateAdapter = true)
data class ShopCategoriesDto(val items: List<ShopCategoryDto>? = null)

@JsonClass(generateAdapter = true)
data class ShopCategoryHomeDto(
    val category: ShopCategoryDto? = null,
    val children: List<ShopCategoryDto>? = null,
    val brands: List<ShopBrandRowDto>? = null,
    val popular: List<ShopProductCardDto>? = null,
) {
    fun toDomain(fallbackId: Long): ShopCategoryHome = ShopCategoryHome(
        category = category?.toDomain() ?: ShopCategory(fallbackId, ""),
        children = children.orEmpty().mapNotNull { it.toDomain() },
        brands = brands.orEmpty().mapNotNull { it.toDomain() },
        popular = popular.orEmpty().mapNotNull { it.toDomain() },
    )
}

@JsonClass(generateAdapter = true)
data class ShopPageDto<T>(val items: List<T>? = null, val nextCursor: String? = null, val total: Int? = null)

@JsonClass(generateAdapter = true)
data class ShopCountDto(val total: Int? = null)

@JsonClass(generateAdapter = true)
data class ShopSizeDto(val label: String? = null, val soldOut: Boolean? = null)

@JsonClass(generateAdapter = true)
data class ShopCategoryPathDto(val id: Long? = null, val name: String? = null, val parent: ShopCategoryPathDto? = null) {
    fun toDomain(): ShopCategoryPath? = id?.let { ShopCategoryPath(it, name.orEmpty(), parent?.toDomain()) }
}

@JsonClass(generateAdapter = true)
data class ShopProductDetailDto(
    val id: Long? = null,
    val name: String? = null,
    val thumbnailUrl: String? = null,
    val brand: ShopBrandRefDto? = null,
    val price: Int? = null,
    val salePrice: Int? = null,
    val discountRate: Int? = null,
    val soldOut: Boolean? = null,
    val scrapCount: Int? = null,
    val scrapped: Boolean? = null,
    val images: List<String>? = null,
    val colors: List<String>? = null,
    val sizes: List<ShopSizeDto>? = null,
    val gender: List<String>? = null,
    val url: String? = null,
    val category: ShopCategoryPathDto? = null,
    val goUrl: String? = null,
    /** ★ 2026-12-22 쇼핑몰 · 혜택(할인 코드). 옛 서버는 안 보낸다. */
    val mall: ShopMallDto? = null,
    val benefit: ShopBenefitDto? = null,
) {
    fun toDomain(): ShopProductDetail? {
        val card = ShopProductCardDto(id, name, thumbnailUrl, brand, price, salePrice, discountRate, soldOut, scrapCount, scrapped, goUrl).toDomain() ?: return null
        val imgs = images.orEmpty().filter { it.isNotBlank() }
        return ShopProductDetail(
            card = card,
            images = imgs.ifEmpty { listOfNotNull(card.thumbnailUrl) },
            colors = colors.orEmpty(),
            sizes = sizes.orEmpty().mapNotNull { s -> s.label?.takeIf { it.isNotBlank() }?.let { ShopSize(it, s.soldOut == true) } },
            gender = gender.orEmpty(),
            url = url?.takeIf { it.isNotBlank() },
            category = category?.toDomain(),
            goUrl = goUrl?.takeIf { it.isNotBlank() },
            mall = mall?.toDomain(),
            benefit = benefit?.toDomain(),
        )
    }
}

@JsonClass(generateAdapter = true)
data class ShopPriceDto(val min: Int? = null, val max: Int? = null)

@JsonClass(generateAdapter = true)
data class ShopFiltersDto(
    val sizes: List<String>? = null,
    val brands: List<ShopBrandRowDto>? = null,
    val price: ShopPriceDto? = null,
    val colors: List<String>? = null,
) {
    fun toDomain() = ShopFilterOptions(
        sizes = sizes.orEmpty().filter { it.isNotBlank() },
        brands = brands.orEmpty().mapNotNull { it.toDomain() },
        price = price?.let { p -> if (p.min != null && p.max != null) ShopPriceRange(p.min, p.max) else null },
        colors = colors.orEmpty(),
    )
}

@JsonClass(generateAdapter = true)
data class ShopTabDto(val id: Long? = null, val name: String? = null)

@JsonClass(generateAdapter = true)
data class ShopBrandDetailDto(
    val id: Long? = null,
    val name: String? = null,
    val nameKo: String? = null,
    val logoUrl: String? = null,
    val verified: Boolean? = null,
    val scrapCount: Int? = null,
    val scrapped: Boolean? = null,
    val productCount: Int? = null,
    val story: String? = null,
    val bannerUrl: String? = null,
    val styleCount: Int? = null,
    val tabs: List<ShopTabDto>? = null,
    /** ★ 12-07 자사몰 주소 · 인스타그램 아이디. 옛 서버는 안 보내므로 없어도 된다. */
    val shopUrl: String? = null,
    val instagram: String? = null,
    /** ★ 2026-12-22 자사몰 · 혜택(할인 코드). 옛 서버는 안 보낸다. */
    val mall: ShopMallDto? = null,
    val benefit: ShopBenefitDto? = null,
) {
    fun toDomain(): ShopBrandDetail? {
        val row = ShopBrandRowDto(id, name, nameKo, logoUrl, verified, scrapCount, scrapped, productCount).toDomain() ?: return null
        return ShopBrandDetail(
            row = row,
            story = story?.takeIf { it.isNotBlank() },
            bannerUrl = bannerUrl?.takeIf { it.isNotBlank() },
            styleCount = styleCount ?: 0,
            tabs = tabs.orEmpty().mapNotNull { t -> t.id?.let { ShopBrandTabRef(it, t.name.orEmpty()) } },
            shopUrl = webUrl(shopUrl),
            instagram = instagramId(instagram),
            mall = mall?.toDomain(),
            benefit = benefit?.toDomain(),
        )
    }

    companion object {
        private val INSTAGRAM_ID = Regex("[A-Za-z0-9._]{1,30}")

        /** http:// · https:// 로 시작하는 주소만 쓴다. 아니면 null(버튼 숨김). */
        fun webUrl(s: String?): String? {
            val t = s?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val low = t.lowercase()
            if (!low.startsWith("http://") && !low.startsWith("https://")) return null
            return t.takeIf { it.substringAfter("://").substringBefore('/').isNotBlank() }
        }

        /** 인스타그램 아이디 — 앞뒤 빈칸과 맨 앞 "@" 를 떼고, 영문·숫자·"."·"_" 1~30자만 쓴다. 아니면 null(버튼 숨김). */
        fun instagramId(s: String?): String? {
            val t = s?.trim()?.removePrefix("@") ?: return null
            return t.takeIf { INSTAGRAM_ID.matches(it) }
        }
    }
}

@JsonClass(generateAdapter = true)
data class ShopIndexLetterDto(val letter: String? = null, val offset: Int? = null)

@JsonClass(generateAdapter = true)
data class ShopBrandIndexDto(val letters: List<ShopIndexLetterDto>? = null) {
    fun toDomain(): List<ShopIndexLetter> = letters.orEmpty().mapNotNull { l -> if (l.letter.isNullOrBlank() || l.offset == null) null else ShopIndexLetter(l.letter, l.offset) }
}

@JsonClass(generateAdapter = true)
data class ShopScrapDto(val scrapped: Boolean? = null, val scrapCount: Int? = null) {
    fun toDomain() = ShopScrapResult(scrapped == true, scrapCount ?: 0)
}
