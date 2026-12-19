package com.muyeon.network.interceptor

import com.muyeon.domain.common.PointsChangeSink
import okhttp3.Interceptor
import okhttp3.Response

/**
 * ★ 2026-12-19 포인트를 쓰거나 받은 응답 뒤 잔액 저장소에 알린다([PointsChangeSink]). 본문은 peek 으로만 읽는다.
 *   받는 쪽이 아직 없으면(시험 · 앱 시작 전) 아무것도 안 한다.
 */
class PointsChangeInterceptor(private val sink: () -> PointsChangeSink?) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val req = chain.request()
        val res = chain.proceed(req)
        if (res.isSuccessful && !req.method.equals("GET", true)) {
            val body = runCatching { res.peekBody(PEEK_LIMIT).string() }.getOrNull()
            if (PointsChangeSink.looksLikePointsChange(req.method, req.url.encodedPath, body)) runCatching { sink()?.pointsMayHaveChanged() }
        }
        return res
    }

    private companion object { const val PEEK_LIMIT = 64L * 1024 }
}
