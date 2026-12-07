package com.muyeon.app.ui.shop

import com.muyeon.domain.repository.ShopRepository

/** 릴리스 빌드 — 가짜 쇼핑 데이터가 없다(늘 서버). */
object ShopDebugData {
    fun create(): ShopRepository? = null
    fun createManage(): com.muyeon.domain.repository.ShopManageRepository? = null
    fun createBrandProfile(): com.muyeon.domain.repository.ShopBrandProfileRepository? = null
}
