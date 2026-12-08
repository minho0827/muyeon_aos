package com.muyeon.app.navigation

import org.junit.Assert.assertNull
import org.junit.Test

/** ★ 2026-12-08 친구 초대 — 초대 안내(/i/:code)·내 초대 현황(/events/friend-invite)은 앱 화면이 없어 웹 창으로 연다(null). */
class NativeRoutesInviteTest {
    @Test fun inviteOpensWeb() {
        assertNull(NativeRoutes.resolve("/i/AB3DEF"))
        assertNull(NativeRoutes.resolve("/events/friend-invite"))
    }
}
