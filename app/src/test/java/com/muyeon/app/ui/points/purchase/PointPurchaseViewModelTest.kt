package com.muyeon.app.ui.points.purchase

import android.app.Activity
import androidx.lifecycle.SavedStateHandle
import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.app.ui.points.PointsUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** ★ 2026-12-17 포인트 구매 — 목록 읽기 · 성공 · 취소 · 확인 실패 → 다시 시도(한 번 적립) · 목표 채움 · 꺼짐. */
@OptIn(ExperimentalCoroutinesApi::class)
class PointPurchaseViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private val body = """{"enabled":true,"products":[{"code":"P1000","productId":"kr.co.muyeon.app.points.1000","price":1000,"points":1000,"bonus":0},{"code":"P3000","productId":"kr.co.muyeon.app.points.3000","price":3000,"points":3300,"bonus":300}],"notice":["a"]}"""

    private class Repo(var catalogText: String, var failSubmit: Int = 0) : PointPurchaseRepository {
        var bal = 50L
        val submits = mutableListOf<String>()
        private val done = mutableSetOf<String>()
        override val isLoggedIn = true
        override suspend fun catalog() = Result.success(PurchaseCatalog.parse(catalogText))
        override suspend fun balance() = Result.success(bal)
        override suspend fun submitGoogle(p: StorePurchase): Result<PurchaseReceipt> {
            submits += p.token
            if (failSubmit > 0) { failSubmit--; return Result.failure(ApiMessageError("x", 500)) }
            if (done.add(p.token)) bal += 3300
            return Result.success(PurchaseReceipt(1, 3300, bal, false))
        }
    }
    private class Store(var next: StoreResult) : PointBilling {
        val consumed = mutableListOf<String>()
        fun buy(id: String): StoreResult = next
        override suspend fun buy(activity: Activity, productId: String, accountId: String?) = next
        override suspend fun unfinished() = emptyList<StorePurchase>()
        override suspend fun consume(token: String): Boolean { consumed += token; return true }
    }

    private fun vm(repo: Repo, store: Store, required: Long = 0) =
        PointPurchaseViewModel(SavedStateHandle(mapOf(PointPurchaseViewModel.ARG_REQUIRED to required, PointPurchaseViewModel.ARG_LABEL to "견적 보내기")), repo, store, PointPurchaseSync(repo, store))

    private val bought = StoreResult.Bought(StorePurchase("kr.co.muyeon.app.points.3000", "t1", "o1"))

    @Test fun 목록읽기_꺼짐이면_빈화면() {
        val c = PurchaseCatalog.parse(body)
        assertEquals(2, c.products.size); assertEquals(300, c.products[1].bonus)
        val v = vm(Repo("""{"enabled":false,"products":[]}"""), Store(bought))
        assertEquals(PointsUiState.Empty, v.state.value.ui)
    }

    @Test fun 성공_보유숫자_소비() {
        val r = Repo(body); val st = Store(bought); val v = vm(r, st)
        v.select("kr.co.muyeon.app.points.3000"); v.payWith { s0 -> st.buy(s0) }
        assertEquals(3350L, (v.state.value.ui as PointsUiState.Content).data.balance)
        assertEquals(listOf("t1"), st.consumed)
        assertEquals(PayStep.Idle, v.state.value.pay)
    }

    @Test fun 취소_아무일없음() {
        val r = Repo(body); val st = Store(StoreResult.Cancelled); val v = vm(r, st)
        v.select("kr.co.muyeon.app.points.1000"); v.payWith { s0 -> st.buy(s0) }
        assertTrue(r.submits.isEmpty()); assertEquals(PayStep.Idle, v.state.value.pay)
    }

    @Test fun 확인실패_다시시도_한번적립_목표채우면팝업() {
        val r = Repo(body, failSubmit = 1); val st = Store(bought); val v = vm(r, st, required = 200)
        v.select("kr.co.muyeon.app.points.3000"); v.payWith { s0 -> st.buy(s0) }
        assertTrue(v.state.value.pay is PayStep.VerifyFailed)
        assertTrue(st.consumed.isEmpty())
        v.retryVerify()
        assertEquals(3350L, (v.state.value.ui as PointsUiState.Content).data.balance)
        assertEquals(listOf("t1", "t1"), r.submits)
        assertTrue(v.state.value.enough)
    }
}
