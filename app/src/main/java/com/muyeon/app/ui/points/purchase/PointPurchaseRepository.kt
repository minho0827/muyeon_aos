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

/**
 * ★ 2026-12-19 잔액은 따로 /points/me 를 읽지 않고 앱 한 벌 잔액 저장소([com.muyeon.app.ui.points.PointBalanceStore])로.
 *  충전 확인 응답의 잔액도 저장소에 넣는다(홈 P 동전 · 혜택 · MY 가 바로 같은 숫자).
 */
class PointPurchaseApi(private val http: NativeHttp, private val balances: com.muyeon.app.ui.points.PointBalanceStore) : PointPurchaseRepository {
    override val isLoggedIn: Boolean get() = http.isLoggedIn
    override suspend fun catalog() = http.get("/points/purchase/products").mapCatching { PurchaseCatalog.parse(it) }
    override suspend fun submitGoogle(p: StorePurchase) = http.call(
        "/points/purchase/google", "POST",
        JSONObject().put("productId", p.productId).put("purchaseToken", p.token).apply { p.orderId?.let { put("orderId", it) } },
    ).mapCatching { PurchaseReceipt.parse(it) }.onSuccess { balances.put(it.balance) }
    override suspend fun balance(): Result<Long> = when (val r = balances.refresh()) {
        is com.muyeon.domain.common.ApiResult.Success -> Result.success(r.data.balance)
        is com.muyeon.domain.common.ApiResult.Error -> Result.failure(IllegalStateException(r.message))
    }
}
