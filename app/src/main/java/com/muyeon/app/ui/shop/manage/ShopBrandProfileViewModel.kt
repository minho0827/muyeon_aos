package com.muyeon.app.ui.shop.manage

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.R
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.shop.BRAND_NOT_FOUND
import com.muyeon.domain.model.shop.SHOP_MANAGE_FORBIDDEN
import com.muyeon.domain.model.shop.ShopBrandProfileRules
import com.muyeon.domain.model.shop.ShopBrandProfileSaveResult
import com.muyeon.domain.repository.ShopBrandProfileRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 화면 상태 하나 — 로딩 · 내용 · 빈 화면(연결된 브랜드 없음) · 오류(다시 시도). */
sealed interface ShopBrandProfileUiState {
    data object Loading : ShopBrandProfileUiState
    data object Empty : ShopBrandProfileUiState
    data class Error(val message: String) : ShopBrandProfileUiState
    data class Content(
        val form: ShopBrandProfileForm,
        val original: ShopBrandProfileForm,
        val errors: Map<ShopBrandProfileField, ShopBrandProfileFieldError> = emptyMap(),
        val saving: Boolean = false,
    ) : ShopBrandProfileUiState {
        /** 처음 값과 다르면 나가기 팝업. */
        val dirty: Boolean get() = !form.sameContent(original)
        /** 바뀐 게 있고, 올리는 중인 사진이 없고, 저장 중이 아닐 때만. */
        val canSave: Boolean get() = dirty && !saving && !form.uploading
    }
}

sealed interface ShopBrandProfileEvent {
    /** 저장 성공 — 앞 화면에 "바뀜" 을 남긴다(화면은 그대로, 서버가 돌려준 값으로). */
    data class Saved(val brandId: Long) : ShopBrandProfileEvent
    data class ScrollTo(val field: ShopBrandProfileField) : ShopBrandProfileEvent
    data class Toast(val res: Int? = null, val text: String? = null) : ShopBrandProfileEvent
}

/**
 * ★ 2026-12-07 내 브랜드 정보 고치기(iOS 와 같은 규칙).
 *   - 임시 저장: 바뀔 때마다 회원 · 브랜드마다 JSON 으로 남긴다(SavedStateHandle + 기기 저장 → 회전 · 앱이 죽어도 이어 쓴다).
 *     처음 값과 같아지면 지운다. 저장에 성공하거나 [삭제하고 나가기] 면 지운다.
 *   - 로고 · 배너는 고르는 대로 올린다(상품 사진과 같은 업로더). 올리는 중이면 저장 버튼이 꺼진다.
 *   - 저장은 한 번만(두 번 누르기 막기). 앱 검사 · 서버 400(field) 오류는 그 칸 아래 빨간 글 + 첫 오류 칸으로 스크롤.
 */
