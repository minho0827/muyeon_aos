package com.muyeon.app.navigation

import com.muyeon.app.navigation.NativeRoutes.Target
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** ★ 2026-12-19 푸시 · 알림톡 요청 링크(/availableQuotes/:id) — 강사 · 학원은 새 목록 + 상세 시트, 그 밖은 예전 요청 화면. */
class NativeRoutesReqLinkTest {
    @After fun reset() { NativeRoutes.opensReqList = { false } }

    @Test fun `강사 · 학원 — 새 목록(open = 요청 번호 · from = link) · 로그인 필요`() {
        NativeRoutes.opensReqList = { true }
        assertEquals(Target.Route("quoteFeed?category=&open=132&from=link", auth = true), NativeRoutes.resolve("/availableQuotes/132"))
        assertEquals(Target.Route("quoteFeed?category=&open=132&from=link", auth = true), NativeRoutes.resolve("/availableQuotes/132?sent=1"))
    }

    @Test fun `강사 · 학원이라도 작성 시트 링크(compose=1)는 예전 길`() {
        NativeRoutes.opensReqList = { true }
        assertEquals(Target.Action("openQuoteRespond", mapOf("quoteId" to "132", "compose" to "1")), NativeRoutes.resolve("/availableQuotes/132?compose=1"))
    }

    @Test fun `일반 회원 · 비회원 — 예전 요청 화면 그대로`() {
        NativeRoutes.opensReqList = { false }
        assertEquals(Target.Action("openQuoteRespond", mapOf("quoteId" to "132")), NativeRoutes.resolve("/availableQuotes/132"))
    }

    @Test fun `링크 주소 모양`() {
        assertEquals("quoteFeed?category=&open=7&from=link", Screen.QuoteFeed.link(7))
    }
}
