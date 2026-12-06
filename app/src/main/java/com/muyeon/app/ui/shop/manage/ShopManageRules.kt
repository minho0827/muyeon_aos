package com.muyeon.app.ui.shop.manage

import com.muyeon.app.ui.shop.ShopColors
import com.muyeon.app.ui.shop.ShopRules
import com.muyeon.domain.model.shop.ShopManageProduct
import com.muyeon.domain.model.shop.ShopManageStatus
import com.muyeon.domain.model.shop.ShopSize
import org.json.JSONArray
import org.json.JSONObject

/** 입력 칸 — 서버 검사 오류의 field 이름과 같은 글자를 쓴다(그 칸 아래 빨간 글 · 첫 오류 칸으로 스크롤). */
enum class ShopManageField(val server: String) {
    IMAGES("images"), BRAND("brandId"), CATEGORY("categoryId"), NAME("name"), PRICE("price"), SALE_PRICE("salePrice"),
    GENDER("gender"), COLORS("colors"), SIZES("sizes"), URL("url"), STATUS("status");

    companion object {
        fun ofServer(f: String?): ShopManageField? = entries.firstOrNull { it.server.equals(f, ignoreCase = true) }
    }
}

/**
 * 칸 오류 — 문구 키는 iOS ShopManageRules.validate 와 같다(shop_manage_err_*). [SERVER] 는 서버 문구를 그대로 보여 준다.
 */
enum class ShopManageError { IMAGES, IMAGES_MAX, BRAND, CATEGORY, NAME, NAME_MAX, PRICE, PRICE_MAX, SALE, GENDER, COLORS, SIZES_MAX, SIZES_DUP, URL, URL_BAD, SERVER }

data class ShopManageFieldError(val kind: ShopManageError, val serverMessage: String? = null)

/** 사진 한 장 — 올리는 중이면 [localUri] 로 보여 주고, 다 올리면 [url]. 실패하면 다시 올리기([localUri] 로). */
data class ShopManagePhoto(
    val key: String,
    val url: String? = null,
    val localUri: String? = null,
    val state: State = State.DONE,
) {
    enum class State { UPLOADING, DONE, FAILED }
}

/** 등록·수정 화면 값. 가격은 숫자만 든 글자(1,000 꼴 표시는 화면이 한다). */
data class ShopManageForm(
    val id: Long? = null,
    val brandId: Long? = null,
    val categoryId: Long? = null,
    val categoryName: String? = null,
    val parentCategoryName: String? = null,
    val name: String = "",
    val price: String = "",
    val salePrice: String = "",
    val gender: Set<String> = emptySet(),
    val colors: List<String> = emptyList(),
    val sizes: List<ShopSize> = emptyList(),
    val photos: List<ShopManagePhoto> = emptyList(),
    val url: String = "",
    val status: ShopManageStatus = ShopManageStatus.ON_SALE,
) {
    val uploadedImages: List<String> get() = photos.mapNotNull { p -> p.url.takeIf { p.state == ShopManagePhoto.State.DONE } }
    val uploading: Boolean get() = photos.any { it.state == ShopManagePhoto.State.UPLOADING }
    val failedPhoto: Boolean get() = photos.any { it.state == ShopManagePhoto.State.FAILED }
    val priceValue: Int? get() = price.toIntOrNull()
    val saleValue: Int? get() = salePrice.toIntOrNull()

    /** 사진 처리 상태·사진 key·카테고리 이름(표시용)은 빼고 견준다(같은 내용인지 — 나가기 팝업·임시 저장 기준). */
    fun sameContent(o: ShopManageForm): Boolean = core() == o.core() && uploadedImages == o.uploadedImages && photos.size == o.photos.size

    private fun core() = copy(photos = emptyList(), categoryName = null, parentCategoryName = null, name = name.trim(), url = url.trim())

    fun toProduct(): ShopManageProduct = ShopManageProduct(
        id = id, brandId = brandId ?: 0L, categoryId = categoryId ?: 0L, name = name.trim(), price = priceValue ?: 0,
        salePrice = saleValue, gender = ShopManageRules.GENDERS.filter { it in gender },
        colors = ShopColors.ALL.map { it.code }.filter { it in colors },
        sizes = sizes.map { ShopSize(ShopManageRules.cleanSize(it.label), it.soldOut) }.filter { it.label.isNotEmpty() },
        images = uploadedImages.distinct(), url = url.trim(), status = status,
    )

    companion object {
        fun of(p: ShopManageProduct, categoryName: String?, parentName: String?): ShopManageForm = ShopManageForm(
            id = p.id, brandId = p.brandId.takeIf { it > 0 }, categoryId = p.categoryId.takeIf { it > 0 }, categoryName = categoryName, parentCategoryName = parentName,
            name = p.name, price = p.price.takeIf { it > 0 }?.toString().orEmpty(), salePrice = p.salePrice?.toString().orEmpty(),
            gender = p.gender.toSet(), colors = p.colors, sizes = p.sizes,
            photos = p.images.mapIndexed { i, u -> ShopManagePhoto("s$i", url = u) }, url = p.url, status = p.status,
        )
    }
}

