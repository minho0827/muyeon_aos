package com.muyeon.app.ui.points.welcome

import com.muyeon.domain.common.TokenStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-20 가입 축하 시트 — 응답 읽기 · 견적 줄 조건 · 한 번만 띄우고 seen. */
@OptIn(ExperimentalCoroutinesApi::class)
class SignupWelcomeTest {
    @Test fun `응답 읽기`() {
        val w = SignupWelcome.parse("""{"show":true,"amount":1000,"balance":1000,"quoteCost":200}""")!!
        assertEquals(SignupWelcome(true, 1000, 1000, 200), w)
        assertTrue(SignupWelcome.shows(w))
        assertEquals(1000L, SignupWelcome.parse("""{"data":{"show":true,"amount":1000,"balance":0,"quoteCost":0}}""")!!.amount)
    }

    @Test fun `모양이 다르면 안 띄움`() {
        assertNull(SignupWelcome.parse("not json"))
        assertNull(SignupWelcome.parse("""{"ok":true}"""))
        assertFalse(SignupWelcome.shows(SignupWelcome.parse("""{"show":false,"amount":0,"balance":0,"quoteCost":0}""")))
        assertFalse(SignupWelcome.shows(SignupWelcome.parse("""{"show":true,"amount":0}""")))
    }

    @Test fun `견적 줄은 강사·무용수 · 값이 있을 때만`() {
        assertTrue(SignupWelcome.showsQuoteRow(200, "TEACHER"))
        assertTrue(SignupWelcome.showsQuoteRow(200, "DANCER"))
        assertFalse(SignupWelcome.showsQuoteRow(200, "GENERAL"))
        assertFalse(SignupWelcome.showsQuoteRow(200, "ACADEMY"))
        assertFalse(SignupWelcome.showsQuoteRow(0, "TEACHER"))
    }

    private class Repo(var w: SignupWelcome?) : SignupWelcomeRepository {
        var gets = 0
        var seens = 0
        override suspend fun get(): SignupWelcome? { gets++; return w }
        override suspend fun seen() { seens++ }
    }

    private class Tokens(var user: Long? = 7) : TokenStore {
        override fun accessToken(): String? = user?.let { "t" }
        override fun myUserId(): Long? = user
    }

    private fun TestScope.observer(repo: Repo, tokens: Tokens = Tokens()) =
        SignupWelcomeObserver(repo, tokens, TestScope(UnconfinedTestDispatcher(testScheduler)))

    @Test fun `show 면 띄우고 seen · 닫은 뒤 다시 안 묻는다`() = runTest {
        val repo = Repo(SignupWelcome(true, 1000, 1000, 200))
        val o = observer(repo)
        o.check()
        assertEquals(SignupWelcomeUiState.Open(1000, 200), o.state.value)
        assertEquals(1, repo.seens)
        o.close()
        o.check()
        assertEquals(SignupWelcomeUiState.Hidden, o.state.value)
        assertEquals(1, repo.gets)
    }

    @Test fun `비회원은 묻지 않고 · 실패면 다음에 다시`() = runTest {
        val tokens = Tokens(null)
        val repo = Repo(null)
        val o = observer(repo, tokens)
        o.check()
        assertEquals(0, repo.gets)
        tokens.user = 7
        o.check(); o.check()
        assertEquals(2, repo.gets)
        assertEquals(SignupWelcomeUiState.Hidden, o.state.value)
        repo.w = SignupWelcome(false, 0, 0, 0)
        o.check(); o.check()
        assertEquals(3, repo.gets)
        assertEquals(0, repo.seens)
    }
}
