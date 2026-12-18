package com.muyeon.network.dto.points

import com.muyeon.domain.model.points.MissionState
import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-18 SNS 인증 반려 — rejected · rejectedNote 는 새 칸(옛 서버는 없음). 모양이 달라도 깨지지 않게. */
class BenefitMissionRejectedDtoTest {
    private val adapter = Moshi.Builder().build().adapter(BenefitMissionDto::class.java)
    private fun parse(json: String) = adapter.fromJson(json)!!.toDomain()!!

    @Test fun `반려 칸이 있으면 읽는다`() {
        val m = parse("""{"code":"sns_instagram","group":"sns","state":"go","rejected":true,"rejectedNote":"팔로우 표시가 안 보임"}""")
        assertTrue(m.rejected)
        assertTrue(m.isRejected)
        assertEquals("팔로우 표시가 안 보임", m.rejectedNote)
        assertEquals(MissionState.GO, m.state)
    }

    @Test fun `옛 서버는 칸이 없다 - 반려 아님`() {
        val m = parse("""{"code":"sns_instagram","group":"sns","state":"go"}""")
        assertFalse(m.rejected)
        assertNull(m.rejectedNote)
    }

    @Test fun `null 이나 빈 글 이나 다른 모양도 받는다`() {
        assertFalse(parse("""{"code":"a","rejected":null,"rejectedNote":null}""").rejected)
        assertTrue(parse("""{"code":"a","rejected":1}""").rejected)
        assertTrue(parse("""{"code":"a","rejected":"true"}""").rejected)
        assertFalse(parse("""{"code":"a","rejected":0}""").rejected)
        assertNull(parse("""{"code":"a","rejected":true,"rejectedNote":"  "}""").rejectedNote)
        assertNull(parse("""{"code":"a","rejected":true,"rejectedNote":{"x":1}}""").rejectedNote)
    }

    @Test fun `반려여도 확인 중 상태면 다시 올리기 아님`() {
        val m = parse("""{"code":"sns_instagram","group":"sns","state":"waiting","rejected":true}""")
        assertFalse(m.isRejected)
    }
}
