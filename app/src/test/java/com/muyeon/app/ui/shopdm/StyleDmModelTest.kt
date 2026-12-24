package com.muyeon.app.ui.shopdm

import com.muyeon.app.ui.common.ApiMessageError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-05 쇼핑몰 메시지 보내기 흐름(StyleDmModel) — 가짜 서버로. */
class StyleDmModelTest {
    private fun target(canMessage: Boolean = true, reason: String? = null) = StyleDmTarget(
        StyleDmRecipient(7, "페어리", null, "AUTHOR"), "보통 1시간 이내 응답", null, canMessage, reason, "안녕하세요", listOf("a", "b"),
    )

    private class Fake(
        var targetResult: Result<StyleDmTarget>,
        var sendResult: Result<StyleDmSendResult> = Result.success(StyleDmSendResult(12, "페어리", null, "PENDING")),
    ) : StyleDmService {
        val sentIds = mutableListOf<String>()
        var gate: CompletableDeferred<Unit>? = null
        override suspend fun target(postId: Long, tagId: Long?) = targetResult
        override suspend fun send(postId: Long, tagId: Long?, pageUrl: String?, text: String, clientMsgId: String): Result<StyleDmSendResult> {
            sentIds += clientMsgId
            gate?.await()
            return sendResult
        }
    }

    private fun CoroutineScope.model(f: Fake) = StyleDmModel(f, 5L, 9L, this)

    @Test fun `처음은 뼈대, 받으면 줄`() = runBlocking {
        val m = model(Fake(Result.success(target())))
        assertEquals(StyleDmBarState.Loading, m.state.value.bar)
        m.load().join()
        assertTrue(m.state.value.bar is StyleDmBarState.Ready)
    }

    @Test fun `옛 서버 404 면 줄을 안 그린다`() = runBlocking {
        val m = model(Fake(Result.failure(ApiMessageError("없음", 404))))
        m.load().join()
        assertEquals(StyleDmBarState.Hidden, m.state.value.bar)
    }

    @Test fun `내 글이면 줄을 안 그린다`() = runBlocking {
        val m = model(Fake(Result.success(target(false, "mine"))))
        m.load().join()
        assertEquals(StyleDmBarState.Hidden, m.state.value.bar)
    }

    @Test fun `X 로 닫으면 다시 받아도 숨고, 새로 들어오면 보인다`() = runBlocking {
        val m = model(Fake(Result.success(target())))
        m.load().join()
        assertTrue(m.state.value.showsBar)
        m.closeBar()
        assertFalse(m.state.value.showsBar)
        m.load().join()
        assertFalse(m.state.value.showsBar)
        val again = model(Fake(Result.success(target())))
        again.load().join()
        assertTrue(again.state.value.showsBar)
    }

    @Test fun `비로그인이 누르면 로그인 이벤트, 시트는 안 열림`() = runBlocking {
        val m = model(Fake(Result.success(target(false, "guest"))))
        m.load().join()
        val ev = launch(Dispatchers.Unconfined) { assertEquals(StyleDmEvent.LoginRequired, m.events.first()) }
        m.openSheet()
        ev.join()
        assertFalse(m.state.value.sheetOpen)
    }

    @Test fun `보내면 시트가 닫히고 Sent`() = runBlocking {
        val m = model(Fake(Result.success(target())))
        m.load().join()
        m.openSheet()
        assertTrue(m.state.value.sheetOpen)
        var sent: StyleDmEvent? = null
        val ev = launch(Dispatchers.Unconfined) { sent = m.events.first() }
        m.sendSuggestion("a")!!.join()
        ev.join()
        assertEquals(12, (sent as StyleDmEvent.Sent).result.roomId)
        assertFalse(m.state.value.sheetOpen)
        assertFalse(m.state.value.sending)
    }

    @Test fun `보내는 중 연타는 무시`() = runBlocking {
        val f = Fake(Result.success(target()))
        f.gate = CompletableDeferred()
        val m = model(f)
        m.load().join()
        m.openSheet()
        val first = m.sendSuggestion("a")
        yield()
        assertTrue(m.state.value.sending)
        assertNull(m.sendSuggestion("b"))
        assertNull(m.sendInput())
        f.gate!!.complete(Unit)
        first!!.join()
        assertEquals(1, f.sentIds.size)
    }

    @Test fun `한도 429 와 차단 403 과 그 밖 실패`() {
        assertEquals(StyleDmError.LIMIT, StyleDmRules.errorFor(ApiMessageError("x", 429, StyleDmErrors.LIMIT)))
        assertEquals(StyleDmError.BLOCKED, StyleDmRules.errorFor(ApiMessageError("x", 403, StyleDmErrors.BLOCKED)))
        assertEquals(StyleDmError.LOGIN, StyleDmRules.errorFor(ApiMessageError("x", 401)))
        assertEquals(StyleDmError.FAILED, StyleDmRules.errorFor(java.io.IOException("끊김")))
    }

    @Test fun `다시 시도는 같은 clientMsgId`() = runBlocking {
        val f = Fake(Result.success(target()), Result.failure(java.io.IOException("끊김")))
        val m = model(f)
        m.load().join()
        m.openSheet()
        m.sendSuggestion("a")!!.join()
        assertEquals(StyleDmError.FAILED, m.state.value.error)
        assertTrue(m.state.value.sheetOpen)
        f.sendResult = Result.success(StyleDmSendResult(12, "페어리", null, "NONE"))
        m.retry()!!.join()
        assertEquals(2, f.sentIds.size)
        assertEquals(f.sentIds[0], f.sentIds[1])
        assertFalse(m.state.value.sheetOpen)
    }

    @Test fun `빈 글은 보내지 않는다`() = runBlocking {
        val m = model(Fake(Result.success(target())))
        m.load().join()
        m.onInput("   ")
        assertNull(m.sendInput())
    }
}
