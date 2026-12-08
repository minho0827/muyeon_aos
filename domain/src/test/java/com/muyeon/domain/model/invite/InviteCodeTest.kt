package com.muyeon.domain.model.invite

import com.muyeon.domain.common.KeyValueStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-08 친구 초대 코드 — 모양 검사 · 30일 만료 · 링크 경로 · 설치 referrer(inv) · 보관소. */
class InviteCodeTest {
    private class MapStore : KeyValueStore {
        val m = mutableMapOf<String, String>()
        override fun getString(key: String) = m[key]
        override fun putString(key: String, value: String?) { if (value == null) m.remove(key) else m[key] = value }
    }

    private val day = 24L * 60 * 60 * 1000

    @Test fun `코드 모양 — 대문자·숫자 6자리, 0·O·1·I·L 없음`() {
        assertEquals("AB3DEF", InviteCodeRules.normalize("AB3DEF"))
        assertEquals("AB3DEF", InviteCodeRules.normalize(" ab3def "))
        assertNull(InviteCodeRules.normalize("AB3DE"))      // 5자리
        assertNull(InviteCodeRules.normalize("AB3DEFG"))    // 7자리
        assertNull(InviteCodeRules.normalize("AB0DEF"))     // 0
        assertNull(InviteCodeRules.normalize("ABODEF"))     // O
        assertNull(InviteCodeRules.normalize("AB1DEF"))     // 1
        assertNull(InviteCodeRules.normalize("ABIDEF"))     // I
        assertNull(InviteCodeRules.normalize("ABLDEF"))     // L
        assertNull(InviteCodeRules.normalize("AB-DEF"))
        assertNull(InviteCodeRules.normalize(""))
        assertNull(InviteCodeRules.normalize(null))
        assertTrue(InviteCodeRules.isValid("Z9Z9Z9"))
        assertFalse(InviteCodeRules.isValid("가나다라마바"))
    }

    @Test fun `30일 만료`() {
        val t = 1_000_000_000_000L
        assertFalse(InviteCodeRules.isExpired(t, t))
        assertFalse(InviteCodeRules.isExpired(t, t + 30 * day - 1))
        assertTrue(InviteCodeRules.isExpired(t, t + 30 * day))
        assertTrue(InviteCodeRules.isExpired(t, t - 1)) // 시계가 뒤로 감
    }

    @Test fun `링크 경로 → 코드`() {
        assertEquals("AB3DEF", InviteCodeRules.codeFromPath("/i/AB3DEF"))
        assertEquals("AB3DEF", InviteCodeRules.codeFromPath("/i/AB3DEF/"))
        assertEquals("AB3DEF", InviteCodeRules.codeFromPath("/app/i/AB3DEF"))
        assertNull(InviteCodeRules.codeFromPath("/i/AB0DEF"))
        assertNull(InviteCodeRules.codeFromPath("/i/"))
        assertNull(InviteCodeRules.codeFromPath("/i/AB3DEF/x"))
        assertNull(InviteCodeRules.codeFromPath("/style/i/AB3DEF"))
        assertNull(InviteCodeRules.codeFromPath(null))
    }

    @Test fun `설치 referrer 의 inv`() {
        assertEquals("AB3DEF", InviteCodeRules.codeFromReferrer("aid=x-1&utm_source=web&inv=AB3DEF"))
        assertEquals("AB3DEF", InviteCodeRules.codeFromReferrer("inv=ab3def&aid=1"))
        assertEquals("AB3DEF", InviteCodeRules.codeFromReferrer("aid=1&inv=%41B3DEF")) // 인코딩
        assertNull(InviteCodeRules.codeFromReferrer("aid=1&utm_source=web"))
        assertNull(InviteCodeRules.codeFromReferrer("inv=AB0DEF"))
        assertNull(InviteCodeRules.codeFromReferrer("inv="))
        assertNull(InviteCodeRules.codeFromReferrer("utm_source=google-play&utm_medium=organic"))
        assertNull(InviteCodeRules.codeFromReferrer(""))
        assertNull(InviteCodeRules.codeFromReferrer(null))
        assertNull(InviteCodeRules.codeFromReferrer("inv=%ZZ"))
    }

    @Test fun `보관소 — 덮어쓰기 · referrer 는 기존 유지 · 30일 지나면 지움`() {
        var now = 1_000_000_000_000L
        val kv = MapStore()
        val store = InviteCodeStore(kv) { now }
        assertNull(store.pending())
        assertFalse(store.save("AB0DEF", InviteSource.APP_LINK))
        assertNull(store.pending())

        assertTrue(store.save("AB3DEF", InviteSource.APP_LINK))
        assertEquals(PendingInvite("AB3DEF", InviteSource.APP_LINK, now), store.pending())

        // 설치 referrer 는 이미 있으면 덮지 않는다.
        assertFalse(store.save("XYZ234", InviteSource.AOS_REFERRER, overwrite = false))
        assertEquals("AB3DEF", store.pending()?.code)

        // 새 링크는 덮어쓴다.
        now += day
        assertTrue(store.save("XYZ234", InviteSource.APP_LINK))
        assertEquals(PendingInvite("XYZ234", InviteSource.APP_LINK, now), store.pending())

        now += 30 * day
        assertNull(store.pending())
        assertNull(kv.getString(InviteCodeStore.KEY))

        // 만료 뒤에는 referrer 도 보관된다.
        assertTrue(store.save("XYZ234", InviteSource.AOS_REFERRER, overwrite = false))
        store.clear()
        assertNull(store.pending())
    }

    @Test fun `깨진 저장값은 지움`() {
        val kv = MapStore().apply { putString(InviteCodeStore.KEY, "garbage") }
        assertNull(InviteCodeStore(kv).pending())
        assertNull(kv.getString(InviteCodeStore.KEY))
        assertNull(InviteCodeRules.decode("AB3DEF|WEB_LINK|1"))
        assertNull(InviteCodeRules.decode("AB3DEF|APP_LINK|x"))
    }
}
