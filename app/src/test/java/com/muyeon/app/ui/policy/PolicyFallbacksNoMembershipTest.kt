package com.muyeon.app.ui.policy

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** ★ 2026-12-21 앱 기본 약관 문구 — 멤버십·구독 말이 없고, paid 는 '포인트 이용약관'. */
class PolicyFallbacksNoMembershipTest {
    private val file = listOf("../data/src/main/assets/policy_fallbacks.json", "data/src/main/assets/policy_fallbacks.json")
        .map(::File).first { it.exists() }
    private val docs = JSONObject(file.readText()).getJSONObject("documents")

    @Test fun `멤버십·구독·자동결제 말이 없다`() {
        val text = file.readText()
        listOf("멤버십", "구독", "정기결제", "자동결제", "자동갱신").forEach { assertFalse(it, text.contains(it)) }
    }

    @Test fun `paid 는 포인트 이용약관`() {
        assertEquals("포인트 이용약관", docs.getJSONObject("paid").getString("title"))
        assertTrue(docs.getJSONObject("paid").getString("md").startsWith("## 무용연 포인트 이용약관"))
    }
}
