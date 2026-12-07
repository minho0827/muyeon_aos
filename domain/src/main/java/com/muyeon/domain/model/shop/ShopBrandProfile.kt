package com.muyeon.domain.model.shop

/**
 * ★ 2026-12-07 내 브랜드 정보(GET·PUT /shop/manage/brands/:id/profile).
 *   [name] 은 읽기 전용(운영자만 바꾼다). 나머지는 비어 있으면 null.
 */
data class ShopBrandProfile(
    val id: Long,
    val name: String,
    val nameKo: String? = null,
    val logoUrl: String? = null,
    val story: String? = null,
    val bannerUrl: String? = null,
    val shopUrl: String? = null,
    val instagram: String? = null,
)

/** 서버 오류 코드 — 내 브랜드가 아님(403) · 없는 브랜드(404) · 검사 오류(400, field 함께). */
const val SHOP_MANAGE_FORBIDDEN = "SHOP_MANAGE_FORBIDDEN"
const val BRAND_NOT_FOUND = "BRAND_NOT_FOUND"
const val SHOP_MANAGE_INVALID = "SHOP_MANAGE_INVALID"

/** 저장 결과 — 검사 오류는 칸 이름([field])과 서버 문구를 함께 준다(그 칸 아래 빨간 글). */
sealed interface ShopBrandProfileSaveResult {
    /** 서버가 저장한 값(서버가 고친 모양 그대로 — 예: 인스타그램 주소 → 아이디). */
    data class Saved(val profile: ShopBrandProfile) : ShopBrandProfileSaveResult
    data class Invalid(val field: String?, val message: String) : ShopBrandProfileSaveResult
    /** 403 · 404 — 이 브랜드를 고칠 수 없다. */
    data class Forbidden(val message: String) : ShopBrandProfileSaveResult
    data class Failed(val message: String) : ShopBrandProfileSaveResult
}

/**
 * 브랜드 정보 입력 규칙(서버 검사와 같은 값 — 서버가 최종 판단).
 *   인스타그램은 "@아이디" · "instagram.com/아이디" · 주소 전체를 모두 받아 아이디만 남긴다.
 */
object ShopBrandProfileRules {
    const val NAME_KO_MAX = 60
    const val STORY_MAX = 500
    const val SHOP_URL_MAX = 1000
    const val INSTAGRAM_MAX = 30
    /** 인스타그램 칸에 붙여 넣는 주소 전체까지 받을 길이. */
    const val INSTAGRAM_INPUT_MAX = 200

    private val INSTAGRAM_ID = Regex("[A-Za-z0-9._]{1,$INSTAGRAM_MAX}")

    /**
     * 인스타그램 입력 → 아이디. 비어 있으면 ""(지우기), 틀리면 null.
     *   "@muyeon" · "instagram.com/muyeon" · "https://www.instagram.com/muyeon/?hl=ko" → "muyeon".
     */
    fun instagramHandle(raw: String?): String? {
        var t = raw?.trim().orEmpty()
        if (t.isEmpty()) return ""
        val low = t.lowercase()
        val host = low.removePrefix("https://").removePrefix("http://").removePrefix("www.").removePrefix("m.")
        if (host.startsWith("instagram.com/") || host == "instagram.com") {
            t = t.substring(t.length - host.length).substringAfter('/', "").substringBefore('/').substringBefore('?').substringBefore('#')
        } else if (low.contains("://") || low.contains('/')) {
            return null
        }
        t = t.removePrefix("@")
        return t.takeIf { INSTAGRAM_ID.matches(it) }
    }

    /** 자사몰 주소 — 비어 있으면 된다(지우기). 있으면 http(s):// 로 시작하고 주소 이름(host)이 있는 1,000자 이하. */
    fun isValidShopUrl(raw: String?): Boolean {
        val t = raw?.trim().orEmpty()
        if (t.isEmpty()) return true
        if (t.length > SHOP_URL_MAX) return false
        val low = t.lowercase()
        if (!low.startsWith("http://") && !low.startsWith("https://")) return false
        return runCatching { java.net.URI(t).host }.getOrNull()?.isNotEmpty() == true
    }
}
