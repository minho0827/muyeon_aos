package com.muyeon.app.ui.entitlement

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-16 GET /me/entitlements 읽기 — 빈 항목 `{}` 은 모름(막지 않음), -1 = 무제한. */
class EntitlementSnapshotTest {
    private val body = """
        {"tier":null,"audience":"LIMITED",
         "items":{
           "LESSON_REQUEST":{"metric":"LESSON_REQUEST","allowed":true,"reason":"OK","period":"MONTH","limit":3,"used":1,"remaining":2},
           "LESSON_REQUEST_BROADCAST":{"metric":"LESSON_REQUEST_BROADCAST","allowed":false,"reason":"MEMBERSHIP_ONLY","period":"MONTH","limit":3,"used":1,"remaining":0},
           "POSTING_JOB":{"allowed":true,"reason":"OK","period":"OPEN","limit":-1,"used":2,"remaining":-1},
           "POSTING_SUB":{}
         },
         "paths":{"membership":"/myMembership","teachers":"/teachers"}}
    """.trimIndent()

    @Test fun `읽기`() {
        val s = EntitlementSnapshot.parse(body)
        assertNull(s.tier)
        assertEquals("LIMITED", s.audience)
        assertEquals(2, s.item("LESSON_REQUEST")?.remaining)
        assertEquals("MEMBERSHIP_ONLY", s.item("LESSON_REQUEST_BROADCAST")?.reason)
        assertEquals("metric 이 빠지면 키로", "POSTING_JOB", s.item("POSTING_JOB")?.metric)
        assertTrue(s.item("POSTING_JOB")!!.unlimited)
        assertNull("빈 항목은 모름", s.item("POSTING_SUB"))
        assertEquals("/teachers", s.paths["teachers"])
    }

    @Test fun `남은 횟수 — 무제한·모름이면 null`() {
        val s = EntitlementSnapshot.parse(body)
        assertEquals(2, s.remaining("LESSON_REQUEST"))
        assertEquals(0, s.remaining("LESSON_REQUEST_BROADCAST"))
        assertNull(s.remaining("POSTING_JOB"))
        assertNull(s.remaining("AI_TEXT"))
    }

    @Test fun `빈 본문·멤버 등급`() {
        val empty = EntitlementSnapshot.parse("")
        assertTrue(empty.items.isEmpty())
        assertEquals("BASIC", EntitlementSnapshot.parse("""{"tier":"BASIC","audience":"GENERAL","items":{}}""").tier)
    }
}
