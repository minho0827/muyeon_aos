package com.muyeon.domain.model.performance

import java.net.URI

/** ★ 2026-12-11 예매 사이트 이름 — 나갈 때 안내에 쓴다("인터파크 티켓 사이트로 이동합니다"). 모르는 곳은 null. iOS BookingSite 와 같은 표. */
object BookingSite {
    private val NAMES = listOf(
        "interpark.com" to "인터파크 티켓", "yanolja.com" to "NOL 티켓", "booking.naver.com" to "네이버 예약",
        "ticketlink.co.kr" to "티켓링크", "yes24.com" to "예스24 티켓", "melon.com" to "멜론티켓",
        "theater.arko.or.kr" to "아르코예술극장", "ntok.go.kr" to "국립극장", "sac.or.kr" to "예술의전당",
        "sejongpac.or.kr" to "세종문화회관", "nanumticket.or.kr" to "나눔티켓", "playticket.co.kr" to "플레이티켓",
    )

    fun name(url: String): String? {
        val host = runCatching { URI(url.trim()).host }.getOrNull()?.lowercase() ?: return null
        return NAMES.firstOrNull { (h, _) -> host == h || host.endsWith(".$h") }?.second
    }
}
