package com.muyeon.app.ui.style

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
}
