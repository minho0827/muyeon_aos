package com.muyeon.app.ui.postingdetail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.OffsetDateTime

class PostingRulesTest {
    private fun at(iso: String) = OffsetDateTime.parse(iso).toInstant().toEpochMilli()
    private val now = at("2026-12-10T16:00:00+09:00")

    @Test fun 마감일_디데이() {
        fun dl(t: String?) = PostingRules.deadline(t, now)
        assertNull(dl(null)); assertNull(dl("")); assertNull(dl("추후 공지"))
        assertEquals(DeadlineInfo("상시 모집", open = true), dl("-"))
        assertEquals(DeadlineInfo("마감", closed = true), dl("2026-12-09"))
        assertEquals(DeadlineInfo("오늘 마감", urgent = true), dl("2026.12.10"))
        assertEquals(DeadlineInfo("D-3", urgent = true), dl("2026/12/13"))
        assertEquals(DeadlineInfo("D-4"), dl("2026-12-14"))
        assertNull(PostingRules.deadline("-", now, openLabel = null)!!.label)
    }

    @Test fun 한국_자정_기준() {
        // 세계시로는 아직 12-09 이지만 한국은 12-10 이다.
        assertEquals("오늘 마감", PostingRules.deadline("2026-12-10", at("2026-12-09T15:00:00Z"))!!.label)
        assertEquals("D-1", PostingRules.deadline("2026-12-10", at("2026-12-09T14:59:59Z"))!!.label)
    }

    @Test fun 남은_시간() {
        val end = LocalDate.of(2026, 12, 10)
        assertEquals("08:00:00", PostingRules.countdown(end, now)!!.text)
        assertEquals("21일 08:00:00", PostingRules.countdown(LocalDate.of(2026, 12, 31), now)!!.text)
        assertEquals("00:00:01", PostingRules.countdown(end, at("2026-12-10T23:59:59+09:00"))!!.text)
        assertNull(PostingRules.countdown(end, at("2026-12-11T00:00:00+09:00")))
    }

    @Test fun 대타_기간_수업의_끝날() {
        assertEquals(LocalDate.of(2026, 7, 12), PostingRules.subEnd("2026-07-10 ~ 07-12"))
        assertEquals(LocalDate.of(2026, 7, 12), PostingRules.subEnd("2026-07-10 ~ 2026-07-12"))
        assertEquals(LocalDate.of(2027, 1, 2), PostingRules.subEnd("2026-12-30 ~ 01-02"))
        assertEquals(LocalDate.of(2026, 7, 10), PostingRules.subEnd("2026-07-10"))
        assertNull(PostingRules.subEnd("-")); assertNull(PostingRules.subEnd(null))
    }

    @Test fun 대타_디데이() {
        assertEquals("오늘 수업", PostingRules.subDeadline("2026-12-10", null, now)!!.label)
        assertEquals("D-2", PostingRules.subDeadline("2026-12-09 ~ 12-12", null, now)!!.label)
        assertEquals(true, PostingRules.subDeadline("2026-12-10", "2026-12-10T06:59:00Z", now)!!.closed)
        assertNull(PostingRules.subDeadline("-", null, now)!!.label)
    }

    @Test fun 수업_시작_시각() {
        assertEquals(at("2026-12-10T14:00:00+09:00"), PostingRules.classStart("2026-12-10", "14:00 ~ 16:00", null))
        assertEquals(at("2026-12-10T05:00:00Z"), PostingRules.classStart("2026-12-11", "9:00", "2026-12-10T05:00:00Z"))
        assertNull(PostingRules.classStart("2026-12-10", "미정", null)); assertNull(PostingRules.classStart("-", "9:00", null))
    }

    @Test fun 등록일은_한국_날짜() = assertEquals("2026.12.10", PostingRules.dotDate("2026-12-09T15:30:00.000Z"))

    @Test fun 출연료_문구() {
        assertEquals("10만원 미만", PostingLabels.castingFee("F0_10", "10만원 미만"))
        assertEquals("추후 협의 · 식대 별도", PostingLabels.castingFee("NEGOTIABLE", "식대 별도"))
        assertEquals("회당 5만원", PostingLabels.castingFee(null, "회당 5만원")); assertNull(PostingLabels.castingFee(null, " "))
    }
}
