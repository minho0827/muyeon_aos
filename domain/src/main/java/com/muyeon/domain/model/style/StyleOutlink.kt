package com.muyeon.domain.model.style

import java.net.URI

/**
 * ★ 2026-12-05 상품 나가기 주소 — 서버 goUrl(이름표 붙여 쇼핑몰로 보냄)에 ch=aos 를 붙여 연다.
 *  goUrl 이 없거나 https 가 아니면(옛 서버) 원래 주소를 연다(스킴 없으면 https://). 서버 docs/STYLE_OUTLINK.md
 *  iOS StyleOutlink 와 같은 규칙.
 */
object StyleOutlink {
    const val CHANNEL = "aos"

    /** ★ 12-11 나가기 주소의 안내 글자(mall=프론투나인 공식몰) — 앱 안 브라우저가 "○○로 이동합니다" 로 보여 준다. 우리 나가기 주소가 아니면 null. */
    fun mallLabel(url: String): String? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        if (uri.host?.removePrefix("www.") != "muyeon.co.kr" || uri.path?.contains("/go/") != true) return null
        val raw = uri.rawQuery?.split('&')?.firstOrNull { it.startsWith("mall=") }?.removePrefix("mall=") ?: return null
        return runCatching { java.net.URLDecoder.decode(raw, "UTF-8") }.getOrNull()?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
    }

    fun openUrl(goUrl: String?, url: String): String? {
        val go = goUrl?.trim().orEmpty()
        val uri = runCatching { URI(go) }.getOrNull()
        if (go.isNotEmpty() && uri != null && uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrEmpty()) {
            val kept = uri.rawQuery?.split('&')?.filter { it.isNotEmpty() && it.substringBefore('=') != "ch" }.orEmpty()
            val query = (kept + "ch=$CHANNEL").joinToString("&")
            val base = go.substringBefore('#').substringBefore('?')
            val frag = uri.rawFragment?.let { "#$it" }.orEmpty()
            return "$base?$query$frag"
        }
        val s = url.trim()
        if (s.isEmpty()) return null
        val lower = s.lowercase()
        return if (lower.startsWith("http://") || lower.startsWith("https://")) s else "https://$s"
    }
}
