package com.muyeon.app.ui.quote.compose

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.muyeon.app.result.ResultActivity
import com.muyeon.app.result.ResultKeys
import com.muyeon.app.result.findActivity
import com.muyeon.app.result.resultKeys
import com.muyeon.app.result.resultPayload
import com.muyeon.app.ui.quote.QuoteFull
import com.muyeon.app.ui.quote.gate.QuoteProfileGate

/**
 * ★ 2026-12-18 견적 작성 전체 화면을 여는 값 — 요약 카드 글자(카드 제목 · 대상 · 지역)는 목록이 이미 가진 값을 넘긴다(없으면 전공 · 지역).
 *  @param prefillAutoMessage 내 자동 인사로 보내는 말을 미리 채운다(요청 상세 화면에서 열 때 — 웹 QuoteRespond 프리필).
 *  @param allowDecline 나를 지정한 요청이면 아래에 정중히 거절.
 */
data class QuoteComposeRequest(
    val quoteId: Int,
    val categoryId: String? = null,
    val title: String? = null,
    val sub: String? = null,
    val prefillAutoMessage: Boolean = false,
    val allowDecline: Boolean = true,
) {
    companion object {
        fun of(q: QuoteFull, title: String? = null, sub: String? = null, prefill: Boolean = false, allowDecline: Boolean = true) =
            QuoteComposeRequest(q.id, q.categoryId, title, sub, prefill, allowDecline)
    }
}

/** 작성 화면이 돌려준 결과 — 보냄([roomId] 고객 채팅방, 비회원 요청이면 null) 또는 정중히 거절([declined]). */
data class QuoteComposeOutcome(val quoteId: Int, val roomId: Int?, val guest: Boolean, val declined: Boolean) {
    fun toBundle(): Bundle = Bundle().apply {
        putInt(K_QUOTE, quoteId)
        roomId?.let { putInt(K_ROOM, it) }
        putBoolean(K_GUEST, guest)
        putBoolean(K_DECLINED, declined)
        putBoolean(K_SENT, !declined)
    }

    companion object {
        const val K_QUOTE = "composedQuoteId"
        const val K_ROOM = "roomId"
        const val K_GUEST = "guest"
        const val K_DECLINED = "declined"
        const val K_SENT = "sent"

        fun from(b: Bundle?): QuoteComposeOutcome? {
            if (b == null || !b.containsKey(K_QUOTE)) return null
            return QuoteComposeOutcome(
                quoteId = b.getInt(K_QUOTE),
                roomId = if (b.containsKey(K_ROOM)) b.getInt(K_ROOM) else null,
                guest = b.getBoolean(K_GUEST),
                declined = b.getBoolean(K_DECLINED),
            )
        }
    }
}

/**
 * onActivityResult 와 같은 일 — 작성 화면을 띄우고 보낸 결과만 받는다. 뒤로 닫기 · 실패면 null(부르는 쪽은 아무것도 안 바꾼다).
 */
class QuoteComposeContract : ActivityResultContract<QuoteComposeRequest, QuoteComposeOutcome?>() {
    /** 결과 키(QUOTES 등) — 부모가 ResultActivity 면 자기 결과에 합친다. */
    var lastKeys: Set<String> = emptySet()
        private set
    var lastPayload: Bundle? = null
        private set

    override fun createIntent(context: Context, input: QuoteComposeRequest): Intent = QuoteComposeActivity.intent(context, input)

    override fun parseResult(resultCode: Int, intent: Intent?): QuoteComposeOutcome? {
        lastKeys = intent.resultKeys()
        lastPayload = intent.resultPayload()
        if (resultCode != Activity.RESULT_OK) return null
        return QuoteComposeOutcome.from(intent.resultPayload()?.getBundle(ResultKeys.QUOTES))
    }
}

/**
 * 작성 시트 자리에 둔다 — [gate] 를 지나 작성 차례가 되면 전체 화면을 한 번 띄우고, 돌아오면 [gate] 를 닫고 [onResult].
 *  같은 요청으로 다시 그려져도(화면 회전 · 프로세스 정리 뒤) 두 번 띄우지 않는다.
 */
@Composable
fun QuoteComposeOpener(gate: QuoteProfileGate, quote: QuoteFull, request: QuoteComposeRequest, onResult: (QuoteComposeOutcome?) -> Unit) {
    val context = LocalContext.current
    val done by rememberUpdatedState(onResult)
    var launched by rememberSaveable(quote.id) { mutableStateOf(false) }
    val contract = remember { QuoteComposeContract() }
    val launcher = rememberLauncherForActivityResult(contract) { out ->
        if (contract.lastKeys.isNotEmpty()) (context.findActivity() as? ResultActivity)?.absorbChildResult(contract.lastKeys, contract.lastPayload)
        launched = false
        gate.close()
        done(out)
    }
    LaunchedEffect(quote.id) {
        if (!launched) {
            launched = true
            launcher.launch(
                request,
                androidx.core.app.ActivityOptionsCompat.makeCustomAnimation(context, com.muyeon.app.R.anim.quote_compose_up_in, com.muyeon.app.R.anim.quote_compose_hold),
            )
        }
    }
}
