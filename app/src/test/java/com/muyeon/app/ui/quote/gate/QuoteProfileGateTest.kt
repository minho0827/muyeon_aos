package com.muyeon.app.ui.quote.gate

import androidx.compose.runtime.saveable.SaverScope
import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.app.ui.quote.ApiMessageException
import com.muyeon.app.ui.quote.QuoteFull
import com.muyeon.app.ui.resume.seekProfileMissing
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-10 견적 보내기 전 프로필 확인 — 판정·흐름·복원. */
@OptIn(ExperimentalCoroutinesApi::class)
class QuoteProfileGateTest {
    private fun quote(id: Int = 1) = QuoteFull.from(JSONObject().put("id", id))
    private val blockedGate = QuoteRespondGate(false, "TEACHER", listOf("희망 근무 지역", "학력"), 7)

    private class Repo(var gate: QuoteRespondGate?, val wait: Long = 0, val fail: Boolean = false, val quote: QuoteFull? = null) : QuoteProfileGateRepository {
        var asked = 0
        override suspend fun respondGate(): QuoteRespondGate? { asked++; delay(wait); if (fail) error("x"); return gate }
        override suspend fun quote(id: Int): QuoteFull? = quote
    }

    private fun gate(repo: Repo) = QuoteProfileGate(repo)
    private fun restored(g: QuoteProfileGate, repo: Repo): QuoteProfileGate {
        val s = QuoteProfileGate.saver(repo)
        val saved = with(s) { SaverScope { true }.save(g) }!!
        return s.restore(saved)!!
    }

    // ── 서버 응답 읽기 ──
    @Test fun `막힘 응답`() = assertEquals(blockedGate, QuoteRespondGate.from("""{"allowed":false,"role":"TEACHER","missing":["희망 근무 지역","학력"],"resumeId":7}"""))
    @Test fun `이력서 없음`() = assertNull(QuoteRespondGate.from("""{"allowed":false,"role":"DANCER","missing":["학력"],"resumeId":null}""")!!.resumeId)
    @Test fun `모양이 다르면 막지 않는다`() {
        for (t in listOf("", "[]", "<html>")) assertNull(QuoteRespondGate.from(t))
        for (t in listOf("{}", """{"allowed":"false"}""", """{"allowed":null}""", """{"allowed":true}""")) assertTrue(t, QuoteRespondGate.from(t)!!.allowed)
    }
    @Test fun `전송 거절 — 두 API 모두`() {
        val data = JSONObject("""{"role":"TEACHER","missing":["희망 근무 지역","학력"],"resumeId":7}""")
        assertEquals(blockedGate, QuoteRespondGate.of(ApiMessageError("m", 403, "PROFILE_REQUIRED", data)))
        assertEquals(blockedGate, QuoteRespondGate.of(ApiMessageException("m", "PROFILE_REQUIRED", data = data)))
        assertEquals(QuoteRespondGate(false, null, emptyList(), null), QuoteRespondGate.of(ApiMessageError("m", 403, "PROFILE_REQUIRED")))
        assertNull(QuoteRespondGate.of(ApiMessageError("m", 403, "OTHER", data)))
        assertNull(QuoteRespondGate.of(java.io.IOException()))
    }

