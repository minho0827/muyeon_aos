package com.muyeon.domain.model.shop

/**
 * ★ 2026-12-06 휴대폰으로 내 브랜드 상품 등록하기(SHOP_MANAGE_CONTRACT.md).
 *   brand_accounts 가 VERIFIED 인 앱 회원이, 연결된 브랜드 상품만 등록·수정·상태 바꾸기를 한다(삭제 없음 → 숨김).
 */
data class ShopManageBrand(val id: Long, val name: String, val nameKo: String? = null, val logoUrl: String? = null)

/** 서버 오류 코드 — 운영자가 숨긴 상품을 바꾸려 할 때(403). */
const val SHOP_MANAGE_LOCKED = "SHOP_MANAGE_LOCKED"

enum class ShopManageStatus(val code: String) {
    ON_SALE("ON_SALE"), SOLD_OUT("SOLD_OUT"), HIDDEN("HIDDEN");

    companion object {
        fun of(code: String?): ShopManageStatus = entries.firstOrNull { it.code == code } ?: ON_SALE
    }
}

/** 관리 목록 한 줄. [categoryName] 2단, [parentCategoryName] 1단. */
data class ShopManageRow(
    val id: Long,
    val name: String,
    val thumbnailUrl: String?,
    val brandId: Long,
    val brandName: String,
    val categoryName: String?,
    val parentCategoryName: String?,
    val price: Int,
    val salePrice: Int?,
    val status: ShopManageStatus,
    val updatedAt: String? = null,
    /** 운영자가 숨기고 잠근 상품 — 앱에서 바꿀 수 없다(PUT·PATCH 가 403 SHOP_MANAGE_LOCKED). */
    val adminLocked: Boolean = false,
)

/** 등록·수정 화면 전체 값(서버 GET /shop/manage/products/:id · POST·PUT 몸). [id] 가 null 이면 새 상품. */
data class ShopManageProduct(
    val id: Long? = null,
    val brandId: Long,
    val categoryId: Long,
    val name: String,
    val price: Int,
    val salePrice: Int?,
    val gender: List<String>,
    val colors: List<String>,
    val sizes: List<ShopSize>,
    val images: List<String>,
    val url: String,
    val status: ShopManageStatus,
    /** 운영자 잠금(읽기 전용). 보낼 때는 쓰지 않는다. */
    val adminLocked: Boolean = false,
)

/** 저장 결과 — 검사 오류는 칸 이름([field])과 서버 문구를 함께 준다(그 칸 아래 빨간 글). */
sealed interface ShopManageSaveResult {
    data class Saved(val id: Long) : ShopManageSaveResult
    data class Invalid(val field: String?, val message: String) : ShopManageSaveResult
    data class Forbidden(val message: String) : ShopManageSaveResult
    /** 403 SHOP_MANAGE_LOCKED — 운영자가 숨긴 상품. [message] 는 서버 문구. */
    data class Locked(val message: String) : ShopManageSaveResult
    data class Failed(val message: String) : ShopManageSaveResult
}
