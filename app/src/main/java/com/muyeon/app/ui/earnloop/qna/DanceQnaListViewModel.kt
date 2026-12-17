package com.muyeon.app.ui.earnloop.qna

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.app.ui.earnloop.DanceQnaRepository
import com.muyeon.app.ui.earnloop.QnaFilter
import com.muyeon.app.ui.earnloop.QnaQuestionItem
import com.muyeon.app.ui.points.PointsUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 한 칸(필터)의 목록. */
data class QnaList(val items: List<QnaQuestionItem>, val nextCursor: String?, val loadingMore: Boolean = false)

/** 무용 질문 목록 화면 상태 — 칸마다 4상태(불러오는 중 · 내용 · 빈 화면 · 오류). [off] = 기능 꺼짐(404 DANCE_QNA_OFF). */
data class QnaListUi(
    val filter: QnaFilter = QnaFilter.ALL,
    val pages: Map<QnaFilter, PointsUiState<QnaList>> = emptyMap(),
    val refreshing: Boolean = false,
    val off: Boolean = false,
)

/**
 * ★ 2026-12-17 무용 질문 목록(혜택 화면 안) — 칸: 전체 · 답변 대기 · 채택 완료 · 내 질문.
 *   고른 칸은 SavedStateHandle(회전 · 프로세스 종료 뒤 그대로). 칸은 처음 보일 때 한 번 받는다.
 *   상세에서 지움 → 그 줄만 뺌 · 바뀜(답변 · 채택) → 그 칸만 조용히 다시 받음(줄 key 가 번호라 스크롤 그대로).
 */
class DanceQnaListViewModel(private val saved: SavedStateHandle, private val repo: DanceQnaRepository) : ViewModel() {
    private val _state = MutableStateFlow(QnaListUi(filter = QnaFilter.entries.firstOrNull { it.code == saved.get<String>(KEY_FILTER) } ?: QnaFilter.ALL))
    val state: StateFlow<QnaListUi> = _state.asStateFlow()
    private val gens = mutableMapOf<QnaFilter, Int>()

    init { ensure(_state.value.filter) }

    fun select(f: QnaFilter) {
        saved[KEY_FILTER] = f.code
        _state.update { it.copy(filter = f) }
        ensure(f)
    }

    /** 칸이 처음 보이면 받는다(이미 있으면 그대로). */
    fun ensure(f: QnaFilter) {
        if (_state.value.pages[f] != null) return
        load(f, pull = false)
    }

    fun retry(f: QnaFilter) = load(f, pull = false)

    fun refresh() {
        if (_state.value.refreshing) return
        val f = _state.value.filter
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch {
            fetch(f, pull = true)
            // 다른 칸은 다음에 볼 때 다시 받는다.
            _state.update { st -> st.copy(refreshing = false, pages = st.pages.filterKeys { it == f }) }
        }
    }

    fun loadMore(f: QnaFilter) {
        val cur = (_state.value.pages[f] as? PointsUiState.Content)?.data ?: return
        val cursor = cur.nextCursor ?: return
        if (cur.loadingMore) return
        put(f, PointsUiState.Content(cur.copy(loadingMore = true)))
        val g = gens[f] ?: 0
        viewModelScope.launch {
            repo.list(f, cursor).onSuccess { p ->
                if (g != (gens[f] ?: 0)) return@onSuccess
                put(f, PointsUiState.Content(QnaList((cur.items + p.items).distinctBy { it.id }, p.nextCursor)))
            }.onFailure { put(f, PointsUiState.Content(cur.copy(loadingMore = false))) }
        }
    }

    /** 상세에서 지웠다 — 모든 칸에서 그 줄만 뺀다. */
    fun removed(id: Int) {
        _state.update { st ->
            st.copy(pages = st.pages.mapValues { (_, v) ->
                if (v is PointsUiState.Content) v.data.items.filterNot { it.id == id }.let { left -> if (left.isEmpty() && v.data.nextCursor == null) PointsUiState.Empty else PointsUiState.Content(v.data.copy(items = left)) } else v
            })
        }
    }

    /** 새 질문 · 답변 · 채택 — 지금 칸만 조용히 다시 받고 다른 칸은 비운다(다음에 볼 때 받음). */
    fun changed() {
        val f = _state.value.filter
        _state.update { st -> st.copy(pages = st.pages.filterKeys { it == f }) }
        viewModelScope.launch { fetch(f, pull = true) }
    }

    private fun load(f: QnaFilter, pull: Boolean) { viewModelScope.launch { fetch(f, pull) } }

    private suspend fun fetch(f: QnaFilter, pull: Boolean) {
        val g = (gens[f] ?: 0) + 1
        gens[f] = g
        val had = _state.value.pages[f] as? PointsUiState.Content
        if (!pull || had == null) put(f, PointsUiState.Loading)
        repo.list(f, null).onSuccess { p ->
            if (g != gens[f]) return@onSuccess
            put(f, if (p.items.isEmpty()) PointsUiState.Empty else PointsUiState.Content(QnaList(p.items, p.nextCursor)))
        }.onFailure { e ->
            if (g != gens[f]) return@onFailure
            if ((e as? ApiMessageError)?.code == OFF_CODE) _state.update { it.copy(off = true) }
            if (pull && had != null) put(f, had) else put(f, PointsUiState.Error(e.message))
        }
    }

    private fun put(f: QnaFilter, v: PointsUiState<QnaList>) { _state.update { it.copy(pages = it.pages + (f to v)) } }

    companion object {
        private const val KEY_FILTER = "qna.filter"
        const val OFF_CODE = "DANCE_QNA_OFF"
    }
}
