package com.muyeon.app.ui.bit.debug

import android.app.Activity
import android.os.Bundle
import com.muyeon.app.ui.quote.QuoteWizardActivity
import com.muyeon.app.utils.TokenManager

/**
 * ★ 2026-12-15 디버그 빌드 전용 — 운영 서버 없이 레슨 요청 위저드(class + detail 두 질문)를 가짜 서버(BitStub)로 연다.
 *
 *   adb shell am start -S -n com.muyeon.app/.ui.bit.debug.BitRefineDebugActivity
 *     --es refine ok          ok | fail(502) | limit(429) | disabled(503) | done(바로 정리 끝)
 *     --el delay 0            답·compose 응답 지연(ms)
 *     --ez home true          home.enabled
 *     --ez long false         정리 글 12줄·500자
 *     --ez inquiry false      ★ 12-25 나이 · 성별 · 문의 질문까지(문의 칩)
 *     --el hintDelay 0        칩 응답 지연(ms)
 *     --ez oldHints false     예전 서버 응답(문의 칩 없음)
 *     --ez keepDraft false    앞에서 저장한 쓰던 내용을 남긴 채 다시 열기
 *     --es teacher ""         지정 요청 강사 id(주면 인트로 없이 바로)
 *     --ez fakeLogin false    로그인 토큰이 없을 때만 가짜 토큰을 넣는다(시험 뒤 --ez logout true 로 지움)
 *
 *   요청 기록: adb logcat -s BitStub
 */
class BitRefineDebugActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        BitStub.install()
        BitStub.reset(keepDraft = intent.getBooleanExtra("keepDraft", false))
        BitStub.config = BitStub.Config(
            refine = intent.getStringExtra("refine") ?: "ok",
            delayMs = intent.getLongExtra("delay", 0),
            homeEnabled = intent.getBooleanExtra("home", true),
            longResult = intent.getBooleanExtra("long", false),
            inquiry = intent.getBooleanExtra("inquiry", false),
            hintDelayMs = intent.getLongExtra("hintDelay", 0),
            oldHints = intent.getBooleanExtra("oldHints", false),
        )
        if (intent.getBooleanExtra("logout", false)) {
            getSharedPreferences("muyeon.quoteQuestionnaire", MODE_PRIVATE).edit().clear().commit()
            if (TokenManager.getAccessToken(this) == FAKE) TokenManager.clearTokens(this)
            finish(); return
        }
        if (intent.getBooleanExtra("fakeLogin", false) && TokenManager.getAccessToken(this).isNullOrEmpty()) {
            TokenManager.saveTokens(this, FAKE, FAKE)
        }
        // 설문 캐시(가짜 세트)를 남기지 않게 비운 뒤 연다.
        getSharedPreferences("muyeon.quoteQuestionnaire", MODE_PRIVATE).edit().clear().apply()
        startActivity(QuoteWizardActivity.intent(this, "ballet", intent.getStringExtra("teacher")?.ifEmpty { null }))
        finish()
    }

    companion object {
        const val FAKE = "bit.stub.token"
    }
}