class ShopBrandProfileViewModel(
    private val handle: SavedStateHandle,
    private val repo: ShopBrandProfileRepository,
    private val drafts: ShopManageDraftStore,
    private val uploader: ShopImageUploader,
    tokens: TokenStore,
) : ViewModel() {
    val brandId: Long? = (handle.get<String>(ARG_BRAND)?.toLongOrNull() ?: handle.get<Long>(ARG_BRAND))?.takeIf { it > 0 }
    private val draftKey: String? = brandId?.let { ShopBrandProfileFormRules.draftKey(tokens.myUserId(), it) }

    private val _state = MutableStateFlow<ShopBrandProfileUiState>(ShopBrandProfileUiState.Loading)
    val state: StateFlow<ShopBrandProfileUiState> = _state.asStateFlow()
    private val _events = Channel<ShopBrandProfileEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()
    private var photoSeq = 0

    init { load() }

    fun load() {
        val id = brandId ?: run { _state.value = ShopBrandProfileUiState.Empty; return }
        _state.value = ShopBrandProfileUiState.Loading
        viewModelScope.launch {
            when (val r = repo.profile(id)) {
                is ApiResult.Success -> {
                    val base = ShopBrandProfileForm.of(r.data)
                    // 회전 · 프로세스 종료 뒤면 SavedStateHandle 값, 아니면 기기에 남긴 임시 저장.
                    val fromHandle = ShopBrandProfileFormRules.fromJson(handle.get<String>(KEY_FORM))
                    val saved = fromHandle ?: ShopBrandProfileFormRules.fromJson(draftKey?.let(drafts::read))
                    val restored = saved?.takeIf { it.brandId == id && !it.sameContent(base) }?.copy(name = base.name)
                    _state.value = ShopBrandProfileUiState.Content(form = restored ?: base, original = base)
                    if (restored != null && fromHandle == null) _events.send(ShopBrandProfileEvent.Toast(res = R.string.shop_manage_draft_restored))
                }
                is ApiResult.Error -> _state.value =
                    // 내 브랜드가 아니거나 없는 브랜드 — 빈 화면(연결된 브랜드 없음).
                    if (r.statusCode == 403 || r.statusCode == 404 || r.code == SHOP_MANAGE_FORBIDDEN || r.code == BRAND_NOT_FOUND) ShopBrandProfileUiState.Empty
                    else ShopBrandProfileUiState.Error(r.message)
            }
        }
    }

    private val content: ShopBrandProfileUiState.Content? get() = _state.value as? ShopBrandProfileUiState.Content

    // === 칸 고치기 — 고친 칸의 오류는 지운다 ===
    private fun edit(vararg cleared: ShopBrandProfileField, f: (ShopBrandProfileForm) -> ShopBrandProfileForm) {
        val c = content ?: return
        if (c.saving) return
        _state.value = c.copy(form = f(c.form), errors = c.errors - cleared.toSet())
        persist()
    }

    fun setNameKo(v: String) = edit(ShopBrandProfileField.NAME_KO) { it.copy(nameKo = ShopBrandProfileFormRules.cleanNameKo(v)) }
    fun setStory(v: String) = edit(ShopBrandProfileField.STORY) { it.copy(story = ShopBrandProfileFormRules.cleanStory(v)) }
    fun setShopUrl(v: String) = edit(ShopBrandProfileField.SHOP_URL) { it.copy(shopUrl = ShopBrandProfileFormRules.cleanLine(v, ShopBrandProfileRules.SHOP_URL_MAX)) }
    fun setInstagram(v: String) = edit(ShopBrandProfileField.INSTAGRAM) { it.copy(instagram = ShopBrandProfileFormRules.cleanLine(v, ShopBrandProfileRules.INSTAGRAM_INPUT_MAX)) }

    // === 로고 · 배너 ===
    fun pickLogo(uri: String?) = pick(ShopBrandProfileField.LOGO, uri)
    fun pickBanner(uri: String?) = pick(ShopBrandProfileField.BANNER, uri)
    fun removeLogo() = edit(ShopBrandProfileField.LOGO) { it.copy(logo = null) }
    fun removeBanner() = edit(ShopBrandProfileField.BANNER) { it.copy(banner = null) }
    fun retryLogo() = retry(ShopBrandProfileField.LOGO)
    fun retryBanner() = retry(ShopBrandProfileField.BANNER)

    private fun pick(field: ShopBrandProfileField, uri: String?) {
        if (uri.isNullOrBlank() || content?.saving != false) return
        val p = ShopManagePhoto("${field.server}.p${++photoSeq}", localUri = uri, state = ShopManagePhoto.State.UPLOADING)
        edit(field) { setImage(it, field, p) }
        viewModelScope.launch { upload(field, p) }
    }

    private fun retry(field: ShopBrandProfileField) {
        val c = content ?: return
        val p = imageOf(c.form, field)?.takeIf { it.state == ShopManagePhoto.State.FAILED } ?: return
        val again = p.copy(state = ShopManagePhoto.State.UPLOADING)
        edit(field) { setImage(it, field, again) }
        viewModelScope.launch { upload(field, again) }
    }

    /** 올리는 사이 다른 사진으로 바꾸거나 뺐으면(key 가 다르면) 결과는 버린다. */
    private suspend fun upload(field: ShopBrandProfileField, p: ShopManagePhoto) {
        val r = uploader.upload(p.localUri ?: return)
        val c = content ?: return
        val cur = imageOf(c.form, field)?.takeIf { it.key == p.key } ?: return
        val next = r.fold(onSuccess = { cur.copy(url = it, state = ShopManagePhoto.State.DONE) }, onFailure = { cur.copy(state = ShopManagePhoto.State.FAILED) })
        _state.value = c.copy(form = setImage(c.form, field, next))
        persist()
    }

    private fun imageOf(f: ShopBrandProfileForm, field: ShopBrandProfileField) = if (field == ShopBrandProfileField.LOGO) f.logo else f.banner
    private fun setImage(f: ShopBrandProfileForm, field: ShopBrandProfileField, p: ShopManagePhoto?) =
        if (field == ShopBrandProfileField.LOGO) f.copy(logo = p) else f.copy(banner = p)

    // === 저장 ===
    fun submit() {
        val c = content ?: return
        if (!c.canSave) return
        val errors = ShopBrandProfileFormRules.validate(c.form)
        if (errors.isNotEmpty()) {
            _state.value = c.copy(errors = errors)
            _events.trySend(ShopBrandProfileEvent.ScrollTo(errors.keys.first()))
            return
        }
        _state.value = c.copy(saving = true, errors = emptyMap())
        viewModelScope.launch {
            val r = repo.save(c.form.toProfile())
            val now = content ?: return@launch
            when (r) {
                is ShopBrandProfileSaveResult.Saved -> {
                    // 서버가 돌려준 값(정리된 모양)으로 보여 준다.
                    val saved = ShopBrandProfileForm.of(r.profile)
                    clearDraft()
                    _state.value = ShopBrandProfileUiState.Content(form = saved, original = saved)
                    _events.send(ShopBrandProfileEvent.Toast(res = R.string.shop_brand_profile_saved))
                    _events.send(ShopBrandProfileEvent.Saved(r.profile.id))
                }
                is ShopBrandProfileSaveResult.Invalid -> {
                    val field = ShopBrandProfileField.ofServer(r.field)
                    if (field != null) {
                        _state.value = now.copy(saving = false, errors = mapOf(field to ShopBrandProfileFieldError(ShopBrandProfileError.SERVER, r.message)))
                        _events.send(ShopBrandProfileEvent.ScrollTo(field))
                    } else {
                        _state.value = now.copy(saving = false)
                        _events.send(ShopBrandProfileEvent.Toast(text = r.message))
                    }
                }
                is ShopBrandProfileSaveResult.Forbidden -> {
                    _state.value = now.copy(saving = false)
                    _events.send(ShopBrandProfileEvent.Toast(text = r.message))
                }
                is ShopBrandProfileSaveResult.Failed -> {
                    _state.value = now.copy(saving = false)
                    _events.send(ShopBrandProfileEvent.Toast(text = r.message))
                }
            }
        }
    }

    // === 임시 저장 ===
    private fun persist() {
        val c = content ?: return
        val json = if (c.form.sameContent(c.original)) null else ShopBrandProfileFormRules.toJson(c.form)
        handle[KEY_FORM] = json
        draftKey?.let { drafts.write(it, json) }
    }

    private fun clearDraft() {
        handle[KEY_FORM] = null
        draftKey?.let { drafts.write(it, null) }
    }

    /** [삭제하고 나가기]. */
    fun discardDraft() = clearDraft()

    companion object {
        const val ARG_BRAND = "brand"
        const val KEY_FORM = "brandProfile.form"
    }
}
