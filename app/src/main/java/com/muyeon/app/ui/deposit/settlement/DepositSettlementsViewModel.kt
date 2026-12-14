package com.muyeon.app.ui.deposit.settlement

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.CursorPage
import com.muyeon.domain.common.CursorState
import com.muyeon.domain.common.fetchCursorPages
import com.muyeon.domain.common.mergeCursorPage
import com.muyeon.domain.model.deposit.DepositSettlement
import com.muyeon.domain.model.deposit.DepositSettlementSummary
import com.muyeon.domain.repository.LessonDepositRepository
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-14 강사 MY › 예약금 정산 — 합계 + 목록(커서 페이지) + 정산 계좌 줄.
 *   당겨서 새로 고침 = 1쪽부터 다시(받은 목록을 통째로 바꾼다 — 섞지 않는다). 받는 동안 다음 쪽은 막는다.
 *   계좌 화면에서 돌아오면 계좌 줄만 다시 받는다(목록·스크롤 자리는 그대로).
 */
class DepositSettlementsViewModel(private val repo: LessonDepositRepository) : ViewModel() {
    private val _state = MutableStateFlow(DepositSettlementsScreenUi())
    val state: StateFlow<DepositSettlementsScreenUi> = _state.asStateFlow()

    /** 1쪽을 다시 받을 때마다 +1 — 늦게 온 이전 응답(다음 쪽 포함)을 버린다. */
    private var gen = 0
    /** 1쪽 응답의 합계(다음 쪽 응답에도 오지만 1쪽 것을 쓴다). */
    private var summary: DepositSettlementSummary? = null

    init { load() }

    fun load() {
        if (_state.value.list is DepositSettlementsUiState.Loading && gen > 0) return
        viewModelScope.launch { fetchFirst(pull = false) }
        viewModelScope.launch { loadAccount() }
    }

    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch {
            coroutineScope {
                launch { fetchFirst(pull = true) }
                launch { loadAccount() }
            }
            _state.update { it.copy(refreshing = false) }
        }
    }

    fun onAccountSaved() { viewModelScope.launch { loadAccount() } }

    fun loadMore() {
        val c = _state.value.list as? DepositSettlementsUiState.Content ?: return
        if (c.loadingMore || !c.cursor.hasMore || _state.value.refreshing) return
        val g = gen
        _state.update { it.copy(list = c.copy(loadingMore = true, moreError = null, cursor = c.cursor.retrying())) }
        viewModelScope.launch {
            val fetch = fetchCursorPages(c.cursor.nextCursor, c.items.mapTo(HashSet()) { it.id }, { s: DepositSettlement -> s.id }) { cur -> page(cur) }
            if (g != gen) return@launch
            _state.update { s ->
                val now = s.list as? DepositSettlementsUiState.Content ?: return@update s
                s.copy(
                    list = now.copy(
                        items = mergeCursorPage(now.items, fetch.items, replace = false) { it.id },
                        cursor = now.cursor.applied(fetch),
                        loadingMore = false,
                        moreError = fetch.error,
                    ),
                )
            }
        }
    }

    private suspend fun fetchFirst(pull: Boolean) {
        val g = ++gen
        summary = null
        val keep = pull && _state.value.list.let { it is DepositSettlementsUiState.Content || it is DepositSettlementsUiState.Empty }
        if (!keep) _state.update { it.copy(list = DepositSettlementsUiState.Loading) }
        val fetch = fetchCursorPages(null, emptySet(), { s: DepositSettlement -> s.id }) { cur -> page(cur) }
        if (g != gen) return
        _state.update { s ->
            if (fetch.pages == 0) {
                // 당겨서 실패면 보던 내용을 그대로 둔다.
                if (keep) s else s.copy(list = DepositSettlementsUiState.Error(fetch.error))
            } else {
                val sum = summary ?: EMPTY_SUMMARY
                val items = mergeCursorPage(emptyList(), fetch.items, replace = true) { it.id }
                val ui = if (items.isEmpty() && fetch.nextCursor == null) DepositSettlementsUiState.Empty(sum)
                else DepositSettlementsUiState.Content(sum, items, CursorState.Initial.applied(fetch), moreError = fetch.error)
                s.copy(list = ui)
            }
        }
    }

    private suspend fun page(cursor: String?): ApiResult<CursorPage<DepositSettlement>> =
        repo.settlements(cursor).map { p ->
            if (cursor == null) summary = p.summary
            CursorPage(p.items, p.nextCursor)
        }

    private suspend fun loadAccount() {
        when (val r = repo.payoutAccount()) {
            is ApiResult.Success -> _state.update { it.copy(account = r.data) }
            is ApiResult.Error -> Unit // 줄은 '등록해 주세요'로 두고, 눌러 들어가면 그 화면이 오류를 보인다.
        }
    }

    companion object {
        val EMPTY_SUMMARY = DepositSettlementSummary(0, 0, 0, 0, null, 0)
    }
}
