package com.muyeon.app.ui.shop

import com.muyeon.domain.model.shop.ShopBrandLang
import com.muyeon.domain.model.shop.ShopBrandTabKind
import com.muyeon.domain.model.shop.ShopQuery
import com.muyeon.domain.repository.ShopRepository

/**
 * ★ 2026-12-06 쇼핑 데이터 출처 — 평소에는 서버([real]).
 *   디버그 빌드에서만, 앱을 `--ez shopFake true` 로 켜면 가짜 데이터(src/debug ShopDebugData)로 바꾼다.
 *   운영 서버에 쇼핑 API 가 아직 없을 때 실기기에서 화면·동작을 확인하려는 것. 릴리스 빌드는 가짜가 없다(ShopDebugData 가 null).
 */
object ShopDataSwitch {
    const val EXTRA_FAKE = "shopFake"

    @Volatile
    var fake: ShopRepository? = null
        private set

    /** 내 브랜드 상품 관리(/shop/manage) 가짜 — [fake] 와 함께 켜진다. */
    @Volatile
    var fakeManage: com.muyeon.domain.repository.ShopManageRepository? = null
        private set

    /** ★ 12-07 내 브랜드 정보 가짜 — [fake] 와 함께 켜진다. */
    @Volatile
    var fakeBrandProfile: com.muyeon.domain.repository.ShopBrandProfileRepository? = null
        private set

    /**
     * 쇼핑 화면의 로그인 여부. 가짜 데이터가 켜져 있으면(디버그 기기 확인 전용) 로그인한 것으로 본다 —
     *   관심 저장·알림을 계정 로그인 없이 확인하려는 것(가짜 저장소는 메모리에만 저장하고 서버를 부르지 않는다).
     */
    fun loggedIn(tokens: com.muyeon.domain.common.TokenStore): Boolean = fake != null || tokens.accessToken() != null

    /** MainActivity 가 시작 인텐트로 부른다 — 디버그 빌드 + 인텐트 값이 있을 때만. */
    fun applyFromIntent(isDebug: Boolean, wantsFake: Boolean) {
        if (isDebug && wantsFake && fake == null) {
            fake = ShopDebugData.create()
            fakeManage = ShopDebugData.createManage()
            fakeBrandProfile = ShopDebugData.createBrandProfile()
        }
    }

    /** 관리 저장소 — 가짜가 켜졌으면 가짜(메모리), 아니면 서버. */
    class SwitchingManage(private val real: com.muyeon.domain.repository.ShopManageRepository) : com.muyeon.domain.repository.ShopManageRepository {
        private val r get() = fakeManage ?: real
        override suspend fun brands() = r.brands()
        override suspend fun products(brandId: Long?, status: com.muyeon.domain.model.shop.ShopManageStatus?, q: String?, cursor: String?, limit: Int) = r.products(brandId, status, q, cursor, limit)
        override suspend fun product(id: Long) = r.product(id)
        override suspend fun save(p: com.muyeon.domain.model.shop.ShopManageProduct) = r.save(p)
        override suspend fun setStatus(id: Long, status: com.muyeon.domain.model.shop.ShopManageStatus) = r.setStatus(id, status)
    }

    /** ★ 12-07 내 브랜드 정보 저장소 — 가짜가 켜졌으면 가짜(메모리), 아니면 서버. */
    class SwitchingBrandProfile(private val real: com.muyeon.domain.repository.ShopBrandProfileRepository) : com.muyeon.domain.repository.ShopBrandProfileRepository {
        private val r get() = fakeBrandProfile ?: real
        override suspend fun profile(brandId: Long) = r.profile(brandId)
        override suspend fun save(p: com.muyeon.domain.model.shop.ShopBrandProfile) = r.save(p)
    }

    /** 사진 올리기 — 가짜가 켜졌으면 서버에 올리지 않고 고른 사진 주소를 그대로 쓴다(운영 서버에 쓰지 않게). */
    class SwitchingUploader(private val real: com.muyeon.app.ui.shop.manage.ShopImageUploader) : com.muyeon.app.ui.shop.manage.ShopImageUploader {
        override suspend fun upload(localUri: String): Result<String> =
            if (fakeManage != null) { kotlinx.coroutines.delay(600); Result.success(localUri) } else real.upload(localUri)
    }

    /** 부를 때마다 가짜가 켜졌는지 본다(앱 시작 뒤 켜도 다음 요청부터). */
    class Switching(private val real: ShopRepository) : ShopRepository {
        private val r: ShopRepository get() = fake ?: real
        override suspend fun categories() = r.categories()
        override suspend fun categoryHome(id: Long) = r.categoryHome(id)
        override suspend fun products(query: ShopQuery, cursor: String?, limit: Int, brandId: Long?) = r.products(query, cursor, limit, brandId)
        override suspend fun productCount(query: ShopQuery, brandId: Long?) = r.productCount(query, brandId)
        override suspend fun filters(category: Long?, sub: Long?, brandId: Long?) = r.filters(category, sub, brandId)
        override suspend fun product(id: Long, from: String?) = r.product(id, from)
        override suspend fun brands(tab: ShopBrandTabKind, lang: ShopBrandLang, q: String?, cursor: String?, limit: Int) = r.brands(tab, lang, q, cursor, limit)
        override suspend fun brandIndex(tab: ShopBrandTabKind, lang: ShopBrandLang, q: String?) = r.brandIndex(tab, lang, q)
        override suspend fun brand(id: Long, from: String?) = r.brand(id, from)
        override suspend fun scrapBrand(id: Long, on: Boolean) = r.scrapBrand(id, on)
        override suspend fun scrapProduct(id: Long, on: Boolean) = r.scrapProduct(id, on)
    }
}
