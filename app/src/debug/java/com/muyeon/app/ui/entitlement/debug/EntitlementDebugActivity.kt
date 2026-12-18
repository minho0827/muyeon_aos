package com.muyeon.app.ui.entitlement.debug

import android.app.Activity
import android.os.Bundle
import com.muyeon.app.ui.quote.QuoteWizardActivity
import com.muyeon.app.utils.TokenManager

/**
 * ★ 2026-12-16 디버그 빌드 전용 — 운영 서버 없이 무료 횟수·유료 안내(EntitlementStore · PaywallRouter)를 레슨 요청 위저드로 본다.
 *
 *   adb shell am start -S -n com.muyeon.app/.ui.entitlement.debug.EntitlementDebugActivity
 *     --es audience LIMITED    LIMITED(학원·공연팀) | GENERAL
 *     --es tier ""             "" = 무료 | BASIC | STANDARD | PRO
 *     --ei used 0              이번 달 이미 보낸 수(3 이면 학원 1:1 다음 요청이 4번째)
 *     --ez fail false          /me/entitlements 실패(막지 않아야 한다)
 *     --es teacher ""          지정 요청 강사 id(주면 1:1 · 없으면 여러 강사 요청)
 *     --ez logout false        가짜 토큰 지우고 끝
 *
 *   요청 기록: adb logcat -s EntitlementStub
 */
class EntitlementDebugActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EntitlementStub.install()
        EntitlementStub.config = EntitlementStub.Config(
            audience = intent.getStringExtra("audience") ?: "LIMITED",
            tier = intent.getStringExtra("tier")?.ifEmpty { null },
            used = intent.getIntExtra("used", 0),
            fail = intent.getBooleanExtra("fail", false),
        )
        if (intent.getBooleanExtra("logout", false)) {
            if (TokenManager.getAccessToken(this) == FAKE) TokenManager.clearTokens(this)
            finish(); return
        }
        if (TokenManager.getAccessToken(this).isNullOrEmpty()) TokenManager.saveTokens(this, FAKE, FAKE)
        getSharedPreferences("muyeon.quoteQuestionnaire", MODE_PRIVATE).edit().clear().apply()
        startActivity(QuoteWizardActivity.intent(this, "ballet", intent.getStringExtra("teacher")?.ifEmpty { null }))
        finish()
    }

    companion object {
        const val FAKE = "entitlement.stub.token"
    }
}
