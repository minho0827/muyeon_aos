package com.muyeon.app.ui.resume

import android.app.Activity
import com.muyeon.app.result.launchScreen
import com.muyeon.app.ui.quote.gate.QuoteProfileGate
import com.muyeon.app.ui.quote.gate.QuoteProfileGateRepository
import com.muyeon.app.utils.TokenManager
import com.muyeon.app.webview.ActiveRole
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * ★ 2026-11-08 구직 프로필 진입(사용자 요청) — 이미 등록한 강사프로필(무용수는 무용수 이력서)이 있으면 이력서 관리로,
 *   없으면 등록 화면으로. [+ 글쓰기]·웹 /profileManage?seek=1 이 같이 쓴다.
 *   목록을 못 읽으면(네트워크) 등록으로 보내지 않는다 — 이미 있는데 새로 또 만들게 되는 걸 막으려고 관리 화면으로 연다(거기서 다시 읽는다).
 */
object SeekProfileEntry {
    fun open(activity: Activity, scope: CoroutineScope, dancer: Boolean) {
        val mode = if (dancer) ResumeMode.DANCER else ResumeMode.TEACHER
        scope.launch {
            val r = ResumeApi(TokenManager.getAccessToken(activity)).list(mode)
            val existing = r.getOrNull()
            if (existing != null && existing.isEmpty()) ResumeActivity.startEdit(activity, null, mode.raw, seekProfile = true)
            else ResumeActivity.startList(activity, mode.raw)
        }
    }

    private var opening: Job? = null

    /**
     * ★ 2026-12-10 견적을 보내려면 프로필이 필요하다고 막혔을 때(자동견적 화면) — 서버가 알려 준 이력서(없으면 새로)를 바로 연다.
     *  확인을 못 하면 기존 길([open]).
     */
    fun openForQuote(activity: Activity, scope: CoroutineScope, gate: QuoteProfileGateRepository) {
        if (opening?.isActive == true) return
        opening = scope.launch {
            val g = withTimeoutOrNull(QuoteProfileGate.CHECK_TIMEOUT_MS) { gate.respondGate() }
            val type = ActiveRole.current(activity)
            if (g != null && !g.allowed) activity.launchScreen(ResumeActivity.quoteProfileIntent(activity, g.resumeId, g.role ?: type))
            else open(activity, scope, ResumeMode.forActiveType(type).isDancer)
        }
    }
}
