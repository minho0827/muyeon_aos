package com.muyeon.app.ui.reqlist

import com.muyeon.app.ui.quotefeed.QuoteFeedViewModel
import com.muyeon.app.ui.reqlist.components.ReqViewer
import com.muyeon.app.ui.reqlist.components.reqViewerOf
import com.muyeon.domain.model.reqlist.ReqViewMode
import org.junit.Assert.assertEquals
import org.junit.Test

/** 12-19 요청서 상세 시트 C안 — 누가 보나에 따라 아래 버튼 줄 · 일반 회원 목록 보기 셋 기억. */
class ReqViewerTest {
    @Test fun mineFirst() = assertEquals(ReqViewer.MINE, reqViewerOf(isMine = true, loggedIn = true, canProvide = true))
    @Test fun guest() = assertEquals(ReqViewer.GUEST, reqViewerOf(isMine = false, loggedIn = false, canProvide = false))
    @Test fun teacher() = assertEquals(ReqViewer.TEACHER, reqViewerOf(isMine = false, loggedIn = true, canProvide = true))
    @Test fun general() = assertEquals(ReqViewer.GENERAL, reqViewerOf(isMine = false, loggedIn = true, canProvide = false))

    @Test fun oldViewValues() {
        assertEquals(ReqViewMode.GRID, QuoteFeedViewModel.viewOf("half"))
        assertEquals(ReqViewMode.LARGE, QuoteFeedViewModel.viewOf("basic"))
        assertEquals(ReqViewMode.COMPACT, QuoteFeedViewModel.viewOf("compact"))
        assertEquals(ReqViewMode.GRID, QuoteFeedViewModel.viewOf(null))
    }
}
