package com.muyeon.app.ui.points

import androidx.annotation.StringRes
import com.muyeon.app.R
import com.muyeon.domain.model.points.PointsHistoryType

/** ★ 2026-12-08 포인트 문구 고르기 — 서버 값 → strings.xml 키(표에 없는 사유는 '포인트'). */
object PointsLabels {
    @StringRes
    fun reason(reason: String): Int = when (reason) {
        "style_view" -> R.string.points_reason_style_view
        "admin_grant" -> R.string.points_reason_admin_grant
        "admin_revoke" -> R.string.points_reason_admin_revoke
        "spend_lesson_deposit" -> R.string.points_reason_spend_lesson_deposit
        "refund_lesson_deposit" -> R.string.points_reason_refund_lesson_deposit
        "expire" -> R.string.points_reason_expire
        "withdraw_forfeit" -> R.string.points_reason_withdraw_forfeit
        "signup_bonus" -> R.string.points_reason_signup_bonus
        "lesson_template_create" -> R.string.points_reason_lesson_template_create
        "lesson_template_revoke" -> R.string.points_reason_lesson_template_revoke
        else -> R.string.points_reason_unknown
    }

    @StringRes
    fun filter(type: PointsHistoryType): Int = when (type) {
        PointsHistoryType.ALL -> R.string.points_filter_all
        PointsHistoryType.EARN -> R.string.points_filter_earn
        PointsHistoryType.SPEND -> R.string.points_filter_spend
        PointsHistoryType.EXPIRE -> R.string.points_filter_expire
    }

    @StringRes
    fun tab(tab: PointsTab): Int = when (tab) {
        PointsTab.HISTORY -> R.string.points_tab_history
        PointsTab.GUIDE -> R.string.points_tab_guide
    }
}
