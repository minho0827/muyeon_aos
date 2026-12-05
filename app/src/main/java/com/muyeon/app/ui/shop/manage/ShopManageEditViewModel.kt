package com.muyeon.app.ui.shop.manage

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.shop.ShopCategory
import com.muyeon.domain.model.shop.ShopManageSaveResult
import com.muyeon.domain.model.shop.ShopManageStatus
import com.muyeon.domain.model.shop.ShopSize
import com.muyeon.domain.repository.ShopManageRepository
import com.muyeon.domain.repository.ShopRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ShopManageEditState(
    val loading: Boolean = true,
    /** 상품을 못 읽었다(수정). [loadErrorNotFound] 면 없는 상품. */
    val loadError: String? = null,
    val loadErrorNotFound: Boolean = false,
    val form: ShopManageForm = ShopManageForm(),
    val original: ShopManageForm = ShopManageForm(),
    val errors: Map<ShopManageField, ShopManageFieldError> = emptyMap(),
    val saving: Boolean = false,
    val categories: List<ShopCategory> = emptyList(),
    /** 저장본을 불러왔다(한 번 알림). */
    val restored: Boolean = false,
) {
    val isEdit: Boolean get() = form.id != null
    val canSave: Boolean get() = !loading && !saving && ShopManageRules.canSave(form)
    /** 처음 값과 다르면 나가기 팝업. */
    val dirty: Boolean get() = !loading && !form.sameContent(original)
}

sealed interface ShopManageEditEvent {
    data class Done(val result: ShopManageResult) : ShopManageEditEvent
    data class ScrollTo(val field: ShopManageField) : ShopManageEditEvent
    data class Toast(val res: Int? = null, val text: String? = null) : ShopManageEditEvent
}

/**
 * ★ 2026-12-06 상품 등록·수정.
 *   임시 저장: 바뀔 때마다 브랜드·상품별 자리(새 상품은 "new")에 JSON 으로 남긴다 → 앱이 죽어도(프로세스 종료) 다시 열면 이어 쓴다.
 *   처음 값과 같아지면 저장본을 지운다. 저장에 성공하거나 [삭제하고 나가기] 면 지운다.
 *   사진은 고르는 대로 하나씩 올린다(올리는 중에는 저장 버튼이 꺼진다).
 */