/**
 * ★ 2026-12-06 상품 등록 규칙(서버 검사와 같은 값 — 서버가 최종 판단).
 */
object ShopManageRules {
    const val NAME_MAX = 120
    const val URL_MAX = 1000
    const val IMAGES_MAX = 10
    /** SHOP_CONTRACT_DELTAS manage — 서버·관리자와 같게 30(계약서의 40 이 아니다). */
    const val SIZES_MAX = 30
    const val SIZE_LABEL_MAX = 20
    const val PRICE_MAX = 100_000_000
    /** 가격 입력은 9자리까지. */
    const val PRICE_DIGITS = 9
    val GENDERS = listOf("F", "M", "K")
    /** 자주 쓰는 사이즈 칩(iOS quickSizes 와 같다). */
    val QUICK_SIZES = listOf("XS", "S", "M", "L", "XL", "220", "225", "230", "235", "240", "245", "250")

    /** 숫자만 남긴다(붙여 넣은 "12,000원" 도). 앞의 0 은 뗀다. 화면은 1,000 꼴로 보여 준다. */
    fun digits(input: String): String = input.filter { it in '0'..'9' }.take(PRICE_DIGITS).trimStart('0')

    /** 상품 이름 — 줄바꿈·탭은 빈칸 하나로, 120자까지(iOS cleanName). */
    fun cleanName(raw: String): String = raw.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ').replace('\t', ' ').take(NAME_MAX)

    /** 사이즈 이름 — 앞뒤 빈칸을 떼고 20자까지. */
    fun cleanSize(raw: String): String = raw.trim().take(SIZE_LABEL_MAX)

    fun discount(form: ShopManageForm): Int {
        val p = form.priceValue ?: return 0
        return ShopRules.discountRate(p, form.saleValue)
    }

    /** http(s):// 로 시작하고 주소 이름(host)이 있는 1,000자 이하. */
    fun isValidUrl(raw: String): Boolean {
        val t = raw.trim()
        if (t.length > URL_MAX || !(t.startsWith("http://") || t.startsWith("https://"))) return false
        return runCatching { java.net.URI(t).host }.getOrNull()?.isNotEmpty() == true
    }

    /** 필수 값(사진 1장 · 브랜드 · 카테고리 · 이름 · 정가 · 주소)이 다 찼는가. */
    fun isComplete(f: ShopManageForm): Boolean =
        f.uploadedImages.isNotEmpty() && f.brandId != null && f.categoryId != null && f.name.isNotBlank() &&
            (f.priceValue ?: 0) > 0 && f.url.isNotBlank()

