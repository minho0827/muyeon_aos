package com.muyeon.app.ui.style

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.R
import com.muyeon.app.ui.style.category.StyleCategoryUiState
import com.muyeon.app.ui.style.write.StyleCropState
import com.muyeon.app.ui.style.write.StyleDraftGate
import com.muyeon.app.ui.style.write.StyleDraftSnapshot
import com.muyeon.app.ui.style.write.StylePick
import com.muyeon.app.ui.style.write.StylePickSelection
import com.muyeon.app.ui.style.write.StyleRatio
import com.muyeon.app.ui.style.write.StyleRatioPopGate
import com.muyeon.app.ui.style.write.StyleUploader
import com.muyeon.app.ui.style.write.StyleWriteFiles
import com.muyeon.app.ui.style.write.StyleWriteStep
import com.muyeon.app.ui.style.write.cropRect
import com.muyeon.app.ui.style.write.remapTagPoint
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.ErrorKind
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.style.StyleBody
import com.muyeon.domain.model.style.StyleBrand
import com.muyeon.domain.model.style.StyleChip
import com.muyeon.domain.model.style.StyleComposeOptions
import com.muyeon.domain.model.style.StyleDraft
import com.muyeon.domain.model.style.StyleImage
import com.muyeon.domain.model.style.StyleLimits
import com.muyeon.domain.model.style.StyleLinkCheck
import com.muyeon.domain.model.style.StyleLinkStatus
import com.muyeon.domain.model.style.StylePhoto
import com.muyeon.domain.model.style.StyleTag
import com.muyeon.domain.model.style.StyleUserProduct
import com.muyeon.domain.model.style.appendStyleHashtag
import com.muyeon.domain.model.style.joinStyleTitleLines
import com.muyeon.domain.model.style.limitStyleTitle
import com.muyeon.domain.usecase.style.StyleComposeUseCase
import com.muyeon.domain.usecase.style.StylePostUseCase
import com.muyeon.domain.usecase.style.WriteStylePostUseCase
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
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

/** ★ 12-06 상품 찾기 시트 — 태그를 놓을 사진·자리. [closing] 이면 화면이 시트를 내린 뒤 [StyleWriteViewModel.closeSearch]. */
data class StyleProductSearchState(
    val photoIndex: Int,
    val x: Float,
    val y: Float,
    val query: String = "",
    val brands: List<StyleBrand> = emptyList(),
    val brandsLoading: Boolean = false,
    val closing: Boolean = false,
)

/** ★ 12-06 체형 정보 시트 — 칸 글자 그대로(숫자만). */
data class StyleBodySheetState(
    val height: String = "",
    val weight: String = "",
    val consent: Boolean = false,
    val saving: Boolean = false,
    val error: String? = null,
    val closing: Boolean = false,
    /** 저장된 값이 있나 — [지우기] 글자 버튼. */
    val hasSaved: Boolean = false,
    /** ⓘ "맞춤 정보" 안내 시트 · [보기] 동의 전문(전체 화면). */
    val infoOpen: Boolean = false,
    val consentOpen: Boolean = false,
) {
    val heightError: Boolean get() = !StyleBody.heightValid(height)
    val weightError: Boolean get() = !StyleBody.weightValid(weight)
    val canSave: Boolean get() = !saving && StyleBody.canSave(height, weight, consent)
}

