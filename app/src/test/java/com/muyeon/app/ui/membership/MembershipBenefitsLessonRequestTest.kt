package com.muyeon.app.ui.membership

import com.muyeon.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** ★ 2026-12-16 멤버십 혜택 레슨 요청 줄 — 스토어 audience 로 학원(lessonRequests)·일반(generalLessonRequests) 한도를 고른다. */
class MembershipBenefitsLessonRequestTest {
    private fun limits(academy: Int?, general: Int?) = MembershipLimits(
        postings = -1, lessons = 3, resumeViews = 0, autoQuotes = 0, boostWeight = 0, performanceDays = 30,
        lessonRequests = academy, generalLessonRequests = general,
    )

    @Test fun `학원·공연팀(LIMITED)은 lessonRequests`() {
        assertEquals(R.string.paywall_benefit_academy_request_unlimited to -1, MembershipBenefits.lessonRequestLine(limits(-1, 2), "LIMITED"))
        assertEquals(R.string.paywall_benefit_academy_request_limited to 3, MembershipBenefits.lessonRequestLine(limits(3, 2), "LIMITED"))
    }

    @Test fun `일반·모름은 generalLessonRequests`() {
        assertEquals(R.string.paywall_benefit_lesson_request_limited to 2, MembershipBenefits.lessonRequestLine(limits(-1, 2), "GENERAL"))
        assertEquals(R.string.paywall_benefit_lesson_request_unlimited to -1, MembershipBenefits.lessonRequestLine(limits(-1, -1), null))
    }

    @Test fun `0·값 없음(구 서버)이면 줄 없음`() {
        assertNull(MembershipBenefits.lessonRequestLine(limits(0, 2), "LIMITED"))
        assertNull(MembershipBenefits.lessonRequestLine(limits(null, null), "GENERAL"))
        assertNull(MembershipBenefits.lessonRequestLine(null, "GENERAL"))
    }
}
