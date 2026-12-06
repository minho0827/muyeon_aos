package com.muyeon.app.ui.shop.manage

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.R
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.shop.ShopCategory
import com.muyeon.domain.model.shop.ShopManageBrand
import com.muyeon.domain.model.shop.ShopManageSaveResult
import com.muyeon.domain.model.shop.ShopManageStatus
import com.muyeon.domain.model.shop.ShopSize
import com.muyeon.domain.repository.ShopManageRepository
import com.muyeon.domain.repository.ShopRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ShopManageEditState(
    val loading: Boolean = true,
    /** 상품·브랜드를 못 읽었다. [loadErrorNotFound] 면 없는 상품. */
    val loadError: String? = null,
    val loadErrorNotFound: Boolean = false,
    val brands: List<ShopManageBrand> = emptyList(),
    val form: ShopManageForm = ShopManageForm(),
    val original: ShopManageForm = ShopManageForm(),
    val errors: Map<ShopManageField, ShopManageFieldError> = emptyMap(),
    val saving: Boolean = false,
    val categories: List<ShopCategory> = emptyList(),
    /** 사이즈 직접 넣기 칸. */
    val sizeInput: String = "",
    /** 운영자가 숨긴 상품(adminLocked) — 읽기 전용, 저장 버튼 없음, 임시 저장 안 함. */
    val locked: Boolean = false,
) {
    val isNew: Boolean get() = form.id == null
    val canSave: Boolean get() = !loading && !saving && !locked && ShopManageRules.canSave(form)
    /** 처음 값과 다르면 나가기 팝업. */
    val dirty: Boolean get() = !loading && !locked && !form.sameContent(original)
    /** 브랜드가 하나뿐이면 고정(고르기 없음). */
    val brandFixed: Boolean get() = brands.size <= 1
    val brandName: String get() = brands.firstOrNull { it.id == form.brandId }?.name.orEmpty()
}

sealed interface ShopManageEditEvent {
    data class Done(val result: ShopManageResult) : ShopManageEditEvent
    /** 화면은 그대로 두고 앞 화면에 결과만 남긴다(운영자 잠금 — 목록이 돌아오자마자 그 줄을 다시 읽게). */
    data class Changed(val result: ShopManageResult) : ShopManageEditEvent
    data class ScrollTo(val field: ShopManageField) : ShopManageEditEvent
    data class Toast(val res: Int? = null, val text: String? = null) : ShopManageEditEvent
}

/**
 * ★ 2026-12-06 상품 등록·수정(iOS ShopManageEditModel 과 같은 규칙).
 *   - 임시 저장: 바뀔 때마다 회원 · 브랜드 · 상품마다(새 상품은 "new") JSON 으로 남긴다 → 앱이 죽어도(프로세스 종료) 다시 열면 이어 쓴다.
 *     처음 값과 같아지면 지운다. 저장에 성공하거나 [삭제하고 나가기] 면 지운다.
 *   - 사진은 고르는 대로 하나씩 올린다(올리는 중·실패한 사진이 있으면 저장 버튼이 꺼진다).
 *   - 저장은 한 번만(두 번 누르기 막기). 앱 검사·서버 400(field) 오류는 그 칸 아래 빨간 글 + 첫 오류 칸으로 스크롤.
 */
