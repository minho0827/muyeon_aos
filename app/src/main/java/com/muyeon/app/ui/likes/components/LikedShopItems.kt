package com.muyeon.app.ui.likes.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.muyeon.app.ui.shop.ShopBrandRow
import com.muyeon.app.ui.shop.ShopProductCard
import com.muyeon.domain.model.scrap.LikedItem
import com.muyeon.domain.model.shop.ShopBrandLang
import com.muyeon.domain.model.shop.ShopBrandRef
import com.muyeon.domain.model.shop.ShopBrandRow as BrandRow
import com.muyeon.domain.model.shop.ShopProductCard as ProductCard

/**
 * ★ 2026-12-07 찜/관심 — 관심 브랜드 줄. 쇼핑 브랜드 탭과 같은 줄(로고 원 · 이름 · 한글명 · 북마크).
 *   관심 수는 /me/scraps 요약에 없어 뺀다. 북마크를 누르면 관심 해제.
 */
@Composable
fun LikedBrandRow(item: LikedItem, onOpen: () -> Unit, onUnlike: () -> Unit) {
    val row = BrandRow(id = item.targetId, name = item.title, nameKo = item.nameKo, logoUrl = item.image, verified = item.verified, scrapped = true)
    ShopBrandRow(row, ShopBrandLang.EN, onOpen = onOpen, onScrap = onUnlike, showCount = false)
}

/**
 * ★ 2026-12-07 찜/관심 — 관심 상품 카드(그리드). 쇼핑 상품 카드와 같다(정사각 사진 · 브랜드 · 이름 · 가격 · 품절).
 */
@Composable
fun LikedProductCard(item: LikedItem, onOpen: () -> Unit, onUnlike: () -> Unit, modifier: Modifier = Modifier) {
    val card = ProductCard(
        id = item.targetId, name = item.title, thumbnailUrl = item.image,
        brand = ShopBrandRef(id = 0, name = item.brandName.orEmpty()),
        price = item.price ?: 0, salePrice = item.salePrice, discountRate = item.discountRate,
        soldOut = item.soldOut, scrapped = true,
    )
    ShopProductCard(card, onOpen = onOpen, onScrap = onUnlike, modifier = modifier, showScrapCount = false)
}
