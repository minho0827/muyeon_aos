package com.muyeon.app.ui.shop

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.shop.ShopBrandProfile
import com.muyeon.domain.model.shop.ShopBrandProfileRules
import com.muyeon.domain.model.shop.ShopBrandProfileSaveResult
import com.muyeon.domain.repository.ShopBrandProfileRepository
import kotlinx.coroutines.delay

/**
 * 디버그 빌드 — 내 브랜드 정보 가짜(메모리에만 저장). 가짜 상품 관리와 같은 브랜드 1·2.
 *   브랜드 1 은 스토리가 12줄(긴 글 확인용). 한글명에 "서버오류" 를 넣으면 nameKo 칸 400 을 돌려준다.
 */
class FakeShopBrandProfileRepository : ShopBrandProfileRepository {
    private val items = linkedMapOf(
        1L to ShopBrandProfile(
            1, "Adagio", nameKo = "아다지오", logoUrl = "https://picsum.photos/seed/muyeonbrand0/240/240",
            story = (1..12).joinToString("\n") { "아다지오 이야기 $it 번째 줄 — 연습복을 만드는 마음" },
            bannerUrl = "https://picsum.photos/seed/muyeonbanner0/900/300", shopUrl = "https://example.com/adagio", instagram = "adagio.ballet",
        ),
        2L to ShopBrandProfile(2, "Allegro Lab", nameKo = "알레그로 랩"),
    )

    override suspend fun profile(brandId: Long): ApiResult<ShopBrandProfile> {
        delay(400)
        return items[brandId]?.let { ApiResult.Success(it) }
            ?: ApiResult.Error(IllegalStateException(), "브랜드를 찾을 수 없어요", 404, "BRAND_NOT_FOUND")
    }

    override suspend fun save(p: ShopBrandProfile): ShopBrandProfileSaveResult {
        delay(700)
        val old = items[p.id] ?: return ShopBrandProfileSaveResult.Forbidden("브랜드를 찾을 수 없어요")
        if (p.nameKo?.contains("서버오류") == true) return ShopBrandProfileSaveResult.Invalid("nameKo", "한글명을 확인해 주세요(가짜 서버 오류)")
        val saved = p.copy(name = old.name, instagram = ShopBrandProfileRules.instagramHandle(p.instagram)?.ifEmpty { null })
        items[p.id] = saved
        return ShopBrandProfileSaveResult.Saved(saved)
    }
}
