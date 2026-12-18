package com.muyeon.network.dto.points

import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** ★ 2026-12-18 GET /points/me — 칸 모양이 바뀌어도(debt true/false 등) 읽기가 실패하지 않는다. */
class PointsMeDtoTest {
    private val adapter = Moshi.Builder().build().adapter(PointsMeDto::class.java)

    @Test fun `debt 가 true false 여도 읽고 0`() {
        val s = adapter.fromJson("""{"enabled":false,"earn":false,"spend":false,"balance":1624,"debt":true}""")!!.toDomain()
        assertEquals(1624L, s.balance)
        assertEquals(0L, s.debt)
    }

    @Test fun `숫자 · 글자 숫자 · 소멸 예정`() {
        val s = adapter.fromJson(
            """{"balance":"1200","totalEarned":2124,"totalSpent":500.0,"debt":30,"expiringSoon":{"amount":100,"date":"2026-12-20T00:00:00Z"}}""",
        )!!.toDomain()
        assertEquals(1200L, s.balance)
        assertEquals(2124L, s.totalEarned)
        assertEquals(500L, s.totalSpent)
        assertEquals(30L, s.debt)
        assertEquals(100L, s.expiringSoon?.amount)
    }

    @Test fun `이상한 소멸 예정은 없음`() {
        assertNull(adapter.fromJson("""{"balance":1,"expiringSoon":true}""")!!.toDomain().expiringSoon)
        assertNull(adapter.fromJson("""{"balance":1,"expiringSoon":{"amount":0,"date":"x"}}""")!!.toDomain().expiringSoon)
    }
}
