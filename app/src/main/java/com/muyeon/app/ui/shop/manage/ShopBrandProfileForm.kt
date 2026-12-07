package com.muyeon.app.ui.shop.manage

import com.muyeon.domain.model.shop.ShopBrandProfile
import com.muyeon.domain.model.shop.ShopBrandProfileRules
import org.json.JSONObject

/** 브랜드 정보 입력 칸 — 서버 검사 오류의 field 이름과 같은 글자(그 칸 아래 빨간 글 · 첫 오류 칸으로 스크롤). 화면 위→아래 순서. */
enum class ShopBrandProfileField(val server: String) {
    LOGO("logoUrl"), NAME_KO("nameKo"), STORY("story"), BANNER("bannerUrl"), SHOP_URL("shopUrl"), INSTAGRAM("instagram");

    companion object {
        fun ofServer(f: String?): ShopBrandProfileField? = entries.firstOrNull { it.server.equals(f, ignoreCase = true) }
    }
}

/** 칸 오류 — [SERVER] 는 서버 문구를 그대로 보여 준다. */
enum class ShopBrandProfileError { IMAGE_FAILED, NAME_KO_MAX, STORY_MAX, SHOP_URL_BAD, INSTAGRAM_BAD, SERVER }

data class ShopBrandProfileFieldError(val kind: ShopBrandProfileError, val serverMessage: String? = null)

/**
 * 브랜드 정보 화면 값. 로고·배너는 상품 사진과 같은 [ShopManagePhoto](올리는 중 · 다 올림 · 실패) — null 이면 없음.
 *   글 칸은 빈 글자 = 없음(저장하면 지운다).
 */
data class ShopBrandProfileForm(
    val brandId: Long,
    val name: String = "",
    val logo: ShopManagePhoto? = null,
    val nameKo: String = "",
    val story: String = "",
    val banner: ShopManagePhoto? = null,
    val shopUrl: String = "",
    val instagram: String = "",
) {
    val uploading: Boolean get() = listOfNotNull(logo, banner).any { it.state == ShopManagePhoto.State.UPLOADING }
    val failedImage: Boolean get() = listOfNotNull(logo, banner).any { it.state == ShopManagePhoto.State.FAILED }

    /** 사진 처리 상태·key 는 빼고 견준다(같은 내용인지 — 나가기 팝업·임시 저장 기준). 실패·올리는 중 사진은 "바뀜" 으로 본다. */
    fun sameContent(o: ShopBrandProfileForm): Boolean = core() == o.core() && imageKey(logo) == imageKey(o.logo) && imageKey(banner) == imageKey(o.banner)

    private fun core() = copy(logo = null, banner = null, nameKo = nameKo.trim(), story = story.trim(), shopUrl = shopUrl.trim(), instagram = instagram.trim())

    private fun imageKey(p: ShopManagePhoto?): String? = when {
        p == null -> null
        p.state == ShopManagePhoto.State.DONE -> p.url
        else -> "pending:${p.localUri}"
    }

    /** 보낼 값 — 인스타그램은 아이디만(@ · 주소 떼기). 검사를 통과한 뒤에만 부른다. */
    fun toProfile(): ShopBrandProfile = ShopBrandProfile(
        id = brandId, name = name,
        nameKo = nameKo.trim().ifEmpty { null }, story = story.trim().ifEmpty { null },
        logoUrl = logo?.url?.takeIf { logo.state == ShopManagePhoto.State.DONE },
        bannerUrl = banner?.url?.takeIf { banner.state == ShopManagePhoto.State.DONE },
        shopUrl = shopUrl.trim().ifEmpty { null },
        instagram = ShopBrandProfileRules.instagramHandle(instagram)?.ifEmpty { null },
    )

    companion object {
        fun of(p: ShopBrandProfile): ShopBrandProfileForm = ShopBrandProfileForm(
            brandId = p.id, name = p.name,
            logo = p.logoUrl?.let { ShopManagePhoto("logo.s", url = it) }, nameKo = p.nameKo.orEmpty(), story = p.story.orEmpty(),
            banner = p.bannerUrl?.let { ShopManagePhoto("banner.s", url = it) }, shopUrl = p.shopUrl.orEmpty(), instagram = p.instagram.orEmpty(),
        )
    }
}

/**
 * ★ 2026-12-07 내 브랜드 정보 규칙(글자 수는 서버와 같다 — 서버가 최종 판단).
 */
