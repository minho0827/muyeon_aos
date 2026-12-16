package com.muyeon.app.ui.benefits.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.muyeon.app.R
import com.muyeon.domain.model.points.BenefitMission
import com.muyeon.domain.model.points.MissionGroup

/**
 * ★ 2026-12-16 미션 묶음 이름 · 미션 그림 — 앱에 있는 그림만 쓴다(새 그림은 시안 3개 확인 뒤).
 *   인스타그램·유튜브·카카오 채널 로고는 앱에 없어 SNS 묶음은 사진기 그림(ic_menu_camera)으로 둔다.
 */
object MissionLabels {
    @StringRes
    fun group(g: MissionGroup): Int = when (g) {
        MissionGroup.DAILY -> R.string.benefits_group_daily
        MissionGroup.ACTIVITY -> R.string.benefits_group_activity
        MissionGroup.LESSON -> R.string.benefits_group_lesson
        MissionGroup.REVIEW -> R.string.benefits_group_review
        MissionGroup.PROFILE -> R.string.benefits_group_profile
        MissionGroup.SNS -> R.string.benefits_group_sns
        MissionGroup.INVITE -> R.string.benefits_group_invite
    }

    @DrawableRes
    fun icon(m: BenefitMission): Int {
        val c = m.code
        return when {
            c.contains("comment") -> R.drawable.ic_chat_bubble
            c.contains("like") || c.contains("scrap") -> R.drawable.ic_web_heart_line
            c.contains("style") -> R.drawable.ic_tab_style
            c.contains("academy") -> R.drawable.ic_menu_building_filled
            c.contains("review") -> R.drawable.ic_menu_star_filled
            c.contains("share") -> R.drawable.ic_shop_share
            else -> when (m.group) {
                MissionGroup.DAILY -> R.drawable.ic_web_calendar
                MissionGroup.ACTIVITY -> R.drawable.ic_tab_community
                MissionGroup.LESSON -> R.drawable.ic_tab_note
                MissionGroup.REVIEW -> R.drawable.ic_menu_star_filled
                MissionGroup.PROFILE -> R.drawable.ic_web_user
                MissionGroup.SNS -> R.drawable.ic_menu_camera
                MissionGroup.INVITE -> R.drawable.ic_paper_plane
            }
        }
    }
}
