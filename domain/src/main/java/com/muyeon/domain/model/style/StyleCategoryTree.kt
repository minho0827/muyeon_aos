package com.muyeon.domain.model.style

/** 대분류 하나 — [children] 은 소분류(없으면 대분류만 고른다). */
data class StyleCategoryGroup(val code: String, val label: String, val children: List<StyleCategory> = emptyList())

/**
 * ★ 2026-12-10 상품 종류 — 대분류·소분류. GET /style/categories.
 *   서버 목록을 그대로 믿는다(코드 모양만 본다). 이름이 비면 화면이 앱 문구로 채운다.
 */
data class StyleCategoryTree(val groups: List<StyleCategoryGroup>, val source: Source) {
    enum class Source {
        /** 서버 groups(대분류 + 소분류). */
        TWO_LEVEL,
        /** 예전 서버 — items(대분류)뿐. */
        FLAT,
        /** 못 받음 — 앱 기본 대분류 12개. */
        DEFAULT,
    }

    private val majors: Set<String> = groups.mapTo(HashSet()) { it.code }
    private val codes: Set<String> = groups.flatMapTo(HashSet()) { g -> listOf(g.code) + g.children.map { it.code } }

    fun groupOf(code: String?): StyleCategoryGroup? = code?.let { c ->
        groups.firstOrNull { g -> g.code == c || g.children.any { it.code == c } } ?: groups.firstOrNull { it.code == StyleCategories.major(c) }
    }

    /** 저장할 때 보낼 코드 — 목록에 있거나 원래 그 태그에 있던 것([original])만. 그 밖은 서버가 400 을 준다. */
    fun sendable(code: String?, original: String?): String? {
        val c = StyleCategories.normalize(code) ?: return null
        val major = StyleCategories.major(c)
        return when {
            c == StyleCategories.normalize(original) -> c
            source == Source.TWO_LEVEL -> c.takeIf { it in codes } ?: major.takeIf { it in majors }
            source == Source.FLAT -> major.takeIf { it in majors }
            else -> c.takeIf { major in majors }
        }
    }

    /**
     * 글 저장 직전 정리. [original] = 글을 열었을 때 태그 id → 종류.
     *   categoryCode 칸은 서버가 소분류를 아는 것이 확실할 때만 보낸다 — groups 를 받았거나, 소분류 코드를 이미 서버에서 받은 글.
     */
    fun prepare(draft: StyleDraft, original: Map<Long, String>): StyleDraft {
        val images = draft.images.map { img ->
            img.copy(tags = img.tags.map { t -> t.copy(category = sendable(t.category, t.id?.let(original::get))) })
        }
        val seenSub = images.any { img -> img.tags.any { t -> t.category?.let { StyleCategories.major(it) != it } == true } }
        return draft.copy(images = images, sendCategoryCode = source == Source.TWO_LEVEL || seenSub)
    }

    companion object {
        val DEFAULT = StyleCategoryTree(StyleCategories.CODES.map { StyleCategoryGroup(it, "") }, Source.DEFAULT)

        /** 받은 목록 → 나무. groups 가 비면 items 로, 둘 다 비면 기본 목록. */
        fun of(items: List<StyleCategory>, groups: List<StyleCategoryGroup>): StyleCategoryTree {
            val g = groups.mapNotNull { x ->
                val code = StyleCategories.normalize(x.code) ?: return@mapNotNull null
                val kids = clean(x.children).filter { it.code != code }
                StyleCategoryGroup(code, x.label.trim(), kids)
            }.distinctBy { it.code }
            if (g.isNotEmpty()) return StyleCategoryTree(g, Source.TWO_LEVEL)
            val flat = clean(items).map { StyleCategoryGroup(it.code, it.label) }
            return if (flat.isEmpty()) DEFAULT else StyleCategoryTree(flat, Source.FLAT)
        }

        private fun clean(l: List<StyleCategory>) =
            l.mapNotNull { c -> StyleCategories.normalize(c.code)?.let { StyleCategory(it, c.label.trim()) } }.distinctBy { it.code }
    }
}
