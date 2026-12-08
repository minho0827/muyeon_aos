package com.muyeon.app.webview

/**
 * ★ 2026-12-08 웹 브리지 share {title,text,url} 규칙(순수 로직) — 공유 시트는 [com.muyeon.app.ui.style.components.StyleShare.send] 재사용.
 *  · 주소는 https://muyeon.co.kr 또는 https://www.muyeon.co.kr 로 시작할 때만(그 밖은 무시 — 다른 사이트 주소를 앱 이름으로 퍼뜨리지 않게).
 *  · 본문 = 문구 + 줄바꿈 + 주소(문구가 비었거나 이미 주소를 담았으면 그대로).
 */
object WebShare {
    private val ALLOWED = Regex("^https://(www\\.)?muyeon\\.co\\.kr(?:[/?#]|$)")

    fun isAllowedUrl(url: String?): Boolean = url != null && ALLOWED.containsMatchIn(url.trim())

    /** 보낼 본문. 주소가 허용 밖이면 null(공유 안 함). */
    fun message(text: String?, url: String?): String? {
        if (!isAllowedUrl(url)) return null
        val u = url!!.trim()
        val t = text?.trim().orEmpty()
        return when {
            t.isEmpty() -> u
            t.contains(u) -> t
            else -> "$t\n$u"
        }
    }
}
