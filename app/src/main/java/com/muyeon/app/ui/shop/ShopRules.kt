package com.muyeon.app.ui.shop

import com.muyeon.domain.model.shop.ShopBrandLang
import com.muyeon.domain.model.shop.ShopBrandRow
import com.muyeon.domain.model.shop.ShopGender
import com.muyeon.domain.model.shop.ShopIndexLetter
import com.muyeon.domain.model.shop.ShopPriceRange
import com.muyeon.domain.model.shop.ShopProductCard
import com.muyeon.domain.model.shop.ShopQuery

/**
 * ★ 2026-12-06 쇼핑 화면 규칙 — 모두 순수 함수(단위 시험 ShopRulesTest). 화면 문구는 strings_shop.xml.
 *   iOS ShopModels 계산 규칙 · 웹 shopRules.js 와 같은 규칙.
 */
object ShopRules {
    /** 할인율(0~99) — 서버 값이 있으면 그대로, 없으면 정가·할인가로 계산(내림). 할인가가 정가 이상이면 0. */
    fun discountRate(price: Int, salePrice: Int?, server: Int = 0): Int {
        if (server in 1..99) return server
        if (salePrice == null || price <= 0 || salePrice >= price || salePrice < 0) return 0
        return ((price - salePrice).toLong() * 100 / price).toInt().coerceIn(0, 99)
    }

    /** 실제 판매가 = 할인가 ?: 정가(가격 정렬·표시 기준). */
    fun salePriceOf(card: ShopProductCard): Int = card.salePrice?.takeIf { it in 0 until card.price } ?: card.price

    /** 1234567 → "1,234,567" (버튼 숫자·가격 공용, 언어와 무관하게 쉼표). */
    fun groupDigits(n: Int): String {
        val neg = n < 0
        val s = kotlin.math.abs(n.toLong()).toString()
        val out = StringBuilder()
        s.forEachIndexed { i, c ->
            if (i > 0 && (s.length - i) % 3 == 0) out.append(',')
            out.append(c)
        }
        return if (neg) "-$out" else out.toString()
    }

    // === 색인(브랜드 탭) ===
    val EN_LETTERS: List<String> = ('A'..'Z').map { it.toString() } + "#"
    val KO_LETTERS: List<String> = listOf("ㄱ", "ㄴ", "ㄷ", "ㄹ", "ㅁ", "ㅂ", "ㅅ", "ㅇ", "ㅈ", "ㅊ", "ㅋ", "ㅌ", "ㅍ", "ㅎ", "#")

    private val CHOSEONG = listOf("ㄱ", "ㄲ", "ㄴ", "ㄷ", "ㄸ", "ㄹ", "ㅁ", "ㅂ", "ㅃ", "ㅅ", "ㅆ", "ㅇ", "ㅈ", "ㅉ", "ㅊ", "ㅋ", "ㅌ", "ㅍ", "ㅎ")
    private val DOUBLE_TO_BASE = mapOf("ㄲ" to "ㄱ", "ㄸ" to "ㄷ", "ㅃ" to "ㅂ", "ㅆ" to "ㅅ", "ㅉ" to "ㅈ")

    /** 한 글자의 초성(된소리는 예사소리로 묶음). 한글 음절·자음이 아니면 null. */
    fun choseong(c: Char): String? {
        if (c in '가'..'힣') {
            val cho = CHOSEONG[(c.code - 0xAC00) / 588]
            return DOUBLE_TO_BASE[cho] ?: cho
        }
        val s = c.toString()
        if (s in CHOSEONG) return DOUBLE_TO_BASE[s] ?: s
        return null
    }

    /** 이름 → 색인 글자. 영문: A~Z(대소문자 무시), 그 밖 '#'. 한글: 초성 ㄱ~ㅎ, 그 밖 '#'. 앞 공백은 건너뛴다. */
    fun indexLetterOf(name: String, lang: ShopBrandLang): String {
        val c = name.trimStart().firstOrNull() ?: return "#"
        return when (lang) {
            ShopBrandLang.EN -> c.uppercaseChar().takeIf { it in 'A'..'Z' }?.toString() ?: "#"
            ShopBrandLang.KO -> choseong(c) ?: "#"
        }
    }

