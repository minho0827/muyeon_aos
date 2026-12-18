package com.muyeon.app.ui.reqlist

import com.muyeon.app.ui.reqlist.components.ReqDetailAction
import com.muyeon.app.ui.reqlist.components.reqDetailAction
import com.muyeon.domain.model.reqlist.ReqListFilter
import com.muyeon.domain.model.reqlist.ReqListItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** ★ 2026-12-18 기기에 남기는 필터 · 내 지역 · 상세 시트 아래 버튼. */
class ReqListViewModelTest {
    @Test fun `필터 저장 · 읽기 — 그대로 돌아온다 · 깨진 값은 빈 필터`() {
        val f = ReqListFilter(
            regionCodes = setOf("11", "41570"), categories = setOf("ballet"), days = setOf("mon"), times = setOf("evening"),
            formats = setOf("private"), classes = setOf("adult"), methods = setOf("visitMe"), asap = true, notSent = true,
        )
        assertEquals(f, ReqListViewModel.decodeFilter(ReqListViewModel.encodeFilter(f)))
        assertEquals(ReqListFilter(), ReqListViewModel.decodeFilter(null))
        assertEquals(ReqListFilter(), ReqListViewModel.decodeFilter("{oops"))
    }

    @Test fun `내 지역 — 대표 지역 코드 앞 2자리(숫자만)`() {
        assertEquals("11", ReqListViewModel.sidoOf("11680"))
        assertEquals("41", ReqListViewModel.sidoOf("41"))
        assertNull(ReqListViewModel.sidoOf("서울"))
        assertNull(ReqListViewModel.sidoOf(null))
    }

    private fun item(sent: Boolean) = ReqListItem(
        id = 1, requesterId = 1, categoryId = "ballet", categoryLabel = null, cardTitle = null, targetSummary = null, regionLabel = null,
        sidoCodes = emptyList(), method = null, methodLabel = null, whenCode = null, whenLabel = null, dayCodes = emptyList(),
        dayLabels = emptyList(), timeLabels = emptyList(), formatLabels = emptyList(), requesterKind = "GENERAL", academyName = null,
        employmentLabel = null, payLabel = null, mySent = sent, hiddenBy = null, expiresAt = null, createdAt = null, guestRequest = false,
        memo = null, targetTeacherId = null, placeOwner = null, requesterType = null, region = null,
    )

    @Test fun `상세 시트 버튼 — 보냄 · 모자람 · 보낼 수 있음 · 포인트 꺼짐`() {
        assertEquals(ReqDetailAction.VIEW_SENT, reqDetailAction(item(true), 0, 200, true))
        assertEquals(ReqDetailAction.CHARGE, reqDetailAction(item(false), 150, 200, true))
        assertEquals(ReqDetailAction.SEND, reqDetailAction(item(false), 1624, 200, true))
        assertEquals(ReqDetailAction.SEND, reqDetailAction(item(false), null, 200, true))
        assertEquals(ReqDetailAction.SEND, reqDetailAction(item(false), 0, 200, false))
    }
}
