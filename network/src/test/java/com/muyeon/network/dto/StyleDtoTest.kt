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
    private val moshi = Moshi.Builder().add(com.muyeon.network.dto.style.StyleTagBodyAdapterFactory).build()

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

    @Test fun `주소를 안 적은 태그(urlAuto) — 버리지 않고 빈 주소, 누르면 goUrl`() {
        val go = "https://muyeon.co.kr/api/style/go"
        val json = """{"id":7,"images":[{"url":"/a.jpg","width":1,"height":1,
            "tags":[{"id":3,"brand":"b","url":"$go/3","urlAuto":true,"brandUrl":"https://b.com/","goUrl":"$go/3"},{"id":4,"brand":"b","url":"$go/4","urlAuto":true}]}]}"""
        val (linked, none) = moshi.adapter(StylePostDto::class.java).fromJson(json)!!.toDomain()!!.allTags
        assertEquals("", linked.url)
        assertEquals("https://b.com/", linked.shownUrl)
        assertEquals("$go/3?ch=aos", linked.openUrl)
        assertNull(none.openUrl)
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

    // ── ★ 12-05 칩 · 상대 스타일 페이지 ──

    @Test fun `칩 줄 — 모르는 종류·값 없는 BRAND 는 버린다`() {
        val json = """{"items":[{"chipKey":"latest","label":"최신","kind":"LATEST","value":null},
            {"chipKey":"b1","label":"레페토","kind":"BRAND","value":"Repetto"},
            {"chipKey":"b2","label":"빈","kind":"BRAND","value":" "},
            {"chipKey":"x","label":"이상","kind":"WHAT"}],"defaultKey":"b1"}"""
        val c = moshi.adapter(com.muyeon.network.dto.style.StyleChipsDto::class.java).fromJson(json)!!.toDomain()
        assertEquals(listOf("latest", "b1"), c.items.map { it.key })
        assertEquals("b1", c.defaultKey)
        assertEquals("Repetto", c.items[1].brand)
    }

    @Test fun `상대 스타일 페이지 머리`() {
        val json = """{"user":{"id":5,"name":"무연","profileImage":""},"postCount":3,"productCount":7,"isMe":false,"blockedByMe":true}"""
        val p = moshi.adapter(com.muyeon.network.dto.style.StyleUserPageDto::class.java).fromJson(json)!!.toDomain(5)
        assertEquals(5L, p.user.id); assertNull(p.user.image); assertEquals(7, p.productCount)
        assertTrue(p.blockedByMe); assertFalse(p.isMe)
    }

    @Test fun `태그 상품 — 주소 없는 줄은 버린다`() {
        val ok = """{"tagId":1,"postId":2,"brand":"레페토","brandLogo":null,"name":"랩스커트","url":"https://a.com/","productImage":null,"price":39000,"cover":"/api/uploads/view?key=c.jpg"}"""
        val a = moshi.adapter(com.muyeon.network.dto.style.StyleUserProductDto::class.java)
        val p = a.fromJson(ok)!!.toDomain()!!
        assertEquals(39000, p.price); assertEquals(1L, p.asTag().id)
        assertNull(a.fromJson("""{"tagId":1,"postId":2,"url":""}""")!!.toDomain())
    }

    @Test fun `태그 상품 한 쪽 — 착용샷·좌표·종류, 첫 쪽 categories`() {
        val json = """{"items":[{"tagId":41,"postId":12,"brand":"Capezio","name":"탱크 레오타드","url":"https://s.com/41","price":69000,"category":"LEOTARD",
            "cover":"/c.jpg","wearImage":"/w.jpg","wearImageWidth":1080,"wearImageHeight":1350,"x":0.42,"y":0.38},
            {"tagId":40,"postId":12,"url":"https://s.com/40","cover":"/c.jpg","x":1.5,"category":"???"}],
            "nextCursor":"abc","categories":[{"code":"LEOTARD","label":"레오타드","count":5},{"code":"bad-code","label":"x","count":1},{"code":"SWIM","label":"수영복","count":1},{"code":"SHOES","label":"슈즈","count":0}]}"""
        val page = moshi.adapter(com.muyeon.network.dto.style.StyleUserProductsDto::class.java).fromJson(json)!!.toDomain()
        assertEquals("abc", page.nextCursor)
        assertEquals(listOf("LEOTARD", "SWIM"), page.categories!!.map { it.code })
        val a = page.items[0]
        assertEquals("/w.jpg", a.previewImage); assertEquals("LEOTARD", a.category); assertEquals(0.42f to 0.38f, a.previewDot)
        val b = page.items[1]
        assertEquals("/c.jpg", b.previewImage); assertNull(b.x); assertNull(b.category); assertNull(b.previewDot)
        // 옛 서버 — categories 없음
        val old = moshi.adapter(com.muyeon.network.dto.style.StyleUserProductsDto::class.java).fromJson("""{"items":[],"nextCursor":null}""")!!.toDomain()
        assertNull(old.categories); assertNull(old.nextCursor)
    }

    // ── ★ 12-06 올리기 흐름 새 칸 ──

    @Test fun `새 칸 — 받기, 옛 서버면 null`() {
        val json = """{"id":1,"body":"b","title":" 연습복 ","genre":"BALLET","styles":["practice","x","stage"],"heightCm":172,"weightKg":78}"""
        val p = moshi.adapter(StylePostDto::class.java).fromJson(json)!!.toDomain()!!
        assertEquals("연습복", p.title)
        assertEquals("ballet", p.genre)
        assertEquals(listOf("practice", "stage"), p.styles)
        assertEquals("172cm/78kg", p.bodyLabel)
        val old = moshi.adapter(StylePostDto::class.java).fromJson("""{"id":2,"body":"b"}""")!!.toDomain()!!
        assertNull(old.title); assertNull(old.genre); assertTrue(old.styles.isEmpty()); assertNull(old.bodyLabel)
        val card = moshi.adapter(com.muyeon.network.dto.style.StyleCardDto::class.java).fromJson("""{"id":3,"heightCm":172}""")!!.toDomain()!!
        assertEquals("172cm", card.bodyLabel)
    }

    @Test fun `새 칸 — 보내기(빈 값은 빈 글자·빈 목록, 키·몸무게는 있을 때만)`() {
        val a = moshi.adapter(StylePostBody::class.java)
        val empty = a.toJson(StylePostBody.of(StyleDraft("b", emptyList())))
        assertTrue(empty.contains("\"title\":\"\""))
        assertTrue(empty.contains("\"genre\":\"\""))
        assertTrue(empty.contains("\"styles\":[]"))
        assertFalse(empty.contains("heightCm"))
        val full = a.toJson(StylePostBody.of(StyleDraft("b", emptyList(), title = " 제목 ", genre = "kpop", styles = listOf("daily"), heightCm = 172, weightKg = 78)))
        assertTrue(full.contains("\"title\":\"제목\""))
        assertTrue(full.contains("\"genre\":\"kpop\""))
        assertTrue(full.contains("\"heightCm\":172"))
        assertTrue(full.contains("\"weightKg\":78"))
    }

    @Test fun `카테고리 — 받기·보내기`() {
        val o = moshi.adapter(com.muyeon.network.dto.style.StyleComposeOptionsDto::class.java)
            .fromJson("""{"genres":[],"styles":[],"sections":[{"code":null,"label":"스타일"},{"code":"CLOTHING","label":"의류"}]}""")!!.toDomain()
        assertEquals(listOf("", "CLOTHING"), o.sections.map { it.code })
        val p = moshi.adapter(StylePostDto::class.java).fromJson("""{"id":1,"body":"b","section":"CLOTHING"}""")!!.toDomain()!!
        assertEquals("CLOTHING", p.section)
        assertTrue("CLOTHING" in p.categories)
        val a = moshi.adapter(StylePostBody::class.java)
        fun sent(s: String?) = a.toJson(StylePostBody.of(StyleDraft("b", emptyList(), section = s)))
        assertTrue(sent("CLOTHING").contains("\"section\":\"CLOTHING\""))
        assertTrue(sent("").contains("\"section\":\"\""))
        assertFalse(sent(null).contains("section"))
    }

    @Test fun `체형·목록 DTO`() {
        val b = moshi.adapter(com.muyeon.network.dto.style.StyleBodyDto::class.java).fromJson("""{"heightCm":172,"weightKg":999,"consent":true}""")!!.toDomain()
        assertEquals(172, b.heightCm); assertNull(b.weightKg); assertTrue(b.consent)
        val o = moshi.adapter(com.muyeon.network.dto.style.StyleComposeOptionsDto::class.java)
            .fromJson("""{"genres":[{"code":"ballet","label":"발레"},{"label":"x"}],"styles":[]}""")!!.toDomain()
        val clean = com.muyeon.domain.model.style.StyleComposeOptions.sanitize(o)
        assertEquals(1, clean.genres.size)
        assertEquals(9, clean.styles.size)
    }

    // ── ★ 12-10 종류 대분류·소분류 ──

    private val categoriesAdapter = moshi.adapter(com.muyeon.network.dto.style.StyleCategoriesDto::class.java)

    @Test fun `종류 목록 — groups 가 있으면 두 단계, 없으면 items 만`() {
        val t = categoriesAdapter.fromJson("""{"items":[{"code":"SHOES","label":"슈즈"}],"groups":[{"code":"SHOES","label":"슈즈","children":[{"code":"SHOES_POINTE","label":"토슈즈"}]},{"code":"HAT","label":null}]}""")!!.toDomain()
        assertEquals(com.muyeon.domain.model.style.StyleCategoryTree.Source.TWO_LEVEL, t.source)
        assertEquals("토슈즈", t.groups[0].children[0].label); assertEquals("", t.groups[1].label)
        val old = categoriesAdapter.fromJson("""{"items":[{"code":"LEOTARD","label":"레오타드"},{"code":"HAT","label":"모자"}]}""")!!.toDomain()
        assertEquals(com.muyeon.domain.model.style.StyleCategoryTree.Source.FLAT, old.source)
        assertEquals(listOf("LEOTARD", "HAT"), old.groups.map { it.code })
    }

    @Test fun `태그 읽기 — categoryCode 먼저, 없으면 category, 모르는 코드도 지킨다`() {
        val a = moshi.adapter(com.muyeon.network.dto.style.StyleTagDto::class.java)
        fun read(x: String) = a.fromJson("""{"id":1,"url":"https://a.com"$x}""")!!.toDomain()!!.category
        assertEquals("SHOES_POINTE", read(""","category":"SHOES","categoryCode":"SHOES_POINTE""""))
        assertEquals("SHOES", read(""","category":"SHOES""""))
        assertEquals("SHOES", read(""","category":"SHOES","categoryCode":null"""))
        assertEquals("SWIM_X1", read(""","category":"SWIM","categoryCode":"SWIM_X1""""))
        assertNull(read(""","category":"이상""""))
    }

    private fun sent(category: String?, code: Boolean): String {
        val tag = StyleTag(null, "n", null, "https://a.com", 0.5f, 0.5f, category = category)
        return moshi.adapter(StylePostBody::class.java).toJson(StylePostBody.of(StyleDraft("b", listOf(StyleImage(StylePhoto("/u", 1, 1), listOf(tag))), sendCategoryCode = code)))
    }

    @Test fun `태그 보내기 — 새 서버는 두 칸, 지운 종류는 null 로 또렷이`() {
        sent("SHOES_POINTE", true).let { assertTrue(it, it.contains("\"category\":\"SHOES\"") && it.contains("\"categoryCode\":\"SHOES_POINTE\"")) }
        sent(null, true).let { assertTrue(it, it.contains("\"category\":null") && it.contains("\"categoryCode\":null")) }
        assertFalse(sent("SHOES", true).contains("twoLevel"))
    }

    @Test fun `태그 보내기 — 예전 서버는 category 만`() {
        sent("SHOES", false).let { assertTrue(it, it.contains("\"category\":\"SHOES\"")); assertFalse(it, it.contains("categoryCode")) }
        sent(null, false).let { assertFalse(it, it.contains("categor")) }
    }

    /** ★ 12-18 POST /style/posts 응답 reward — 서버 금액 그대로 · 0P · null 은 없음. */
    @Test fun `올리기 응답 — reward`() {
        val adapter = moshi.adapter(StylePostDto::class.java)
        val got = adapter.fromJson("""{"id":77,"body":"b","reward":{"points":500,"code":"style_post","waitingUntil":"2026-12-25T00:00:00.000Z"}}""")!!.toDomain()!!
        assertEquals(500L, got.reward?.points)
        assertEquals("style_post", got.reward?.code)
        assertEquals("2026-12-25T00:00:00.000Z", got.reward?.waitingUntil)
        assertNull(adapter.fromJson("""{"id":77,"body":"b","reward":null}""")!!.toDomain()!!.reward)
        assertNull(adapter.fromJson("""{"id":77,"body":"b","reward":{"points":0,"code":"style_post"}}""")!!.toDomain()!!.reward)
        assertNull(adapter.fromJson("""{"id":77,"body":"b"}""")!!.toDomain()!!.reward)
    }
}
