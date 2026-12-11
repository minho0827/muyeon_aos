package com.muyeon.domain.model.performance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookingSiteTest {
    @Test
    fun `예매 사이트 이름`() {
        assertEquals("인터파크 티켓", BookingSite.name("https://ticket.interpark.com/a?b=1"))
        assertEquals("티켓링크", BookingSite.name("http://www.ticketlink.co.kr/x"))
        assertEquals("국립극장", BookingSite.name("https://NTOK.go.kr:443"))
        assertNull(BookingSite.name("https://fakeinterpark.com/"))
        assertNull(BookingSite.name("https://www.ulsan.go.kr"))
        assertNull(BookingSite.name("이상한 주소"))
        assertNull(BookingSite.name(""))
    }
}