    /** 저장 버튼이 켜지는 조건 — 필수 값이 찼고, 올리는 중이거나 실패한 사진이 없다. */
    fun canSave(f: ShopManageForm): Boolean = isComplete(f) && !f.uploading && !f.failedPhoto

    /** 칸별 검사(위에서 아래 순서 · iOS validate 와 같은 규칙). 비어 있으면 보내도 된다. */
    fun validate(f: ShopManageForm): LinkedHashMap<ShopManageField, ShopManageFieldError> {
        val e = HashMap<ShopManageField, ShopManageError>()
        if (f.uploadedImages.isEmpty()) e[ShopManageField.IMAGES] = ShopManageError.IMAGES
        if (f.uploadedImages.size > IMAGES_MAX) e[ShopManageField.IMAGES] = ShopManageError.IMAGES_MAX
        if (f.brandId == null) e[ShopManageField.BRAND] = ShopManageError.BRAND
        if (f.categoryId == null) e[ShopManageField.CATEGORY] = ShopManageError.CATEGORY
        val n = f.name.trim()
        if (n.isEmpty()) e[ShopManageField.NAME] = ShopManageError.NAME else if (n.length > NAME_MAX) e[ShopManageField.NAME] = ShopManageError.NAME_MAX
        val price = f.priceValue ?: 0
        if (price <= 0) e[ShopManageField.PRICE] = ShopManageError.PRICE else if (price > PRICE_MAX) e[ShopManageField.PRICE] = ShopManageError.PRICE_MAX
        val sale = f.saleValue
        if (sale != null && f.priceValue != null && sale >= price) e[ShopManageField.SALE_PRICE] = ShopManageError.SALE
        if (f.gender.any { it !in GENDERS }) e[ShopManageField.GENDER] = ShopManageError.GENDER
        if (f.colors.any { ShopColors.of(it) == null }) e[ShopManageField.COLORS] = ShopManageError.COLORS
        val labels = f.sizes.map { it.label.lowercase() }
        if (f.sizes.size > SIZES_MAX) e[ShopManageField.SIZES] = ShopManageError.SIZES_MAX
        else if (labels.toSet().size != labels.size) e[ShopManageField.SIZES] = ShopManageError.SIZES_DUP
        val u = f.url.trim()
        if (u.isEmpty()) e[ShopManageField.URL] = ShopManageError.URL else if (!isValidUrl(u)) e[ShopManageField.URL] = ShopManageError.URL_BAD
        return ShopManageField.entries.filter { it in e }.associateWithTo(LinkedHashMap()) { ShopManageFieldError(e.getValue(it)) }
    }

    /** 사이즈 더하기 — 빈 이름 · 겹치는 이름(대소문자 무시) · 30개 넘음은 그대로 둔다(iOS addingSize). */
    fun addSize(sizes: List<ShopSize>, raw: String): List<ShopSize> {
        val l = cleanSize(raw)
        if (l.isEmpty() || sizes.size >= SIZES_MAX || sizes.any { it.label.equals(l, ignoreCase = true) }) return sizes
        return sizes + ShopSize(l)
    }

    /** [from] 자리 것을 [to] 자리로(범위 밖이면 그대로). 사진·사이즈 순서 바꾸기. */
    fun <T> move(list: List<T>, from: Int, to: Int): List<T> {
        if (from !in list.indices || to !in list.indices || from == to) return list
        return list.toMutableList().apply { add(to, removeAt(from)) }
    }

    fun toggleColor(colors: List<String>, code: String): List<String> = if (code in colors) colors - code else colors + code

    /** 사진 자리 — 남은 수(10장 − 이미 넣은 수). */
    fun photoRoom(f: ShopManageForm): Int = (IMAGES_MAX - f.photos.size).coerceAtLeast(0)

    // === 임시 저장(회원 · 브랜드 · 상품마다, 새 상품은 "new" — iOS ShopManageDraftStore.key 와 같은 모양) ===
    fun draftKey(userId: Long?, brandId: Long?, productId: Long?): String =
        "${userId ?: "guest"}.${brandId ?: "any"}.${productId ?: "new"}"

