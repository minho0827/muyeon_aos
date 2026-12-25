package com.muyeon.network.dto

import com.muyeon.domain.model.reqlist.ReqSentState
import com.muyeon.network.dto.points.BenefitBeetDto
import com.muyeon.network.dto.quotefeed.QuoteFeedHomePageDto
import com.muyeon.network.dto.reqlist.ReqListPageDto
import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Test

/** ★ 12-25 새 서버를 임시 DB 로 띄워 받은 진짜 응답(가짜 회원) — 앱이 빠짐없이 읽는지. */
class ServerSampleDtoTest {
    private val moshi = Moshi.Builder().build()
    private fun <T> read(name: String, type: Class<T>): T =
        moshi.adapter(type).fromJson(checkNotNull(javaClass.getResource("/ServerSamples/srv_$name.json")).readText())!!

    @Test fun `요청 목록 — 보낸 견적 상태`() {
        val items = read("available", ReqListPageDto::class.java).toDomain(0).items
        assertEquals(mapOf(14L to null, 13L to null, 12L to ReqSentState.UNSEEN, 11L to ReqSentState.SEEN), items.associate { it.id to it.sentState })
    }

    @Test fun `홈 카드 — 보낸 견적 상태`() {
        val items = read("home", QuoteFeedHomePageDto::class.java).toDomain().items
        assertEquals(mapOf(14L to null, 13L to null, 12L to ReqSentState.UNSEEN, 11L to ReqSentState.SEEN), items.associate { it.id to it.card?.sentState })
    }

    @Test fun `비트 — 알에서 시작`() {
        val growth = read("beet", BenefitBeetDto::class.java).toDomain()?.growth!!
        assertEquals("EGG", growth.form.code)
        assertEquals(3, growth.waterNeed)
        assertEquals(5, growth.dexTotal)
        assertEquals(3, growth.snacks?.total)
    }
}
