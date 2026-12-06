package com.muyeon.network.dto.shop

import com.muyeon.domain.model.shop.ShopManageBrand
import com.muyeon.domain.model.shop.ShopManageProduct
import com.muyeon.domain.model.shop.ShopManageRow
import com.muyeon.domain.model.shop.ShopManageStatus
import com.muyeon.domain.model.shop.ShopSize
import com.squareup.moshi.JsonClass

/** ★ 2026-12-06 내 브랜드 상품 관리 — SHOP_MANAGE_CONTRACT.md 응답 모양(서버 칸은 전부 `?`). */
@JsonClass(generateAdapter = true)
data class ShopManageBrandDto(val id: Long? = null, val name: String? = null, val nameKo: String? = null, val logoUrl: String? = null) {
    fun toDomain(): ShopManageBrand? = id?.let { ShopManageBrand(it, name.orEmpty(), nameKo?.takeIf { n -> n.isNotBlank() }, logoUrl?.takeIf { u -> u.isNotBlank() }) }
}

@JsonClass(generateAdapter = true)
data class ShopManageBrandsDto(val items: List<ShopManageBrandDto>? = null)

@JsonClass(generateAdapter = true)
data class ShopManageRefDto(val id: Long? = null, val name: String? = null, val parent: ShopManageRefDto? = null)

@JsonClass(generateAdapter = true)
data class ShopManageRowDto(
    val id: Long? = null,
    val name: String? = null,
    val thumbnailUrl: String? = null,
    val brand: ShopManageRefDto? = null,
    val category: ShopManageRefDto? = null,
    val price: Int? = null,
    val salePrice: Int? = null,
    val status: String? = null,
    val updatedAt: String? = null,
    val adminLocked: Boolean? = null,
) {
    fun toDomain(): ShopManageRow? = id?.let {
        ShopManageRow(
            id = it, name = name.orEmpty(), thumbnailUrl = thumbnailUrl?.takeIf { u -> u.isNotBlank() },
            brandId = brand?.id ?: 0L, brandName = brand?.name.orEmpty(),
            categoryName = category?.name, parentCategoryName = category?.parent?.name,
            price = price ?: 0, salePrice = salePrice?.takeIf { s -> s in 0 until (price ?: 0) },
            status = ShopManageStatus.of(status), updatedAt = updatedAt, adminLocked = adminLocked == true,
        )
    }
}

@JsonClass(generateAdapter = true)
data class ShopManageSizeDto(val label: String? = null, val soldOut: Boolean? = null)

/** GET 응답이자 POST·PUT 몸(보낼 때 id 는 null — Moshi 는 null 칸을 빼고 보낸다). */
@JsonClass(generateAdapter = true)
data class ShopManageProductDto(
    val id: Long? = null,
    val brandId: Long? = null,
    val categoryId: Long? = null,
    val name: String? = null,
    val price: Int? = null,
    val salePrice: Int? = null,
    val gender: List<String>? = null,
    val colors: List<String>? = null,
    val sizes: List<ShopManageSizeDto>? = null,
    val images: List<String>? = null,
    val url: String? = null,
    val status: String? = null,
    /** 응답에만 온다(보낼 때 null → 빠진다). */
    val adminLocked: Boolean? = null,
) {
    fun toDomain(): ShopManageProduct? {
        val i = id ?: return null
        return ShopManageProduct(
            id = i, brandId = brandId ?: 0L, categoryId = categoryId ?: 0L, name = name.orEmpty(),
            price = price ?: 0, salePrice = salePrice, gender = gender.orEmpty(), colors = colors.orEmpty(),
            sizes = sizes.orEmpty().mapNotNull { s -> s.label?.takeIf { it.isNotBlank() }?.let { ShopSize(it, s.soldOut == true) } },
            images = images.orEmpty().filter { it.isNotBlank() }, url = url.orEmpty(), status = ShopManageStatus.of(status),
            adminLocked = adminLocked == true,
        )
    }

    companion object {
        fun body(p: ShopManageProduct) = ShopManageProductDto(
            id = null, brandId = p.brandId, categoryId = p.categoryId, name = p.name, price = p.price, salePrice = p.salePrice,
            gender = p.gender, colors = p.colors, sizes = p.sizes.map { ShopManageSizeDto(it.label, it.soldOut) },
            images = p.images, url = p.url, status = p.status.code,
        )
    }
}

@JsonClass(generateAdapter = true)
data class ShopManageIdDto(val id: Long? = null)

@JsonClass(generateAdapter = true)
data class ShopManageStatusBody(val status: String)
