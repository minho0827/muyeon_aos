package com.muyeon.app.ui.shop.manage

import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.shop.ShopManageBrand
import com.muyeon.domain.repository.ShopManageRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * ★ 2026-12-06 내가 관리하는 브랜드(GET /shop/manage/brands) — MY 메뉴·브랜드 상세 [상품 관리] 가 함께 본다.
 *   비어 있으면 두 자리 모두 숨긴다. 로그아웃이거나 실패면 빈 목록(진입점을 보이지 않는 쪽이 안전).
 */
class ShopManageAccess(private val repo: ShopManageRepository, private val tokens: TokenStore) {
    private val _brands = MutableStateFlow<List<ShopManageBrand>>(emptyList())
    val brands: StateFlow<List<ShopManageBrand>> = _brands.asStateFlow()

    suspend fun refresh() {
        if (!com.muyeon.app.ui.shop.ShopDataSwitch.loggedIn(tokens)) { _brands.value = emptyList(); return }
        when (val r = repo.brands()) {
            is ApiResult.Success -> _brands.value = r.data
            is ApiResult.Error -> if (r.statusCode == 401 || r.statusCode == 403) _brands.value = emptyList()
        }
    }

    fun canManage(brandId: Long): Boolean = _brands.value.any { it.id == brandId }
}
