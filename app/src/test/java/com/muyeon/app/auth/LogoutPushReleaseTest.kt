package com.muyeon.app.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-07 로그아웃: 서버 토큰 지우기 요청을 먼저 걸고, 실패해도 로컬 토큰은 꼭 지운다. */
class LogoutPushReleaseTest {
    @Test fun release_isCalledBeforeLocalClear() {
        val calls = mutableListOf<String>()
        LogoutPushRelease.run(true, "tok", release = { calls += "release:$it" }) { calls += "clearLocal" }
        assertEquals(listOf("release:tok", "clearLocal"), calls)
    }

    @Test fun releaseFailure_doesNotBlockLogout() {
        var cleared = false
        LogoutPushRelease.run(true, "tok", release = { throw RuntimeException("network off") }) { cleared = true }
        assertTrue(cleared)
    }

    @Test fun notLoggedIn_skipsRelease_butClears() {
        val calls = mutableListOf<String>()
        LogoutPushRelease.run(false, "tok", release = { calls += "release" }) { calls += "clearLocal" }
        assertEquals(listOf("clearLocal"), calls)
    }

    @Test fun unusableCachedToken_passesNull_soReleaseRefetches() {
        val got = mutableListOf<String?>()
        LogoutPushRelease.run(true, "unknown", release = { got += it }) {}
        LogoutPushRelease.run(true, "  ", release = { got += it }) {}
        LogoutPushRelease.run(true, null, release = { got += it }) {}
        assertEquals(listOf<String?>(null, null, null), got)
    }
}
