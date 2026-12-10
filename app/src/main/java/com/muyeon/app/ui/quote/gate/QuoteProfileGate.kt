package com.muyeon.app.ui.quote.gate

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import com.muyeon.app.ui.quote.QuoteFull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/**
 * ★ 2026-12-10 견적 작성 시트를 여는 관문 — 프로필 확인 → 안내창 → 프로필 작성 → 이어서 시트.
 *  모아보기·요청 하나·수강생 상담 세 화면이 같이 쓴다(그리기는 [QuoteProfileGateHost]).
 *  어느 요청이었는지·어디까지 왔는지는 [saver] 가 보존한다(프로세스 종료 포함).
 */
@Stable
class QuoteProfileGate(private val repo: QuoteProfileGateRepository, private val timeoutMs: Long = CHECK_TIMEOUT_MS) {
    /** 지금 다루는 요청. 화면이 다시 만들어지면 번호만 남아 [restoreQuote] 로 다시 읽는다. */
    var quoteId: Int? = null
        private set
    var quote by mutableStateOf<QuoteFull?>(null)
        private set

    /** 프로필 확인 중 — 버튼을 막는다. */
    var checking by mutableStateOf(false)
        private set

    /** 작성 시트가 열려 있나. */
    var composing by mutableStateOf(false)
        private set

    /** 안내창 — null 이면 안 보인다. */
    var blocked by mutableStateOf<QuoteRespondGate?>(null)
        private set

    /** 프로필 작성 화면에 가 있나. */
    var onProfile = false
        private set

    private var ticket = 0

    /** [제안 보내기] — 확인이 실패하거나 오래 걸리면 막지 않고 연다(서버가 전송 때 다시 막는다). */
    suspend fun request(target: QuoteFull) {
        if (checking || composing || onProfile || blocked != null) return
        quoteId = target.id
        quote = target
        checking = true
        val mine = ++ticket
        try {
            val gate = withTimeoutOrNull(timeoutMs) { runCatching { repo.respondGate() }.onFailure { if (it is CancellationException) throw it }.getOrNull() }
            if (mine != ticket) return
            if (gate == null || gate.allowed) composing = true else blocked = gate
        } finally {
            if (mine == ticket) checking = false
        }
    }

    /** 확인이 끝나기 전에 그 요청을 떠났다(덱 닫기). */
    fun cancelCheck() {
        ticket++
        checking = false
    }

    /** 전송 실패가 프로필 미작성이면 안내창을 띄운다 — 시트는 열어 둔 채(쓰던 글 보존). 다른 실패면 false. */
    fun blockOnSend(e: Throwable): Boolean {
        blocked = QuoteRespondGate.of(e) ?: return false
        return true
    }

    /** 안내창 [나중에]. */
    fun later() { blocked = null }

    /** 안내창 [프로필 작성하기]. */
    fun goProfile() {
        blocked = null
        onProfile = true
    }

    /** 프로필 작성 화면에서 돌아옴 — 저장했으면 다시 묻지 않고 시트. 저장 없이 나왔으면 보던 그대로. */
    fun backFromProfile(saved: Boolean) {
        if (!onProfile) return
        onProfile = false
        if (saved && quoteId != null) composing = true
    }

    /** 시트 닫기(보냄·취소·거절). */
    fun close() { composing = false }

    /** 다시 만들어진 화면 — 요청을 다시 읽는다. 못 읽으면 조용히 닫는다. */
    suspend fun restoreQuote() {
        val id = quoteId
        if (quote == null && id != null) quote = repo.quote(id)
        if (quote == null) close()
    }

    companion object {
        const val CHECK_TIMEOUT_MS = 4_000L

        fun saver(repo: QuoteProfileGateRepository): Saver<QuoteProfileGate, Any> = Saver(
            save = { g -> g.save() },
            restore = { v -> QuoteProfileGate(repo).also { it.restore(v as List<*>) } },
        )
    }

    private fun save(): ArrayList<Any?> =
        arrayListOf(quoteId, composing, onProfile, blocked != null, blocked?.role, blocked?.resumeId, ArrayList(blocked?.missing.orEmpty()))

    private fun restore(v: List<*>) {
        quoteId = v[0] as Int?
        composing = v[1] as Boolean
        onProfile = v[2] as Boolean
        if (v[3] as Boolean) blocked = QuoteRespondGate(false, v[4] as String?, (v[6] as List<*>).map { it.toString() }, v[5] as Int?)
    }
}
