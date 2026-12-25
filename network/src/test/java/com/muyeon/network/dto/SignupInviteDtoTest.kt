package com.muyeon.network.dto

import com.muyeon.network.dto.auth.RegisterBody
import com.muyeon.network.dto.auth.SocialCompleteBody
import com.squareup.moshi.Moshi
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-08 친구 초대 — 가입 몸통의 inviteCode·inviteSource 는 있을 때만 보낸다(null 칸은 빠짐). */
class SignupInviteDtoTest {
    private val moshi = Moshi.Builder().build()

    @Test fun `초대 코드 없으면 칸이 빠진다`() {
        val reg = moshi.adapter(RegisterBody::class.java).toJson(RegisterBody("a@b.co", "pw", "n", agreements = mapOf("terms" to true)))
        assertFalse(reg.contains("inviteCode"))
        assertFalse(reg.contains("inviteSource"))
        val social = moshi.adapter(SocialCompleteBody::class.java).toJson(SocialCompleteBody("n"))
        assertFalse(social.contains("invite"))
    }

    @Test fun `간식 초대 코드는 따로 싣고 없으면 빠진다`() {
        val reg = moshi.adapter(RegisterBody::class.java).toJson(RegisterBody("a@b.co", "pw", "n", agreements = mapOf("terms" to true), snackInviteCode = "AB3DEF", snackInviteSource = "APP_LINK"))
        assertTrue(reg.contains("\"snackInviteCode\":\"AB3DEF\"")); assertTrue(reg.contains("\"snackInviteSource\":\"APP_LINK\"")); assertFalse(reg.contains("\"inviteCode\""))
        val social = moshi.adapter(SocialCompleteBody::class.java).toJson(SocialCompleteBody("n", snackInviteCode = "XYZ234", snackInviteSource = "AOS_REFERRER"))
        assertTrue(social.contains("\"snackInviteCode\":\"XYZ234\"")); assertTrue(social.contains("\"snackInviteSource\":\"AOS_REFERRER\""))
    }

    @Test fun `초대 코드 있으면 싣는다`() {
        val reg = moshi.adapter(RegisterBody::class.java)
            .toJson(RegisterBody("a@b.co", "pw", "n", agreements = mapOf("terms" to true), inviteCode = "AB3DEF", inviteSource = "APP_LINK"))
        assertTrue(reg.contains("\"inviteCode\":\"AB3DEF\""))
        assertTrue(reg.contains("\"inviteSource\":\"APP_LINK\""))
        val social = moshi.adapter(SocialCompleteBody::class.java).toJson(SocialCompleteBody("n", null, "XYZ234", "AOS_REFERRER"))
        assertTrue(social.contains("\"inviteCode\":\"XYZ234\""))
        assertTrue(social.contains("\"inviteSource\":\"AOS_REFERRER\""))
    }
}
