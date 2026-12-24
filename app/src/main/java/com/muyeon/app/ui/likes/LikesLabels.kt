package com.muyeon.app.ui.likes

import android.content.Context
import com.muyeon.app.R
import com.muyeon.app.ui.community.CommunityLabels
import com.muyeon.app.ui.home.HomeLabels
import com.muyeon.app.ui.resume.ResumeOptions
import com.muyeon.app.ui.shop.ShopRules
import com.muyeon.domain.model.scrap.LikedItem

/** 찜 카드 표시값 — 웹 Likes cardOf(종류마다 귀퉁이 한 줄이 다르다). */
object LikesLabels {
    fun corner(item: LikedItem, ctx: Context): String = when (item.targetType) {
        "TEACHER", "DANCER" -> (item.fields.map(ResumeOptions::fieldLabel).ifEmpty { item.genres }.take(2) +
            listOfNotNull(item.career?.let(ResumeOptions::careerLabel)?.takeIf { it.isNotBlank() })).joinToString(" · ")
        "SPACE" -> item.pricePerHour?.let { ctx.getString(R.string.likes_price_hour, HomeLabels.won(it)) } ?: item.region.orEmpty()
        "LESSON" -> listOfNotNull(item.genre, item.price?.let { ctx.getString(R.string.home_price_won, HomeLabels.won(it)) }).joinToString(" · ")
        "PERFORMANCE" -> listOfNotNull(item.genre, item.venue).joinToString(" · ")
        "POST" -> item.category?.let { ctx.getString(CommunityLabels.category(it)) }.orEmpty()
        // ★ 2026-12-07 쇼핑 관심 — 브랜드는 한글명, 상품은 브랜드 · (할인율) 판매가 · 품절.
        "BRAND" -> item.nameKo.orEmpty()
        "SHOP_PRODUCT" -> listOfNotNull(item.brandName, productPrice(item, ctx), ctx.getString(R.string.shop_sold_out).takeIf { item.soldOut }).joinToString(" · ")
        else -> listOfNotNull(item.genre, item.salary?.let(ResumeOptions::salaryLabel)?.takeIf { it.isNotBlank() }).joinToString(" · ")
    }

    /** 종류 칩 이름. */
    fun tab(type: String): Int = when (type) {
        "LESSON" -> R.string.likes_tab_lesson
        LikesViewModel.VIDEO -> R.string.likes_tab_video
        "TEACHER" -> R.string.likes_tab_teacher
        "PERFORMANCE" -> R.string.likes_tab_performance
        "POST" -> R.string.likes_tab_post
        "BRAND" -> R.string.likes_tab_brand
        "SHOP_PRODUCT" -> R.string.likes_tab_product
        else -> R.string.common_all
    }

    /** 누르면 갈 주소(웹 PATH_BY_TYPE) — 앱 화면이 있으면 NativeRoutes 가 앱으로 연다. */
    fun path(item: LikedItem): String? = when (item.targetType) {
        "LESSON" -> "/lessons/${item.targetId}"
        "TEACHER" -> "/teachers/${item.targetId}"
        "PERFORMANCE" -> "/performance/${item.targetId}"
        "SPACE" -> "/spaces/${item.targetId}"
        "JOB" -> "/jobs/${item.targetId}"
        "SUB" -> "/subs/${item.targetId}"
        "DANCER" -> "/dancers/${item.targetId}"
        "CASTING" -> "/casting/${item.targetId}"
        "POST" -> "/community/post/${item.targetId}"
        // ★ 2026-12-05 스타일 관심 — 앱 스타일 상세(NativeRoutes).
        "STYLE" -> "/style/post/${item.targetId}"
        // ★ 2026-12-07 쇼핑 관심 — 웹 MyScraps 와 같은 주소(NativeRoutesStyle 이 앱 브랜드·상품 상세로 연다).
        "BRAND" -> "/style/shop/brand/${item.targetId}"
        "SHOP_PRODUCT" -> "/style/shop/product/${item.targetId}"
        else -> null
    }

    /** 상품 가격 한 줄 — 할인 있으면 "20% 40,000원", 없으면 "50,000원"(ShopPriceLine 과 같은 규칙). */
    fun productPrice(item: LikedItem, ctx: Context): String? {
        val price = item.price ?: return null
        val sale = item.salePrice?.takeIf { it in 0 until price } ?: price
        val won = ctx.getString(R.string.shop_price_won, ShopRules.groupDigits(sale))
        val rate = ShopRules.discountRate(price, item.salePrice, item.discountRate)
        return if (rate > 0) "${ctx.getString(R.string.shop_discount, rate)} $won" else won
    }

    /** 브랜드는 그리드에서도 한 줄 전체(로고 원 + 이름 줄). */
    fun fullSpan(item: LikedItem): Boolean = item.targetType == "BRAND"

    /**
     * 그리드 칸 위치 — 0(왼쪽)·1(오른쪽), 한 줄 전체는 null. 전체 줄 다음은 다시 왼쪽부터
     *   (섞여 있을 때 좌우 여백이 어긋나지 않게).
     */
    fun gridColumns(items: List<LikedItem>): List<Int?> {
        var col = 0
        return items.map { i ->
            if (fullSpan(i)) { col = 0; null } else (col % 2).also { col++ }
        }
    }
}
