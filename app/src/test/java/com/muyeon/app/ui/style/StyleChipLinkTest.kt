package com.muyeon.app.ui.style

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class StyleChipLinkTest {
    @Test fun `스타일 둘러보기 주소만 기본 칩`() {
        assertTrue(StyleChipLink.wantsDefaultChip("/style?chip=latest"))
        assertTrue(StyleChipLink.wantsDefaultChip("/style?a=1&chip=latest"))
    }

    @Test fun `그냥 스타일 주소는 보던 칩 그대로`() {
        assertFalse(StyleChipLink.wantsDefaultChip("/style"))
        assertFalse(StyleChipLink.wantsDefaultChip("/style?"))
        assertFalse(StyleChipLink.wantsDefaultChip("/style?chip="))
        assertFalse(StyleChipLink.wantsDefaultChip("/style?tab=1"))
    }

    @Test fun `이벤트 상세 스타일 올리기 주소만 올리기 시트`() {
        assertTrue(StyleChipLink.wantsUploadSheet("/style/write?sheet=1"))
        assertFalse(StyleChipLink.wantsUploadSheet("/style/write"))
        assertFalse(StyleChipLink.wantsUploadSheet("/style?sheet=1"))
        assertFalse(StyleChipLink.wantsUploadSheet("/style/write?sheet=0"))
        assertEquals(com.muyeon.app.navigation.NativeRoutes.Target.Tab(com.muyeon.app.ui.main.MainTab.STYLE),
            com.muyeon.app.navigation.NativeRoutes.resolve("/style/write?sheet=1"))
        assertTrue(com.muyeon.app.navigation.NativeRoutes.resolve("/style/write") is com.muyeon.app.navigation.NativeRoutes.Target.Route)
    }
}
