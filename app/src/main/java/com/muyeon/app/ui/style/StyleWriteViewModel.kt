package com.muyeon.app.ui.style

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.R
import com.muyeon.app.navigation.AppResults
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.ErrorKind
import com.muyeon.domain.model.style.StyleDraft
import com.muyeon.domain.model.style.StyleImage
import com.muyeon.domain.model.style.StyleLimits
import com.muyeon.domain.model.style.StyleLinkCheck
import com.muyeon.domain.model.style.StyleLinkStatus
import com.muyeon.domain.model.style.StylePhoto
import com.muyeon.domain.model.style.StyleTag
import com.muyeon.domain.usecase.style.StylePostUseCase
import com.muyeon.domain.usecase.style.WriteStylePostUseCase
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 태그 입력 시트 — [tagIndex] 가 있으면 고치기(지우기 버튼이 보인다). */
data class StyleTagSheetState(
    val photoIndex: Int,
    val tagIndex: Int?,
    val x: Float,
    val y: Float,
    val brand: String = "",
    val name: String = "",
    val url: String = "",
    /** 원래 태그 id·말풍선 방향(고치기에서 이어 간다). */
    val id: Long? = null,
    val bubbleSide: String = StyleTag.SIDE_AUTO,
    val errorRes: Int? = null,
    /** ★ 12-05 브랜드 직접 입력 중인가 — false 면 셀렉트 박스로 고른 값(또는 아직 안 고름). 목록이 비면 늘 true. */
    val brandCustom: Boolean = true,
    /** ★ 12-05 이번 시트에서 새로 고른 로고 업로드 주소. */
    val newLogo: String? = null,
    val logoUploading: Boolean = false,
    /** ★ 12-05 상품 사진(선택)·가격(선택, 숫자 글자). */
    val productImage: String? = null,
    val productUploading: Boolean = false,
    val price: String = "",
    /** ★ 12-05 쇼핑몰 주소 확인 — [link] 는 [checkedUrl] 에 대한 마지막 결과. 주소를 고치면 둘 다 지운다. */
    val linkChecking: Boolean = false,
    val link: StyleLinkCheck? = null,
    val checkedUrl: String? = null,
    /** [붙이기]를 눌러 확인을 기다리는 중(버튼 로딩, 끝나면 이어서 저장). */
    val saving: Boolean = false,
    /** ★ 12-05 3차 무용복 종류 코드(없으면 null — 고르지 않아도 저장은 된다). */
    val category: String? = null,
) {
    /** 열리지 않는 주소 — [붙이기]를 막는다(주소를 고치면 풀림). */
    val linkBroken: Boolean get() = link?.status == StyleLinkStatus.BROKEN
}

/**
 * ★ 12-05 태그 시트의 로고 칸 모양 — 브랜드 이름으로 목록·같은 글의 다른 태그에서 찾는다.
 *   [shown] 보여 줄 로고, [readOnly] 남이 넣은 로고(넣는 칸 없이 보여 주기만), [canChange] 내 로고(로고 바꾸기),
 *   [canRemove] 이번에 고른 로고(X 로 빼기). shown 이 null 이고 브랜드가 있으면 "로고 넣기" 칸.
 */
data class StyleLogoSlot(val visible: Boolean, val shown: String?, val readOnly: Boolean, val canChange: Boolean, val canRemove: Boolean)

data class StyleWriteUiState(
    val body: String = "",
    val images: List<StyleImage> = emptyList(),
    val loading: Boolean = false,
    val uploading: Boolean = false,
    val submitting: Boolean = false,
    val error: String? = null,
    val errorRes: Int? = null,
    /** 태그 편집 화면이 열린 사진 번호. */
    val editorIndex: Int? = null,
    val sheet: StyleTagSheetState? = null,
    /** ★ 12-05 브랜드 고르기 목록(화면이 열릴 때 한 번). */
    val brands: List<com.muyeon.domain.model.style.StyleBrand> = emptyList(),
    /** ★ 12-05 3차 태그 시트 "종류" 줄(못 받으면 앱 기본 목록). */
    val categories: List<com.muyeon.domain.model.style.StyleCategory> = com.muyeon.domain.model.style.StyleCategories.DEFAULT,
)

sealed interface StyleWriteEvent {
    data class ToastRes(val res: Int) : StyleWriteEvent
    /** 저장 끝 — 새 글이면 그 글 id(상세로 바꾼다). */
    data class Done(val postId: Long) : StyleWriteEvent
}

