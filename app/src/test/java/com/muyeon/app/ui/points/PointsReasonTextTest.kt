package com.muyeon.app.ui.points

import com.muyeon.app.R
import com.muyeon.app.ui.points.shortage.PointShortageState
import com.muyeon.domain.model.points.PointEntry
import org.junit.Assert.assertEquals
import org.junit.Test

/** ★ 2026-12-19 기능 사용 줄은 무엇에 썼는지 보여 준다. */
class PointsReasonTextTest {
    private val names = mapOf(
        R.string.points_feature_quote to "견적 보내기",
        R.string.power_feature_label to "파워 공고",
        R.string.points_reason_spend_feature to "기능 사용",
        R.string.points_reason_refund_feature to "기능 사용 환불",
        R.string.points_reason_style_view to "스타일 보기",
    )
    private fun text(reason: String, feature: String?) = PointsLabels.reasonText(
        PointEntry(1, -100, reason, 0, null, "2026-12-19T00:00:00Z", feature),
        { names.getValue(it) },
        { id, a -> assertEquals(R.string.points_reason_refund_feature_of, id); "$a 환불" },
    )

    @Test fun `사용은 기능 이름`() = assertEquals("견적 보내기", text("spend_feature", "QUOTE_SEND"))

    @Test fun `환불은 기능 이름 환불`() = assertEquals("파워 공고 환불", text("refund_feature", "POSTING_POWER"))

    @Test fun `모르는 키나 키 없음은 예전 문구`() {
        assertEquals("기능 사용", text("spend_feature", "NEW_THING"))
        assertEquals("기능 사용 환불", text("refund_feature", null))
    }

    @Test fun `다른 사유는 그대로`() = assertEquals("스타일 보기", text("style_view", "QUOTE_SEND"))

    @Test fun `12개 기능 모두 이름이 있다`() {
        listOf(
            "QUOTE_SEND", "LESSON_REQUEST", "LESSON_REQUEST_BROADCAST", "POSTING", "RESUME_VIEW", "SUB_DISPATCH",
            "AI_TEXT", "AI_IMAGE", "AUTO_QUOTE", "BEET_SNACK", "POSTING_BUMP", "REMIND", "POSTING_POWER",
        ).forEach { assert(PointShortageState.featureLabel(it) != null) { it } }
    }
}
