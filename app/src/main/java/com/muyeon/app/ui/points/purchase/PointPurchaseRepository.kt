package com.muyeon.app.ui.points.purchase

import com.muyeon.app.ui.common.NativeHttp
import org.json.JSONObject

/** ★ 2026-12-17 포인트 구매 서버 — 화면 · 동기화는 이 인터페이스만 본다(기기 시험은 디버그 가짜 서버). */
interface PointPurchaseRepository {
    val isLoggedIn: Boolean
    suspend fun catalog(): Result<PurchaseCatalog>
    /** 서버 확인 · 적립. 같은 토큰을 다시 보내도 같은 결과(서버가 한 번만 적립). */
    suspend fun submitGoogle(p: StorePurchase): Result<PurchaseReceipt>
    suspend fun balance(): Result<Long>
}

class PointPurchaseApi(private val http: NativeHttp) : PointPurchaseRepository {
    override val isLoggedIn: Boolean get() = http.isLoggedIn
    override suspend fun catalog() = http.get("/points/purchase/products").mapCatching { PurchaseCatalog.parse(it) }
    override suspend fun submitGoogle(p: StorePurchase) = http.call(
        "/points/purchase/google", "POST",
        JSONObject().put("productId", p.productId).put("purchaseToken", p.token).apply { p.orderId?.let { put("orderId", it) } },
    ).mapCatching { PurchaseReceipt.parse(it) }
    override suspend fun balance() = http.get("/points/me").mapCatching { JSONObject(it).optLong("balance") }
}
