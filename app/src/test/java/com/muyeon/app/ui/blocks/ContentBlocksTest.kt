package com.muyeon.app.ui.blocks

import com.muyeon.app.ui.blocks.ContentBlock.Image
import com.muyeon.app.ui.blocks.ContentBlock.Text
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-17 글 · 사진 블록 규칙(사진 넣는 자리 · 합치기 · 서버 형식 · AI 붙여넣기 순서). */
class ContentBlocksTest {
    private fun kinds(b: List<ContentBlock>) = b.joinToString(",") { if (it is Text) "t" else "i" }

    @Test fun 사진은_커서_글_바로_뒤에_넣고_그_아래_빈_글로_커서() {
        val a = ContentBlocks.text("첫 글")
        val b = ContentBlocks.text("둘째 글")
        // 뒤가 글이 있는 칸이면 빈 칸을 새로 넣는다(PACERA)
        val r = ContentBlocks.insertImages(listOf(a, b), a.id, listOf("content://1", "content://2"))
        assertEquals("t,i,i,t,t", kinds(r.blocks))
        assertEquals(r.blocks[3].id, r.focusId)
        assertEquals("", (r.blocks[3] as Text).value)
        // 뒤가 빈 칸이면 그 칸을 쓴다
        val empty = ContentBlocks.text("")
        val r1 = ContentBlocks.insertImages(listOf(a, empty), a.id, listOf("content://1"))
        assertEquals("t,i,t", kinds(r1.blocks))
        assertEquals(empty.id, r1.focusId)
        val r2 = ContentBlocks.insertImages(listOf(a), a.id, listOf("content://1"))
        assertEquals("t,i,t", kinds(r2.blocks))
        assertEquals(r2.blocks.last().id, r2.focusId)
    }

    @Test fun 커서가_없으면_맨_끝에_넣는다() {
        val start = listOf(ContentBlocks.text("a"), ContentBlocks.image("https://x/1.jpg"), ContentBlocks.text("b"))
        val r = ContentBlocks.insertImages(start, null, listOf("content://9"))
        assertEquals("t,i,t,i,t", kinds(r.blocks))
    }

    @Test fun 사진은_10장까지_자른다() {
        val start = listOf(ContentBlocks.text("a"))
        val r = ContentBlocks.insertImages(start, null, (1..12).map { "content://$it" })
        assertEquals(10, ContentBlocks.imageCount(r.blocks))
        assertTrue(r.clipped)
        val r2 = ContentBlocks.insertImages(r.blocks, null, listOf("content://x"))
        assertEquals(10, ContentBlocks.imageCount(r2.blocks))
        assertTrue(r2.clipped)
        assertTrue(r2.added.isEmpty())
    }

    @Test fun 사진을_지우면_빈_글_칸만_접고_쓴_글은_그대로() {
        val img = ContentBlocks.image("https://x/1.jpg")
        val list = listOf(ContentBlocks.text("위"), img, ContentBlocks.text("아래"))
        val out = ContentBlocks.remove(list, img.id)
        assertEquals("t,t", kinds(out))
        assertEquals("위", (out[0] as Text).value)
        val img2 = ContentBlocks.image("https://x/2.jpg")
        val out2 = ContentBlocks.remove(listOf(ContentBlocks.text("a"), ContentBlocks.text(""), img2, ContentBlocks.text("")), img2.id)
        assertEquals("t,t", kinds(out2))
    }

    @Test fun 서버_형식은_빈_글을_빼고_사진은_주소만() {
        val local = ContentBlocks.image("content://media/1")
        val list = listOf(ContentBlocks.text("소개"), local, ContentBlocks.text(""), ContentBlocks.image("https://muyeon.co.kr/api/uploads/view?key=a"))
        assertNull(ContentBlocks.toServer(list)) // 올리지 않은 사진이 있으면 보내지 않는다
        val arr = ContentBlocks.toServer(list, mapOf(local.id to "https://muyeon.co.kr/api/uploads/view?key=b"))!!
        assertEquals(3, arr.length())
        assertEquals("text", arr.getJSONObject(0).getString("type"))
        assertEquals("https://muyeon.co.kr/api/uploads/view?key=b", arr.getJSONObject(1).getString("url"))
    }

