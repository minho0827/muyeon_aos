package com.muyeon.domain.model.style

/**
 * ★ 2026-12-05 상세 상품 줄 — 같은 상품을 한 칸으로 합친다(사진 위 태그는 그대로 둘 다 보인다).
 *   같은 상품 기준(iOS StyleProducts · 웹 styleProducts 와 같은 규칙):
 *   1. url 이 있으면 정규화한 url 이 같으면 같은 상품 — 앞뒤 공백 제거, ? · # 뒤 제거, 끝 / 제거, host 소문자.
 *   2. url 이 없으면 (브랜드 소문자 trim, 이름 소문자 trim) 이 같으면 같은 상품. 둘 다 비면 합치지 않는다.
 *   남기는 칸은 처음 나온 태그(사진 순서 · 태그 순서상 앞) — 누르면 그 태그 id 로 열고 기록한다.
 */
object StyleProducts {
    /** 상품 줄에 보일 태그 — 같은 상품은 처음 것 하나만. */
    fun dedupe(tags: List<StyleTag>): List<StyleTag> {
        val seen = HashSet<String>()
        return tags.filter { t -> productKey(t.url, t.brand, t.name)?.let { seen.add(it) } ?: true }
    }

    /** 같은 상품 판단 키. 판단할 값이 없으면 null(합치지 않음). */
    fun productKey(url: String?, brand: String?, name: String?): String? {
        val u = normalizeUrl(url.orEmpty())
        if (u.isNotEmpty()) return "u:$u"
        val b = brand.orEmpty().trim().lowercase()
        val n = name.orEmpty().trim().lowercase()
        if (b.isEmpty() && n.isEmpty()) return null
        return "n:$b\u0001$n"
    }

    /** 주소 정규화 — 앞뒤 공백 제거 → ? · # 뒤 제거 → 끝 / 제거 → host(스킴 포함 첫 / 앞까지) 소문자. */
    fun normalizeUrl(raw: String): String {
        var s = raw.trim()
        val cut = s.indexOfFirst { it == '?' || it == '#' }
        if (cut >= 0) s = s.substring(0, cut)
        s = s.trimEnd('/')
        val scheme = s.indexOf("://")
        val hostStart = if (scheme >= 0) scheme + 3 else 0
        val slash = s.indexOf('/', hostStart)
        val hostEnd = if (slash >= 0) slash else s.length
        return s.substring(0, hostEnd).lowercase() + s.substring(hostEnd)
    }
}