/**
 * ★ 2026-12-05 스타일 올리기·고치기 — 사진 1~10장(하나씩 /uploads/image 로 올리고 폭·높이와 함께 들고 있는다),
 *   사진마다 상품 태그(누른 자리에 추가 → 시트 → 끌어 옮기기), 본문 2000자. [editId] 가 있으면 고치기(PATCH, 기존 태그 id 그대로).
 */
class StyleWriteViewModel(
    private val editId: Long?,
    private val posts: StylePostUseCase,
    private val write: WriteStylePostUseCase,
) : ViewModel() {
    val isEdit = editId != null
    private val _state = MutableStateFlow(StyleWriteUiState(loading = editId != null))
    val state: StateFlow<StyleWriteUiState> = _state.asStateFlow()
    private val _events = MutableSharedFlow<StyleWriteEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<StyleWriteEvent> = _events.asSharedFlow()

    init {
        // ★ 12-05 브랜드 고르기 목록 — 실패하면 빈 목록(시트는 글자 칸만).
        viewModelScope.launch { val list = write.pickableBrands(); _state.update { it.copy(brands = list) } }
        viewModelScope.launch { val cats = write.categories(); _state.update { it.copy(categories = cats) } }
        editId?.let { id ->
            viewModelScope.launch {
                when (val r = posts.get(id)) {
                    is ApiResult.Success -> _state.update { it.copy(body = r.data.body, images = r.data.images, loading = false) }
                    is ApiResult.Error -> _state.update { it.copy(loading = false, error = r.message) }
                }
            }
        }
    }

    val room: Int get() = StyleLimits.PHOTOS_MAX - _state.value.images.size

    fun onBody(v: String) = _state.update { it.copy(body = v.take(StyleLimits.BODY_MAX)) }
    fun onUploading(v: Boolean) = _state.update { it.copy(uploading = v) }
    fun addPhoto(p: StylePhoto) = _state.update {
        if (it.images.size >= StyleLimits.PHOTOS_MAX) it else it.copy(images = it.images + StyleImage(p, emptyList()), error = null, errorRes = null)
    }
    fun removePhoto(i: Int) = _state.update { it.copy(images = it.images.filterIndexed { j, _ -> j != i }) }
    fun uploadFailed(message: String?) = _state.update { it.copy(error = message, errorRes = if (message == null) R.string.style_upload_failed else null) }

    // ── 태그 편집 ──
    fun openEditor(i: Int) = _state.update { it.copy(editorIndex = i) }
    fun closeEditor() {
        cancelLinkCheck()
        _state.update { it.copy(editorIndex = null, sheet = null) }
    }

    /** 사진을 누른 자리 — 한도(5) 안이면 입력 시트. */
    fun tapAt(photoIndex: Int, x: Float, y: Float) {
        val img = _state.value.images.getOrNull(photoIndex) ?: return
        if (img.tags.size >= StyleLimits.TAGS_PER_PHOTO) { _events.tryEmit(StyleWriteEvent.ToastRes(R.string.style_tag_limit)); return }
        _state.update { it.copy(sheet = StyleTagSheetState(photoIndex, null, x, y, brandCustom = it.brands.isEmpty())) }
    }

    fun editTag(photoIndex: Int, tagIndex: Int) {
        val t = _state.value.images.getOrNull(photoIndex)?.tags?.getOrNull(tagIndex) ?: return
        _state.update {
            // 목록에 있는 브랜드면(대소문자 무시) 그 이름으로. 목록에 없는 이름도 고르기 칸에 그대로 보인다
            // (★ 12-05 직접 입력 칸을 따로 열지 않는다 — 목록을 못 받았을 때만 글자 칸).
            val hit = t.brand?.let { b -> it.brands.firstOrNull { x -> x.brand.equals(b.trim(), ignoreCase = true) } }
            val custom = it.brands.isEmpty()
            it.copy(sheet = StyleTagSheetState(
                photoIndex, tagIndex, t.x, t.y, hit?.brand ?: t.brand.orEmpty(), t.name.orEmpty(), t.url, t.id, t.bubbleSide,
                brandCustom = custom, newLogo = t.newBrandLogo,
                productImage = t.productImage, price = t.price?.toString().orEmpty(),
                category = t.category,
            ))
        }
    }

    fun dragTag(photoIndex: Int, tagIndex: Int, x: Float, y: Float) = updateTags(photoIndex) { tags ->
        tags.mapIndexed { i, t -> if (i == tagIndex) t.copy(x = x, y = y) else t }
    }

    /** 끌기 시작 — 지금 보이는 쪽으로 left/right 고정(iOS 같음). */
    fun lockSide(photoIndex: Int, tagIndex: Int, isRight: Boolean) = updateTags(photoIndex) { tags ->
        tags.mapIndexed { i, t -> if (i == tagIndex) t.copy(bubbleSide = if (isRight) StyleTag.SIDE_RIGHT else StyleTag.SIDE_LEFT) else t }
    }

    fun onSheet(brand: String? = null, name: String? = null, url: String? = null) {
        val before = _state.value.sheet ?: return
        val newUrl = url?.take(StyleLimits.URL_MAX) ?: before.url
        // ★ 12-05 주소를 고치면 확인 결과·진행 중인 확인을 지운다(막힘도 풀린다).
        val urlChanged = newUrl != before.url
        if (urlChanged) cancelLinkCheck()
        _state.update { s ->
            val sh = s.sheet ?: return@update s
            s.copy(sheet = sh.copy(
                brand = brand?.take(StyleLimits.BRAND_MAX) ?: sh.brand,
                name = name?.take(StyleLimits.NAME_MAX) ?: sh.name,
                url = newUrl,
                errorRes = null,
            ).let { if (urlChanged) it.copy(link = null, checkedUrl = null, linkChecking = false, saving = false) else it })
        }
    }

    fun dismissSheet() {
        cancelLinkCheck()
        _state.update { it.copy(sheet = null) }
    }

    // ── ★ 12-05 쇼핑몰 주소 확인(POST /style/link-check) ──
    /** 지금 확인 중인 주소와 그 결과. 같은 주소로 다시 부르면 이것을 기다린다. */
    private var linkJob: Pair<String, Deferred<StyleLinkCheck>>? = null

    private fun cancelLinkCheck() {
        linkJob?.second?.cancel()
        linkJob = null
    }

    /** 주소 칸에서 포커스가 빠질 때 — 형식이 틀리면 부르지 않는다(붙이기 때 로컬 검사로 끝). 마지막 확인과 같은 주소면 다시 안 부른다. */
    fun onUrlBlur() {
        val sh = _state.value.sheet ?: return
        val url = sh.url.trim()
        if (!WriteStylePostUseCase.looksLikeUrl(url) || sh.checkedUrl == url) return
        startLinkCheck(url)
    }

    private fun startLinkCheck(url: String): Deferred<StyleLinkCheck> {
        linkJob?.takeIf { it.first == url && !it.second.isCancelled }?.let { return it.second }
        cancelLinkCheck()
        _state.update { s -> s.copy(sheet = s.sheet?.copy(linkChecking = true)) }
        val d = viewModelScope.async { write.checkLink(url) }
        linkJob = url to d
        viewModelScope.launch {
            val r = runCatching { d.await() }.getOrNull() ?: return@launch
            applyLinkResult(url, r)
        }
        return d
    }

    /** 결과는 지금 칸의 주소가 그대로일 때만 쓴다(그사이 고쳤으면 버린다). */
    private fun applyLinkResult(url: String, r: StyleLinkCheck) = _state.update { s ->
        val sh = s.sheet
        if (sh == null || sh.url.trim() != url) s
        else s.copy(sheet = sh.copy(linkChecking = false, link = r, checkedUrl = url))
    }

    // ── ★ 12-05 브랜드 고르기·로고 ──
    /** 셀렉트 박스에서 고르기 — null 이면 "직접 입력"(빈 글자 칸). 브랜드가 바뀌면 이번에 고른 로고는 뺀다. */
    fun pickBrand(b: com.muyeon.domain.model.style.StyleBrand?) = _state.update { s ->
        // ★ 12-05 팝업 검색으로 찾은 브랜드는 처음 목록에 없을 수 있다 — 목록에 붙여 둬야 로고 규칙(logoSlot)이 그대로 맞는다.
        val list = if (b != null && s.brands.none { it.brand.equals(b.brand, ignoreCase = true) }) s.brands + b else s.brands
        s.copy(brands = list, sheet = s.sheet?.copy(brand = b?.brand.orEmpty(), brandCustom = b == null, newLogo = null, errorRes = null))
    }

    /** ★ 12-05 팝업의 "새 브랜드로 넣기" — 글자를 그대로 브랜드로(직접 입력 칸은 다시 열지 않는다). 로고 칸은 기존 규칙 그대로. */
    fun newBrand(name: String) = _state.update { s ->
        val n = name.trim().take(StyleLimits.BRAND_MAX)
        if (n.isEmpty()) s else s.copy(sheet = s.sheet?.copy(brand = n, brandCustom = false, newLogo = null, errorRes = null))
    }

    /** ★ 12-05 브랜드 칸 오른쪽 x — 고른 브랜드 비우기(직접 입력 상태도 푼다). */
    fun clearBrand() = _state.update { s ->
        s.copy(sheet = s.sheet?.copy(brand = "", brandCustom = false, newLogo = null, errorRes = null))
    }

    /** ★ 12-05 팝업 검색 — 실패면 null. */
    suspend fun searchBrands(q: String): List<com.muyeon.domain.model.style.StyleBrand>? = write.searchBrands(q)

    fun onProductUploading(v: Boolean) = _state.update { s -> s.copy(sheet = s.sheet?.copy(productUploading = v)) }
    fun setProductImage(url: String?) = _state.update { s -> s.copy(sheet = s.sheet?.copy(productImage = url, productUploading = false)) }
    /** 가격 — 숫자만, 한도 안. */
    fun onPrice(v: String) = _state.update { s ->
        val digits = v.filter(Char::isDigit).trimStart('0').take(10)
        val n = digits.toLongOrNull()
        s.copy(sheet = s.sheet?.copy(price = if (n != null && n > StyleLimits.PRICE_MAX) StyleLimits.PRICE_MAX.toString() else digits))
    }

    fun onLogoUploading(v: Boolean) = _state.update { s -> s.copy(sheet = s.sheet?.copy(logoUploading = v)) }
    fun setLogo(url: String?) = _state.update { s -> s.copy(sheet = s.sheet?.copy(newLogo = url, logoUploading = false)) }

    /** 목록에서 이 브랜드 찾기(대소문자 무시). */
    private fun brandOf(name: String) = name.trim().takeIf { it.isNotEmpty() }
        ?.let { n -> _state.value.brands.firstOrNull { it.brand.equals(n, ignoreCase = true) } }

    /** 같은 글의 다른 태그에서 이번에 고른 같은 브랜드 로고(저장 전). */
    private fun pendingLogoOf(name: String, except: StyleTagSheetState): String? {
        val n = name.trim().takeIf { it.isNotEmpty() } ?: return null
        return _state.value.images.flatMapIndexed { pi, img ->
            img.tags.filterIndexed { ti, _ -> !(pi == except.photoIndex && ti == except.tagIndex) }
        }.firstOrNull { it.brand?.equals(n, ignoreCase = true) == true && it.newBrandLogo != null }?.newBrandLogo
    }

    fun logoSlot(sh: StyleTagSheetState): StyleLogoSlot {
        if (sh.brand.isBlank()) return StyleLogoSlot(false, null, false, false, false)
        val hit = brandOf(sh.brand)
        val existing = hit?.logoUrl
        val pending = pendingLogoOf(sh.brand, sh)
        return when {
            sh.newLogo != null -> StyleLogoSlot(true, sh.newLogo, false, false, true)
            existing != null -> StyleLogoSlot(true, existing, readOnly = !hit.logoMine, canChange = hit.logoMine, canRemove = false)
            pending != null -> StyleLogoSlot(true, pending, false, false, false)
            else -> StyleLogoSlot(true, null, false, false, false)
        }
    }

    private fun localError(sh: StyleTagSheetState): Int? = when {
        sh.brand.isBlank() && sh.name.isBlank() -> R.string.style_tag_need_label
        !WriteStylePostUseCase.looksLikeUrl(sh.url) -> R.string.style_tag_bad_url
        else -> null
    }

    /**
     * [붙이기] — 로컬 검사 → 쇼핑몰 주소 확인(마지막 확인이 같은 주소면 그 결과, 아니면 불러서 기다린 뒤 이어서 저장).
     *   broken 이면 막고, ok·unknown·네트워크 실패면 붙인다.
     */
    fun saveSheet() {
        val sh = _state.value.sheet ?: return
        if (sh.logoUploading || sh.productUploading || sh.saving || sh.linkBroken) return
        val err = localError(sh)
        if (err != null) { _state.update { it.copy(sheet = sh.copy(errorRes = err)) }; return }
        val url = sh.url.trim()
        if (sh.checkedUrl == url && sh.link != null) { commitSheet(sh); return }
        _state.update { s -> s.copy(sheet = s.sheet?.copy(saving = true)) }
        val d = startLinkCheck(url)
        viewModelScope.launch {
            val r = runCatching { d.await() }.getOrNull()
            // 기다리는 사이 주소를 고쳤거나 시트를 닫았으면 저장하지 않는다(onSheet 가 saving 을 이미 풀었다).
            val cur = _state.value.sheet ?: return@launch
            if (r == null || cur.url.trim() != url) { _state.update { s -> s.copy(sheet = s.sheet?.copy(saving = false)) }; return@launch }
            applyLinkResult(url, r)
            val now = _state.value.sheet ?: return@launch
            if (r.status == StyleLinkStatus.BROKEN) { _state.update { s -> s.copy(sheet = s.sheet?.copy(saving = false)) }; return@launch }
            val e = localError(now)
            if (e != null) { _state.update { s -> s.copy(sheet = s.sheet?.copy(saving = false, errorRes = e)) }; return@launch }
            if (now.logoUploading || now.productUploading) { _state.update { s -> s.copy(sheet = s.sheet?.copy(saving = false)) }; return@launch }
            commitSheet(now)
        }
    }

    private fun commitSheet(sh: StyleTagSheetState) {
        cancelLinkCheck()
        val brand = sh.brand.trim().ifEmpty { null }
        // ★ 12-05 로고 — 화면에 보일 것은 목록 로고(또는 같은 글에서 고른 로고), 보낼 것은 이번에 고른 로고만.
        val shownLogo = brand?.let { brandOf(it)?.logoUrl ?: pendingLogoOf(it, sh) }
        val tag = StyleTag(
            sh.id, sh.name.trim().ifEmpty { null }, brand, sh.url.trim(), sh.x, sh.y, sh.bubbleSide,
            brandLogoUrl = shownLogo, newBrandLogo = sh.newLogo?.takeIf { brand != null },
            productImage = sh.productImage, price = sh.price.toIntOrNull(),
            category = sh.category,
        )
        updateTags(sh.photoIndex) { tags -> if (sh.tagIndex == null) tags + tag else tags.mapIndexed { i, t -> if (i == sh.tagIndex) tag else t } }
        _state.update { it.copy(sheet = null) }
    }

    /** ★ 12-05 3차 종류 고르기 — 같은 것을 다시 누르면 해제. */
    fun pickCategory(code: String) = _state.update { s ->
        val sh = s.sheet ?: return@update s
        s.copy(sheet = sh.copy(category = if (sh.category == code) null else code))
    }

    fun deleteSheetTag() {
        val sh = _state.value.sheet ?: return
        val ti = sh.tagIndex ?: return
        cancelLinkCheck()
        updateTags(sh.photoIndex) { tags -> tags.filterIndexed { i, _ -> i != ti } }
        _state.update { it.copy(sheet = null) }
    }

    private fun updateTags(photoIndex: Int, f: (List<StyleTag>) -> List<StyleTag>) = _state.update { s ->
        s.copy(images = s.images.mapIndexed { i, img -> if (i == photoIndex) img.copy(tags = f(img.tags)) else img })
    }

    // ── 올리기(연타 막기: submitting 동안 무시) ──
    fun submit() {
        val s = _state.value
        if (s.uploading || s.submitting || s.loading) return
        val draft = StyleDraft(s.body, s.images)
        when (write.validate(draft)) {
            WriteStylePostUseCase.Invalid.NoPhoto -> { _state.update { it.copy(errorRes = R.string.style_need_photo, error = null) }; return }
            WriteStylePostUseCase.Invalid.TooManyTags -> { _events.tryEmit(StyleWriteEvent.ToastRes(R.string.style_tag_limit)); return }
            else -> Unit
        }
        _state.update { it.copy(submitting = true, error = null, errorRes = null) }
        viewModelScope.launch {
            when (val r = write.save(editId, draft)) {
                is ApiResult.Success -> {
                    // ★ 12-05 3차 새 글 = 목록 맨 앞에 넣기(실시간과 id 로 중복 막음), 고침 = 그 칸만 바꾸기
                    if (editId == null) StyleResults.publishCreated(r.data.id) else StyleResults.publishEdited(r.data.id)
                    _state.update { it.copy(submitting = false) }
                    _events.tryEmit(StyleWriteEvent.Done(r.data.id))
                }
                is ApiResult.Error -> _state.update {
                    it.copy(submitting = false, error = r.message.takeIf { r.kind == ErrorKind.REJECTED },
                        errorRes = if (r.kind == ErrorKind.REJECTED) null else R.string.style_save_failed)
                }
            }
        }
    }
}
