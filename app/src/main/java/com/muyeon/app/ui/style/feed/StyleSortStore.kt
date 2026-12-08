package com.muyeon.app.ui.style.feed

import android.content.Context
import com.muyeon.domain.model.style.StyleSort

/**
 * ★ 2026-12-08 스타일 탭 정렬 줄에서 마지막으로 고른 값 — 기기 저장(서버로 보내지 않는다). 모든 칩이 하나를 같이 쓴다.
 *   시험에서는 메모리 판으로 바꾼다.
 */
interface StyleSortStore {
    fun load(): StyleSort
    fun save(sort: StyleSort)
}

/** SharedPreferences 판(최근 검색어 [com.muyeon.app.ui.style.search.StyleSearchStore] 와 같은 방식). 없거나 모르는 값이면 추천순. */
class StyleSortPrefs(context: Context) : StyleSortStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override fun load(): StyleSort = StyleSort.from(prefs.getString(K_SORT, null))

    override fun save(sort: StyleSort) {
        prefs.edit().putString(K_SORT, sort.value).apply()
    }

    private companion object {
        const val PREFS = "style_feed_sort"
        const val K_SORT = "sort"
    }
}