data class StyleWriteUiState(
    val step: StyleWriteStep = StyleWriteStep.PICK,
    // ── 사진 고르기 ──
    val picks: List<StylePick> = emptyList(),
    val selection: StylePickSelection = StylePickSelection.EMPTY,
    val ratio: StyleRatio = StyleRatio.PORTRAIT,
    /** 시스템 고르기에서 받은 사진을 줄여 담는 중인 수. */
    val importing: Int = 0,
    /** [다음] — 자르는 중. */
    val cropping: Boolean = false,
    /** 마지막으로 자른 비율 — 같은 비율·같은 사진이면 태그를 지킨다. */
    val croppedRatio: StyleRatio? = null,
    // ── 태그·글쓰기 ──
    val images: List<StyleImage> = emptyList(),
    /** [images] 와 같은 순서의 고르기 칸 id(고치기면 비어 있다). */
    val sources: List<String> = emptyList(),
    /** ★ 12-10 사진마다 자르기 상태(고르기 칸 id → 상태, 없으면 기본) · [images] 를 자를 때 쓴 상태. */
    val crops: Map<String, StyleCropState> = emptyMap(),
    val appliedCrops: Map<String, StyleCropState> = emptyMap(),
    val title: String = "",
    val body: String = "",
    val genre: String? = null,
    val styles: List<String> = emptyList(),
    val heightCm: Int? = null,
    val weightKg: Int? = null,
    val loading: Boolean = false,
    val submitting: Boolean = false,
    val error: String? = null,
    val errorRes: Int? = null,
    val sheet: StyleTagSheetState? = null,
    val search: StyleProductSearchState? = null,
    val bodySheet: StyleBodySheetState? = null,
    /** 방금 붙인 태그(사진 번호, 태그 번호) — 0.2초 흐림 → 또렷. */
    val freshTag: Pair<Int, Int>? = null,
    /** ★ 12-05 브랜드 고르기 목록(화면이 열릴 때 한 번). */
    val brands: List<StyleBrand> = emptyList(),
    /** ★ 12-10 종류 팝업(받는 중 · 내용 · 실패). */
    val categories: StyleCategoryUiState = StyleCategoryUiState.Loading,
    /** ★ 12-06 상품 찾기 "내가 태그한 상품". null = 받는 중(뼈대 줄). */
    val myProducts: List<StyleUserProduct>? = null,
    val options: StyleComposeOptions = StyleComposeOptions.DEFAULT,
    val hashtags: List<StyleChip> = emptyList(),
    /** ★ 12-23 카테고리(게시판) 코드 — "" = 스타일. 목록은 [options].sections(서버). */
    val section: String = "",
) {
    val previewPick: StylePick? get() = picks.firstOrNull { it.id == selection.preview }
    fun cropOf(pickId: String): StyleCropState = crops[pickId] ?: StyleCropState.DEFAULT
    val bodyLabel: String? get() = StyleBody.label(heightCm, weightKg)

    fun snapshot() = StyleDraftSnapshot(step, ratio, picks, selection, croppedRatio, sources, images, title, body, genre, styles, heightCm, weightKg, crops, appliedCrops, section)
}

sealed interface StyleWriteEvent {
    data class ToastRes(val res: Int) : StyleWriteEvent
    data class Toast(val text: String) : StyleWriteEvent
    /** ★ 12-06 위에서 내려오는 알림(체크 아이콘) — 체형 정보 저장. */
    data class TopToastRes(val res: Int) : StyleWriteEvent
    /** 고치기 저장 끝 — 그 글 id. */
    data class Done(val postId: Long) : StyleWriteEvent
    /** ★ 12-06 새 글 [등록] — 흐름을 닫고 스타일 탭으로(띠가 올린다). */
    data object Posted : StyleWriteEvent
    /** 처음 시스템 사진 고르기에서 아무것도 안 고름 — 흐름을 닫는다. */
    data object Abandon : StyleWriteEvent
}

/**
 * ★ 2026-12-06 스타일 올리기 흐름(계획: Muyeon/docs/style-upload-flow-plan-2026-12-06.md) — 사진 고르기 → 상품 태그 → 글쓰기 → [등록].
 *   새 글은 사진을 기기에만 두고(cacheDir), [등록] 뒤 [StyleUploader] 가 한 장씩 올린다. 고치기([editId])는 태그 단계부터, [등록]은 바로 저장.
 *   쓰던 글은 [StyleWriteFiles] 에 JSON 으로 둔다(나가기·백그라운드·프로세스 종료 뒤 이어 쓰기). 화면 회전은 ViewModel 이 그대로 쥔다.
 */
