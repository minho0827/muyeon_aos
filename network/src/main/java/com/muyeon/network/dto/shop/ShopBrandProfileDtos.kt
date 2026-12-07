package com.muyeon.network.dto.shop

import com.muyeon.domain.model.shop.ShopBrandProfile
import com.squareup.moshi.JsonClass

/** ★ 2026-12-07 내 브랜드 정보 응답(서버 칸은 전부 `?`, 빈 글자는 null 로). */
@JsonClass(generateAdapter = true)
data class ShopBrandProfileDto(
    val id: Long? = null,
    val name: String? = null,
    val nameKo: String? = null,
    val logoUrl: String? = null,
    val story: String? = null,
    val bannerUrl: String? = null,
    val shopUrl: String? = null,
    val instagram: String? = null,
) {
    fun toDomain(): ShopBrandProfile? = id?.let {
        ShopBrandProfile(
            id = it, name = name.orEmpty(), nameKo = nameKo.clean(), logoUrl = logoUrl.clean(), story = story.clean(),
            bannerUrl = bannerUrl.clean(), shopUrl = shopUrl.clean(), instagram = instagram.clean()?.removePrefix("@"),
        )
    }

    private fun String?.clean(): String? = this?.trim()?.takeIf { s -> s.isNotEmpty() }
}

/**
 * PUT 몸 — 여섯 칸을 언제나 다 보낸다(Moshi 는 null 칸을 빼고 보내므로 빈 값은 "" 로 = 지우기).
 *   name 은 읽기 전용이라 넣지 않는다.
 */
@JsonClass(generateAdapter = true)
data class ShopBrandProfileBody(
    val nameKo: String,
    val story: String,
    val logoUrl: String,
    val bannerUrl: String,
    val shopUrl: String,
    val instagram: String,
) {
    companion object {
        fun of(p: ShopBrandProfile) = ShopBrandProfileBody(
            nameKo = p.nameKo?.trim().orEmpty(), story = p.story?.trim().orEmpty(), logoUrl = p.logoUrl.orEmpty(),
            bannerUrl = p.bannerUrl.orEmpty(), shopUrl = p.shopUrl?.trim().orEmpty(), instagram = p.instagram?.trim().orEmpty(),
        )
    }
}
