package com.muyeon.domain.model.style

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-06 스타일 올리기 흐름 — 유형·스타일 코드 · 체형 이름표·검사 · 제목 · 해시태그. */
class StyleComposeTest {
    @Test fun 체형_이름표() {
        assertEquals("172cm/78kg", StyleBody.label(172, 78))
        assertEquals("172cm", StyleBody.label(172, null))
        assertEquals("78kg", StyleBody.label(null, 78))
        assertNull(StyleBody.label(null, null))
        // 범위 밖 값은 보이지 않는다
        assertEquals("78kg", StyleBody.label(10, 78))
        assertNull(StyleBody.label(300, 500))
    }

    @Test fun 체형_칸_검사() {
        assertEquals("172", StyleBody.cleanInput("0172cm9"))
        assertTrue(StyleBody.heightValid(""))
        assertFalse(StyleBody.heightValid("17"))
        assertTrue(StyleBody.heightValid("30"))
        assertTrue(StyleBody.heightValid("250"))
        assertFalse(StyleBody.heightValid("251"))
        assertFalse(StyleBody.weightValid("19"))
        assertTrue(StyleBody.weightValid("300"))
        assertFalse(StyleBody.canSave("", "", true))
        assertFalse(StyleBody.canSave("17", "65", true))
        assertTrue(StyleBody.canSave("172", "", true))
        // 키는 꼭, 동의도 꼭
        assertFalse(StyleBody.canSave("", "65", true))
        assertFalse(StyleBody.canSave("172", "78", false))
        assertFalse(StyleBody.canSave("172", "19", true))
        assertTrue(StyleBody.canSave("172", "78", true))
    }

    @Test fun 목록_정리_못받으면_기본() {
        assertEquals(StyleComposeOptions.DEFAULT, StyleComposeOptions.sanitize(null))
        val got = StyleComposeOptions.sanitize(
            StyleComposeOptions(
                listOf(StyleComposeOption("BALLET", " 발레 "), StyleComposeOption("unknown", "x"), StyleComposeOption("ballet", "dup")),
                emptyList(),
            ),
        )
        assertEquals(listOf(StyleComposeOption("ballet", "발레")), got.genres)
        assertEquals(StyleComposeOptions.DEFAULT.styles, got.styles)
        assertEquals(7, StyleComposeOptions.DEFAULT.genres.size)
        assertEquals(9, StyleComposeOptions.DEFAULT.styles.size)
    }

    @Test fun 카테고리_서버_이름과_순서_그대로() {
        val got = StyleComposeOptions.sanitize(StyleComposeOptions(emptyList(), emptyList(), listOf(
            StyleComposeOption("", "스타일"), StyleComposeOption("CLOTHING", " 의류 "), StyleComposeOption("CLOTHING", "겹침"),
            StyleComposeOption("SHOES_BOARD", "슈즈"), StyleComposeOption("a-b", "모양 틀림"), StyleComposeOption("NONAME", ""),
        )))
        assertEquals(listOf(StyleComposeOption("", "스타일"), StyleComposeOption("CLOTHING", "의류"), StyleComposeOption("SHOES_BOARD", "슈즈")), got.sections)
        assertTrue(got.showsSections)
        assertFalse(got.copy(sections = got.sections.take(1)).showsSections)
        assertFalse(StyleComposeOptions.DEFAULT.showsSections)
    }

    @Test fun 스타일_고르기_최대5() {
        var cur = emptyList<String>()
        listOf("practice", "stage", "daily", "minimal", "colorful").forEach { cur = StyleComposeOptions.toggleStyle(cur, it).first }
        assertEquals(5, cur.size)
        val (same, ok) = StyleComposeOptions.toggleStyle(cur, "classic")
        assertFalse(ok)
        assertEquals(cur, same)
        assertEquals(listOf("practice", "daily", "minimal", "colorful"), StyleComposeOptions.toggleStyle(cur, "stage").first)
        assertEquals(listOf("stage", "daily"), StyleComposeOptions.normalizeStyles(listOf("STAGE", "x", "daily", "stage")))
    }

    @Test fun 제목_40자() {
        assertNull(cleanStyleTitle("   "))
        assertEquals("안녕", cleanStyleTitle(" 안녕 "))
        assertEquals(40, StyleLimits.TITLE_MAX)
        assertEquals("가".repeat(40), cleanStyleTitle("가".repeat(45)))
        // 이모지도 1자
        val emoji = "😀".repeat(41)
        assertEquals(40, limitStyleTitle(emoji).codePointCount(0, limitStyleTitle(emoji).length))
    }

    @Test fun 제목_줄바꿈은_빈칸_하나로() {
        assertEquals("가 나 다", joinStyleTitleLines("가\n나\r\n\r\n 다"))
        assertEquals("가 나", joinStyleTitleLines("가 \u2028 나"))
        assertEquals("가  나 ", joinStyleTitleLines("가  나 ")) // 줄바꿈이 없으면 그대로
        assertEquals("가 나", cleanStyleTitle("\n가\n나\n"))
        // 빈칸으로 바꾼 뒤 40자
        assertEquals(40, limitStyleTitle(joinStyleTitleLines("가".repeat(30) + "\n" + "나".repeat(30))).length)
    }

    @Test fun 제목_확인키_알아보기() {
        assertTrue(isStyleTitleEnter("가나", "가나\n"))
        assertTrue(isStyleTitleEnter("가나", "가\n나"))
        assertTrue(isStyleTitleEnter("", "\n"))
        assertFalse(isStyleTitleEnter("가나", "가나다"))
        assertFalse(isStyleTitleEnter("가나", "가나\n다")) // 붙여넣기
        assertFalse(isStyleTitleEnter("가나", "가\n다"))
    }

    @Test fun 해시태그_붙이기() {
        assertEquals("#레오타드 ", appendStyleHashtag("", "레오타드"))
        assertEquals("오늘 #보부상백 ", appendStyleHashtag("오늘", "보부 상백"))
        assertEquals("오늘 #a ", appendStyleHashtag("오늘 ", "#a"))
        assertEquals("x".repeat(10), appendStyleHashtag("x".repeat(10), "길다", max = 12))
    }

    @Test fun 글_이름표() {
        val p = StylePost(1, "", emptyList(), 0, 0, false, false, true, null, StyleAuthor(1, null, null), null, null,
            title = "t", heightCm = 172, weightKg = 78)
        assertEquals("172cm/78kg", p.bodyLabel)
        assertEquals("172cm/78kg", p.toCard().bodyLabel)
        assertEquals("t", p.toCard().title)
    }
}
