package com.muyeon.app.ui.bit

import com.muyeon.app.ui.quote.QuoteAnswer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import java.net.URLEncoder

/** ★ 2026-12-25 칩을 받을 때 보내는 답 — 수업 · 나이 · 성별(여러 개는 쉼표, 없는 답은 뺀다). 웹 requestHints.hintProfile 과 같다. */
data class HintProfile(val values: Map<String, String> = emptyMap()) {
    /** 쉼표 · '40s+' 의 + 까지 모두 이스케이프한다. */
    fun query(categoryId: String): String =
        (listOf("categoryId" to categoryId) + values.toList()).joinToString("&") { (k, v) -> k + "=" + URLEncoder.encode(v, "UTF-8") }

    companion object {
        val EMPTY = HintProfile()
        private val QUESTION_IDS = listOf("class", "age", "gender")

        fun of(answers: Map<String, QuoteAnswer>): HintProfile = HintProfile(
            QUESTION_IDS.mapNotNull { id ->
                answers[id]?.selectedOptionIds?.sorted()?.joinToString(",")?.takeIf { it.isNotEmpty() }?.let { id to it }
            }.toMap(),
        )
    }
}

data class RequestHintsState(val pool: BitHintPool = BitHintPool.EMPTY, val loading: Boolean = true)

/**
 * ★ 2026-12-25 레슨 요청 칩 받기 — 답이 바뀌면 다시 받고, 같은 답이면 받아 둔 것을 쓴다.
 *   못 받으면 앞서 받은 칩을 그대로 둔다(처음부터 못 받았으면 빈 풀 = 화면은 예전 그대로).
 */
class RequestHintsLoader(private val repo: BitRefineRepository?, private val categoryId: String) {
    private val _state = MutableStateFlow(RequestHintsState(loading = repo != null))
    val state: StateFlow<RequestHintsState> = _state.asStateFlow()
    private val cache = mutableMapOf<String, BitHintPool>()

    suspend fun load(profile: HintProfile) {
        val r = repo ?: return
        val key = profile.query(categoryId)
        cache[key]?.let { hit -> _state.value = RequestHintsState(hit, loading = false); return }
        val first = _state.value.pool.hints.isEmpty()
        _state.update { it.copy(loading = true) }
        // 여러 개를 이어서 고르는 동안은 한 번만 받는다(답이 바뀌면 이 호출이 취소된다).
        if (!first) delay(DEBOUNCE_MS)
        val pool = try {
            r.hints(categoryId, profile).copy(key = key)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            BitHintPool.EMPTY
        }
        if (pool.hints.isNotEmpty()) cache[key] = pool
        _state.update { RequestHintsState(if (pool.hints.isNotEmpty()) pool else it.pool, loading = false) }
    }

    /** 받는 중이면 [timeoutMs] 까지만 기다린다. */
    suspend fun await(timeoutMs: Long = INQUIRY_WAIT_MS): BitHintPool {
        withTimeoutOrNull(timeoutMs) { state.first { !it.loading } }
        return state.value.pool
    }

    companion object {
        const val DEBOUNCE_MS = 300L
        const val INQUIRY_WAIT_MS = 2_500L
    }
}

/** ★ 2026-12-25 POST /quotes · 임시 저장에 싣는 칩 id — 문의 칩과 추가 요청 칩을 합친 것. */
data class RequestHintIds(val picked: List<String> = emptyList(), val shown: List<String> = emptyList()) {
    companion object {
        const val MAX_PICKED = 50
        const val MAX_SHOWN = 300

        fun merge(inquiryPicked: List<String>, inquiryShown: List<String>, deck: BitHintDeck): RequestHintIds {
            val picked = (inquiryPicked + deck.hintIds).distinct().take(MAX_PICKED)
            return RequestHintIds(picked, (picked + inquiryShown + deck.shownHintIds).distinct().take(MAX_SHOWN))
        }
    }
}