class StyleWriteViewModel(
    private val editId: Long?,
    resume: Boolean,
    private val saved: SavedStateHandle,
    private val posts: StylePostUseCase,
    private val write: WriteStylePostUseCase,
    private val compose: StyleComposeUseCase,
    private val tokens: TokenStore,
    private val files: StyleWriteFiles,
    private val uploader: StyleUploader,
    /** ★ 12-23 보던 칩의 값 — 새 글에 미리 고른다(카테고리 목록에 없으면 스타일). */
    wantedSection: String? = null,
) : ViewModel() {
    val isEdit = editId != null
    /** ★ 12-06 쓰던 글 저장 문지기 — init 보다 먼저 만든다. */
    private val gate = StyleDraftGate({ saved.get<Boolean>(KEY_OWNED) == true }, { saved[KEY_OWNED] = it })
    private val _state = MutableStateFlow(StyleWriteUiState(
        loading = editId != null || resume || saved.get<Boolean>(KEY_ACTIVE) == true, section = wantedSection.takeIf { editId == null }.orEmpty(),
    ))
    val state: StateFlow<StyleWriteUiState> = _state.asStateFlow()
    private val _events = MutableSharedFlow<StyleWriteEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<StyleWriteEvent> = _events.asSharedFlow()

    /** 화면이 처음 시스템 사진 고르기를 열었나(회전·프로세스 종료 뒤 다시 열지 않게). */
    var autoPickDone: Boolean
        get() = saved.get<Boolean>(KEY_AUTO_PICK) == true
        set(v) { saved[KEY_AUTO_PICK] = v }

    private val ratioPop = StyleRatioPopGate({ saved.get<Boolean>(KEY_RATIO_POP) == true }, { saved[KEY_RATIO_POP] = it })

    /** ★ 12-10 비율 캡슐을 한 번 강조해도 되나 — 화면을 열 때마다 한 번만 true. */
    fun claimRatioPop(): Boolean = ratioPop.claim()

    private var nextPickId = 0

    /** 서버에 저장된 내 체형이 있나(GET 결과·저장 뒤). */
    private var bodySaved = false

    private var categoryJob: Job? = null

    /** ★ 12-10 고치기로 연 글의 태그 id → 원래 종류(목록에 없는 종류도 그대로 다시 보낸다). */
    private var originalCategories: Map<Long, String> = emptyMap()

    /** ★ 12-23 글에 있던 카테고리(새 글은 스타일) — 닫힌 카테고리를 골랐으면 이 값으로 되돌린다. */
    private var originalSection = ""

    init {
        // ★ 12-05 브랜드 고르기 목록 — 실패하면 빈 목록(시트는 글자 칸만).
        viewModelScope.launch { val list = write.pickableBrands(); _state.update { it.copy(brands = list) } }
        loadCategories()
        val optionsJob = viewModelScope.launch { refreshOptions() }
        viewModelScope.launch { val c = compose.hashtagChips(); _state.update { it.copy(hashtags = c) } }
        viewModelScope.launch { val p = compose.myProducts(tokens.myUserId()); _state.update { it.copy(myProducts = p) } }
        when {
            editId != null -> viewModelScope.launch {
                val r = posts.get(editId)
                originalCategories = r.getOrNull()?.allTags.orEmpty().mapNotNull { t -> t.id?.let { id -> t.category?.let { id to it } } }.toMap()
                originalSection = r.getOrNull()?.section.orEmpty()
                when (r) {
                    is ApiResult.Success -> _state.update {
                        val p = r.data
                        it.copy(
                            step = StyleWriteStep.TAG, images = p.images, title = p.title.orEmpty(), body = p.body, genre = p.genre,
                            styles = p.styles, heightCm = p.heightCm, weightKg = p.weightKg, section = p.section.orEmpty(), loading = false,
                            ratio = StyleRatio.nearest(p.images.firstOrNull()?.photo?.aspect ?: StyleRatio.PORTRAIT.aspect),
                        )
                    }
                    is ApiResult.Error -> _state.update { it.copy(loading = false, error = r.message) }
                }
            }
            _state.value.loading -> viewModelScope.launch {
                // 이어 쓰기 · 프로세스가 죽었다 다시 열림 — 기기에 둔 쓰던 글.
                val d = files.loadDraft()
                nextPickId = d?.picks?.mapNotNull { it.id.toIntOrNull() }?.maxOrNull()?.plus(1) ?: 0
                _state.update { s ->
                    if (d == null) s.copy(loading = false)
                    else s.copy(
                        loading = false, step = d.step, ratio = d.ratio, picks = d.picks, selection = d.selection, croppedRatio = d.croppedRatio,
                        sources = d.sources, images = d.images, title = d.title, body = d.body, genre = d.genre, styles = d.styles,
                        heightCm = d.heightCm, weightKg = d.weightKg, crops = d.crops, appliedCrops = d.appliedCrops,
                        section = d.section,
                    )
                }
                if (d != null) { autoPickDone = true; owned = true }
                prefillBody()
                optionsJob.join()
                if (!keepOpenSection()) _events.tryEmit(StyleWriteEvent.ToastRes(R.string.style_section_closed))
            }
            else -> viewModelScope.launch { prefillBody() }
        }
        if (editId == null) saved[KEY_ACTIVE] = true
    }

    /** 내 체형 정보로 미리 채우기 — 글에 아직 값이 없을 때만. */
    private suspend fun prefillBody() {
        val b = compose.myBody()
        if (b.isEmpty) return
        bodySaved = true
        _state.update { s -> if (s.heightCm == null && s.weightKg == null) s.copy(heightCm = b.heightCm, weightKg = b.weightKg) else s }
    }

    val hasContent: Boolean get() = _state.value.snapshot().hasContent

    /** ★ 12-06 [나가기]로 남길 쓰던 글이 있나 — 넘긴 사진이 없으면 "작성 중인 내용이 사라져요" 창(iOS 와 같게). */
    val canKeepDraft: Boolean get() = _state.value.snapshot().canKeepDraft(isEdit)

    /**
     * 이 화면이 기기의 쓰던 글을 맡았나 — 이어 쓰기로 열었거나 사진을 하나라도 받았을 때부터.
     *   맡기 전에는 저장·지우기를 하지 않는다(다른 길로 열었다가 바로 닫아도 남겨 둔 쓰던 글을 지우지 않게).
     */
    private var owned: Boolean
        get() = gate.owned
        set(v) { gate.owned = v }

    /** 기기에 쓰던 글 저장 — 백그라운드로 갈 때·나가기·단계 바꿀 때. 고치기는 두지 않는다. 나간 뒤에는 하지 않는다. */
    fun persist() {
        val snap = _state.value.snapshot()
        when (gate.persistAction(isEdit, snap)) {
            StyleDraftGate.Action.SAVE -> files.saveLater(snap)
            StyleDraftGate.Action.DELETE -> files.deleteLater()
            StyleDraftGate.Action.NONE -> Unit
        }
    }

    /**
     * [나가기] — 쓰던 글을 남긴다. [삭제하고 나가기] — 지운다.
     *   ★ 12-06 나간 뒤 화면이 내려가는 0.4초 사이에 ON_STOP 이 오면 persist() 가 지운 글을 다시 써서(사진 파일은 지워진 JSON)
     *   다음 [+]에 빈 글로 이어 쓰기를 물었다. 문지기가 나간 뒤 저장을 막는다.
     */
    fun leave(keep: Boolean) {
        saved[KEY_ACTIVE] = false
        val snap = _state.value.snapshot()
        // 화면이 닫혀도 끝나도록 파일 쪽 범위(한 줄로 차례대로)에서.
        when (gate.leaveAction(isEdit, keep, snap)) {
            StyleDraftGate.Action.SAVE -> files.saveLater(snap)
            StyleDraftGate.Action.DELETE -> files.deleteLater()
            StyleDraftGate.Action.NONE -> Unit
        }
    }

    // ── 사진 고르기 ──

    /** 시스템 사진 고르기 결과 — 기기 캐시로 줄여 복사하고 격자에 넣는다. */
    fun onPicked(uris: List<Uri>) {
        if (uris.isEmpty()) {
            if (_state.value.picks.isEmpty() && _state.value.images.isEmpty()) _events.tryEmit(StyleWriteEvent.Abandon)
            return
        }
        _state.update { it.copy(importing = it.importing + uris.size) }
        owned = true
        viewModelScope.launch {
            val added = mutableListOf<String>()
            uris.forEach { u ->
                val id = (nextPickId++).toString()
                val p = files.import(u, id)
                _state.update { s -> s.copy(importing = (s.importing - 1).coerceAtLeast(0), picks = if (p != null) s.picks + p else s.picks) }
                if (p != null) added += p.id else _events.tryEmit(StyleWriteEvent.ToastRes(R.string.style_upload_failed))
            }
            val before = _state.value.selection
            val next = before.added(added, StyleLimits.PHOTOS_MAX)
            if (before.selected.size + added.size > StyleLimits.PHOTOS_MAX && before.multi) _events.tryEmit(StyleWriteEvent.ToastRes(R.string.style_pick_max))
            _state.update { it.copy(selection = next) }
            if (_state.value.picks.isEmpty()) _events.tryEmit(StyleWriteEvent.Abandon) else persist()
        }
    }

    fun tapPick(id: String) {
        val (next, limited) = _state.value.selection.tap(id, StyleLimits.PHOTOS_MAX)
        if (limited) _events.tryEmit(StyleWriteEvent.ToastRes(R.string.style_pick_max))
        _state.update { it.copy(selection = next) }
    }

    fun setMulti(on: Boolean) = _state.update { it.copy(selection = it.selection.setMulti(on)) }

    /** 비율은 모든 사진이 함께 쓴다 — 바꾸면 사진마다 맞춘 자리도 처음으로. */
    fun setRatio(r: StyleRatio) {
        ratioPop.cancel()
        _state.update { if (it.ratio == r) it else it.copy(ratio = r, crops = emptyMap()) }
    }

    /** ★ 12-10 크게 보는 사진을 확대·이동한 뒤 손을 뗌. */
    fun setCrop(pickId: String, c: StyleCropState) = _state.update {
        when {
            it.picks.none { p -> p.id == pickId } -> it
            c == StyleCropState.DEFAULT -> it.copy(crops = it.crops - pickId)
            else -> it.copy(crops = it.crops + (pickId to c))
        }
    }

    /**
     * [다음] — 보이는 그대로 잘라 태그 단계로. 비율·자르기가 그대로인 사진은 다시 자르지 않는다.
     *   다시 자른 사진의 태그는 사진 속 같은 점으로 옮긴다(지우지 않는다).
     */
    fun pickNext() {
        val s = _state.value
        if (s.cropping || s.importing > 0) return
        val chosen = s.selection.selected.mapNotNull { id -> s.picks.firstOrNull { it.id == id } }
        if (chosen.isEmpty()) return
        ratioPop.cancel()
        _state.update { it.copy(cropping = true) }
        viewModelScope.launch {
            val images = mutableListOf<StyleImage>()
            val sources = mutableListOf<String>()
            for (p in chosen) {
                val img = croppedImage(s, p)
                if (img == null) { _events.tryEmit(StyleWriteEvent.ToastRes(R.string.style_upload_failed)); continue }
                images += img
                sources += p.id
            }
            _state.update {
                if (images.isEmpty()) it.copy(cropping = false)
                else it.copy(
                    cropping = false, images = images, sources = sources, croppedRatio = s.ratio,
                    appliedCrops = s.crops.filterKeys { id -> id in sources }, step = StyleWriteStep.TAG, freshTag = null,
                )
            }
            persist()
            if (images.isNotEmpty()) files.pruneCropsLater(images.mapTo(mutableSetOf()) { it.photo.url })
        }
    }

    private suspend fun croppedImage(s: StyleWriteUiState, p: StylePick): StyleImage? {
        val old = s.sources.indexOf(p.id).takeIf { it >= 0 }?.let { s.images.getOrNull(it) }
        val now = s.cropOf(p.id)
        val before = s.appliedCrops[p.id] ?: StyleCropState.DEFAULT
        if (old != null && s.croppedRatio == s.ratio && before == now) return old
        val (url, w, h) = files.crop(p, s.ratio, now) ?: return null
        val from = cropRect(p.width, p.height, (s.croppedRatio ?: s.ratio).aspect, before)
        val to = cropRect(p.width, p.height, s.ratio.aspect, now)
        val tags = old?.tags.orEmpty().map { t -> remapTagPoint(t.x, t.y, from, to).let { (x, y) -> t.copy(x = x, y = y) } }
        return StyleImage(StylePhoto(url, w, h), tags)
    }

    // ── 단계 ──

    fun toCompose() {
        if (_state.value.images.isEmpty()) return
        _state.update { it.copy(step = StyleWriteStep.COMPOSE) }
        persist()
    }

    /** ← · 시스템 뒤로 — 앞 단계로. 첫 단계면 false(화면이 나가기 확인). */
    fun stepBack(): Boolean {
        val s = _state.value
        val prev = when (s.step) {
            StyleWriteStep.COMPOSE -> StyleWriteStep.TAG
            StyleWriteStep.TAG -> if (isEdit || s.picks.isEmpty()) null else StyleWriteStep.PICK
            StyleWriteStep.PICK -> null
        } ?: return false
        ratioPop.cancel()
        _state.update { it.copy(step = prev) }
        persist()
        return true
    }

    // ── ★ 12-06 상품 태그 단계 ──

    /** [상품 태그 추가하기](사진 가운데) · 사진 빈 곳 누르기(그 자리) — 한도(5) 안이면 상품 찾기 시트. */
    fun startTag(photoIndex: Int, x: Float = 0.5f, y: Float = 0.5f) {
        val img = _state.value.images.getOrNull(photoIndex) ?: return
        if (img.tags.size >= StyleLimits.TAGS_PER_PHOTO) { _events.tryEmit(StyleWriteEvent.ToastRes(R.string.style_tag_limit)); return }
        _state.update { it.copy(search = StyleProductSearchState(photoIndex, x, y)) }
    }

    private var brandJob: Job? = null

    fun onSearchQuery(q: String) {
        _state.update { s -> s.copy(search = s.search?.copy(query = q.take(StyleLimits.BRAND_MAX), brandsLoading = q.isNotBlank())) }
        brandJob?.cancel()
        val t = q.trim()
        if (t.isEmpty()) return
        brandJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            val list = write.searchBrands(t)
            _state.update { s ->
                val sh = s.search ?: return@update s
                if (sh.query.trim() != t) s
                else s.copy(search = sh.copy(brands = list ?: s.brands.filter { it.brand.contains(t, ignoreCase = true) }, brandsLoading = false))
            }
        }
    }

    /** 시트 [취소]·밖 누르기 — 화면이 내린 뒤 부른다. */
    fun closeSearch() {
        brandJob?.cancel()
        _state.update { it.copy(search = null) }
    }

    /** "내가 태그한 상품" 누르기 — 바로 태그(사진 그 자리, 0.2초 흐림 → 또렷)하고 시트를 내린다. */
    fun pickMyProduct(p: StyleUserProduct) {
        val sh = _state.value.search ?: return
        val tag = StyleTag(
            id = null, name = p.name, brand = p.brand, url = p.url, x = sh.x, y = sh.y, bubbleSide = sideFor(sh.x),
            brandLogoUrl = p.brandLogo, productImage = p.productImage, price = p.price, category = p.category,
        )
        addTag(sh.photoIndex, tag)
        _state.update { it.copy(search = sh.copy(closing = true)) }
    }

    /** 브랜드 고르기 · "'입력한 말' 직접 입력" — 시트를 내리고 상품 입력 시트(브랜드 채움). */
    fun pickSearchBrand(brand: String, picked: StyleBrand?) {
        val sh = _state.value.search ?: return
        _state.update { s ->
            val list = if (picked != null && s.brands.none { it.brand.equals(picked.brand, ignoreCase = true) }) s.brands + picked else s.brands
            s.copy(
                brands = list,
                search = sh.copy(closing = true),
                sheet = StyleTagSheetState(sh.photoIndex, null, sh.x, sh.y, brand = brand.trim().take(StyleLimits.BRAND_MAX), brandCustom = list.isEmpty(), bubbleSide = sideFor(sh.x)),
            )
        }
    }

    private fun addTag(photoIndex: Int, tag: StyleTag) {
        var idx = -1
        updateTags(photoIndex) { tags -> idx = tags.size; tags + tag }
        _state.update { it.copy(freshTag = photoIndex to idx) }
        persist()
    }

    /** 상품 줄 [수정] — 입력 시트를 다시 연다. */
    fun editTag(photoIndex: Int, tagIndex: Int) {
        val t = _state.value.images.getOrNull(photoIndex)?.tags?.getOrNull(tagIndex) ?: return
        _state.update {
            val hit = t.brand?.let { b -> it.brands.firstOrNull { x -> x.brand.equals(b.trim(), ignoreCase = true) } }
            it.copy(sheet = StyleTagSheetState(
                photoIndex, tagIndex, t.x, t.y, hit?.brand ?: t.brand.orEmpty(), t.name.orEmpty(), t.url, t.id, t.bubbleSide,
                brandCustom = it.brands.isEmpty(), newLogo = t.newBrandLogo,
                productImage = t.productImage, price = t.price?.toString().orEmpty(),
                category = t.category,
            ))
        }
    }

    /** 상품 줄 ✕ — 태그 지우기. */
    fun removeTag(photoIndex: Int, tagIndex: Int) {
        updateTags(photoIndex) { tags -> tags.filterIndexed { i, _ -> i != tagIndex } }
        _state.update { it.copy(freshTag = null) }
        persist()
    }

    /** 끄는 동안 — 점만 따라간다(사진 안으로 가둔 값). */
    fun dragTag(photoIndex: Int, tagIndex: Int, x: Float, y: Float) = updateTags(photoIndex) { tags ->
        tags.mapIndexed { i, t -> if (i == tagIndex) t.copy(x = x.coerceIn(0f, 1f), y = y.coerceIn(0f, 1f)) else t }
    }

    /** 손을 뗌 — 자리가 넓은 쪽(왼쪽·오른쪽)으로 말풍선을 다시 붙인다. */
    fun releaseTag(photoIndex: Int, tagIndex: Int) {
        updateTags(photoIndex) { tags -> tags.mapIndexed { i, t -> if (i == tagIndex) t.copy(bubbleSide = sideFor(t.x)) else t } }
        persist()
    }

    private fun sideFor(x: Float) = if (x < 0.5f) StyleTag.SIDE_RIGHT else StyleTag.SIDE_LEFT

    // ── ★ 12-06 글쓰기 ──

    /** ★ 12-10 줄바꿈은 빈칸 하나로(제목 칸은 두 줄까지 보이지만 줄바꿈은 없다). */
    fun onTitle(v: String) = _state.update { it.copy(title = limitStyleTitle(joinStyleTitleLines(v))) }
    fun onBody(v: String) = _state.update { it.copy(body = v.take(StyleLimits.BODY_MAX)) }
    fun onHashtag(label: String) = _state.update { it.copy(body = appendStyleHashtag(it.body, label)) }
    fun pickGenre(code: String) = _state.update { it.copy(genre = if (it.genre == code) null else code) }

    fun toggleStyle(code: String) {
        val (next, ok) = StyleComposeOptions.toggleStyle(_state.value.styles, code)
        if (!ok) _events.tryEmit(StyleWriteEvent.ToastRes(R.string.style_styles_max))
        _state.update { it.copy(styles = next) }
    }

    /** 썸네일 ✕ — 한 장은 남긴다. */
    fun removePhoto(i: Int) = _state.update { s ->
        if (s.images.size <= 1) s
        else s.copy(
            images = s.images.filterIndexed { j, _ -> j != i },
            sources = s.sources.filterIndexed { j, _ -> j != i },
            selection = s.sources.getOrNull(i)?.let { id -> s.selection.copy(selected = s.selection.selected - id) } ?: s.selection,
            freshTag = null,
        )
    }

    fun openBodySheet() = _state.update {
        val has = it.heightCm != null || it.weightKg != null
        it.copy(bodySheet = StyleBodySheetState(it.heightCm?.toString().orEmpty(), it.weightKg?.toString().orEmpty(), consent = has, hasSaved = has || bodySaved))
    }

    fun showBodyInfo(on: Boolean) = _state.update { s -> s.copy(bodySheet = s.bodySheet?.copy(infoOpen = on)) }
    fun showConsent(on: Boolean) = _state.update { s -> s.copy(bodySheet = s.bodySheet?.copy(consentOpen = on)) }

    /** [지우기] — PUT null·null(동의 없이 된다). 이 글에서도 뺀다. 옛 서버·실패여도 이 글에서는 뺀다. */
    fun removeBody() {
        val sh = _state.value.bodySheet ?: return
        if (sh.saving) return
        _state.update { it.copy(bodySheet = sh.copy(saving = true, error = null)) }
        viewModelScope.launch {
            val r = compose.saveBody(StyleBody(null, null, consent = false))
            if (r is ApiResult.Error && r.kind == ErrorKind.REJECTED) {
                _state.update { s -> s.copy(bodySheet = s.bodySheet?.copy(saving = false, error = r.message)) }
                return@launch
            }
            bodySaved = false
            _state.update { s -> s.copy(heightCm = null, weightKg = null, bodySheet = s.bodySheet?.copy(saving = false, closing = true)) }
            _events.tryEmit(StyleWriteEvent.TopToastRes(R.string.style_body_removed))
            persist()
        }
    }

    fun onBodyHeight(v: String) = _state.update { s -> s.copy(bodySheet = s.bodySheet?.copy(height = StyleBody.cleanInput(v), error = null)) }
    fun onBodyWeight(v: String) = _state.update { s -> s.copy(bodySheet = s.bodySheet?.copy(weight = StyleBody.cleanInput(v), error = null)) }
    fun toggleBodyConsent() = _state.update { s -> s.copy(bodySheet = s.bodySheet?.let { it.copy(consent = !it.consent) }) }
    fun closeBodySheet() = _state.update { it.copy(bodySheet = null) }

    /**
     * [동의 후 저장하기] — PUT /style/me/body(키 꼭·동의 꼭). 범위·동의가 틀리면(400) 서버 문구를 시트에.
     *   옛 서버(404)·네트워크 실패여도 이 글에는 넣는다(글에 박아 두는 값) — 시트를 내리고 위 알림.
     */
    fun saveBody() {
        val sh = _state.value.bodySheet ?: return
        if (!sh.canSave) return
        _state.update { it.copy(bodySheet = sh.copy(saving = true, error = null)) }
        val body = StyleBody(sh.height.toIntOrNull(), sh.weight.toIntOrNull(), consent = true)
        viewModelScope.launch {
            val r = compose.saveBody(body)
            if (r is ApiResult.Error && r.kind == ErrorKind.REJECTED) {
                _state.update { s -> s.copy(bodySheet = s.bodySheet?.copy(saving = false, error = r.message)) }
                return@launch
            }
            if (r is ApiResult.Success) bodySaved = true
            _state.update { s -> s.copy(heightCm = body.heightCm, weightKg = body.weightKg, bodySheet = s.bodySheet?.copy(saving = false, closing = true)) }
            _events.tryEmit(StyleWriteEvent.TopToastRes(R.string.style_body_saved))
            persist()
        }
    }

    // ── ★ 12-23 카테고리(게시판) ──
    fun pickSection(code: String) { _state.update { it.copy(section = code) }; persist() }

    /** 고르기 목록을 (다시) 받는다. 고른 카테고리가 닫혔으면 되돌리고 false. 못 받으면(빈 목록) 가진 목록 그대로 true. */
    private suspend fun refreshOptions(): Boolean {
        val o = compose.options()
        if (o.sections.isEmpty() && _state.value.options.sections.isNotEmpty()) return true
        _state.update { it.copy(options = o) }
        return keepOpenSection()
    }

    private fun keepOpenSection(): Boolean {
        val s = _state.value
        val list = s.options.sections
        if (list.isEmpty() || s.section == originalSection || list.any { it.code == s.section }) return true
        _state.update { it.copy(section = originalSection) }
        return false
    }

    /** ★ 12-10 보내도 되는 종류만([StyleCategoryTree.prepare]). ★ 12-23 카테고리는 칸이 보일 때만, 고치기는 바꿨을 때만. */
    private fun sendable(d: StyleDraft): StyleDraft {
        val s = _state.value
        val send = s.options.showsSections && (!isEdit || d.section != originalSection)
        return s.categories.tree.prepare(d, originalCategories).copy(section = d.section.takeIf { send })
    }

    /** [등록] — 새 글은 흐름을 닫고 띠가 올린다. 고치기는 바로 저장. */
    fun submit() {
        val s = _state.value
        if (s.submitting || s.loading) return
        val draft = sendable(s.snapshot().toDraft())
        when (write.validate(draft)) {
            WriteStylePostUseCase.Invalid.NoPhoto -> { _events.tryEmit(StyleWriteEvent.ToastRes(R.string.style_need_photo)); return }
            WriteStylePostUseCase.Invalid.TooManyTags -> { _events.tryEmit(StyleWriteEvent.ToastRes(R.string.style_tag_limit)); return }
            WriteStylePostUseCase.Invalid.BodyTooLong, null -> Unit
        }
        if (editId == null) {
            _state.update { it.copy(submitting = true) }
            viewModelScope.launch {
                // ★ 12-23 화면이 닫힌 뒤 올리기가 막히지 않게 고른 카테고리가 아직 열려 있는지 먼저 본다.
                val open = !s.options.showsSections || s.section == originalSection || refreshOptions()
                if (!open) _events.tryEmit(StyleWriteEvent.ToastRes(R.string.style_section_closed))
                // 기다리는 사이 뒤로 갔으면 올리지 않는다.
                if (!open || _state.value.step != s.step) { _state.update { it.copy(submitting = false) }; return@launch }
                saved[KEY_ACTIVE] = false
                val (snap, dir) = files.detachForUpload(_state.value.snapshot())
                uploader.start(sendable(snap.toDraft()), dir)
                _events.tryEmit(StyleWriteEvent.Posted)
            }
            return
        }
        _state.update { it.copy(submitting = true, error = null, errorRes = null) }
        viewModelScope.launch {
            when (val r = write.save(editId, draft)) {
                is ApiResult.Success -> {
                    StyleResults.publishEdited(r.data.id)
                    _state.update { it.copy(submitting = false) }
                    _events.tryEmit(StyleWriteEvent.Done(r.data.id))
                }
                is ApiResult.Error -> {
                    if (r.kind == ErrorKind.REJECTED) refreshOptions() // 닫힌 카테고리면 원래 값으로
                    _state.update { it.copy(submitting = false) }
                    if (r.kind == ErrorKind.REJECTED) _events.tryEmit(StyleWriteEvent.Toast(r.message))
                    else _events.tryEmit(StyleWriteEvent.ToastRes(R.string.style_save_failed))
                }
            }
        }
    }

    // ── 태그 입력 시트(12-05 그대로) ──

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
        !WriteStylePostUseCase.urlValid(sh.url) -> R.string.style_tag_bad_url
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
        // ★ 12-11 주소는 선택 — 비었으면 확인할 것이 없다(누르면 브랜드 공식 주소).
        if (url.isEmpty() || sh.checkedUrl == url && sh.link != null) { commitSheet(sh); return }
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
        _state.update { it.copy(sheet = null) }
        // ★ 12-06 새 태그는 0.2초 흐림 → 또렷(addTag), 고친 태그는 그 자리 그대로.
        if (sh.tagIndex == null) addTag(sh.photoIndex, tag)
        else { updateTags(sh.photoIndex) { tags -> tags.mapIndexed { i, t -> if (i == sh.tagIndex) tag else t } }; persist() }
    }

    /** ★ 12-10 종류 팝업에서 고름 — null 은 '선택 안 함'. */
    fun pickCategory(code: String?) = _state.update { s -> s.copy(sheet = s.sheet?.copy(category = code)) }

    /** ★ 12-10 종류 목록 받기(처음 · [다시 시도]). 실패하면 앱 기본 목록으로 고를 수 있다. */
    fun loadCategories() {
        if (categoryJob?.isActive == true) return
        _state.update { it.copy(categories = StyleCategoryUiState.Loading) }
        categoryJob = viewModelScope.launch {
            val tree = write.categories()
            _state.update { it.copy(categories = if (tree == null) StyleCategoryUiState.Error else StyleCategoryUiState.Content(tree)) }
        }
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


    private companion object {
        const val KEY_ACTIVE = "styleWrite.active"
        const val KEY_AUTO_PICK = "styleWrite.autoPick"
        const val KEY_RATIO_POP = "styleWrite.ratioPop"
        const val KEY_OWNED = "styleWrite.owned"
        const val SEARCH_DEBOUNCE_MS = 250L
    }
}
