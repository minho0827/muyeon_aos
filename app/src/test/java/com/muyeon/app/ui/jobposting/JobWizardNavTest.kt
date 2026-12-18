package com.muyeon.app.ui.jobposting

import org.junit.Assert.assertEquals
import org.junit.Test

/** ★ 12-18 위쪽 뒤로 · 기기 뒤로 = 전체 나가기(쓴 내용 있으면 팝업), 아래 [이전] = 한 단계. */
class JobWizardNavTest {
    @Test fun 쓴_내용이_있으면_어느_단계든_나가기_팝업() {
        assertEquals(JobWizardNav.Exit.PROMPT, JobWizardNav.onTopBack(dirty = true))
    }

    @Test fun 쓴_내용이_없으면_바로_나감() {
        assertEquals(JobWizardNav.Exit.CLOSE, JobWizardNav.onTopBack(dirty = false))
    }

    @Test fun 이전은_한_단계만() {
        assertEquals(2, JobWizardNav.onPrev(3)); assertEquals(0, JobWizardNav.onPrev(1)); assertEquals(0, JobWizardNav.onPrev(0))
    }
}
