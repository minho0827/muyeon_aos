package com.muyeon.app.ui.cover

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 쓰기 화면의 대표 사진 칸 — [catalog] 4상태 · 고른 비트 이미지 · 사진 시트.
 *   [genre] = 이미지 분야 코드. [pickedId] = 지금 칸에 든 비트 이미지(null = 빈 칸). [removed] = [삭제]로 비움(분야를 바꿔도 다시 안 채움).
 */
data class CoverSlotUi(
    val catalog: CoverUiState = CoverUiState.Loading,
    val genre: String = DefaultCovers.COMMON,
    val pickedId: Int? = null,
    val removed: Boolean = false,
    val sheet: Boolean = false,
) {
    val ready: CoverCatalog? get() = (catalog as? CoverUiState.Ready)?.catalog
    val picked: CoverImage? get() = ready?.image(pickedId)
    /** [다른 비트 이미지]를 보일까 — 켜짐이고 분야(또는 공통)에 이미지가 있을 때. */
    val canNext: Boolean get() = ready?.pool(genre)?.isNotEmpty() == true
}

/**
 * ★ 2026-12-17 대표 사진 기본 이미지(비트) — 레슨 · 채용 · 대타 · 캐스팅 쓰기 화면이 하나씩(Koin key 로 화면마다 따로).
 *   고른 값 · 분야 · 비움은 SavedStateHandle(화면 회전 · 프로세스 종료 뒤에도 작성 중 그대로).
 *   스위치 꺼짐 · 오류면 화면은 예전 대표 사진 칸을 그대로 그린다.
 */
class DefaultCoverViewModel(
    private val saved: SavedStateHandle,
    private val repo: DefaultCoverRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(
        CoverSlotUi(
            genre = saved.get<String>(K_GENRE) ?: DefaultCovers.COMMON,
            pickedId = saved.get<Int>(K_PICKED),
            removed = saved.get<Boolean>(K_REMOVED) ?: false,
        ),
    )
    val state: StateFlow<CoverSlotUi> = _state.asStateFlow()
    private var started = false
    /** 수정 화면 — 서버가 준 고른 값(없으면 null). 불러오기 전에 prefill 하지 않게. */
    private var waitingExisting = false

    /** 화면이 처음 열릴 때 한 번. [editing] 이면 [setExisting] 이 올 때까지 미리 채우지 않는다. */
    fun start(editing: Boolean) {
        if (started) return
        started = true
        waitingExisting = editing && saved.get<Boolean>(K_TOUCHED) != true
        viewModelScope.launch {
            val r = repo.catalog()
            _state.update { s ->
                val c = r.fold({ it?.let { cat -> CoverUiState.Ready(cat) } ?: CoverUiState.Off }, { CoverUiState.Error(it.message) })
                prefill(s.copy(catalog = c))
            }
        }
    }

    /** 수정 화면 — 불러온 글의 coverDefault.id(사진이 있으면 null). */
    fun setExisting(id: Int?, hasPhoto: Boolean) {
        if (!waitingExisting) return
        waitingExisting = false
        _state.update { s -> prefill(s.copy(pickedId = id ?: s.pickedId), keepEmpty = hasPhoto) }
        persist()
    }

    /** 분야가 바뀜 — 직접 올린 사진이 없고 비우지 않았을 때만 그 분야 첫 이미지로. */
    fun setGenre(genre: String?, hasPhoto: Boolean) {
        val code = DefaultCovers.genreCode(genre)
        val s = _state.value
        if (code == s.genre && s.pickedId != null) return
        _state.update { cur ->
            val moved = cur.copy(genre = code)
            val pool = moved.ready?.pool(code).orEmpty()
            when {
                hasPhoto || cur.removed || waitingExisting -> moved
                pool.isEmpty() -> moved
                cur.pickedId != null && pool.any { it.id == cur.pickedId } -> moved
                else -> moved.copy(pickedId = pool.first().id)
            }
        }
        persist()
    }

    fun openSheet() { if (!_state.value.sheet) _state.update { it.copy(sheet = true) } }
    fun closeSheet() { _state.update { it.copy(sheet = false) } }

    /** [다른 비트 이미지] — 같은 분야 다음 것(차례대로 돌림). 비웠어도 다시 채운다. */
    fun next() {
        _state.update { s ->
            val pool = s.ready?.pool(s.genre).orEmpty()
            if (pool.isEmpty()) return@update s
            val i = pool.indexOfFirst { it.id == s.pickedId }
            s.copy(pickedId = pool[(i + 1) % pool.size].id, removed = false)
        }
        touch()
    }

    /** [삭제] — 칸을 비운다(직접 올린 사진은 화면이 지운다). */
    fun remove() {
        _state.update { it.copy(pickedId = null, removed = true) }
        touch()
    }

    /** 직접 사진을 올림 — 비움 표시는 푼다(사진이 우선이라 고른 비트 값은 저장 때 안 보냄). */
    fun onUserPhoto() {
        _state.update { it.copy(removed = false) }
        touch()
    }

    /**
     * 저장 본문 값 — 꺼짐 · 오류 · 직접 올린 사진이면 null(안 넣음). 비웠으면 수정만 JSON null(고른 것 지우기).
     */
    fun saveValue(hasPhoto: Boolean, editing: Boolean): CoverSave? {
        val s = _state.value
        if (s.ready == null || hasPhoto) return null
        return when {
            s.pickedId != null -> CoverSave(s.pickedId)
            editing -> CoverSave(null)
            else -> null
        }
    }

    private fun prefill(s: CoverSlotUi, keepEmpty: Boolean = false): CoverSlotUi {
        val cat = s.ready ?: return s
        if (keepEmpty || s.removed || waitingExisting) return s
        if (s.pickedId != null && cat.image(s.pickedId) != null) return s
        val first = cat.pool(s.genre).firstOrNull() ?: return s.copy(pickedId = null)
        return s.copy(pickedId = first.id)
    }

    private fun touch() { saved[K_TOUCHED] = true; persist() }

    private fun persist() {
        val s = _state.value
        saved[K_GENRE] = s.genre
        saved[K_PICKED] = s.pickedId
        saved[K_REMOVED] = s.removed
    }

    private companion object {
        const val K_GENRE = "cover.genre"
        const val K_PICKED = "cover.picked"
        const val K_REMOVED = "cover.removed"
        const val K_TOUCHED = "cover.touched"
    }
}
