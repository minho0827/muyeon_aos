package com.muyeon.domain.common

/**
 * ★ 2026-12-19 포인트를 쓰거나 받았을 수 있는 응답 알림 — 받는 쪽은 앱의 잔액 저장소(PointBalanceStore) 하나.
 *   네트워크 층(OkHttp 가로채기 · NativeHttp)이 성공한 쓰기 요청(POST · PATCH · PUT · DELETE)의 본문에서
 *   포인트 말(charged · balance · rewardPoints · claimed …)을 보면 부른다. 화면마다 잔액을 다시 받는 코드를 두지 않게.
 */
fun interface PointsChangeSink {
    fun pointsMayHaveChanged()

    companion object {
        private val KEYS = listOf("\"charged\"", "\"balance\"", "\"balanceAfter\"", "\"rewardPoints\"", "\"pointsCharged\"", "\"claimed\"", "\"refunded\"")

        /** 쓰기 요청이 성공했고 본문에 포인트 말이 있나(잔액 조회 자체 · 읽기 요청은 아니다). */
        fun looksLikePointsChange(method: String, path: String, body: String?): Boolean {
            if (method.equals("GET", true) || body.isNullOrEmpty()) return false
            if (path.contains("/points/me")) return false
            return KEYS.any { body.contains(it) }
        }
    }
}
