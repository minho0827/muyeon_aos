package com.muyeon.network.dto

import com.muyeon.domain.model.style.StyleDraft
import com.muyeon.domain.model.style.StyleImage
import com.muyeon.domain.model.style.StylePhoto
import com.muyeon.domain.model.style.StyleTag
import com.muyeon.network.dto.style.StyleCommentDto
import com.muyeon.network.dto.style.StylePostBody
import com.muyeon.network.dto.style.StylePostDto
import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-05 스타일 DTO — 서버 detail·comments 모양(style.service.ts) → 도메인, 보내는 본문 좌표 넷째 자리. */
class StyleDtoTest {
    private val moshi = Moshi.Builder().build()

    @Test fun `상세 — 사진·칩·내 글 통계`() {
        val json = """{"id":7,"body":"코디","images":[{"url":"/api/uploads/view?key=a_v2.jpg","width":1080,"height":1350,
            "tags":[{"id":3,"name":"랩스커트","brand":null,"url":"https://a.com/","x":0.3,"y":0.6,"bubbleSide":"auto"},
                    {"id":4,"name":"x","url":"","x":0.1,"y":0.1}]}],
            "likeCount":2,"commentCount":1,"likedByMe":true,"scrappedByMe":false,"isMine":true,"status":"VISIBLE",
            "author":{"id":9,"name":"무연","image":null,"memberTypes":["GENERAL"]},"stats":{"viewCount":12,"clickCount":3}}"""
        val p = moshi.adapter(StylePostDto::class.java).fromJson(json)!!.toDomain()!!
        assertEquals(1, p.images.size)
        assertEquals(0.8f, p.images[0].photo.aspect, 0.001f)
        // 주소 없는 칩은 버린다.
        assertEquals(1, p.allTags.size)
        assertTrue(p.allTags[0].bubbleOnRight)
        assertNull(p.allTags[0].brand)
        assertEquals(12, p.stats!!.viewCount)
        assertTrue(p.isMine)
    }

    @Test fun `지운 댓글 — 작성자 null`() {
        val json = """{"id":1,"parentId":null,"author":null,"body":"삭제된 댓글이에요.","likeCount":0,"likedByMe":false,"isMine":false,"deleted":true,"replyCount":2}"""
        val c = moshi.adapter(StyleCommentDto::class.java).fromJson(json)!!.toDomain()!!
        assertTrue(c.deleted)
        assertNull(c.author.id)
        assertEquals(2, c.replyCount)
        assertFalse(c.isMine)
    }

    @Test fun `보내는 본문 — 좌표 소수 넷째 자리·빈 이름은 뺀다`() {
        val tag = StyleTag(null, " ", "레페토", " https://a.com ", 0.123456f, 1.2f, StyleTag.SIDE_LEFT)
        val body = StylePostBody.of(StyleDraft("b", listOf(StyleImage(StylePhoto("/u", 100, 125), listOf(tag)))))
        val t = body.images[0].tags[0]
        assertEquals(0.1235, t.x, 0.0)
        assertEquals(1.0, t.y, 0.0)
        assertNull(t.name)
        assertEquals("https://a.com", t.url)
        assertEquals("left", t.bubbleSide)
    }

    @Test fun `12-05 보관 — 없으면 false, 있으면 그대로`() {
        val a = moshi.adapter(StylePostDto::class.java).fromJson("""{"id":1,"archived":true}""")!!.toDomain()!!
        val b = moshi.adapter(StylePostDto::class.java).fromJson("""{"id":2}""")!!.toDomain()!!
        assertTrue(a.archived)
        assertFalse(b.archived)
        val c = moshi.adapter(com.muyeon.network.dto.style.StyleCardDto::class.java).fromJson("""{"id":3,"archived":true}""")!!.toDomain()!!
        assertTrue(c.archived)
    }

    @Test fun `12-05 쇼핑몰 주소 확인 — 모르는 status 는 unknown, 빈 문구는 null`() {
        val ad = moshi.adapter(com.muyeon.network.dto.style.StyleLinkCheckDto::class.java)
        val broken = ad.fromJson("""{"status":"broken","message":"열리지 않는 주소예요. 주소를 다시 확인해 주세요."}""")!!.toDomain()
        assertEquals(com.muyeon.domain.model.style.StyleLinkStatus.BROKEN, broken.status)
        assertEquals("열리지 않는 주소예요. 주소를 다시 확인해 주세요.", broken.message)
        val ok = ad.fromJson("""{"status":"ok","httpStatus":200,"title":"x","image":null}""")!!.toDomain()
        assertEquals(com.muyeon.domain.model.style.StyleLinkStatus.OK, ok.status)
        val odd = ad.fromJson("""{"status":"weird","message":" "}""")!!.toDomain()
        assertEquals(com.muyeon.domain.model.style.StyleLinkStatus.UNKNOWN, odd.status)
        assertNull(odd.message)
    }
}