object ShopBrandProfileFormRules {
    /** 한글명 — 줄바꿈·탭은 빈칸 하나로, 60자까지. */
    fun cleanNameKo(raw: String): String = ShopManageRules.cleanName(raw).take(ShopBrandProfileRules.NAME_KO_MAX)

    /** 브랜드 스토리 — 줄바꿈은 그대로, 500자까지. */
    fun cleanStory(raw: String): String = raw.replace("\r\n", "\n").take(ShopBrandProfileRules.STORY_MAX)

    /** 주소·아이디 칸 — 줄바꿈은 뗀다. */
    fun cleanLine(raw: String, max: Int): String = raw.replace("\r", "").replace("\n", "").take(max)

    /** 칸별 검사(위에서 아래 순서). 비어 있으면 보내도 된다. */
    fun validate(f: ShopBrandProfileForm): LinkedHashMap<ShopBrandProfileField, ShopBrandProfileFieldError> {
        val e = HashMap<ShopBrandProfileField, ShopBrandProfileError>()
        if (f.logo?.state == ShopManagePhoto.State.FAILED) e[ShopBrandProfileField.LOGO] = ShopBrandProfileError.IMAGE_FAILED
        if (f.nameKo.trim().length > ShopBrandProfileRules.NAME_KO_MAX) e[ShopBrandProfileField.NAME_KO] = ShopBrandProfileError.NAME_KO_MAX
        if (f.story.trim().length > ShopBrandProfileRules.STORY_MAX) e[ShopBrandProfileField.STORY] = ShopBrandProfileError.STORY_MAX
        if (f.banner?.state == ShopManagePhoto.State.FAILED) e[ShopBrandProfileField.BANNER] = ShopBrandProfileError.IMAGE_FAILED
        if (!ShopBrandProfileRules.isValidShopUrl(f.shopUrl)) e[ShopBrandProfileField.SHOP_URL] = ShopBrandProfileError.SHOP_URL_BAD
        if (ShopBrandProfileRules.instagramHandle(f.instagram) == null) e[ShopBrandProfileField.INSTAGRAM] = ShopBrandProfileError.INSTAGRAM_BAD
        return ShopBrandProfileField.entries.filter { it in e }.associateWithTo(LinkedHashMap()) { ShopBrandProfileFieldError(e.getValue(it)) }
    }

    // === 임시 저장(회원 · 브랜드마다 — 상품 임시 저장과 같은 자리, 겹치지 않는 key) ===
    fun draftKey(userId: Long?, brandId: Long): String = "${userId ?: "guest"}.brandProfile.$brandId"

    /** 다 올린 사진 주소만 남긴다(올리는 중·실패한 사진은 앱을 껐다 켜면 다시 고른다). */
    fun toJson(f: ShopBrandProfileForm): String = JSONObject()
        .put("brandId", f.brandId).put("name", f.name)
        .put("logoUrl", doneUrl(f.logo) ?: JSONObject.NULL).put("nameKo", f.nameKo).put("story", f.story)
        .put("bannerUrl", doneUrl(f.banner) ?: JSONObject.NULL).put("shopUrl", f.shopUrl).put("instagram", f.instagram)
        .toString()

    fun fromJson(s: String?): ShopBrandProfileForm? = runCatching {
        if (s.isNullOrBlank()) return null
        val o = JSONObject(s)
        fun str(k: String) = if (o.isNull(k)) null else o.optString(k).takeIf { it.isNotBlank() }
        ShopBrandProfileForm(
            brandId = o.getLong("brandId"), name = o.optString("name"),
            logo = str("logoUrl")?.let { ShopManagePhoto("logo.d", url = it) },
            nameKo = cleanNameKo(o.optString("nameKo")), story = cleanStory(o.optString("story")),
            banner = str("bannerUrl")?.let { ShopManagePhoto("banner.d", url = it) },
            shopUrl = cleanLine(o.optString("shopUrl"), ShopBrandProfileRules.SHOP_URL_MAX),
            instagram = cleanLine(o.optString("instagram"), ShopBrandProfileRules.INSTAGRAM_INPUT_MAX),
        )
    }.getOrNull()

    private fun doneUrl(p: ShopManagePhoto?): String? = p?.url?.takeIf { p.state == ShopManagePhoto.State.DONE }
}
