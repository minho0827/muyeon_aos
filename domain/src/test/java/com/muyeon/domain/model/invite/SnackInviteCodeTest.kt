package com.muyeon.domain.model.invite

import com.muyeon.domain.common.KeyValueStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-08 친구 초대 코드 — 모양 검사 · 30일 만료 · 링크 경로 · 설치 referrer(inv) · 보관소. */
class SnackInviteCodeTest {
    private class MapStore : KeyValueStore {
        val m = mutableMapOf<String, String>()
        override fun getString(key: String) = m[key]
        override fun putString(key: String, value: String?) { if (value == null) m.remove(key) else m[key] = value }
    }

    private val day = 24L * 60 * 60 * 1000

    @Test fun `코드 모양 — 대문자·숫자 6자리, 0·O·1·I·L 없음`() {
        assertEquals("AB3DEF", SnackInviteCodeRules.normalize("AB3DEF"))
        assertEquals("AB3DEF", SnackInviteCodeRules.normalize(" ab3def "))
        assertNull(SnackInviteCodeRules.normalize("AB3DE"))      // 5자리
        assertNull(SnackInviteCodeRules.normalize("AB3DEFG"))    // 7자리
        assertNull(SnackInviteCodeRules.normalize("AB0DEF"))     // 0
        assertNull(SnackInviteCodeRules.normalize("ABODEF"))     // O
        assertNull(SnackInviteCodeRules.normalize("AB1DEF"))     // 1
        assertNull(SnackInviteCodeRules.normalize("ABIDEF"))     // I
        assertNull(SnackInviteCodeRules.normalize("ABLDEF"))     // L
        assertNull(SnackInviteCodeRules.normalize("AB-DEF"))
        assertNull(SnackInviteCodeRules.normalize(""))
        assertNull(SnackInviteCodeRules.normalize(null))
        assertTrue(SnackInviteCodeRules.isValid("Z9Z9Z9"))
        assertFalse(SnackInviteCodeRules.isValid("가나다라마바"))
    }

    @Test fun `30일 만료`() {
        val t = 1_000_000_000_000L
        assertFalse(SnackInviteCodeRules.isExpired(t, t))
        assertFalse(SnackInviteCodeRules.isExpired(t, t + 30 * day - 1))
        assertTrue(SnackInviteCodeRules.isExpired(t, t + 30 * day))
        assertTrue(SnackInviteCodeRules.isExpired(t, t - 1)) // 시계가 뒤로 감
    }

    @Test fun `링크 경로 → 코드`() {
        assertEquals("AB3DEF", SnackInviteCodeRules.codeFromPath("/snack/AB3DEF"))
        assertEquals("AB3DEF", SnackInviteCodeRules.codeFromPath("/snack/AB3DEF/"))
        assertEquals("AB3DEF", SnackInviteCodeRules.codeFromPath("/app/snack/AB3DEF"))
        assertNull(SnackInviteCodeRules.codeFromPath("/snack/AB0DEF"))
        assertNull(SnackInviteCodeRules.codeFromPath("/snack/"))
        assertNull(SnackInviteCodeRules.codeFromPath("/snack/AB3DEF/x"))
        assertNull(SnackInviteCodeRules.codeFromPath("/style/snack/AB3DEF"))
        assertNull("친구 초대 링크는 받지 않는다", SnackInviteCodeRules.codeFromPath("/i/AB3DEF"))
        assertNull(SnackInviteCodeRules.codeFromPath(null))
    }

    @Test fun `설치 referrer 의 inv`() {
        assertEquals("AB3DEF", SnackInviteCodeRules.codeFromReferrer("aid=x-1&utm_source=web&sinv=AB3DEF"))
        assertEquals("AB3DEF", SnackInviteCodeRules.codeFromReferrer("sinv=ab3def&aid=1"))
        assertEquals("AB3DEF", SnackInviteCodeRules.codeFromReferrer("aid=1&sinv=%41B3DEF")) // 인코딩
        assertNull(SnackInviteCodeRules.codeFromReferrer("aid=1&utm_source=web"))
        assertNull(SnackInviteCodeRules.codeFromReferrer("sinv=AB0DEF"))
        assertNull(SnackInviteCodeRules.codeFromReferrer("sinv="))
        assertNull(SnackInviteCodeRules.codeFromReferrer("utm_source=google-play&utm_medium=organic"))
        assertNull(SnackInviteCodeRules.codeFromReferrer(""))
        assertNull("친구 초대 코드는 받지 않는다", SnackInviteCodeRules.codeFromReferrer("inv=AB3DEF"))
        assertNull(InviteCodeRules.codeFromReferrer("sinv=AB3DEF"))
        assertNull(SnackInviteCodeRules.codeFromReferrer(null))
        assertNull(SnackInviteCodeRules.codeFromReferrer("sinv=%ZZ"))
    }

    @Test fun `보관소 — 덮어쓰기 · referrer 는 기존 유지 · 30일 지나면 지움`() {
        var now = 1_000_000_000_000L
        val kv = MapStore()
        val store = SnackInviteCodeStore(kv) { now }
        assertNull(store.pending())
        assertFalse(store.save("AB0DEF", SnackInviteSource.APP_LINK))
        assertNull(store.pending())

        assertTrue(store.save("AB3DEF", SnackInviteSource.APP_LINK))
        assertEquals(PendingSnackInvite("AB3DEF", SnackInviteSource.APP_LINK, now), store.pending())

        // 설치 referrer 는 이미 있으면 덮지 않는다.
        assertFalse(store.save("XYZ234", SnackInviteSource.AOS_REFERRER, overwrite = false))
        assertEquals("AB3DEF", store.pending()?.code)

        // 새 링크는 덮어쓴다.
        now += day
        assertTrue(store.save("XYZ234", SnackInviteSource.APP_LINK))
        assertEquals(PendingSnackInvite("XYZ234", SnackInviteSource.APP_LINK, now), store.pending())

        now += 30 * day
        assertNull(store.pending())
        assertNull(kv.getString(SnackInviteCodeStore.KEY))

        // 만료 뒤에는 referrer 도 보관된다.
        assertTrue(store.save("XYZ234", SnackInviteSource.AOS_REFERRER, overwrite = false))
        store.clear()
        assertNull(store.pending())
    }

    @Test fun `깨진 저장값은 지움`() {
        val kv = MapStore().apply { putString(SnackInviteCodeStore.KEY, "garbage") }
        assertNull(SnackInviteCodeStore(kv).pending())
        assertNull(kv.getString(SnackInviteCodeStore.KEY))
        assertNull(SnackInviteCodeRules.decode("AB3DEF|WEB_LINK|1"))
        assertNull(SnackInviteCodeRules.decode("AB3DEF|APP_LINK|x"))
    }
}