class ShopManageEditViewModel(
    handle: SavedStateHandle,
    private val repo: ShopManageRepository,
    private val shop: ShopRepository,
    private val drafts: ShopManageDraftStore,
    private val uploader: ShopImageUploader,
) : ViewModel() {
    val brandId: Long = handle.get<String>(ARG_BRAND)?.toLongOrNull() ?: handle.get<Long>(ARG_BRAND) ?: 0L
    val productId: Long? = (handle.get<String>(ARG_PRODUCT)?.toLongOrNull() ?: handle.get<Long>(ARG_PRODUCT))?.takeIf { it > 0 }
    private val draftKey = ShopManageRules.draftKey(brandId, productId)

    private val _state = MutableStateFlow(ShopManageEditState(form = ShopManageForm(id = productId, brandId = brandId), original = ShopManageForm(id = productId, brandId = brandId)))
    val state: StateFlow<ShopManageEditState> = _state.asStateFlow()
    private val _events = Channel<ShopManageEditEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()
    private var photoSeq = 0

    init {
        load()
        viewModelScope.launch {
            (shop.categories() as? ApiResult.Success)?.let { r ->
                _state.update { it.copy(categories = r.data) }
                fillCategoryNames()
            }
        }
    }

    fun load() {
        _state.update { it.copy(loading = true, loadError = null, loadErrorNotFound = false) }
        viewModelScope.launch {
            val draft = ShopManageRules.fromJson(drafts.read(draftKey))?.takeIf { it.brandId == brandId && it.id == productId }
            val original = if (productId == null) ShopManageForm(brandId = brandId) else {
                when (val r = repo.product(productId)) {
                    is ApiResult.Success -> {
                        val cat = categoryNames(r.data.categoryId)
                        ShopManageForm.of(r.data, cat?.first, cat?.second)
                    }
                    is ApiResult.Error -> {
                        _state.update { it.copy(loading = false, loadError = r.message, loadErrorNotFound = r.statusCode == 404 || r.code == "SHOP_PRODUCT_NOT_FOUND") }
                        return@launch
                    }
                }
            }
            val form = draft?.takeUnless { it.sameContent(original) } ?: original
            _state.update { it.copy(loading = false, original = original, form = form, restored = form !== original) }
            fillCategoryNames()
            if (form !== original) _events.send(ShopManageEditEvent.Toast(res = com.muyeon.app.R.string.shop_manage_draft_restored))
        }
    }

    /** 상품 응답에는 카테고리 이름이 없다 — 목록이 오면 처음 값·지금 값 모두 이름을 채운다(내용 비교에 끼지 않게 둘 다). */
    private fun fillCategoryNames() {
        fun fill(f: ShopManageForm): ShopManageForm {
            val id = f.categoryId ?: return f
            if (f.categoryName != null) return f
            val n = categoryNames(id) ?: return f
            return f.copy(categoryName = n.first, parentCategoryName = n.second)
        }
        _state.update { it.copy(original = fill(it.original), form = fill(it.form)) }
    }

    /** 카테고리 목록이 오기 전이면 이름 없이 둔다(시트를 열면 채워진다). */
    private fun categoryNames(subId: Long): Pair<String, String?>? {
        _state.value.categories.forEach { top -> top.children.firstOrNull { it.id == subId }?.let { return it.name to top.name } }
        return null
    }

    // === 칸 고치기 — 고친 칸의 오류는 지운다 ===
    private fun edit(vararg cleared: ShopManageField, f: (ShopManageForm) -> ShopManageForm) {
        if (_state.value.loading) return
        _state.update { s -> s.copy(form = f(s.form), errors = s.errors - cleared.toSet()) }
        persist()
    }

    fun setName(v: String) = edit(ShopManageField.NAME) { it.copy(name = v.take(ShopManageRules.NAME_MAX + 20)) }
    fun setPrice(v: String) = edit(ShopManageField.PRICE, ShopManageField.SALE_PRICE) { it.copy(price = ShopManageRules.digits(v)) }
    fun setSalePrice(v: String) = edit(ShopManageField.SALE_PRICE) { it.copy(salePrice = ShopManageRules.digits(v)) }
    fun setUrl(v: String) = edit(ShopManageField.URL) { it.copy(url = v.replace("\n", "").take(ShopManageRules.URL_MAX + 20)) }
    fun toggleGender(code: String) = edit(ShopManageField.GENDER) { it.copy(gender = if (code in it.gender) it.gender - code else it.gender + code) }
    fun toggleColor(code: String) = edit(ShopManageField.COLORS) { it.copy(colors = ShopManageRules.toggleColor(it.colors, code)) }
    fun setStatus(s: ShopManageStatus) = edit(ShopManageField.STATUS) { it.copy(status = s) }
    fun setCategory(sub: ShopCategory, parent: ShopCategory) = edit(ShopManageField.CATEGORY) { it.copy(categoryId = sub.id, categoryName = sub.name, parentCategoryName = parent.name) }

    /** 사이즈 넣기 — 결과를 돌려준다(빈칸·겹침·가득 참은 화면이 알림). */
    fun addSize(raw: String): ShopManageRules.SizeAdd {
        val r = ShopManageRules.addSize(_state.value.form.sizes, raw)
        if (r is ShopManageRules.SizeAdd.Added) edit(ShopManageField.SIZES) { it.copy(sizes = r.sizes) }
        return r
    }
    fun removeSize(label: String) = edit(ShopManageField.SIZES) { it.copy(sizes = it.sizes.filterNot { s -> s.label == label }) }
    fun toggleSizeSoldOut(label: String) = edit(ShopManageField.SIZES) { it.copy(sizes = it.sizes.map { s -> if (s.label == label) ShopSize(s.label, !s.soldOut) else s }) }

    // === 사진 ===
    /** 고른 사진(content://…)을 남은 자리만큼 넣고 하나씩 올린다. */
    fun addPicked(uris: List<String>) {
        val room = ShopManageRules.photoRoom(_state.value.form)
        if (uris.isEmpty()) return
        if (room <= 0) { _events.trySend(ShopManageEditEvent.Toast(res = com.muyeon.app.R.string.shop_manage_photo_full)); return }
        val added = uris.take(room).map { ShopManagePhoto("p${++photoSeq}", localUri = it, state = ShopManagePhoto.State.UPLOADING) }
        if (uris.size > room) _events.trySend(ShopManageEditEvent.Toast(res = com.muyeon.app.R.string.shop_manage_photo_full))
        edit(ShopManageField.IMAGES) { it.copy(photos = it.photos + added) }
        viewModelScope.launch { added.forEach { upload(it) } }
    }

    private suspend fun upload(p: ShopManagePhoto) {
        val uri = p.localUri ?: return
        val r = uploader.upload(uri)
        updatePhoto(p.key) { cur ->
            r.fold(onSuccess = { cur.copy(url = it, state = ShopManagePhoto.State.DONE) }, onFailure = { cur.copy(state = ShopManagePhoto.State.FAILED) })
        }
        if (r.isFailure) _events.send(ShopManageEditEvent.Toast(res = com.muyeon.app.R.string.shop_manage_photo_failed))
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

    fun movePhoto(from: Int, to: Int) = edit(ShopManageField.IMAGES) { it.copy(photos = ShopManageRules.move(it.photos, from, to)) }

    // === 저장 ===
    /** 두 번 눌러도 한 번만 보낸다. 먼저 앱에서 검사하고, 서버 400 은 그 칸 아래에 보인다. */
    fun submit() {
        val s = _state.value
        if (s.saving || s.loading) return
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
                is ShopManageSaveResult.Forbidden -> {
                    _state.update { it.copy(saving = false) }
                    _events.send(ShopManageEditEvent.Toast(res = com.muyeon.app.R.string.shop_manage_forbidden))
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
        if (s.loading) return
        drafts.write(draftKey, if (s.form.sameContent(s.original)) null else ShopManageRules.toJson(s.form))
    }

    /** [삭제하고 나가기]. */
    fun discardDraft() = drafts.write(draftKey, null)

    companion object {
        const val ARG_BRAND = "brand"
        const val ARG_PRODUCT = "product"
    }
}
