package com.muyeon.app.ui.lesson

import com.muyeon.app.ui.blocks.ContentBlocks
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 12-17 레슨 쓰기 임시 저장 — 예전 대표 사진(images)은 블록 맨 앞 사진으로 옮긴다, 보내는 images = 블록 사진 순서. */
class LessonWizardDraftCodecTest {
    @Test fun 예전_임시저장_대표사진은_블록_앞으로() {
        val old = LessonWizardDraft(title = "t", images = listOf("https://x/c.jpg"),
            blocks = listOf(ContentBlocks.text("소개"), ContentBlocks.image("https://x/1.jpg"), ContentBlocks.text("")))
        val (back, step) = LessonWizardDraftCodec.decode(LessonWizardDraftCodec.encode(old, 1))!!
        assertEquals(1, step)
        assertTrue(back.images.isEmpty())
        assertEquals(listOf("https://x/c.jpg", "https://x/1.jpg"), ContentBlocks.imageUrls(back.blocks))
        val sent = back.toPayload().getJSONArray("images")
        assertEquals(listOf("https://x/c.jpg", "https://x/1.jpg"), (0 until sent.length()).map { sent.getString(it) })
        assertEquals(2, (back.toPayload().get("contentBlocks") as JSONArray).let { a -> (0 until a.length()).count { a.getJSONObject(it).getString("type") == "image" } })
    }
}
