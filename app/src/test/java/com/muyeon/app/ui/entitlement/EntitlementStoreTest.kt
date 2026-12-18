package com.muyeon.app.ui.entitlement

import com.muyeon.domain.common.SessionEvents
import com.muyeon.domain.common.TokenStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** ★ 2026-12-16 EntitlementStore — 새로고침 시점 · 실패해도 막지 않음 · 로그아웃 비우기 · 위저드 판정(gate·남은 횟수). */
@OptIn(ExperimentalCoroutinesApi::class)
class EntitlementStoreTest {
    private class Tokens(var logged: Boolean = true) : TokenStore {
        override fun accessToken(): String? = if (logged) "t" else null
        override fun myUserId(): Long? = if (logged) 7 else null
    }

    private class Repo(var next: Result<EntitlementSnapshot>) : EntitlementRepository {
        var calls = 0
        var gate: CompletableDeferred<Unit>? = null
        override suspend fun fetch(): Result<EntitlementSnapshot> { calls++; gate?.await(); return next }
    }

    private fun item(metric: String, allowed: Boolean, reason: String, limit: Int, used: Int, remaining: Int) =
        EntitlementItem(metric, allowed, reason, "MONTH", limit, used, remaining)

    /** 무료 학원: 1:1 3번 중 1번 씀 · 여러 강사 = 멤버십 전용. */
    private val freeAcademy = EntitlementSnapshot(
        tier = null, audience = "LIMITED",
        items = mapOf(
            EntitlementMetric.LESSON_REQUEST to item(EntitlementMetric.LESSON_REQUEST, true, "OK", 3, 1, 2),
            EntitlementMetric.LESSON_REQUEST_BROADCAST to item(EntitlementMetric.LESSON_REQUEST_BROADCAST, false, "MEMBERSHIP_ONLY", 3, 1, 0),
        ),
        paths = mapOf("membership" to "/myMembership", "teachers" to "/teachers"),
    )
    private val member = freeAcademy.copy(
        tier = "BASIC",
        items = mapOf(
            EntitlementMetric.LESSON_REQUEST to item(EntitlementMetric.LESSON_REQUEST, true, "OK", -1, 5, -1),
            EntitlementMetric.LESSON_REQUEST_BROADCAST to item(EntitlementMetric.LESSON_REQUEST_BROADCAST, true, "OK", -1, 5, -1),
        ),
    )

    @Before fun setUp() = SessionEvents.resetForTest()
    @After fun tearDown() = SessionEvents.resetForTest()

    private fun TestScope.store(repo: Repo, tokens: Tokens = Tokens(), payments: MutableSharedFlow<Any?> = MutableSharedFlow()) =
        EntitlementStore(repo, tokens, payments, TestScope(UnconfinedTestDispatcher(testScheduler))).also { it.listen() }

    @Test fun `refresh 하면 값을 받고 남은 횟수 줄은 한도가 있는 항목만`() = runTest {
        val s = store(Repo(Result.success(freeAcademy)))
        s.refresh()
        assertEquals(freeAcademy, s.snapshot.value)
        assertEquals(2, s.remaining(EntitlementMetric.LESSON_REQUEST))
        assertEquals(0, s.remaining(EntitlementMetric.LESSON_REQUEST_BROADCAST))
        assertNull("모르는 항목", s.remaining(EntitlementMetric.POSTING_JOB))
    }

    @Test fun `무제한이면 남은 횟수 줄 없음`() = runTest {
        val s = store(Repo(Result.success(member)))
        s.refresh()
        assertNull(s.remaining(EntitlementMetric.LESSON_REQUEST))
        assertNull(s.remaining(EntitlementMetric.LESSON_REQUEST_BROADCAST))
    }

    @Test fun `실패하면 들고 있던 값 그대로 · 값이 없으면 막지 않는다`() = runTest {
        val repo = Repo(Result.failure(RuntimeException("offline")))
        val s = store(repo)
        assertNull("처음부터 실패 — 막지 않음", s.gate(EntitlementMetric.LESSON_REQUEST_BROADCAST))
        repo.next = Result.success(freeAcademy)
        s.refresh()
        repo.next = Result.failure(RuntimeException("timeout"))
        s.refresh()
        assertEquals("실패해도 옛 값 유지", freeAcademy, s.snapshot.value)
    }

