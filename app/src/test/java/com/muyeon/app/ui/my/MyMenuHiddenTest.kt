package com.muyeon.app.ui.my

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-06 MY 숨김 메뉴 — 모든 유형에서 뺀다(웹 myMenuRules MY_HIDDEN · iOS 와 같은 표). */
class MyMenuHiddenTest {
    private fun item(t: String, path: String? = null, bridge: String? = null) = MyMenuItem(t, "myinfo", path, bridge)

    @Test fun dropsHiddenItemsAndEmptyGroups() {
        val groups = listOf(
            listOf(item("개인정보 관리", "/profileEdit"), item("학원 연결", "/my/academyInvites", "academyInvites")),
            listOf(item("내가 예약한 내역", "/myReservations"), item("공간 예약 내역", bridge = "mySpaceBookings"),
                item("내 공간 관리", bridge = "mySpaces"), item("내 양도 글", bridge = "myStudioTransfers")),
            listOf(item("알림함", "/notifications", "notifications"), item("1:1 문의", "/support/inquiries"),
                item("상담 채팅", "/support/chat"), item("의견 남기기", "/support/feedback"), item("FAQ", "/faq")),
            listOf(item("내 공간 관리", "/mySpaces")),
        )
        val out = MyMenuBuilder.dropHidden(groups)
        assertEquals(listOf(listOf("개인정보 관리"), listOf("내가 예약한 내역"), listOf("알림함", "상담 채팅")), out.map { g -> g.map { it.title } })
    }

    @Test fun matchesPathWithoutQueryOnly() {
        assertTrue(MyMenuBuilder.isHidden(item("FAQ", "/faq?from=my")))
        assertFalse(MyMenuBuilder.isHidden(item("FAQs", "/faqs")))
        assertFalse(MyMenuBuilder.isHidden(item("상담 채팅", "/support/chat")))
    }
}