    // ── 흐름 ──
    @Test fun `통과면 바로 시트`() = runTest {
        val g = gate(Repo(QuoteRespondGate(true, null, emptyList(), null))); g.request(quote())
        assertTrue(g.composing); assertNull(g.blocked); assertFalse(g.checking)
    }
    @Test fun `막히면 안내창만`() = runTest {
        val g = gate(Repo(blockedGate)); g.request(quote())
        assertFalse(g.composing); assertEquals(blockedGate, g.blocked)
    }
    @Test fun `조회 실패면 시트`() = runTest {
        for (r in listOf(Repo(null), Repo(null, fail = true))) { val g = gate(r); g.request(quote()); assertTrue(g.composing) }
    }
    @Test fun `오래 걸리면 4초 뒤 시트`() = runTest {
        val g = gate(Repo(blockedGate, wait = 60_000))
        launch { g.request(quote()) }
        advanceTimeBy(3_900); assertTrue(g.checking); assertFalse(g.composing)
        advanceTimeBy(200); assertTrue(g.composing); assertFalse(g.checking); assertNull(g.blocked)
    }
    @Test fun `연타해도 한 번만 묻는다`() = runTest {
        val r = Repo(blockedGate, wait = 100); val g = gate(r)
        repeat(3) { launch { g.request(quote(it)) } }
        advanceTimeBy(200); runCurrent()
        assertEquals(1, r.asked); assertEquals(0, g.quoteId)
    }
    @Test fun `확인 중에 떠나면 아무것도 안 연다 — 다시 누르면 된다`() = runTest {
        val g = gate(Repo(blockedGate, wait = 100))
        launch { g.request(quote()) }
        runCurrent(); g.cancelCheck(); assertFalse(g.checking)
        advanceTimeBy(200); runCurrent(); assertNull(g.blocked); assertFalse(g.composing)
        g.request(quote(2)); assertEquals(blockedGate, g.blocked)
    }
    @Test fun `나중에 — 닫히고 다시 누르면 또 묻는다`() = runTest {
        val r = Repo(blockedGate); val g = gate(r); g.request(quote()); g.later()
        assertNull(g.blocked); assertFalse(g.composing)
        g.request(quote()); assertEquals(2, r.asked)
    }
    @Test fun `프로필 저장 — 다시 묻지 않고 그 요청의 시트`() = runTest {
        val r = Repo(blockedGate); val g = gate(r); g.request(quote(5)); g.goProfile()
        assertNull(g.blocked); g.backFromProfile(true)
        assertTrue(g.composing); assertEquals(5, g.quote!!.id); assertEquals(1, r.asked)
    }
    @Test fun `저장 없이 나오면 보던 화면`() = runTest {
        val g = gate(Repo(blockedGate)); g.request(quote()); g.goProfile(); g.backFromProfile(false)
        assertFalse(g.composing); assertNull(g.blocked)
    }
    @Test fun `전송이 막히면 시트를 둔 채 안내창 — 저장하고 와도 시트 그대로`() = runTest {
        val g = gate(Repo(null)); g.request(quote())
        assertFalse(g.blockOnSend(java.io.IOException()))
        assertTrue(g.blockOnSend(ApiMessageError("m", 403, "PROFILE_REQUIRED")))
        assertTrue(g.composing)
        g.goProfile(); g.backFromProfile(false); assertTrue(g.composing)
        g.blockOnSend(ApiMessageError("m", 403, "PROFILE_REQUIRED")); g.goProfile(); g.backFromProfile(true); assertTrue(g.composing)
    }
    @Test fun `프로필 화면에 간 적 없으면 결과를 무시`() = runTest {
        val g = gate(Repo(blockedGate)); g.request(quote()); g.later(); g.backFromProfile(true); assertFalse(g.composing)
    }

    // ── 화면 재생성 ──
    @Test fun `프로필 화면에 가 있는 사이 다시 만들어져도 그 요청의 시트`() = runTest {
        val r = Repo(blockedGate, quote = quote(5)); val g = gate(r); g.request(quote(5)); g.goProfile()
        val g2 = restored(g, r); g2.backFromProfile(true)
        assertTrue(g2.composing); assertNull(g2.quote); g2.restoreQuote(); assertEquals(5, g2.quote!!.id)
    }
    @Test fun `안내창도 그대로`() = runTest {
        val g = gate(Repo(blockedGate)); g.request(quote()); assertEquals(blockedGate, restored(g, Repo(null)).blocked)
        assertNull(restored(gate(Repo(null)), Repo(null)).blocked)
    }
    @Test fun `요청을 다시 못 읽으면 조용히 닫는다`() = runTest {
        val r = Repo(QuoteRespondGate(true, null, emptyList(), null)); val g = gate(r); g.request(quote())
        val g2 = restored(g, r); assertTrue(g2.composing); g2.restoreQuote(); assertFalse(g2.composing)
    }

    // ── 저장에 필요한 칸 ──
    @Test fun `강사는 어느 길이든 세 칸`() {
        for (q in listOf(true, false)) assertEquals(listOf("활동 지역", "희망 근무 지역", "학력"), seekProfileMissing(false, q, false, false, false))
        assertEquals(emptyList<String>(), seekProfileMissing(false, true, true, true, true))
    }
    @Test fun `무용수는 견적 길에서만 학력`() {
        assertEquals(listOf("학력"), seekProfileMissing(true, true, false, false, false))
        assertEquals(emptyList<String>(), seekProfileMissing(true, false, false, false, false))
        assertEquals(emptyList<String>(), seekProfileMissing(true, true, false, false, true))
    }
}
