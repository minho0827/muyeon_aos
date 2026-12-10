package com.muyeon.app.ui.postingdetail

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.CursorPage
import com.muyeon.domain.common.refetchCursorPages
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RefetchCursorPagesTest {
    private fun page(c: String?): ApiResult<CursorPage<Int>> {
        val from = c?.toInt() ?: 0
        return ApiResult.Success(CursorPage((from until from + 20).toList(), if (from + 20 < 60) (from + 20).toString() else null))
    }

    @Test fun 보던_만큼_이어_받는다() = runTest {
        assertEquals((0 until 40).toList(), refetchCursorPages(39, { it: Int -> it }) { page(it) }.items)
        assertEquals("40", refetchCursorPages(39, { it: Int -> it }) { page(it) }.nextCursor)
        assertEquals(20, refetchCursorPages(0, { it: Int -> it }) { page(it) }.items.size)
        assertEquals(60, refetchCursorPages(999, { it: Int -> it }) { page(it) }.items.size)
    }
}
