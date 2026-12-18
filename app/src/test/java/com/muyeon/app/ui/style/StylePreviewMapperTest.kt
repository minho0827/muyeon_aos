package com.muyeon.app.ui.style

import com.muyeon.domain.model.style.StyleAuthor
import com.muyeon.domain.model.style.StyleImage
import com.muyeon.domain.model.style.StylePhoto
import com.muyeon.domain.model.style.StyleTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 12-06 글쓰기 미리보기 — 작성 중 값 → 미리보기 글·카드 · 나 · 태그 시트 말풍선. */
class StylePreviewMapperTest {
    private val me = StyleAuthor(7, "무용이", "https://muyeon.co.kr/u/7.jpg")
    private fun tag(id: Long?, url: String) = StyleTag(id, "레오타드", "브랜드", url, 0.3f, 0.4f)
    private val images = listOf(
        StyleImage(StylePhoto("a.jpg", 800, 1000), listOf(tag(null, "https://a.com/1"), tag(55, "https://a.com/2"))),
        StyleImage(StylePhoto("b.jpg", 800, 1000), emptyList()),
        StyleImage(StylePhoto("c.jpg", 800, 1000), listOf(tag(null, "https://a.com/3"))),
    )

    @Test fun `글 - 숫자 0 · 작성자 나 · 내 글 · 본문 그대로`() {
        val p = StylePreviewMapper.post("본문", images, me, "2026-12-06T00:00:00Z")
        assertEquals(StylePreviewMapper.PREVIEW_POST_ID, p.id)
        assertEquals("본문", p.body)
        assertEquals(0, p.likeCount)
        assertEquals(0, p.commentCount)
        assertFalse(p.likedByMe)
        assertFalse(p.scrappedByMe)
        assertTrue(p.isMine)
        assertEquals(me, p.author)
        assertEquals(3, p.images.size)
        assertEquals("2026-12-06T00:00:00Z", p.createdAt)
    }

    @Test fun `태그 id 는 겹치지 않는 음수 · 자리와 내용은 그대로`() {
        val p = StylePreviewMapper.post("", images, me, null)
        val ids = p.allTags.map { it.id }
        assertEquals(listOf(-1L, -2L, -3L), ids)
        assertEquals(listOf("https://a.com/1", "https://a.com/2", "https://a.com/3"), p.allTags.map { it.url })
        assertEquals(0.3f, p.allTags.first().x)
        assertEquals(3, p.productTags.size)
    }

    @Test fun `카드 - 표지 첫 사진 · 사진 수 · 태그 합 · 좋아요 0 · 나`() {
        val c = StylePreviewMapper.card("첫 줄\n둘째 줄", images, me, null)
        assertEquals("a.jpg", c.cover?.url)
        assertEquals(3, c.photoCount)
        assertEquals(3, c.tagCount)
        assertEquals(0, c.likeCount)
        assertEquals(me, c.author)
        assertEquals("첫 줄 둘째 줄", c.bodyPreview)
    }

    @Test fun `나 - 못 받으면 기본 이름 · 사진 없음`() {
        assertEquals(StyleAuthor(null, "나", null), StylePreviewMapper.me(null, "나"))
        assertEquals(StyleAuthor(7, "나", "x"), StylePreviewMapper.me(StyleAuthor(7, " ", "x"), "나"))
        assertEquals(me, StylePreviewMapper.me(me, "나"))
    }

    @Test fun `시트 말풍선 - 입력값 그대로 · 상품 사진 없으면 로고 · 둘 다 없으면 null`() {
        val sh = StyleTagSheetState(0, null, 0.5f, 0.5f, brand = " 브랜드 ", name = "", price = "25000", productImage = null)
        val logo = StyleLogoSlot(true, "logo.png", false, false, false)
        val t = StylePreviewMapper.sheetTag(sh, logo)
        assertEquals("브랜드", t.brand)
        assertNull(t.name)
        assertEquals(25000, t.price)
        assertEquals("logo.png", t.thumb)

        val withPhoto = StylePreviewMapper.sheetTag(sh.copy(productImage = "p.jpg"), logo)
        assertEquals("p.jpg", withPhoto.thumb)

        val none = StylePreviewMapper.sheetTag(sh.copy(price = ""), StyleLogoSlot(false, null, false, false, false))
        assertNull(none.thumb)
        assertNull(none.price)
    }
}
