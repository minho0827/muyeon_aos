package com.muyeon.app.ui.quote.compose

import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.muyeon.app.R
import com.muyeon.app.result.ResultActivity
import com.muyeon.app.result.ResultKeys
import com.muyeon.app.ui.common.setEdgeContent

/**
 * ★ 2026-12-18 견적 작성 전체 화면 — 예전에는 목록 위 시트(Dialog)였다. 아래에서 올라오고, 보내면 결과를 돌려주고 닫힌다.
 *   - 보냄 · 거절: QUOTES 결과 + [QuoteComposeOutcome] (부르는 쪽이 상세 시트를 닫고 "견적을 보냈습니다" · 그 카드만 '보낸 견적').
 *   - 뒤로 · 실패: 결과 없음 — 부르는 쪽은 아무것도 바꾸지 않는다(상세 시트로 그대로 돌아간다).
 */
class QuoteComposeActivity : ResultActivity() {

    private var outcome: QuoteComposeOutcome? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val req = QuoteComposeRequest(
            quoteId = intent.getIntExtra(EXTRA_ID, 0),
            categoryId = intent.getStringExtra(EXTRA_CAT),
            title = intent.getStringExtra(EXTRA_TITLE),
            sub = intent.getStringExtra(EXTRA_SUB),
            prefillAutoMessage = intent.getBooleanExtra(EXTRA_PREFILL, false),
            allowDecline = intent.getBooleanExtra(EXTRA_DECLINE, true),
        )
        if (req.quoteId <= 0) { finish(); return }
        // ★ 12-18 저녁 iOS 작성 화면처럼 흰 머리 — 상태 표시줄도 흰색(아이콘은 머리가 검정으로 맞춘다).
        setEdgeContent(statusBar = com.muyeon.app.ui.theme.AppColors.Surface) {
            QuoteComposeScreen(
                request = req,
                onClose = { finish() },
                onDone = { out ->
                    outcome = out
                    putResultPayload(ResultKeys.QUOTES, out.toBundle())
                    finish()
                },
            )
        }
    }

    override fun finish() {
        // 보내지 않고 닫으면 결과 없음(뒤 화면은 그대로) — ResultActivity 기본 키를 쓰지 않는다.
        if (outcome == null) setResult(RESULT_CANCELED)
        super.finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(R.anim.quote_compose_hold, R.anim.quote_compose_down_out)
    }

    companion object {
        private const val EXTRA_ID = "quoteId"
        private const val EXTRA_CAT = "categoryId"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_SUB = "sub"
        private const val EXTRA_PREFILL = "prefill"
        private const val EXTRA_DECLINE = "decline"

        fun intent(context: Context, r: QuoteComposeRequest): Intent = Intent(context, QuoteComposeActivity::class.java)
            .putExtra(EXTRA_ID, r.quoteId)
            .putExtra(EXTRA_CAT, r.categoryId)
            .putExtra(EXTRA_TITLE, r.title)
            .putExtra(EXTRA_SUB, r.sub)
            .putExtra(EXTRA_PREFILL, r.prefillAutoMessage)
            .putExtra(EXTRA_DECLINE, r.allowDecline)
            .putExtra(ResultKeys.EXTRA_FROM_NATIVE, true)
    }
}
