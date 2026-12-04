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
import com.muyeon.domain.model.style.StylePhoto
import com.muyeon.domain.model.style.StyleTag
import com.muyeon.domain.usecase.style.StylePostUseCase
import com.muyeon.domain.usecase.style.WriteStylePostUseCase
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
)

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
    fun closeEditor() = _state.update { it.copy(editorIndex = null, sheet = null) }

    /** 사진을 누른 자리 — 한도(5) 안이면 입력 시트. */
    fun tapAt(photoIndex: Int, x: Float, y: Float) {
        val img = _state.value.images.getOrNull(photoIndex) ?: return
        if (img.tags.size >= StyleLimits.TAGS_PER_PHOTO) { _events.tryEmit(StyleWriteEvent.ToastRes(R.string.style_tag_limit)); return }
        _state.update { it.copy(sheet = StyleTagSheetState(photoIndex, null, x, y)) }
    }

    fun editTag(photoIndex: Int, tagIndex: Int) {
        val t = _state.value.images.getOrNull(photoIndex)?.tags?.getOrNull(tagIndex) ?: return
        _state.update {
            it.copy(sheet = StyleTagSheetState(photoIndex, tagIndex, t.x, t.y, t.brand.orEmpty(), t.name.orEmpty(), t.url, t.id, t.bubbleSide))
        }
    }

    fun dragTag(photoIndex: Int, tagIndex: Int, x: Float, y: Float) = updateTags(photoIndex) { tags ->
        tags.mapIndexed { i, t -> if (i == tagIndex) t.copy(x = x, y = y) else t }
    }

    /** 끌기 시작 — 지금 보이는 쪽으로 left/right 고정(iOS 같음). */
    fun lockSide(photoIndex: Int, tagIndex: Int, isRight: Boolean) = updateTags(photoIndex) { tags ->
        tags.mapIndexed { i, t -> if (i == tagIndex) t.copy(bubbleSide = if (isRight) StyleTag.SIDE_RIGHT else StyleTag.SIDE_LEFT) else t }
    }

    fun onSheet(brand: String? = null, name: String? = null, url: String? = null) = _state.update { s ->
        s.copy(sheet = s.sheet?.copy(
            brand = brand?.take(StyleLimits.BRAND_MAX) ?: s.sheet.brand,
            name = name?.take(StyleLimits.NAME_MAX) ?: s.sheet.name,
            url = url?.take(StyleLimits.URL_MAX) ?: s.sheet.url,
            errorRes = null,
        ))
    }

    fun dismissSheet() = _state.update { it.copy(sheet = null) }

    fun saveSheet() {
        val sh = _state.value.sheet ?: return
        val err = when {
            sh.brand.isBlank() && sh.name.isBlank() -> R.string.style_tag_need_label
            !WriteStylePostUseCase.looksLikeUrl(sh.url) -> R.string.style_tag_bad_url
            else -> null
        }
        if (err != null) { _state.update { it.copy(sheet = sh.copy(errorRes = err)) }; return }
        val tag = StyleTag(sh.id, sh.name.trim().ifEmpty { null }, sh.brand.trim().ifEmpty { null }, sh.url.trim(), sh.x, sh.y, sh.bubbleSide)
        updateTags(sh.photoIndex) { tags -> if (sh.tagIndex == null) tags + tag else tags.mapIndexed { i, t -> if (i == sh.tagIndex) tag else t } }
        _state.update { it.copy(sheet = null) }
    }

    fun deleteSheetTag() {
        val sh = _state.value.sheet ?: return
        val ti = sh.tagIndex ?: return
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
                    AppResults.publish(setOf(StyleGridViewModel.RESULT_STYLE))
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
