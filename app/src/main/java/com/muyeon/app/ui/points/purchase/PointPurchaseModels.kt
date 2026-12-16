package com.muyeon.app.ui.points.purchase

import org.json.JSONObject

/**
 * ★ 2026-12-17 포인트 구매(인앱 결제) — 서버 GET /points/purchase/products 한 줄.
 *   받는 포인트 · 보너스 · 가격은 모두 서버(관리자 값). 앱에는 금액을 두지 않는다.
 */
data class PurchaseProduct(val code: String, val productId: String, val price: Long, val points: Long, val bonus: Long)

/** enabled=false(스위치 꺼짐 · 심사 명단 아님)면 구매 화면 · 버튼을 하나도 보이지 않는다. */
data class PurchaseCatalog(val enabled: Boolean, val products: List<PurchaseProduct>, val notice: List<String>) {
    companion object {
        val OFF = PurchaseCatalog(false, emptyList(), emptyList())

        fun parse(text: String): PurchaseCatalog {
            val o = JSONObject(text)
            val list = o.optJSONArray("products")
            val products = (0 until (list?.length() ?: 0)).mapNotNull { i ->
                val p = list!!.optJSONObject(i) ?: return@mapNotNull null
                val id = p.optString("productId").ifEmpty { return@mapNotNull null }
                PurchaseProduct(p.optString("code"), id, p.optLong("price"), p.optLong("points"), p.optLong("bonus"))
            }.filter { it.points > 0 && it.price > 0 }
            val n = o.optJSONArray("notice")
            val notice = (0 until (n?.length() ?: 0)).mapNotNull { n!!.optString(it).takeIf { s -> s.isNotBlank() } }
            return PurchaseCatalog(o.optBoolean("enabled") && products.isNotEmpty(), products, notice)
        }
    }
}

/** POST /points/purchase/google — 202 = 결제 대기(pending). */
data class PurchaseReceipt(val purchaseId: Long, val points: Long, val balance: Long, val pending: Boolean) {
    companion object {
        fun parse(text: String): PurchaseReceipt {
            val o = JSONObject(text)
            return PurchaseReceipt(o.optLong("purchaseId"), o.optLong("points"), o.optLong("balance"), o.optBoolean("pending"))
        }
    }
}

/** 스토어에서 받은 구매 한 건(구글 Purchase 를 앱 모양으로). */
data class StorePurchase(val productId: String, val token: String, val orderId: String?)

/** 스토어 결제창 결과. */
sealed interface StoreResult {
    data class Bought(val purchase: StorePurchase) : StoreResult
    data object Cancelled : StoreResult
    /** 결제 대기(편의점 결제 등) — 끝나면 다음 시작 · 복귀 때 서버로 보낸다. */
    data object Pending : StoreResult
    data class Failed(val reason: Reason) : StoreResult
    enum class Reason { UNAVAILABLE, ITEM_UNAVAILABLE, OTHER }
}
