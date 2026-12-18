package com.muyeon.app.ui.benefits

import com.muyeon.app.ui.benefits.components.MissionRowRules
import com.muyeon.app.ui.benefits.components.MissionRowRules.Action
import com.muyeon.domain.model.points.MissionGroup
import com.muyeon.domain.model.points.MissionState
import org.junit.Assert.assertEquals
import org.junit.Test

/** ★ 2026-12-18 SNS 인증 1안 — 미션 줄 오른쪽 모양 · 보조 글. */
class MissionRowRulesTest {
    private fun sns(state: MissionState, rejected: Boolean = false, note: String? = null) =
        mission("sns_instagram", state, MissionGroup.SNS).copy(subtitle = "@muyeon.official", rejected = rejected, rejectedNote = note)

    @Test fun sns_waiting_is_admin_review_chip_not_date() {
        assertEquals(Action.REVIEWING, MissionRowRules.action(sns(MissionState.WAITING), hasDate = true))
        assertEquals(Action.REVIEWING, MissionRowRules.action(sns(MissionState.WAITING), hasDate = false))
    }

    @Test fun non_sns_waiting_unchanged() {
        assertEquals(Action.WAITING_DATE, MissionRowRules.action(mission("profile_dancer", MissionState.WAITING, MissionGroup.PROFILE), true))
        assertEquals(Action.WAITING, MissionRowRules.action(mission("profile_dancer", MissionState.WAITING, MissionGroup.PROFILE), false))
        assertEquals(Action.WAITING, MissionRowRules.action(mission("request_received", MissionState.WAITING, MissionGroup.LESSON), true))
    }

    @Test fun rejected_go_is_retry_and_plain_go_is_go() {
        assertEquals(Action.RETRY, MissionRowRules.action(sns(MissionState.GO, rejected = true), false))
        assertEquals(Action.GO, MissionRowRules.action(sns(MissionState.GO), false))
        assertEquals(Action.CLAIM, MissionRowRules.action(sns(MissionState.CLAIM), false))
        assertEquals(Action.DONE, MissionRowRules.action(sns(MissionState.DONE), false))
    }

    @Test fun rejected_subtitle_shows_reason() {
        assertEquals("반려 · 팔로우 표시가 안 보임", MissionRowRules.subtitle(sns(MissionState.GO, true, "팔로우 표시가 안 보임"), "반려"))
        assertEquals("반려", MissionRowRules.subtitle(sns(MissionState.GO, true, null), "반려"))
        assertEquals("@muyeon.official", MissionRowRules.subtitle(sns(MissionState.GO), "반려"))
        // 반려 뒤 다시 올려 확인 중이면 원래 보조 글.
        assertEquals("@muyeon.official", MissionRowRules.subtitle(sns(MissionState.WAITING, true, "x"), "반려"))
    }
}
