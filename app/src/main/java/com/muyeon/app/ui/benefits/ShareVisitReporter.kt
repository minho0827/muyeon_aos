package com.muyeon.app.ui.benefits

import android.content.Context
import com.muyeon.app.ui.common.NativeHttp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * ★ 2026-12-16 링크 공유 미션(share_visit) — 로그인한 회원이 남이 공유한 링크(/i/<초대 코드>)로 들어오면
 *   POST /benefits/share-visit { code, target } 을 한 번 알린다(공유한 사람이 50P · 하루 2명, 판정·중복 막기는 서버).
 *   로그인 전이면 부르지 않는다(가입 때 초대 코드로 따로 간다). 결과는 화면에 안 보인다.
 */
object ShareVisitReporter {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun report(context: Context, code: String, target: String?) {
        val http = NativeHttp(context)
        if (!http.isLoggedIn) return
        scope.launch {
            val body = JSONObject().put("code", code).apply { if (!target.isNullOrBlank()) put("target", target.take(80)) }
            http.call("/benefits/share-visit", "POST", body)
        }
    }
}
