package com.muyeon.app.ui

import com.muyeon.app.ui.bitconsult.model.ConsultItem
import com.muyeon.app.ui.bitconsult.model.ConsultJson
import com.muyeon.app.ui.earnloop.BeetDex
import com.muyeon.app.ui.earnloop.BeetGrowResult
import com.muyeon.app.ui.earnloop.BeetStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 12-25 새 서버를 임시 DB 로 띄워 받은 진짜 응답(가짜 회원) — 앱이 빠짐없이 읽는지. */
class ServerSampleTest {
    private fun sample(name: String) = checkNotNull(javaClass.getResource("/ServerSamples/srv_$name.json")).readText()

    @Test fun `비트 상담 — 입구 · 방 · 답`() {
        val entry = ConsultJson.entry(sample("entry"))!!
        assertEquals("비트와 상담하기", entry.button?.title)
        assertNotNull(entry.popup)
        assertEquals(4, entry.consent?.items?.size)
        val room = ConsultJson.room(sample("room"))!!
        assertTrue(room.canSend)
        assertEquals(5, room.welcome?.chips?.size)
        val reply = ConsultJson.reply(sample("reply"))!!
        assertNotNull(reply.userItem)
        assertEquals(listOf(ConsultItem.Text::class, ConsultItem.Choice::class), reply.items.map { it::class })
    }

    @Test fun `비트 키우기 — 도감 · 스토어 · 자라기`() {
        val dex = BeetDex.parse(sample("dex"))
        assertEquals(5, dex.items.size)
        assertEquals("알 비트", dex.items.first().form?.name)
        assertEquals(1, dex.items.count { it.form != null })
        val store = BeetStore.parse(sample("store"))
        assertEquals(3, store.snacks.total)
        assertEquals(listOf("pudding", "cake"), store.goods.map { it.code })
        assertEquals(listOf(100L, 450L, 800L), store.packs.map { it.price })
        assertEquals(7, store.goods.last().power)
        val grown = BeetGrowResult.parse(sample("evolve"))
        assertTrue(grown.ok)
        assertEquals("PEACH", grown.to?.path)
    }
}
