package com.muyeon.app.ui.common.banner

import com.muyeon.app.service.ChatNotifier
import com.muyeon.app.ui.common.banner.TopBannerRules.PushRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-05 위 배너 시간(영상 0.15초 내려옴 · 3.3초 머묾 · 0.1초 올라감)과 채팅 푸시 갈림길. */
class TopBannerTest {
    @Test fun `배너 시간 - 영상 수치`() {
        assertEquals(150, TopBannerTimings.ENTER_MS)
        assertEquals(3300L, TopBannerTimings.HOLD_MS)
        assertEquals(100, TopBannerTimings.EXIT_MS)
        assertEquals(3450L, TopBannerTimings.VISIBLE_MS)
        assertTrue(TopBannerTimings.isShowing(1000, 1000))
        assertTrue(TopBannerTimings.isShowing(1000, 4449))
        assertFalse(TopBannerTimings.isShowing(1000, 4450))
    }

    @Test fun `앱 쓰는 중 채팅은 배너, 보고 있는 방은 아무것도, 뒤에 있으면 시스템 알림`() {
        assertEquals(PushRoute.BANNER, TopBannerRules.routeChatPush(true, true, 3, null))
        assertEquals(PushRoute.BANNER, TopBannerRules.routeChatPush(true, true, 3, 4))
        assertEquals(PushRoute.SKIP, TopBannerRules.routeChatPush(true, true, 3, 3))
        assertEquals(PushRoute.SYSTEM, TopBannerRules.routeChatPush(false, true, 3, 3))
        assertEquals(PushRoute.SYSTEM, TopBannerRules.routeChatPush(true, false, 3, null))
        assertEquals(PushRoute.SYSTEM, TopBannerRules.routeChatPush(true, true, null, null))
    }

    @Test fun `새 배너는 바꾸고, 지난 배너 닫기는 무시`() {
        val a = TopBannerItem(null, "a", "a", key = 1)
        val b = TopBannerItem(null, "b", "b", key = 2)
        TopBannerCenter.show(a)
        TopBannerCenter.show(b)
        TopBannerCenter.dismiss(1)
        assertEquals(b, TopBannerCenter.current.value)
        TopBannerCenter.dismiss(2)
        assertNull(TopBannerCenter.current.value)
    }

    @Test fun `채팅 알림 - 방마다 한 번호, 채팅 type 만`() {
        assertEquals(ChatNotifier.notificationId(5), ChatNotifier.notificationId(5))
        assertNotEquals(ChatNotifier.notificationId(5), ChatNotifier.notificationId(6))
        assertTrue(ChatNotifier.isChatPush("chat_message", 5))
        assertTrue(ChatNotifier.isChatPush("chat_request", 5))
        assertTrue(ChatNotifier.isChatPush(null, 5)) // 옛 서버(type 없음)
        assertFalse(ChatNotifier.isChatPush("QUOTE_NEW", 5))
        assertFalse(ChatNotifier.isChatPush("chat_message", null))
    }
}
