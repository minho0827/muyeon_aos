package com.muyeon.app.ui.shop

import com.muyeon.domain.model.shop.ShopBrandRow
import com.muyeon.domain.model.shop.ShopProductCard

/**
 * ★ 2026-12-06 쇼핑 화면 상태 하나 — 4상태(불러오는 중 · 내용 · 빈 화면 · 오류+다시 시도).
 *   화면은 상태마다 다른 컴포저블을 그린다(한 화면 안에서 if/else 로 통째 바꾸지 않는다).
 */
sealed interface ShopUiState<out T> {
    data object Loading : ShopUiState<Nothing>
    data class Content<T>(val data: T) : ShopUiState<T>
    data object Empty : ShopUiState<Nothing>
    data class Error(val message: String) : ShopUiState<Nothing>
}

fun <T> ShopUiState<T>.dataOrNull(): T? = (this as? ShopUiState.Content<T>)?.data

/**
 * 관심 바뀜 결과 — 상세에서 돌아올 때 앞 화면의 SavedStateHandle 에 문자열로 둔다(그 줄만 고친다).
 *   "P:12:1:34" = 상품 12 관심 켜짐 34명, "B:7:0:3" = 브랜드 7 꺼짐 3명.
 */
data class ShopScrapChange(val kind: Kind, val id: Long, val scrapped: Boolean, val count: Int) {
    enum class Kind(val code: String) { PRODUCT("P"), BRAND("B") }

    fun encode(): String = "${kind.code}:$id:${if (scrapped) 1 else 0}:$count"

    companion object {
        const val KEY = "shop.scrapChange"

        fun decode(raw: String?): ShopScrapChange? {
            val p = raw?.split(':') ?: return null
            if (p.size != 4) return null
            val kind = Kind.entries.firstOrNull { it.code == p[0] } ?: return null
            val id = p[1].toLongOrNull() ?: return null
            val on = when (p[2]) { "1" -> true; "0" -> false; else -> return null }
            val count = p[3].toIntOrNull() ?: return null
            return ShopScrapChange(kind, id, on, count)
        }
    }
}

/** 목록에서 그 상품 줄만 바꾼다(같은 목록 객체를 돌려주면 다시 그리지 않는다). */
fun List<ShopProductCard>.withScrap(id: Long, scrapped: Boolean, count: Int): List<ShopProductCard> {
    val i = indexOfFirst { it.id == id }
    if (i < 0) return this
    val old = this[i]
    if (old.scrapped == scrapped && old.scrapCount == count) return this
    return toMutableList().also { it[i] = old.copy(scrapped = scrapped, scrapCount = count.coerceAtLeast(0)) }
}

fun List<ShopBrandRow>.withBrandScrap(id: Long, scrapped: Boolean, count: Int): List<ShopBrandRow> {
    val i = indexOfFirst { it.id == id }
    if (i < 0) return this
    val old = this[i]
    if (old.scrapped == scrapped && old.scrapCount == count) return this
    return toMutableList().also { it[i] = old.copy(scrapped = scrapped, scrapCount = count.coerceAtLeast(0)) }
}

/** 관심을 누른 순간의 낙관적 값 — 켜면 +1, 끄면 −1(0 아래로는 가지 않음). */
fun optimisticCount(current: Int, on: Boolean): Int = if (on) current + 1 else (current - 1).coerceAtLeast(0)

/** 화면 아래 알림(MuyeonToastHost) 한 번 — [seq] 가 바뀌면 같은 문구라도 시간을 처음부터 센다. */
/** [imageUrl] 알림 왼쪽 작은 사진(브랜드 로고는 동그랗게 [round], 상품은 둥근 네모) — 없으면 숨긴다(영상 101초). */
/** ★ 2026-12-22 [arg] = 문구에 넣을 값(혜택 코드 복사 알림의 코드). */
data class ShopToast(val seq: Long, val kind: Kind, val imageUrl: String? = null, val round: Boolean = false, val arg: String? = null) {
    enum class Kind { BRAND_SAVED, PRODUCT_SAVED, UNSAVED, FAILED, BENEFIT_COPIED, BENEFIT_SOLD_OUT, BENEFIT_CLAIM_FAILED }
}
