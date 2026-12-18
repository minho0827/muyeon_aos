package com.muyeon.network.dto.points

import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** ★ 2026-12-19 내역 줄의 기능 키 — meta.feature 먼저, 없으면 refId 앞부분. 모양이 달라도 읽기 실패 없음. */
class PointEntryFeatureDtoTest {
    private val adapter = Moshi.Builder().build().adapter(PointsHistoryDto::class.java)

    private fun one(extra: String) = adapter.fromJson(
        """{"items":[{"id":1,"amount":-200,"reason":"spend_feature","balanceAfter":10,"createdAt":"2026-12-19T00:00:00Z"$extra}]}""",
    )!!.toDomain().items.single()

    @Test fun `서버 feature 칸이 가장 먼저`() {
        assertEquals("QUOTE_SEND", one(""","feature":"QUOTE_SEND"""").feature)
        assertEquals("POSTING_POWER", one(""","feature":"POSTING_POWER","meta":{"feature":"AI_TEXT"},"refId":"REMIND:1"""").feature)
    }

    @Test fun `feature 칸이 null 이거나 이상하면 meta refId 로`() {
        assertEquals("AI_TEXT", one(""","feature":null,"meta":{"feature":"AI_TEXT"}""").feature)
        assertEquals("REMIND", one(""","feature":123,"refId":"REMIND:9"""").feature)
    }

    @Test fun `meta 객체의 feature`() = assertEquals("AI_TEXT", one(""","meta":{"feature":"AI_TEXT"},"refId":"QUOTE_SEND:1"""").feature)

    @Test fun `meta 가 JSON 글자여도 읽는다`() = assertEquals("REMIND", one(""","meta":"{\"feature\":\"REMIND\",\"x\":1}"""").feature)

    @Test fun `meta 없으면 refId 앞부분`() = assertEquals("QUOTE_SEND", one(""","refId":"QUOTE_SEND:173"""").feature)

    @Test fun `공고는 refId 에 콜론이 여러 개`() = assertEquals("POSTING", one(""","refId":"POSTING:job:12"""").feature)

    @Test fun `이상한 모양은 null`() {
        assertNull(one("").feature)
        assertNull(one(""","refId":173,"meta":true""").feature)
        assertNull(one(""","refId":"no-colon"""").feature)
        assertNull(one(""","refId":"lower:1"""").feature)
    }
}
