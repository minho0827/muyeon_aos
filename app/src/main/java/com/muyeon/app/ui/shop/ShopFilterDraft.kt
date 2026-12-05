package com.muyeon.app.ui.shop

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.shop.ShopQuery
import com.muyeon.domain.model.shop.ShopSort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 필터 시트 버튼 숫자 — 고르는 동안은 [loading](버튼 꺼짐), 0.3초 멈추면 서버 count. */
data class ShopCountState(val loading: Boolean = false, val total: Int? = null)

/** 필터 시트가 열려 있는 동안의 상태 — 고르는 중인 조건(적용 전) · 탭 · 버튼 숫자. */
data class ShopSheetState(
    val draft: ShopQuery,
    val tab: ShopRules.FilterTab,
    val count: ShopCountState,
)

/**
 * ★ 2026-12-06 필터 시트 공용 도우미 — 상품 목록·브랜드 상세가 같이 쓴다(ViewModel 이 갖는다).
 *   칩을 누르면 [edit] 로 바로 바꿔 보이고, 숫자는 Flow.debounce(0.3초) 뒤 [count] 로 센다. 세는 동안 버튼은 꺼진다.
 *   늦게 온 숫자(그새 또 고침)는 버린다.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class ShopFilterDraft(
    scope: CoroutineScope,
    private val count: suspend (ShopQuery) -> ApiResult<Int>,
) {
    private val _sheet = MutableStateFlow<ShopSheetState?>(null)
    val sheet: StateFlow<ShopSheetState?> = _sheet.asStateFlow()
    private val countFlow = MutableStateFlow<ShopQuery?>(null)

    init {
        scope.launch {
            countFlow.filterNotNull()
                .debounce(COUNT_DEBOUNCE_MS)
                .mapLatest { q -> q to count(q) }
                .collect { (q, r) ->
                    _sheet.update { s ->
                        if (s == null || s.draft.forCount() != q) s // 그새 또 바꿨다 — 다음 결과를 기다린다
                        else s.copy(count = ShopCountState(loading = false, total = (r as? ApiResult.Success)?.data ?: s.count.total))
                    }
                }
        }
    }

    fun open(applied: ShopQuery, tab: ShopRules.FilterTab, knownTotal: Int?) {
        _sheet.value = ShopSheetState(applied, tab, ShopCountState(loading = true, total = knownTotal))
        countFlow.value = applied.forCount()
    }

    fun selectTab(tab: ShopRules.FilterTab) = _sheet.update { it?.copy(tab = tab) }

    fun edit(change: (ShopQuery) -> ShopQuery) {
        val cur = _sheet.value ?: return
        val next = change(cur.draft)
        if (next == cur.draft) return
        _sheet.value = cur.copy(draft = next, count = cur.count.copy(loading = true))
        countFlow.value = next.forCount()
    }

    fun reset() = edit { it.clearedSheetFilters() }

    /** 닫는다 — 고르던 조건을 돌려준다(적용할 때 쓴다). */
    fun close(): ShopQuery? {
        val d = _sheet.value?.draft
        _sheet.value = null
        countFlow.value = null
        return d
    }

    /** 개수는 정렬과 무관하다 — 정렬만 다른 조건은 같은 요청으로 본다. */
    private fun ShopQuery.forCount(): ShopQuery = copy(sort = ShopSort.RECOMMEND)

    companion object { const val COUNT_DEBOUNCE_MS = 300L }
}
