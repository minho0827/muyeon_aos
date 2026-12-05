package com.muyeon.domain.model.style

import org.junit.Assert.assertEquals
import org.junit.Test

/** ★ 2026-12-05 상세 상품 줄 — 같은 상품(정규화 url, url 없으면 브랜드+이름)은 처음 나온 태그 한 칸만. */
class StyleProductsTest {
    private fun tag(id: Long, url: String, brand: String? = null, name: String? = null) =
        StyleTag(id = id, name = name, brand = brand, url = url, x = 0.5f, y = 0.5f)

    @Test fun 주소_정규화() {
        assertEquals("https://shop.example.com/Item/1", StyleProducts.normalizeUrl("  https://Shop.Example.COM/Item/1/?utm=a#top "))
        assertEquals("www.a.com", StyleProducts.normalizeUrl("WWW.A.com/"))
        assertEquals("https://a.com", StyleProducts.normalizeUrl("https://a.com#x"))
        assertEquals("", StyleProducts.normalizeUrl("   "))
    }

    @Test fun 같은_주소는_처음_것만() {
        val tags = listOf(tag(1, "https://shop.com/legwarmer?ref=1"), tag(2, "https://a.com/x"),
            tag(3, " https://SHOP.com/legwarmer/ "), tag(4, "https://shop.com/Legwarmer"))
        assertEquals(listOf(1L, 2L, 4L), StyleProducts.dedupe(tags).map { it.id })  // 경로 대소문자는 다른 상품
    }

    @Test fun 주소_없으면_브랜드와_이름() {
        val tags = listOf(tag(1, "", "Repetto ", "레그워머"), tag(2, " ", "repetto", " 레그워머"),
            tag(3, "", "repetto", "레오타드"), tag(4, "", null, null), tag(5, "", " ", ""),
            tag(6, "https://r.com", "repetto", "레그워머"))
        assertEquals(listOf(1L, 3L, 4L, 5L, 6L), StyleProducts.dedupe(tags).map { it.id })  // 빈 값끼리는 합치지 않음
    }

    @Test fun 글_상품줄은_사진을_넘어_합친다() {
        val photo = StylePhoto("/p.jpg", 1080, 1350)
        val post = StylePost(
            id = 1, body = "",
            images = listOf(StyleImage(photo, listOf(tag(10, "https://shop.com/leg"))),
                StyleImage(photo, listOf(tag(11, "https://b.com"), tag(20, "https://shop.com/leg/")))),
            likeCount = 0, commentCount = 0, likedByMe = false, scrappedByMe = false, isMine = false, status = null,
            author = StyleAuthor(1, "a", null), createdAt = null, stats = null,
        )
        assertEquals(3, post.allTags.size)                              // 사진 위 태그는 그대로
        assertEquals(listOf(10L, 11L), post.productTags.map { it.id })  // 상품 줄은 한 칸
    }
}