class ShopManageEditViewModel(
    handle: SavedStateHandle,
    private val repo: ShopManageRepository,
    private val shop: ShopRepository,
    private val drafts: ShopManageDraftStore,
    private val uploader: ShopImageUploader,
    tokens: TokenStore,
) : ViewModel() {
    private val argBrand: Long? = (handle.get<String>(ARG_BRAND)?.toLongOrNull() ?: handle.get<Long>(ARG_BRAND))?.takeIf { it > 0 }
    val productId: Long? = (handle.get<String>(ARG_PRODUCT)?.toLongOrNull() ?: handle.get<Long>(ARG_PRODUCT))?.takeIf { it > 0 }
    private val draftKey = ShopManageRules.draftKey(tokens.myUserId(), argBrand, productId)

    private val _state = MutableStateFlow(ShopManageEditState(form = ShopManageForm(id = productId, brandId = argBrand), original = ShopManageForm(id = productId, brandId = argBrand)))
    val state: StateFlow<ShopManageEditState> = _state.asStateFlow()
    private val _events = Channel<ShopManageEditEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()
    private var photoSeq = 0

    init { load() }

    fun load() {
        _state.update { it.copy(loading = true, loadError = null, loadErrorNotFound = false) }
        viewModelScope.launch {
            val cats = async { shop.categories() }
            val brands = when (val r = repo.brands()) {
                is ApiResult.Success -> r.data
                is ApiResult.Error -> { _state.update { it.copy(loading = false, loadError = r.message) }; return@launch }
            }
            (cats.await() as? ApiResult.Success)?.let { r -> _state.update { it.copy(categories = r.data) } }
            var base = ShopManageForm(brandId = argBrand ?: brands.singleOrNull()?.id)
            var locked = false
            if (productId != null) {
                when (val r = repo.product(productId)) {
                    is ApiResult.Success -> { base = ShopManageForm.of(r.data, null, null); locked = r.data.adminLocked }
                    is ApiResult.Error -> {
                        _state.update { it.copy(loading = false, loadError = r.message, loadErrorNotFound = r.statusCode == 404 || r.code == "SHOP_PRODUCT_NOT_FOUND") }
                        return@launch
                    }
                }
            }
            base = withCategoryNames(base)
            if (locked) {
                // 운영자 잠금 — 예전 임시 저장도 쓰지 않고 지운다(바꿀 수 없는 상품).
                drafts.write(draftKey, null)
                _state.update { it.copy(loading = false, brands = brands, original = base, form = base, locked = true) }
                return@launch
            }
            val draft = ShopManageRules.fromJson(drafts.read(draftKey))?.takeIf { it.id == productId }?.let(::withCategoryNames)
            val restored = draft != null && !draft.sameContent(base)
            var form = if (restored) draft!! else base
            if (form.brandId == null && brands.size == 1) form = form.copy(brandId = brands[0].id)
            _state.update { it.copy(loading = false, brands = brands, original = base, form = form) }
            if (restored) _events.send(ShopManageEditEvent.Toast(res = R.string.shop_manage_draft_restored))
        }
    }

    /** 상품 응답에는 카테고리 이름이 없다 — 목록에서 "1단 > 2단" 을 찾아 채운다(표시용, 내용 비교에는 끼지 않는다). */
    private fun withCategoryNames(f: ShopManageForm): ShopManageForm {
        val id = f.categoryId ?: return f
        if (f.categoryName != null) return f
        _state.value.categories.forEach { top -> top.children.firstOrNull { it.id == id }?.let { return f.copy(categoryName = it.name, parentCategoryName = top.name) } }
        return f
    }

    // === 칸 고치기 — 고친 칸의 오류는 지운다 ===
    private fun edit(vararg cleared: ShopManageField, f: (ShopManageForm) -> ShopManageForm) {
        if (_state.value.loading || _state.value.locked) return
        _state.update { s -> s.copy(form = f(s.form), errors = s.errors - cleared.toSet()) }
        persist()
    }

    fun setName(v: String) = edit(ShopManageField.NAME) { it.copy(name = ShopManageRules.cleanName(v)) }
    fun setPrice(v: String) = edit(ShopManageField.PRICE, ShopManageField.SALE_PRICE) { it.copy(price = ShopManageRules.digits(v)) }
    fun setSalePrice(v: String) = edit(ShopManageField.SALE_PRICE) { it.copy(salePrice = ShopManageRules.digits(v)) }
    fun setUrl(v: String) = edit(ShopManageField.URL) { it.copy(url = v.replace("\n", "").take(ShopManageRules.URL_MAX)) }
    fun setBrand(id: Long) = edit(ShopManageField.BRAND) { it.copy(brandId = id) }
    fun toggleGender(code: String) = edit(ShopManageField.GENDER) { it.copy(gender = if (code in it.gender) it.gender - code else it.gender + code) }
    fun toggleColor(code: String) = edit(ShopManageField.COLORS) { it.copy(colors = ShopManageRules.toggleColor(it.colors, code)) }
    fun setStatus(s: ShopManageStatus) = edit(ShopManageField.STATUS) { it.copy(status = s) }
    fun setCategory(parent: ShopCategory, sub: ShopCategory) = edit(ShopManageField.CATEGORY) { it.copy(categoryId = sub.id, categoryName = sub.name, parentCategoryName = parent.name) }

    // === 사이즈 ===
    fun setSizeInput(v: String) = _state.update { it.copy(sizeInput = v.take(ShopManageRules.SIZE_LABEL_MAX)) }

    /** 넣었으면 입력 칸을 비운다. 빈 이름·겹침·30개는 그대로 둔다(iOS 와 같다). */
    fun addSize(raw: String) {
        val before = _state.value.form.sizes
        val next = ShopManageRules.addSize(before, raw)
        if (next.size == before.size) return
        edit(ShopManageField.SIZES) { it.copy(sizes = next) }
        _state.update { it.copy(sizeInput = "") }
    }
    /** 자주 쓰는 칩 — 있으면 빼고 없으면 넣는다. */
    fun toggleQuickSize(label: String) {
        if (_state.value.form.sizes.any { it.label.equals(label, ignoreCase = true) }) removeSize(_state.value.form.sizes.first { it.label.equals(label, ignoreCase = true) }.label)
        else edit(ShopManageField.SIZES) { it.copy(sizes = ShopManageRules.addSize(it.sizes, label)) }
    }
    fun removeSize(label: String) = edit(ShopManageField.SIZES) { it.copy(sizes = it.sizes.filterNot { s -> s.label == label }) }
    fun toggleSizeSoldOut(label: String) = edit { it.copy(sizes = it.sizes.map { s -> if (s.label == label) ShopSize(s.label, !s.soldOut) else s }) }
    fun moveSize(label: String, by: Int) = edit {
        val i = it.sizes.indexOfFirst { s -> s.label == label }
        it.copy(sizes = ShopManageRules.move(it.sizes, i, i + by))
    }

    // === 사진 ===
    /** 고른 사진(content://…)을 남은 자리만큼 넣고 하나씩 올린다. */
    fun addPicked(uris: List<String>) {
        if (_state.value.locked) return
        val room = ShopManageRules.photoRoom(_state.value.form)
        if (uris.isEmpty() || room <= 0) return
        val added = uris.take(room).map { ShopManagePhoto("p${++photoSeq}", localUri = it, state = ShopManagePhoto.State.UPLOADING) }
        edit(ShopManageField.IMAGES) { it.copy(photos = it.photos + added) }
        viewModelScope.launch { added.forEach { upload(it) } }
    }

    private suspend fun upload(p: ShopManagePhoto) {
        val uri = p.localUri ?: return
        val r = uploader.upload(uri)
        updatePhoto(p.key) { cur ->
            r.fold(onSuccess = { cur.copy(url = it, state = ShopManagePhoto.State.DONE) }, onFailure = { cur.copy(state = ShopManagePhoto.State.FAILED) })
        }
    }

    private fun updatePhoto(key: String, f: (ShopManagePhoto) -> ShopManagePhoto) {
        _state.update { s -> s.copy(form = s.form.copy(photos = s.form.photos.map { if (it.key == key) f(it) else it })) }
        persist()
    }

    fun retryPhoto(key: String) {
        val p = _state.value.form.photos.firstOrNull { it.key == key && it.state == ShopManagePhoto.State.FAILED } ?: return
        updatePhoto(key) { it.copy(state = ShopManagePhoto.State.UPLOADING) }
        viewModelScope.launch { upload(p) }
    }

    fun removePhoto(key: String) = edit(ShopManageField.IMAGES) { it.copy(photos = it.photos.filterNot { p -> p.key == key }) }

    /** 순서 바꾸기 — 첫 장이 대표. */
    fun movePhoto(from: Int, to: Int) = edit(ShopManageField.IMAGES) { it.copy(photos = ShopManageRules.move(it.photos, from, to)) }

    // === 저장 ===
    fun submit() {
        val s = _state.value
        if (s.saving || s.loading || s.locked) return
        val errors = ShopManageRules.validate(s.form)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(errors = errors) }
            _events.trySend(ShopManageEditEvent.ScrollTo(errors.keys.first()))
            return
        }
        _state.update { it.copy(saving = true, errors = emptyMap()) }
        viewModelScope.launch {
            when (val r = repo.save(s.form.toProduct())) {
                is ShopManageSaveResult.Saved -> {
                    drafts.write(draftKey, null)
                    _state.update { it.copy(saving = false, original = it.form) }
                    _events.send(ShopManageEditEvent.Done(ShopManageResult(r.id, created = productId == null)))
                }
                is ShopManageSaveResult.Invalid -> {
                    val field = ShopManageField.ofServer(r.field)
                    if (field != null) {
                        _state.update { it.copy(saving = false, errors = mapOf(field to ShopManageFieldError(ShopManageError.SERVER, r.message))) }
                        _events.send(ShopManageEditEvent.ScrollTo(field))
                    } else {
                        _state.update { it.copy(saving = false) }
                        _events.send(ShopManageEditEvent.Toast(text = r.message))
                    }
                }
                is ShopManageSaveResult.Locked -> {
                    // 그사이 운영자가 잠갔다 — 서버 문구를 보여 주고 읽기 전용으로. 임시 저장은 지운다.
                    drafts.write(draftKey, null)
                    _state.update { it.copy(saving = false, locked = true, form = it.original, errors = emptyMap()) }
                    _events.send(ShopManageEditEvent.Toast(text = r.message))
                    productId?.let { _events.send(ShopManageEditEvent.Changed(ShopManageResult(it, created = false, changedOnly = true))) }
                }
                is ShopManageSaveResult.Forbidden -> {
                    _state.update { it.copy(saving = false) }
                    _events.send(ShopManageEditEvent.Toast(res = R.string.shop_manage_forbidden))
                }
                is ShopManageSaveResult.Failed -> {
                    _state.update { it.copy(saving = false) }
                    _events.send(ShopManageEditEvent.Toast(text = r.message))
                }
            }
        }
    }

    // === 임시 저장 ===
    private fun persist() {
        val s = _state.value
        if (s.loading || s.locked) return
        drafts.write(draftKey, if (s.form.sameContent(s.original)) null else ShopManageRules.toJson(s.form))
    }

    /** [삭제하고 나가기]. */
    fun discardDraft() = drafts.write(draftKey, null)

    companion object {
        const val ARG_BRAND = "brand"
        const val ARG_PRODUCT = "product"
    }
}
