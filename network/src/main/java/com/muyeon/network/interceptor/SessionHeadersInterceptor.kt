package com.muyeon.network.interceptor

import com.muyeon.domain.common.ActiveTypeStore
import com.muyeon.domain.common.TokenStore
import okhttp3.Interceptor
import okhttp3.Response

/**
 * 모든 요청에 로그인 토큰·활성유형을 싣는다.
 *   - 토큰은 요청 직전마다 새로 읽는다(화면을 띄운 뒤 로그인·갱신이 일어나도 낡은 토큰을 쓰지 않게 — NativeHttp 와 같은 규약).
 *   - `X-Active-Type`: 서버 유형 게이트(SWITCH_REQUIRED·ROLE_REQUIRED)·메뉴·추천이 이 헤더를 본다.
 *   - `X-Muyeon-Client: app`: 서버가 앱·브라우저 세션을 따로 센다(웹 axios 인터셉터와 같은 값).
 *   - `X-Client-Caps`: 이 앱이 아는 기능 목록(쉼표 구분). ★ 2026-12-21 `withdraw-points` — 탈퇴 포인트 소멸 동의 칸을 안다
 *     (서버는 이 값이 있어야 pointsForfeit 동의를 꼭 받는다. 없는 옛 앱은 안내 문구만 보고 통과).
 *     요청에 이미 값이 있으면 지우지 않고 뒤에 붙인다.
 */
class SessionHeadersInterceptor(
    private val tokens: TokenStore,
    private val activeType: ActiveTypeStore,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val b = chain.request().newBuilder()
        tokens.accessToken()?.takeIf { it.isNotBlank() }?.let { b.header("Authorization", "Bearer $it") }
        activeType.current()?.let { b.header("X-Active-Type", it) }
        b.header("X-Muyeon-Client", "app")
        b.header(CAPS_HEADER, mergeCaps(chain.request().header(CAPS_HEADER)))
        return chain.proceed(b.build())
    }

    companion object {
        const val CAPS_HEADER = "X-Client-Caps"
        /** 이 앱이 아는 기능 — 서버 clientKnowsPointsAgreement 가 본다. */
        val CAPS = listOf("withdraw-points")

        /** 이미 있는 값([existing]) 뒤에 [CAPS] 중 없는 것만 붙인다. */
        fun mergeCaps(existing: String?): String {
            val have = existing.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
            return (have + CAPS.filter { it !in have }).joinToString(",")
        }
    }
}
