package com.muyeon.app.ui.points.purchase.debug

import android.app.Activity
import android.util.Log
import com.muyeon.app.ui.points.purchase.PointBilling
import com.muyeon.app.ui.points.purchase.StorePurchase
import com.muyeon.app.ui.points.purchase.StoreResult
import kotlinx.coroutines.delay

/**
 * ★ 2026-12-17 디버그 전용 가짜 스토어 — 구글 결제창 없이 성공 · 취소 · 실패 · 대기를 흉내 낸다.
 *   소비 전 구매는 [owned] 에 남고 consume 하면 빠진다(앱 시작 재전송 시험).
 */
object FakePointBilling : PointBilling {
    /** ok | cancel | fail | unavailable | pending */
    @Volatile var mode: String = "ok"
    val owned: MutableList<StorePurchase> = java.util.Collections.synchronizedList(mutableListOf())
    val consumed: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())
    @Volatile var buys = 0
    private var seq = 0

    fun reset(mode: String, owned: List<StorePurchase> = emptyList()) {
        this.mode = mode; buys = 0; this.owned.clear(); this.owned += owned; consumed.clear()
    }

    override suspend fun buy(activity: Activity, productId: String, accountId: String?): StoreResult {
        buys++
        Log.i("PointsStub", "FAKE buy $productId mode=$mode")
        owned.firstOrNull { it.productId == productId }?.let { return StoreResult.Bought(it) }
        delay(400) // 결제창 흉내
        return when (mode) {
            "cancel" -> StoreResult.Cancelled
            "fail" -> StoreResult.Failed(StoreResult.Reason.OTHER)
            "unavailable" -> StoreResult.Failed(StoreResult.Reason.UNAVAILABLE)
            "pending" -> StoreResult.Pending
            else -> StorePurchase(productId, "tok-${++seq}-$productId", "GPA.TEST-$seq").also { owned += it }.let { StoreResult.Bought(it) }
        }
    }

    override suspend fun unfinished(): List<StorePurchase> = owned.toList()

    override suspend fun consume(token: String): Boolean {
        owned.removeAll { it.token == token }
        consumed += token
        return true
    }
}
