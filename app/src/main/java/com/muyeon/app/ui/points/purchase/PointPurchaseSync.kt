package com.muyeon.app.ui.points.purchase

import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.muyeon.app.ui.common.ApiMessageError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * ★ 2026-12-17 포인트 구매 마무리 — 결제는 됐는데 서버 확인을 못 한 구매를 앱 시작 · 앞으로 나올 때 다시 보낸다
 *   (queryPurchasesAsync → POST /points/purchase/google → 성공이면 consume). 서버는 같은 토큰을 한 번만 적립한다.
 *   [visible] = 구매 화면 · 버튼을 보일지(GET /points/purchase/products enabled). 꺼짐 · 모름이면 false.
 */
class PointPurchaseSync(private val repo: PointPurchaseRepository, private val billing: PointBilling) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutex = Mutex()
    private val _visible = MutableStateFlow(false)
    val visible: StateFlow<Boolean> = _visible.asStateFlow()
    private val _offer = MutableStateFlow<PurchaseOffer?>(null)
    /** ★ 12-18 3안 띠 숫자(최대 보너스 % · 최저 가격). 목록을 아직 못 받았으면 null. */
    val offer: StateFlow<PurchaseOffer?> = _offer.asStateFlow()
    @Volatile private var catalogAt = 0L

    fun install() {
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) { flushUnfinished(); refreshVisible() }
        })
    }

    /** 구매 버튼을 보일지 다시 묻는다(1분 안에는 다시 안 물음). 로그인 전이면 false. */
    fun refreshVisible(force: Boolean = false) {
        if (!repo.isLoggedIn) { _visible.value = false; return }
        if (!force && System.currentTimeMillis() - catalogAt < 60_000L) return
        scope.launch {
            repo.catalog().onSuccess { setCatalog(it) }
                .onFailure { e -> if ((e as? ApiMessageError)?.status == 404) _visible.value = false }
        }
    }

    /** 화면이 받은 목록으로 바로 맞춘다. */
    fun setVisible(on: Boolean) { _visible.value = on; catalogAt = System.currentTimeMillis() }

    /** 목록 통째로 — 보일지 + 띠 숫자. */
    fun setCatalog(cat: PurchaseCatalog) {
        if (cat.enabled) PurchaseOffer.of(cat.products)?.let { _offer.value = it }
        setVisible(cat.enabled)
    }

    fun flushUnfinished() {
        if (!repo.isLoggedIn) return
        scope.launch { finishAll() }
    }

    /** 소비 전 구매를 모두 서버로 보내고 성공한 것만 소비. 보낸 수(적립 확인된 수). */
    suspend fun finishAll(): Int = mutex.withLock {
        val list = billing.unfinished() ?: return@withLock 0
        var done = 0
        for (p in list) if (finishLocked(p) is Finish.Done) done++
        done
    }

    /** 한 건 — 서버 확인 뒤 소비. 화면 구매와 시작 재전송이 같은 토큰을 동시에 보내지 않게 한 줄로. */
    suspend fun finish(p: StorePurchase): Finish = mutex.withLock { finishLocked(p) }

    private suspend fun finishLocked(p: StorePurchase): Finish {
        val r = repo.submitGoogle(p)
        val receipt = r.getOrElse { e ->
            val status = (e as? ApiMessageError)?.status
            runCatching { Log.w(TAG, "포인트 구매 서버 확인 실패: $status ${e.message}") } // 단위 시험(JVM)에서는 Log 가 없다
            // 4xx(401 제외)는 다시 보내도 같다 — 소비하지 않고 남겨 둔다(고객센터 · 관리자 확인). 그 밖은 다음 기회에 다시.
            return Finish.Failed(status, (e as? ApiMessageError)?.message)
        }
        if (receipt.pending) return Finish.Pending
        billing.consume(p.token)
        return Finish.Done(receipt)
    }

    sealed interface Finish {
        data class Done(val receipt: PurchaseReceipt) : Finish
        data object Pending : Finish
        data class Failed(val status: Int?, val message: String?) : Finish
    }

    private companion object { const val TAG = "PointPurchaseSync" }
}
