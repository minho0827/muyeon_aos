package com.muyeon.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** ★ 2026-12-21 대타 매너 온도(/subManner) · 대타 평가(/sub-rating/:id — 푸시 주소)는 앱 화면(로그인 필요). */
class NativeRoutesSubMannerTest {
    @Test fun subMannerOpensApp() {
        assertEquals(NativeRoutes.Target.Route(Screen.SubManner.route, auth = true), NativeRoutes.resolve("/subManner"))
    }

    @Test fun subRatingOpensApp() {
        assertEquals(NativeRoutes.Target.Route("subRating/123", auth = true), NativeRoutes.resolve("/sub-rating/123"))
        assertEquals(NativeRoutes.Target.Route("subRating/7", auth = true), NativeRoutes.resolve("/sub-rating/7/"))
        assertNull(NativeRoutes.resolve("/sub-rating/abc"))
    }
}
