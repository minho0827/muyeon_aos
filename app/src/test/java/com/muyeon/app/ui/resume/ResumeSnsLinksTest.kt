package com.muyeon.app.ui.resume

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResumeSnsLinksTest {
    @Test fun `저장 값은 공백을 지우고 빈 줄을 빼고 5개까지`() {
        val raw = listOf("  https://instagram.com/a ", "", "   ", "https://b.com", "c", "d", "e", "f")
        assertEquals(listOf("https://instagram.com/a", "https://b.com", "c", "d", "e"), cleanSnsLinks(raw))
    }

    @Test fun `상세에는 http(s) 링크만`() {
        val links = listOf("instagram.com/a", "https://instagram.com/a", "HTTP://x.com", "javascript:alert(1)", "https://instagram.com/a")
        assertEquals(listOf("https://instagram.com/a", "HTTP://x.com"), openableSnsLinks(links))
        assertEquals(emptyList<String>(), openableSnsLinks(null))
    }

    @Test fun `링크 표시 글은 앞뒤를 덜어 낸다`() {
        assertEquals("instagram.com/abc", snsLinkLabel("https://www.instagram.com/abc/"))
        assertEquals("youtube.com/@me", snsLinkLabel("http://youtube.com/@me"))
    }

    @Test fun `공개 범위 키는 서버 키만 — 연락처 없음, SNS 있음`() {
        val keys = FieldVisibilityFlags.KEYS.map { it.first }
        assertFalse("contact" in keys)
        assertTrue("sns" in keys)
        assertEquals(
            setOf("photo", "name", "oneLiner", "fields", "region", "lessonTime", "career", "education",
                "certificate", "performance", "award", "sns", "body"),
            keys.toSet(),
        )
        // 서버가 보낸 contact 값은 읽지도, 다시 보내지도 않는다.
        val f = FieldVisibilityFlags.from(JSONObject("""{"sns":false,"contact":false}"""))
        assertFalse(f.isOn("sns"))
        assertFalse(f.toJson().has("contact"))
    }

    @Test fun `이력서 sns 는 data sns 배열로 저장된다`() {
        val json = ResumeData(sns = listOf("https://instagram.com/a")).toJson()
        assertEquals("https://instagram.com/a", json.getJSONArray("sns").getString(0))
    }
}