    @Test fun 서버_응답은_너그럽게_읽고_고칠_때는_끝에_빈_글() {
        val raw = JSONArray("""[{"type":"text","text":"a"},{"type":"video","url":"x"},{"type":"image","url":"https://x/1.jpg"}]""")
        val read = ContentBlocks.fromServer(raw)!!
        assertEquals("t,i", kinds(read))
        assertEquals("t,i,t", kinds(ContentBlocks.forEditing(read, null, null)))
        assertNull(ContentBlocks.fromServer(null))
        assertNull(ContentBlocks.fromServer(JSONArray()))
    }

    @Test fun 블록이_없는_예전_글은_소개_다음_상세_이미지() {
        val b = ContentBlocks.forEditing(null, "예전 소개", listOf("https://x/1.jpg", "https://x/2.jpg"))
        assertEquals("t,i,i,t", kinds(b))
        assertEquals("예전 소개", (b[0] as Text).value)
        assertEquals("t", kinds(ContentBlocks.forEditing(null, "글만", null)))
    }

    @Test fun 예전_칸은_글을_빈_줄로_잇고_사진_주소만() {
        val b = listOf(ContentBlocks.text("a"), ContentBlocks.image("https://x/1.jpg"), ContentBlocks.text(" b "), ContentBlocks.image("content://2"))
        assertEquals("a\n\nb", ContentBlocks.bodyText(b))
        assertEquals(listOf("https://x/1.jpg"), ContentBlocks.imageUrls(b))
        assertFalse(ContentBlocks.hasContent(ContentBlocks.empty()))
    }

    @Test fun AI_붙여넣기_순서() {
        val plan = ContentBlocks.aiPlan(listOf("소개", "이런 분께", "커리큘럼", "준비물"), (1..5).map { "content://$it" })
        assertEquals("t,i,t,i,t,i,t,i,i,t", kinds(plan))
        assertEquals("content://1", (plan[1] as Image).source)
        assertEquals("", (plan.last() as Text).value)
        // 빈 글은 건너뛰되 사진 자리는 그대로
        assertEquals("t,i,i,t", kinds(ContentBlocks.aiPlan(listOf("소개", ""), listOf("content://1", "content://2"))))
        // 사진이 2장이면 커리큘럼 · 준비물은 한 칸(빈 줄로 이음), 끝이 글이면 그 칸에 이어 쓴다
        val two = ContentBlocks.aiPlan(listOf("소개", "이런 분께", "커리큘럼", "준비물"), listOf("content://1", "content://2"))
        assertEquals("t,i,t,i,t", kinds(two))
        assertEquals("커리큘럼\n\n준비물", (two.last() as Text).value)
    }

    @Test fun 임시_저장_형식은_앨범_주소까지_그대로() {
        val b = listOf(ContentBlocks.text("a"), ContentBlocks.image("content://1"), ContentBlocks.image("https://x/1.jpg"))
        val back = ContentBlocks.decodeString(ContentBlocks.encodeString(b))
        assertEquals(b, back)
    }

    @Test fun 대표사진은_블록_맨앞_사진으로_빠짐없이() {
        val legacy = ContentBlocks.withCovers(null, "소개", listOf("https://x/c.jpg", "https://x/d1.jpg"), listOf("https://x/d1.jpg", "https://x/d2.jpg"))
        assertEquals(listOf("text", "image", "image", "image", "text"), legacy.map { if (it is ContentBlock.Text) "text" else "image" })
        assertEquals(listOf("https://x/c.jpg", "https://x/d1.jpg", "https://x/d2.jpg"), ContentBlocks.imageUrls(legacy))
        val server = listOf(ContentBlock.Text("a1", "a"), ContentBlock.Image("i1", "https://x/1.jpg", null), ContentBlock.Text("b1", "b"))
        val with = ContentBlocks.withCovers(server, null, listOf("https://x/c.jpg", "https://x/1.jpg"), null)
        assertEquals(listOf("https://x/c.jpg", "https://x/1.jpg"), ContentBlocks.imageUrls(with))
        assertEquals(server.map { it.id }, ContentBlocks.withCovers(server, null, listOf("https://x/1.jpg"), null).map { it.id })
    }
}