    /** 브랜드 줄이 색인에서 쓰는 이름 — 한글 색인은 nameKo(없으면 name). */
    fun indexName(row: ShopBrandRow, lang: ShopBrandLang): String =
        if (lang == ShopBrandLang.KO) row.nameKo?.takeIf { it.isNotBlank() } ?: row.name else row.name

    /** 색인 줄 한 칸 — 서버 색인에 없는 글자는 흐리게(누를 수 없음). */
    data class IndexKey(val letter: String, val offset: Int?) {
        val enabled: Boolean get() = offset != null
    }

    /** 색인 줄 — 언어의 전체 글자 순서 그대로, 서버가 준 첫 위치를 붙인다. 표에 없는 글자(서버가 다른 글자를 보냄)는 '#' 앞에 붙인다. */
    fun indexKeys(lang: ShopBrandLang, server: List<ShopIndexLetter>): List<IndexKey> {
        val base = if (lang == ShopBrandLang.KO) KO_LETTERS else EN_LETTERS
        val map = server.associate { it.letter to it.offset }
        val extra = server.map { it.letter }.filter { it !in base }
        val ordered = base.dropLast(1) + extra + base.last()
        return ordered.map { IndexKey(it, map[it]) }
    }

    /** 지금 맨 위에 보이는 줄([index]) 이 속한 글자 — 그 줄 이하의 가장 큰 offset 글자. */
    fun letterAt(index: Int, server: List<ShopIndexLetter>): String? =
        server.filter { it.offset <= index }.maxByOrNull { it.offset }?.letter

    // === 브랜드 목록(숫자 커서 = offset) ===
    /**
     * 보이는 줄([first]~[last]) 중 아직 없고([has] false) 받는 중([loading])도 아닌 첫 줄 — 그 줄을 cursor 로 받는다.
     *   색인 글자를 눌러 가운데로 뛰어도 그 자리부터 받는다(서버 cursor = offset). 없으면 null.
     */
    fun missingStart(first: Int, last: Int, total: Int, has: (Int) -> Boolean, loading: List<IntRange>): Int? {
        if (total <= 0) return null
        val lo = first.coerceAtLeast(0)
        val hi = last.coerceAtMost(total - 1)
        for (i in lo..hi) {
            if (has(i)) continue
            if (loading.any { i in it }) continue
            return i
        }
        return null
    }

    // === 필터 ===
    enum class FilterTab { GENDER, COLOR, BRAND, SIZE, PRICE }

    /** 브랜드 상세 필터 — 한 브랜드 안이라 [브랜드] 탭은 뺀다. */
    val BRAND_DETAIL_TABS: List<FilterTab> = FilterTab.entries - FilterTab.BRAND

    /** 탭에 고른 개수(가격대는 고르면 1). */
    fun selectedCount(tab: FilterTab, q: ShopQuery): Int = when (tab) {
        FilterTab.GENDER -> q.genders.size
        FilterTab.COLOR -> q.colors.size
        FilterTab.BRAND -> q.brands.size
        FilterTab.SIZE -> q.sizes.size
        FilterTab.PRICE -> if (q.priceMin != null || q.priceMax != null) 1 else 0
    }

    /** 칩·탭 이름 — 고른 것이 없으면 이름만, 있으면 "사이즈 5" 꼴. */
    fun tabLabel(base: String, count: Int): String = if (count > 0) "$base $count" else base

    /** 아래 선택 칩 한 개 — [remove] 하면 그 값만 뺀 조건. */
    data class SelectedChip(val key: String, val label: String, val remove: (ShopQuery) -> ShopQuery)