    /** 올린 사진 주소만 남긴다(올리는 중·실패한 사진은 앱을 껐다 켜면 다시 고른다). */
    fun toJson(f: ShopManageForm): String = JSONObject()
        .put("id", f.id ?: JSONObject.NULL).put("brandId", f.brandId ?: JSONObject.NULL)
        .put("categoryId", f.categoryId ?: JSONObject.NULL).put("categoryName", f.categoryName ?: JSONObject.NULL)
        .put("parentCategoryName", f.parentCategoryName ?: JSONObject.NULL)
        .put("name", f.name).put("price", f.price).put("salePrice", f.salePrice)
        .put("gender", JSONArray(GENDERS.filter { it in f.gender })).put("colors", JSONArray(f.colors))
        .put("sizes", JSONArray(f.sizes.map { JSONObject().put("label", it.label).put("soldOut", it.soldOut) }))
        .put("images", JSONArray(f.uploadedImages)).put("url", f.url).put("status", f.status.code)
        .toString()

    fun fromJson(s: String?): ShopManageForm? = runCatching {
        if (s.isNullOrBlank()) return null
        val o = JSONObject(s)
        fun str(k: String) = if (o.isNull(k)) null else o.optString(k)
        fun arr(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
        ShopManageForm(
            id = if (o.isNull("id")) null else o.optLong("id"),
            brandId = if (o.isNull("brandId")) null else o.optLong("brandId"),
            categoryId = if (o.isNull("categoryId")) null else o.optLong("categoryId"),
            categoryName = str("categoryName"), parentCategoryName = str("parentCategoryName"),
            name = cleanName(o.optString("name")), price = digits(o.optString("price")), salePrice = digits(o.optString("salePrice")),
            gender = arr("gender").filter { it in GENDERS }.toSet(),
            colors = arr("colors").filter { ShopColors.of(it) != null }.distinct(),
            sizes = o.optJSONArray("sizes")?.let { a -> (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { ShopSize(it.optString("label"), it.optBoolean("soldOut")) } } }.orEmpty().filter { it.label.isNotBlank() },
            photos = arr("images").filter { it.isNotBlank() }.mapIndexed { i, u -> ShopManagePhoto("d$i", url = u) },
            url = o.optString("url"), status = ShopManageStatus.of(str("status")),
        )
    }.getOrNull()
}

/** 임시 저장 자리 — 앱은 SharedPreferences, 시험은 메모리(커뮤니티 만들기 임시 저장과 같은 모양). */
interface ShopManageDraftStore {
    fun read(key: String): String?
    fun write(key: String, value: String?)
}

class PrefsShopManageDraftStore(context: android.content.Context) : ShopManageDraftStore {
    private val prefs = context.applicationContext.getSharedPreferences("shop_manage_drafts", android.content.Context.MODE_PRIVATE)
    override fun read(key: String): String? = prefs.getString(key, null)
    override fun write(key: String, value: String?) {
        prefs.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply()
    }
}

/** 상품 사진 올리기(POST /uploads/image). 고른 사진 주소(content://…)를 받아 올린 주소를 돌려준다. */
fun interface ShopImageUploader {
    suspend fun upload(localUri: String): Result<String>
}

/** 앱 업로더 — 기존 길 그대로(UploadImagePreparer 로 줄이고 NativeHttp.uploadImage). */
class AppShopImageUploader(private val context: android.content.Context) : ShopImageUploader {
    override suspend fun upload(localUri: String): Result<String> {
        val bytes = com.muyeon.app.ui.common.UploadImagePreparer.prepare(context, android.net.Uri.parse(localUri))
            ?: return Result.failure(IllegalStateException("prepare failed"))
        return com.muyeon.app.ui.common.NativeHttp(context).uploadImage(bytes)
    }
}