    @Test fun `여러 강사 요청 판정 — 무료 학원은 1대1 안내 시트, 멤버는 통과`() = runTest {
        val repo = Repo(Result.success(freeAcademy))
        val s = store(repo)
        val sheet = s.gate(EntitlementMetric.LESSON_REQUEST_BROADCAST)
        assertEquals(PaywallKind.DIRECT_ONLY, sheet?.kind)
        assertEquals(listOf(PaywallAction.TEACHERS, PaywallAction.MEMBERSHIP), sheet?.actions)
        assertNull("1:1 은 남았다", s.gate(EntitlementMetric.LESSON_REQUEST))
        repo.next = Result.success(member)
        s.refresh()
        assertNull(s.gate(EntitlementMetric.LESSON_REQUEST_BROADCAST))
    }

    @Test fun `gate 는 값이 있으면 다시 부르지 않는다`() = runTest {
        val repo = Repo(Result.success(freeAcademy))
        val s = store(repo)
        s.gate(EntitlementMetric.LESSON_REQUEST)
        s.gate(EntitlementMetric.LESSON_REQUEST_BROADCAST)
        assertEquals(1, repo.calls)
    }

    @Test fun `받는 중에 또 refresh 하면 한 번만 부른다`() = runTest {
        val repo = Repo(Result.success(freeAcademy)).apply { gate = CompletableDeferred() }
        val s = store(repo)
        s.refresh(); s.refresh(); s.refresh()
        repo.gate!!.complete(Unit)
        assertEquals(1, repo.calls)
        assertEquals(freeAcademy, s.snapshot.value)
    }

    @Test fun `비회원이면 부르지 않고 비운다`() = runTest {
        val repo = Repo(Result.success(freeAcademy))
        val s = store(repo, Tokens(logged = false))
        s.refresh()
        assertEquals(0, repo.calls)
        assertNull(s.snapshot.value)
        assertNull(s.gate(EntitlementMetric.LESSON_REQUEST_BROADCAST))
    }

    @Test fun `로그아웃이면 즉시 비우고 다시 로그인하면 새 계정 값을 받는다`() = runTest {
        val tokens = Tokens()
        val repo = Repo(Result.success(freeAcademy))
        SessionEvents.start("7")
        val s = store(repo, tokens)
        s.refresh()
        assertNotNull(s.snapshot.value)
        tokens.logged = false
        SessionEvents.onAccount(null)
        assertNull("로그아웃 — 옛 계정 값 없음", s.snapshot.value)
        assertEquals(1, repo.calls)
        tokens.logged = true
        repo.next = Result.success(member)
        SessionEvents.onAccount("8")
        assertEquals(2, repo.calls)
        assertEquals(member, s.snapshot.value)
    }

    @Test fun `받는 중에 계정이 바뀌면 옛 응답을 버린다`() = runTest {
        val tokens = Tokens()
        val repo = Repo(Result.success(freeAcademy)).apply { gate = CompletableDeferred() }
        SessionEvents.start("7")
        val s = store(repo, tokens)
        s.refresh()
        tokens.logged = false
        SessionEvents.onAccount(null)
        repo.gate!!.complete(Unit)
        assertNull(s.snapshot.value)
    }

    @Test fun `결제가 반영되면 다시 받는다`() = runTest {
        val repo = Repo(Result.success(freeAcademy))
        val payments = MutableSharedFlow<Any?>()
        val s = store(repo, payments = payments)
        s.refresh()
        repo.next = Result.success(member)
        payments.emit(null)
        assertEquals(2, repo.calls)
        assertEquals(member, s.snapshot.value)
    }

    @Test fun `403 판정 막힘이면 시트를 주고 다시 받는다 · 다른 오류는 그대로`() = runTest {
        val repo = Repo(Result.success(freeAcademy))
        val s = store(repo)
        val ent = JSONObject().put("metric", "LESSON_REQUEST").put("allowed", false).put("reason", "LIMIT_REACHED")
        val sheet = s.paywallFor("LESSON_REQUEST_LIMIT", "이번 달 3번 다 씀", null, ent)
        assertEquals(PaywallKind.LESSON_LIMIT, sheet?.kind)
        assertEquals("이번 달 3번 다 씀", sheet?.message)
        assertEquals(1, repo.calls)
        assertNull(s.paywallFor("QUOTE_ANSWERS_INVALID", "답 확인", null, null))
        assertEquals("판정 막힘이 아니면 다시 받지 않는다", 1, repo.calls)
    }

    @Test fun `clear 는 값을 비운다`() = runTest {
        val s = store(Repo(Result.success(freeAcademy)))
        s.refresh()
        s.clear()
        assertNull(s.snapshot.value)
    }
}