    /**
     * 필터 시트 아래 선택 칩 줄 — 탭 순서(성별 → 색상 → 브랜드 → 사이즈 → 가격대), 탭 안에서는 고른 순서가 아니라 보기 순서.
     *   이름은 부르는 쪽이 정한다(문자열 파일·서버 이름).
     */
    fun selectedChips(
        q: ShopQuery,
        genderName: (ShopGender) -> String,
        colorName: (String) -> String,
        brandName: (Long) -> String,
        priceLabel: (Int?, Int?) -> String,
        sizeOrder: List<String> = emptyList(),
    ): List<SelectedChip> = buildList {
        ShopGender.entries.filter { it in q.genders }.forEach { g ->
            add(SelectedChip("g:${g.code}", genderName(g)) { it.copy(genders = it.genders - g) })
        }
        ShopColors.ALL.map { it.code }.filter { it in q.colors }.forEach { c ->
            add(SelectedChip("c:$c", colorName(c)) { it.copy(colors = it.colors - c) })
        }
        q.brands.sorted().forEach { b -> add(SelectedChip("b:$b", brandName(b)) { it.copy(brands = it.brands - b) }) }
        val sizes = sizeOrder.filter { it in q.sizes } + q.sizes.filter { it !in sizeOrder }.sorted()
        sizes.forEach { s -> add(SelectedChip("s:$s", s) { it.copy(sizes = it.sizes - s) }) }
        if (q.priceMin != null || q.priceMax != null) {
            add(SelectedChip("p", priceLabel(q.priceMin, q.priceMax)) { it.copy(priceMin = null, priceMax = null) })
        }
    }

    /** 고르면 넣고, 이미 있으면 뺀다. */
    fun <T> toggle(set: Set<T>, v: T): Set<T> = if (v in set) set - v else set + v

    /** 가격대 칩 — 고정 구간 중 범위와 겹치는 것만(범위가 없으면 모두). 끝 구간은 위가 열려 있다. */
    data class PriceBucket(val min: Int?, val max: Int?)

    private val BUCKET_EDGES = listOf(30_000, 50_000, 100_000, 200_000)

    fun priceBuckets(range: ShopPriceRange?): List<PriceBucket> {
        val all = buildList {
            add(PriceBucket(null, BUCKET_EDGES.first()))
            BUCKET_EDGES.zipWithNext().forEach { (a, b) -> add(PriceBucket(a, b)) }
            add(PriceBucket(BUCKET_EDGES.last(), null))
        }
        if (range == null) return all
        if (range.max <= 0) return emptyList() // 서버: 상품 0개면 { min: 0, max: 0 }
        return all.filter { b -> (b.min == null || b.min <= range.max) && (b.max == null || b.max >= range.min) }
    }

    /** 30000 → "3만", 15000 → "1.5만", 5000 → "5천" (가격대 칩 한국어 줄임). */
    fun manwon(won: Int): String = when {
        won >= 10_000 && won % 10_000 == 0 -> "${won / 10_000}만"
        won >= 10_000 -> "${won / 10_000}.${(won % 10_000) / 1_000}만"
        won % 1_000 == 0 && won > 0 -> "${won / 1_000}천"
        else -> groupDigits(won)
    }
}

/**
 * 색상 코드 고정 18개(서버 상수와 같다). 이름은 strings_shop.xml(shop_color_<code>).
 *   multi 는 무지개 그라데이션이라 [argb] 가 없다.
 */
object ShopColors {
    data class Swatch(val code: String, val argb: Long?)

    val ALL: List<Swatch> = listOf(
        Swatch("black", 0xFF111111), Swatch("gray", 0xFF9E9E9E), Swatch("white", 0xFFFFFFFF), Swatch("ivory", 0xFFF3EBD8),
        Swatch("beige", 0xFFD8C3A0), Swatch("pink", 0xFFF4A7C0), Swatch("red", 0xFFE53935), Swatch("orange", 0xFFF58232),
        Swatch("yellow", 0xFFFDD835), Swatch("green", 0xFF43A047), Swatch("mint", 0xFF7FD8C2), Swatch("skyblue", 0xFF81C7F5),
        Swatch("blue", 0xFF1E63E9), Swatch("navy", 0xFF1F2A5A), Swatch("purple", 0xFF8E44AD), Swatch("brown", 0xFF7B4A2E),
        Swatch("khaki", 0xFF7C7B4E), Swatch("multi", null),
    )

    fun of(code: String): Swatch? = ALL.firstOrNull { it.code == code }

    /** 밝은 색(흰·아이보리) 은 테두리를 그린다 — 흰 바탕에서 안 보이지 않게. */
    fun needsBorder(code: String): Boolean = code == "white" || code == "ivory"

    /** 서버가 준 색 중 표에 있는 것만, 표 순서대로. 비면 표 전체. */
    fun ordered(server: List<String>): List<Swatch> = if (server.isEmpty()) ALL else ALL.filter { it.code in server }
}
