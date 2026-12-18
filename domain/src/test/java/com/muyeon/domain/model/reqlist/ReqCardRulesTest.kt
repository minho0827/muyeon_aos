package com.muyeon.domain.model.reqlist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** ★ 2026-12-18 카드 계산 — 마감 D-n · 올라온 지 · NEW · 평일 · 숨기기 / 되돌리기 · 보낸 뒤 그 카드만. */
class ReqCardRulesTest {
    private val now = Instant.parse("2026-12-18T12:00:00Z").toEpochMilli()
    private fun iso(ms: Long) = Instant.ofEpochMilli(ms).toString()
    private val h = 3_600_000L
    private val d = 24 * h

    private fun item(id: Long, requester: Long? = 1, created: String? = iso(now - h), sent: Boolean = false, guest: Boolean = false, whenCode: String? = null) = ReqListItem(
        id = id, requesterId = requester, categoryId = "ballet", categoryLabel = "발레", cardTitle = "주 2회", targetSummary = null,
        regionLabel = null, sidoCodes = emptyList(), method = null, methodLabel = null, whenCode = whenCode, whenLabel = null,
        dayCodes = emptyList(), dayLabels = emptyList(), timeLabels = emptyList(), formatLabels = emptyList(), requesterKind = "GENERAL",
        academyName = null, employmentLabel = null, payLabel = null, mySent = sent, hiddenBy = null, expiresAt = null, createdAt = created,
        guestRequest = guest, memo = null, targetTeacherId = null, placeOwner = null, requesterType = null, region = null,
    )

    @Test fun `마감 — 채용 카드와 같은 규칙 · 한국 날짜끼리 뺀 날 · 0 오늘 · 지나면 음수 · 모르면 null`() {
        val noon = Instant.parse("2026-12-18T03:00:00Z").toEpochMilli() // 한국 12-18 12시
        assertEquals(6L, ReqCardRules.daysLeft("2026-12-24T03:00:00Z", noon))
        assertEquals(0L, ReqCardRules.daysLeft("2026-12-18T14:00:00Z", noon)) // 한국 12-18 23시
        assertEquals(1L, ReqCardRules.daysLeft("2026-12-18T16:00:00Z", noon)) // 한국 12-19 새벽
        assertEquals(-1L, ReqCardRules.daysLeft("2026-12-17T03:00:00Z", noon))
        assertNull(ReqCardRules.daysLeft(null, noon))
        assertNull(ReqCardRules.daysLeft("not-a-date", noon))
    }

    @Test fun `마감 날짜 — 한국 날짜로`() {
        assertEquals(java.time.LocalDate.of(2027, 6, 14), ReqCardRules.endDate("2027-06-14T03:00:00Z"))
        assertEquals(java.time.LocalDate.of(2027, 6, 15), ReqCardRules.endDate("2027-06-14T16:00:00Z"))
        assertNull(ReqCardRules.endDate(null))
    }

    @Test fun `올라온 지 — 분 · 시간 · 일`() {
        assertEquals(ReqCardRules.Age.Minutes(1), ReqCardRules.age(iso(now - 10_000), now))
        assertEquals(ReqCardRules.Age.Minutes(30), ReqCardRules.age(iso(now - 30 * 60_000), now))
        assertEquals(ReqCardRules.Age.Hours(3), ReqCardRules.age(iso(now - 3 * h), now))
        assertEquals(ReqCardRules.Age.Days(2), ReqCardRules.age(iso(now - 2 * d), now))
        assertNull(ReqCardRules.age(null, now))
    }

    @Test fun `NEW — 3시간 안 · 안 보냄만`() {
        assertTrue(ReqCardRules.isNew(item(1, created = iso(now - 2 * h)), now))
        assertFalse(ReqCardRules.isNew(item(1, created = iso(now - 4 * h)), now))
        assertFalse(ReqCardRules.isNew(item(1, created = iso(now - h), sent = true), now))
    }

    @Test fun `평일 · 바로 시작`() {
        assertTrue(ReqCardRules.isWeekdays(listOf("fri", "mon", "tue", "wed", "thu")))
        assertFalse(ReqCardRules.isWeekdays(listOf("mon", "tue", "wed", "thu", "sat")))
        assertTrue(ReqCardRules.startsSoon(item(1, whenCode = "asap")))
        assertTrue(ReqCardRules.startsSoon(item(1, whenCode = "week")))
        assertFalse(ReqCardRules.startsSoon(item(1, whenCode = "negotiable")))
    }

    @Test fun `숨기기 — 이 요청만 또는 같은 회원 모두 · 되돌리기는 원래 자리로`() {
        val list = listOf(item(1, requester = 7), item(2, requester = 8), item(3, requester = 7), item(4, requester = null))
        val (left1, gone1) = ReqCardRules.hide(list, list[0], ReqHideMode.QUOTE)
        assertEquals(listOf(2L, 3L, 4L), left1.map { it.id })
        assertEquals(listOf(1L), gone1.map { it.id })
        val (left2, gone2) = ReqCardRules.hide(list, list[0], ReqHideMode.REQUESTER)
        assertEquals(listOf(2L, 4L), left2.map { it.id })
        assertEquals(listOf(1L, 3L), gone2.map { it.id })
        // 회원 번호가 없으면 이 요청만.
        assertEquals(listOf(4L), ReqCardRules.hide(list, list[3], ReqHideMode.REQUESTER).second.map { it.id })
        assertEquals(listOf(1L, 2L, 3L, 4L), ReqCardRules.restore(left2, list, gone2).map { it.id })
    }

    @Test fun `되돌리기 — 그새 보낸 표시는 지금 값을 쓴다`() {
        val list = listOf(item(1), item(2), item(3))
        val (left, gone) = ReqCardRules.hide(list, list[1], ReqHideMode.QUOTE)
        val now2 = ReqCardRules.markSent(left, 3)
        val back = ReqCardRules.restore(now2, list, gone)
        assertEquals(listOf(1L, 2L, 3L), back.map { it.id })
        assertTrue(back[2].mySent)
    }

    @Test fun `보낸 뒤 — 그 카드만 바뀐다`() {
        val out = ReqCardRules.markSent(listOf(item(1), item(2)), 2)
        assertFalse(out[0].mySent)
        assertTrue(out[1].mySent)
    }
}
