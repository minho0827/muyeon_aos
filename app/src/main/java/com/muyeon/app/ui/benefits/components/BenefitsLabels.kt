package com.muyeon.app.ui.benefits.components

import androidx.annotation.StringRes
import com.muyeon.app.R
import com.muyeon.domain.model.points.BenefitIneligibleReason

/** ★ 2026-12-08 혜택 문구 고르기(서버 값 → 문구 자원). */
object BenefitsLabels {
    @StringRes
    fun reason(r: BenefitIneligibleReason?): Int = when (r) {
        BenefitIneligibleReason.IDENTITY -> R.string.benefits_reason_identity
        BenefitIneligibleReason.AGE -> R.string.benefits_reason_age
        BenefitIneligibleReason.STATUS, BenefitIneligibleReason.EXCLUDED, null -> R.string.benefits_reason_not_target
    }
}
