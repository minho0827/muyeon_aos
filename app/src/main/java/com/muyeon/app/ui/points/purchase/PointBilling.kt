package com.muyeon.app.ui.points.purchase

import android.app.Activity
import android.app.Application
import android.util.Log
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.resume

/**
 * ★ 2026-12-17 포인트 구매 스토어 창구 — 화면 · 동기화는 이 인터페이스만 본다(디버그 시험은 가짜 스토어).
 *   소모성 상품(kr.co.muyeon.app.points.*). 확인(acknowledge)은 서버, 소비(consume)는 서버 적립 성공 뒤 앱.
 */
interface PointBilling {
    /** 스토어 결제창. 이미 산 것(소비 전)이 있으면 그 구매를 돌려준다(서버로 다시 보내 마무리). */
    suspend fun buy(activity: Activity, productId: String, accountId: String?): StoreResult
    /** 소비 전 구매(결제 완료) — 앱 시작 · 복귀 때 서버로 다시 보낸다. 조회 실패면 null. */
    suspend fun unfinished(): List<StorePurchase>?
    /** 서버 적립 성공 뒤 소비 — 같은 상품을 다시 살 수 있게. */
    suspend fun consume(token: String): Boolean
}

/**
 * 구글 Play — MembershipBilling(구독)과 같은 방식, 연결 · 상품 · 구매 콜백만 일회성 상품용으로 따로 둔다
 *  (구독 창구가 포인트 구매를 멤버십 서버로 보내지 않게 MembershipBilling 은 멤버십 상품만 본다).
 */
class GooglePointBilling(private val app: Application) : PointBilling, PurchasesUpdatedListener {
    private val client: BillingClient = BillingClient.newBuilder(app)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()
    private val connectMutex = Mutex()
    private val details = mutableMapOf<String, ProductDetails>()
    @Volatile private var waiter: CompletableDeferred<StoreResult>? = null

    override suspend fun buy(activity: Activity, productId: String, accountId: String?): StoreResult {
        if (waiter != null) return StoreResult.Cancelled
        if (!ready()) return StoreResult.Failed(StoreResult.Reason.UNAVAILABLE)
        // 소비 못 한 같은 상품이 있으면 결제창 없이 그 구매로 마무리(ITEM_ALREADY_OWNED 를 미리 막음).
        unfinished()?.firstOrNull { it.productId == productId }?.let { return StoreResult.Bought(it) }
        val d = productDetails(productId) ?: return StoreResult.Failed(StoreResult.Reason.ITEM_UNAVAILABLE)
        val offer = d.oneTimePurchaseOfferDetailsList?.firstOrNull()
        val params = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d)
            .apply { offer?.offerToken?.let { setOfferToken(it) } }.build()
        val flow = BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(params))
            .apply { accountId?.let { setObfuscatedAccountId(it) } }.build()
        val w = CompletableDeferred<StoreResult>()
        waiter = w
        try {
            val launched = client.launchBillingFlow(activity, flow)
            if (launched.responseCode != BillingResponseCode.OK) return failure(launched)
            return w.await()
        } finally {
            waiter = null
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        val w = waiter ?: return // 결제창 밖에서 온 구매는 다음 시작 · 복귀 때 unfinished() 로 보낸다.
        val mine = purchases.orEmpty().filter { p -> p.products.any { it.startsWith(PREFIX) } }
        when (result.responseCode) {
            BillingResponseCode.OK -> {
                val bought = mine.firstOrNull { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                w.complete(
                    when {
                        bought != null -> StoreResult.Bought(bought.toStore())
                        mine.any { it.purchaseState == Purchase.PurchaseState.PENDING } -> StoreResult.Pending
                        else -> StoreResult.Failed(StoreResult.Reason.OTHER)
                    },
                )
            }
            BillingResponseCode.USER_CANCELED -> w.complete(StoreResult.Cancelled)
            else -> {
                Log.w(TAG, "포인트 구매 실패: ${result.responseCode} ${result.debugMessage}")
                w.complete(failure(result))
            }
        }
    }

    override suspend fun unfinished(): List<StorePurchase>? {
        if (!ready()) return null
        val params = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        return suspendCancellableCoroutine { cont ->
            client.queryPurchasesAsync(params) { r, list ->
                val ok = r.responseCode == BillingResponseCode.OK
                if (!ok) Log.w(TAG, "포인트 구매 조회 실패: ${r.responseCode}")
                val out = if (ok) list.filter { p -> p.purchaseState == Purchase.PurchaseState.PURCHASED && p.products.any { it.startsWith(PREFIX) } }.map { it.toStore() } else null
                if (cont.isActive) cont.resume(out)
            }
        }
    }

    override suspend fun consume(token: String): Boolean {
        if (!ready()) return false
        return suspendCancellableCoroutine { cont ->
            client.consumeAsync(ConsumeParams.newBuilder().setPurchaseToken(token).build()) { r, _ ->
                if (r.responseCode != BillingResponseCode.OK) Log.w(TAG, "포인트 소비 실패: ${r.responseCode}")
                if (cont.isActive) cont.resume(r.responseCode == BillingResponseCode.OK || r.responseCode == BillingResponseCode.ITEM_NOT_OWNED)
            }
        }
    }

    private suspend fun productDetails(id: String): ProductDetails? {
        details[id]?.let { return it }
        val params = QueryProductDetailsParams.newBuilder().setProductList(
            listOf(QueryProductDetailsParams.Product.newBuilder().setProductId(id).setProductType(BillingClient.ProductType.INAPP).build()),
        ).build()
        val list = suspendCancellableCoroutine { cont ->
            client.queryProductDetailsAsync(params) { r, result ->
                if (r.responseCode != BillingResponseCode.OK) Log.w(TAG, "포인트 상품 조회 실패: ${r.responseCode}")
                if (cont.isActive) cont.resume(result.productDetailsList)
            }
        }
        list.forEach { details[it.productId] = it }
        return details[id]
    }

    private fun Purchase.toStore() = StorePurchase(products.first { it.startsWith(PREFIX) }, purchaseToken, orderId)

    private fun failure(r: BillingResult): StoreResult = when (r.responseCode) {
        BillingResponseCode.USER_CANCELED -> StoreResult.Cancelled
        BillingResponseCode.BILLING_UNAVAILABLE, BillingResponseCode.SERVICE_UNAVAILABLE -> StoreResult.Failed(StoreResult.Reason.UNAVAILABLE)
        BillingResponseCode.ITEM_UNAVAILABLE -> StoreResult.Failed(StoreResult.Reason.ITEM_UNAVAILABLE)
        else -> StoreResult.Failed(StoreResult.Reason.OTHER)
    }

    private suspend fun ready(): Boolean {
        if (client.isReady) return true
        return connectMutex.withLock {
            if (client.isReady) return@withLock true
            suspendCancellableCoroutine { cont ->
                client.startConnection(object : BillingClientStateListener {
                    override fun onBillingSetupFinished(result: BillingResult) {
                        if (cont.isActive) cont.resume(result.responseCode == BillingResponseCode.OK)
                    }
                    override fun onBillingServiceDisconnected() { if (cont.isActive) cont.resume(false) }
                })
            }
        }
    }

    companion object {
        const val PREFIX = "kr.co.muyeon.app.points."
        private const val TAG = "PointBilling"
    }
}
