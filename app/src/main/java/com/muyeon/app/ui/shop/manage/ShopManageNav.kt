package com.muyeon.app.ui.shop.manage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavBackStackEntry

/**
 * 등록·수정 결과 — 수정 화면이 앞 화면(관리 목록) SavedStateHandle 에 남기고, 목록은 한 번 읽고 지운다.
 *   [changedOnly] = 저장은 못 했지만 서버에서 그 상품이 바뀌었다(운영자 잠금 403) — 목록은 토스트 없이 그 줄만 다시 읽는다.
 */
data class ShopManageResult(val id: Long, val created: Boolean, val changedOnly: Boolean = false) {
    fun encode(): String = "$id:${if (changedOnly) "x" else if (created) "c" else "u"}"

    companion object {
        const val KEY = "shop.manage.result"
        fun decode(raw: String?): ShopManageResult? {
            val (id, kind) = raw?.split(':')?.takeIf { it.size == 2 } ?: return null
            return id.toLongOrNull()?.let { ShopManageResult(it, kind == "c", changedOnly = kind == "x") }
        }
    }
}

/** 관리 화면이 밖으로 나가는 길(AppNavGraphShop 이 채운다). */
class ShopManageActions(
    val back: () -> Unit,
    /** [brandId] 가 null 이면 등록 화면에서 브랜드를 고른다(여러 브랜드 · 전체 칩). */
    val openEdit: (brandId: Long?, productId: Long?) -> Unit,
    /** 수정 화면 → 앞 화면에 결과를 남긴다. */
    val sendResult: (ShopManageResult) -> Unit,
    val entry: NavBackStackEntry? = null,
    /** ★ 12-07 내 브랜드 정보 화면 열기. */
    val openBrandProfile: (brandId: Long) -> Unit = {},
    /** ★ 12-07 브랜드 정보 화면 → 앞 화면에 "이 브랜드 정보가 바뀜" 을 남긴다. */
    val sendBrandProfileChanged: (brandId: Long) -> Unit = {},
)

/** ★ 12-07 브랜드 정보 저장 결과(바뀐 브랜드 id) — 앞 화면 SavedStateHandle 에 남기고, 앞 화면은 한 번 읽고 지운다. 안 바뀌면 남기지 않는다. */
object ShopBrandProfileResult {
    const val KEY = "shop.manage.brandProfile.changed"
}

@Composable
fun ShopBrandProfileResultEffect(entry: NavBackStackEntry?, onChanged: (Long) -> Unit) {
    val handle = entry?.savedStateHandle ?: return
    LaunchedEffect(handle) {
        handle.getStateFlow<String?>(ShopBrandProfileResult.KEY, null).collect { raw ->
            raw?.toLongOrNull()?.let { onChanged(it); handle[ShopBrandProfileResult.KEY] = null }
        }
    }
}

@Composable
fun ShopManageResultEffect(entry: NavBackStackEntry?, onResult: (ShopManageResult) -> Unit) {
    val handle = entry?.savedStateHandle ?: return
    LaunchedEffect(handle) {
        handle.getStateFlow<String?>(ShopManageResult.KEY, null).collect { raw ->
            ShopManageResult.decode(raw)?.let { onResult(it); handle[ShopManageResult.KEY] = null }
        }
    }
}
