package com.muyeon.app.ui.style.category

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.style.feed.categoryLabelRes
import com.muyeon.domain.model.style.StyleCategories
import com.muyeon.domain.model.style.StyleCategoryTree

/** ★ 2026-12-10 종류 팝업 상태. [tree] 는 지금 고를 수 있는 목록(못 받았으면 앱 기본 대분류). */
sealed interface StyleCategoryUiState {
    val tree: StyleCategoryTree

    data object Loading : StyleCategoryUiState { override val tree get() = StyleCategoryTree.DEFAULT }
    data class Content(override val tree: StyleCategoryTree) : StyleCategoryUiState
    data object Error : StyleCategoryUiState { override val tree get() = StyleCategoryTree.DEFAULT }
}

/**
 * 종류 이름 규칙 — 서버 이름 → 앱 문구 → 없음(null = 그 종류는 보이지 않는다). [app] 은 코드의 앱 문구.
 */
class StyleCategoryNames(private val app: (String) -> String?) {
    fun name(code: String, label: String): String? = label.ifBlank { app(code) }

    /** 고른 값 글자 (대분류, 소분류). 소분류 이름을 모르면 대분류만, 대분류도 모르면 null. */
    fun path(tree: StyleCategoryTree, code: String?): Pair<String, String?>? {
        if (code == null) return null
        val g = tree.groupOf(code)
        val major = g?.let { name(it.code, it.label) } ?: app(StyleCategories.major(code)) ?: return null
        return major to g?.children?.firstOrNull { it.code == code }?.let { name(it.code, it.label) }
    }
}

@Composable
fun rememberStyleCategoryNames(): StyleCategoryNames {
    val res = androidx.compose.ui.platform.LocalContext.current.resources
    return androidx.compose.runtime.remember(res) { StyleCategoryNames { c -> categoryLabelRes(c)?.let(res::getString) } }
}

/** "슈즈 · 토슈즈" · "슈즈" · null. */
@Composable
fun StyleCategoryTree.pathText(code: String?): String? {
    val (major, sub) = rememberStyleCategoryNames().path(this, code) ?: return null
    return if (sub == null) major else stringResource(R.string.style_category_path, major, sub)
}
