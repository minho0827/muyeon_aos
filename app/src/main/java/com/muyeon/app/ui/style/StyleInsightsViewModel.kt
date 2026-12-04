package com.muyeon.app.ui.style

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.style.StyleMyInsights
import com.muyeon.domain.model.style.StylePostInsights
import com.muyeon.domain.model.style.StyleQuery
import com.muyeon.domain.usecase.style.GetStyleFeedUseCase
import com.muyeon.domain.usecase.style.StyleInsightsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StyleInsightsUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val post: StylePostInsights? = null,
    val mine: StyleMyInsights? = null,
)

/** ★ 2026-12-05 작성자 통계 — [postId] 가 있으면 글 하나(GET /style/posts/:id/insights), 없으면 내 스타일 전체(GET /style/me/insights). */
class StyleInsightsViewModel(private val postId: Long?, private val insights: StyleInsightsUseCase) : ViewModel() {
    private val _state = MutableStateFlow(StyleInsightsUiState())
    val state: StateFlow<StyleInsightsUiState> = _state.asStateFlow()

    init { load() }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            if (postId != null) when (val r = insights.post(postId)) {
                is ApiResult.Success -> _state.update { it.copy(loading = false, post = r.data) }
                is ApiResult.Error -> _state.update { it.copy(loading = false, error = r.message) }
            } else when (val r = insights.mine()) {
                is ApiResult.Success -> _state.update { it.copy(loading = false, mine = r.data) }
                is ApiResult.Error -> _state.update { it.copy(loading = false, error = r.message) }
            }
        }
    }
}

/**
 * ★ 2026-12-05 내 스타일 — 칩 [내가 올린 스타일](GET /style/posts?authorId=내id) / [관심](scope=scrapped) + 위 전체 합계(GET /style/me/insights).
 */
class MyStyleViewModel(
    private val feed: GetStyleFeedUseCase,
    private val insights: StyleInsightsUseCase,
    private val tokens: TokenStore,
) : StyleGridViewModel(MINE) {
    private val _totals = MutableStateFlow<StyleMyInsights?>(null)
    val totals: StateFlow<StyleMyInsights?> = _totals.asStateFlow()

    init {
        start()
        loadTotals()
    }

    fun loadTotals() {
        viewModelScope.launch { insights.mine().onSuccess { _totals.value = it } }
    }

    override suspend fun page(filter: String, cursor: String?) =
        when (filter) {
            StyleQuery.SCOPE_SCRAPPED -> feed.scrapped(cursor)
            StyleQuery.SCOPE_ARCHIVED -> feed.archived(cursor) // ★ 12-05 보관함
            else -> feed.mine(tokens.myUserId() ?: 0L, cursor)
        }

    companion object { const val MINE = "mine" }
}
