package com.muyeon.app.ui.quote.confirm

import com.muyeon.app.ui.common.NativeHttp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * 회원이 받은 견적 하나를 열었다는 기록 — POST /quotes/responses/:responseId/open { channel: "AOS" }(실패 무시).
 *   ★ 2026-12-25 강사에게 보이던 '이 회원의 견적 확인' 카드는 뺐다(사용자 결정). 기록만 계속 쌓는다.
 */
interface QuoteOpenRepository {
    suspend fun markOpened(responseId: Int): Result<Unit>
}

class QuoteOpenApi(private val http: NativeHttp) : QuoteOpenRepository {
    override suspend fun markOpened(responseId: Int): Result<Unit> =
        http.call("/quotes/responses/$responseId/open", "POST", JSONObject().put("channel", CHANNEL)).map { }

    companion object {
        const val CHANNEL = "AOS"
    }
}

/**
 * 같은 화면 · 같은 견적은 한 번만 서버에 알린다(화면 막지 않음).
 *   화면마다 하나(remember) — 화면을 다시 열면 다시 알린다(서버가 첫 확인만 센다).
 */
class QuoteResponseOpenTracker(
    private val repo: QuoteOpenRepository,
    private val scope: CoroutineScope,
) {
    private val sent = mutableSetOf<Int>()

    fun opened(responseId: Int?) {
        val id = responseId?.takeIf { it > 0 } ?: return
        if (!sent.add(id)) return
        scope.launch { repo.markOpened(id) }
    }
}
