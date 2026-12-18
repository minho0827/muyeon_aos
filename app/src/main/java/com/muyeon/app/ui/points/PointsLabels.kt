package com.muyeon.app.ui.points

import androidx.annotation.StringRes
import com.muyeon.app.R
import com.muyeon.app.ui.points.shortage.PointShortageState
import com.muyeon.domain.model.points.PointEntry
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
        // ★ 2026-12-16 포인트 2차 — 미션 적립(mission_<미션 코드>) · 회수 · 기능 쓰기(point-missions.rules · point-features.rules)
        "mission_attendance" -> R.string.points_reason_attendance
        "mission_draw" -> R.string.points_reason_draw
        "mission_draw_bonus" -> R.string.points_reason_draw_bonus
        "mission_signup" -> R.string.points_reason_signup_bonus
        "mission_comment" -> R.string.points_reason_style_comment
        "mission_style_post" -> R.string.points_reason_style_post
        "mission_share_visit" -> R.string.points_reason_share_visit
        "mission_invite" -> R.string.points_reason_invite
        "mission_lesson_create" -> R.string.points_reason_lesson_template_create
        "mission_scrap_received" -> R.string.points_reason_lesson_like
        "mission_request_received" -> R.string.points_reason_lesson_request
        "mission_lesson_confirmed" -> R.string.points_reason_lesson_confirmed
        "mission_review_received" -> R.string.points_reason_review_received
        "mission_review_photo_received" -> R.string.points_reason_photo_review_received
        "mission_review_write" -> R.string.points_reason_review_write
        "mission_review_photo_write" -> R.string.points_reason_photo_review_write
        "mission_review_helpful" -> R.string.points_reason_review_helpful
        "mission_profile_teacher" -> R.string.points_reason_profile_teacher
        "mission_profile_dancer" -> R.string.points_reason_profile_dancer
        "mission_profile_complete" -> R.string.points_reason_profile_complete
        "mission_academy_verified" -> R.string.points_reason_academy_verify
        "mission_sns_instagram" -> R.string.points_reason_sns_instagram
        "mission_sns_youtube" -> R.string.points_reason_sns_youtube
        "mission_sns_kakao" -> R.string.points_reason_sns_kakao
        "mission_revoke" -> R.string.points_reason_mission_revoke
        // ★ 2026-12-17 포인트 계속 모으기 A안
        "mission_quote_reply" -> R.string.points_reason_quote_reply
        "mission_quote_booked" -> R.string.points_reason_quote_booked
        "mission_beet_harvest" -> R.string.points_reason_beet_harvest
        "mission_pickup" -> R.string.points_reason_pickup
        "mission_qna_adopted" -> R.string.points_reason_qna_adopted
        "mission_promo_visit" -> R.string.points_reason_promo_visit
        "mission_promo_request" -> R.string.points_reason_promo_request
        "spend_feature" -> R.string.points_reason_spend_feature
        "refund_feature" -> R.string.points_reason_refund_feature
        else -> if (reason.startsWith("mission_sns_")) R.string.points_reason_sns else R.string.points_reason_unknown
    }

    /**
     * ★ 2026-12-19 내역 줄 문구 — spend_feature 는 기능 이름, refund_feature 는 "기능 이름 환불".
     *   기능 키를 모르면 예전 문구(기능 사용 · 기능 사용 환불) 그대로.
     */
    fun reasonText(entry: PointEntry, str: (Int) -> String, fmt: (Int, String) -> String): String {
        val f = PointShortageState.featureLabel(entry.feature)
        return when {
            f != null && entry.reason == "spend_feature" -> str(f)
            f != null && entry.reason == "refund_feature" -> fmt(R.string.points_reason_refund_feature_of, str(f))
            else -> str(reason(entry.reason))
        }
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
