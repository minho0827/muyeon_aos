package com.muyeon.domain.model.style

import java.net.URI

/**
 * ★ 2026-12-05 상품 나가기 주소 — 서버 goUrl(이름표 붙여 쇼핑몰로 보냄)에 ch=aos 를 붙여 연다.
 *  goUrl 이 없거나 https 가 아니면(옛 서버) 원래 주소를 연다(스킴 없으면 https://). 서버 docs/STYLE_OUTLINK.md
 *  iOS StyleOutlink 와 같은 규칙.
 */
object StyleOutlink {
    const val CHANNEL = "aos"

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
