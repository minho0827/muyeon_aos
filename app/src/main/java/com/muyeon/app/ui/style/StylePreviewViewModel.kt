package com.muyeon.app.ui.style

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.style.StyleAuthor
import com.muyeon.domain.usecase.style.StyleUserPageUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ★ 12-06 글쓰기 미리보기의 "나"(이름·사진) — GET /style/users/{내 id} 한 번.
 *   못 받으면 null 그대로(화면이 "나"·기본 사진으로 채운다).
 */
class StylePreviewViewModel(
    private val userPage: StyleUserPageUseCase,
    private val tokens: TokenStore,
) : ViewModel() {
    private val _me = MutableStateFlow<StyleAuthor?>(null)
    val me: StateFlow<StyleAuthor?> = _me.asStateFlow()

    init {
        tokens.myUserId()?.let { id ->
            viewModelScope.launch { (userPage.page(id) as? ApiResult.Success)?.let { _me.value = it.data.user } }
        }
    }
}
