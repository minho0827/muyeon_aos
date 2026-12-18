package com.muyeon.app.ui.entitlement

import com.muyeon.app.BuildConfig
import com.muyeon.app.ui.quote.ApiMessageException
import com.muyeon.app.webview.withActiveType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

/** ★ 2026-12-16 무료 횟수·유료 판정을 받는 곳 — 시험은 가짜로 바꾼다(BitRefineRepository 와 같은 자리). */
interface EntitlementRepository {
    suspend fun fetch(): Result<EntitlementSnapshot>
}

/**
 * GET /me/entitlements(로그인 필요) — QuoteApi 와 같은 호출(AppHttp · Bearer 토큰 · X-Active-Type).
 *  토큰은 부를 때마다 읽는다(앱에 하나라 로그인·로그아웃을 따라가야 한다).
 */
class EntitlementApi(private val token: () -> String?) : EntitlementRepository {
    private val client get() = com.muyeon.app.ui.common.AppHttp.client
    private val apiBase = BuildConfig.API_BASE_URL + "/api"

    override suspend fun fetch(): Result<EntitlementSnapshot> = withContext(Dispatchers.IO) {
        com.muyeon.app.util.runCatchingCancellable {
            val t = token()
            val req = Request.Builder().url("$apiBase/me/entitlements").get()
                .apply { if (!t.isNullOrEmpty()) addHeader("Authorization", "Bearer $t") }.withActiveType()
                .build()
            client.newCall(req).execute().use { res ->
                val text = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw ApiMessageException("HTTP ${res.code}", code = res.code.toString())
                EntitlementSnapshot.parse(text)
            }
        }
    }
}
