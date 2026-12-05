package com.muyeon.app.ui.shop.manage

import androidx.lifecycle.SavedStateHandle
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.shop.ShopCategory
import com.muyeon.domain.model.shop.ShopManageBrand
import com.muyeon.domain.model.shop.ShopManageProduct
import com.muyeon.domain.model.shop.ShopManageRow
import com.muyeon.domain.model.shop.ShopManageSaveResult
import com.muyeon.domain.model.shop.ShopManageStatus
import com.muyeon.domain.model.shop.ShopPage
import com.muyeon.domain.model.shop.ShopSize
import com.muyeon.domain.repository.ShopManageRepository
import com.muyeon.domain.repository.ShopRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.lang.reflect.Proxy

/** ★ 2026-12-06 상품 관리 ViewModel — 가짜 저장소 · 메모리 임시 저장 · 가상 시간. */
@OptIn(ExperimentalCoroutinesApi::class)
class ShopManageViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private class MemDrafts : ShopManageDraftStore {
        val map = HashMap<String, String>()
        override fun read(key: String) = map[key]
        override fun write(key: String, value: String?) { if (value == null) map.remove(key) else map[key] = value }
    }

    private class Repo : ShopManageRepository {
        var brands = listOf(ShopManageBrand(1, "A"), ShopManageBrand(2, "B"))
        val rows = (1..25L).map { ShopManageRow(it, "상품 $it", null, 1, "A", "민소매", "레오타드", 30000, null, if (it % 5 == 0L) ShopManageStatus.HIDDEN else ShopManageStatus.ON_SALE) }.toMutableList()
        val productCalls = mutableListOf<Triple<Long?, ShopManageStatus?, String?>>()
        val saves = mutableListOf<ShopManageProduct>()
        var saveResult: ShopManageSaveResult = ShopManageSaveResult.Saved(99)
        var saveGate: CompletableDeferred<Unit>? = null
        var failStatus = false
        /** 이 id 는 상세에 adminLocked=true. */
        var lockedIds = setOf<Long>()
        /** 상태 바꾸기가 403 SHOP_MANAGE_LOCKED. */
        var statusLocked = false
        override suspend fun brands() = ApiResult.Success(brands)
        override suspend fun products(brandId: Long?, status: ShopManageStatus?, q: String?, cursor: String?, limit: Int): ApiResult<ShopPage<ShopManageRow>> {
            productCalls += Triple(brandId, status, q)
            delay(50)
            val all = rows.filter { (status == null || it.status == status) && (q.isNullOrBlank() || it.name.contains(q)) }
            val from = cursor?.toInt() ?: 0
            val page = all.drop(from).take(limit)
            return ApiResult.Success(ShopPage(page, (from + page.size).takeIf { it < all.size }?.toString(), all.size))
        }
        override suspend fun product(id: Long): ApiResult<ShopManageProduct> =
            if (id == 404L) ApiResult.Error(IllegalStateException(), "없음", 404, "SHOP_PRODUCT_NOT_FOUND")
            else ApiResult.Success(ShopManageProduct(id, 1, 101, "원래 이름", 30000, null, listOf("F"), emptyList(), listOf(ShopSize("S")), listOf("https://img/1.jpg"), "https://x.com", ShopManageStatus.ON_SALE, adminLocked = id in lockedIds))
        override suspend fun save(p: ShopManageProduct): ShopManageSaveResult { saves += p; saveGate?.await(); delay(100); return saveResult }
        override suspend fun setStatus(id: Long, status: ShopManageStatus): ApiResult<Unit> {
            delay(50)
            if (statusLocked) return ApiResult.Error(IllegalStateException(), "운영자가 숨긴 상품이라 바꿀 수 없어요.", 403, com.muyeon.domain.model.shop.SHOP_MANAGE_LOCKED)
            return if (failStatus) ApiResult.Error(IllegalStateException(), "실패") else ApiResult.Success(Unit)
        }
    }

    /** 카테고리만 쓰는 쇼핑 저장소(나머지는 부르지 않는다). */
    private val shop: ShopRepository = Proxy.newProxyInstance(ShopRepository::class.java.classLoader, arrayOf(ShopRepository::class.java)) { _, m, _ ->
        if (m.name == "categories") ApiResult.Success(listOf(ShopCategory(1, "레오타드", children = listOf(ShopCategory(101, "민소매"), ShopCategory(102, "반팔")))))
        else error("unexpected ${m.name}")
    } as ShopRepository

    private val uploads = mutableListOf<String>()
    private var uploadFails = setOf<String>()
    private val uploader = ShopImageUploader { uri -> delay(200); uploads += uri; if (uri in uploadFails) Result.failure(IllegalStateException()) else Result.success("https://cdn/${uri.substringAfterLast('/')}") }

    private val tokens = object : com.muyeon.domain.common.TokenStore {
        override fun accessToken(): String? = "t"
        override fun myUserId(): Long? = 5
    }

    private fun edit(repo: Repo = Repo(), drafts: MemDrafts = MemDrafts(), product: Long? = null, brand: String? = "1") =
        ShopManageEditViewModel(SavedStateHandle(mapOf(ShopManageEditViewModel.ARG_BRAND to brand, ShopManageEditViewModel.ARG_PRODUCT to product?.toString())), repo, shop, drafts, uploader, tokens)

    private fun TestScope.fill(vm: ShopManageEditViewModel) {
        vm.addPicked(listOf("content://m/1"))
        advanceUntilIdle()
        vm.setCategory(ShopCategory(1, "레오타드"), ShopCategory(101, "민소매"))
        vm.setName("새 레오타드")
        vm.setPrice("39,000")
        vm.setUrl("https://shop.example.com/1")
    }

    // === 등록·수정 ===
    @Test fun `새 상품 — 필수를 채우면 저장 켜짐 · 저장하면 결과 · 임시 저장 지움`() = runTest(dispatcher) {
        val repo = Repo(); val drafts = MemDrafts()
        val vm = edit(repo, drafts)
        advanceUntilIdle()
        assertFalse(vm.state.value.canSave)
        fill(vm)
        assertTrue(vm.state.value.canSave)
        assertTrue(drafts.map.containsKey("5.1.new"))
        val events = mutableListOf<ShopManageEditEvent>()
        val job = launch { vm.events.toList(events) }
        vm.submit()
        advanceUntilIdle()
        assertEquals(1, repo.saves.size)
        val sent = repo.saves.single()
        assertNull(sent.id)
        assertEquals(39000, sent.price)
        assertEquals(listOf("https://cdn/1"), sent.images)
        assertEquals(ShopManageEditEvent.Done(ShopManageResult(99, created = true)), events.last())
        assertFalse(drafts.map.containsKey("5.1.new"))
        job.cancel()
    }

    @Test fun `두 번 눌러도 한 번만 보낸다`() = runTest(dispatcher) {
        val repo = Repo().apply { saveGate = CompletableDeferred() }
        val vm = edit(repo)
        advanceUntilIdle(); fill(vm)
        vm.submit(); advanceTimeBy(10)
        assertTrue(vm.state.value.saving)
        vm.submit(); vm.submit()
        repo.saveGate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, repo.saves.size)
    }

    @Test fun `앱 검사 오류 — 칸 오류 · 첫 오류 칸으로 스크롤 · 저장소는 부르지 않음`() = runTest(dispatcher) {
        val repo = Repo()
        val vm = edit(repo)
        advanceUntilIdle()
        vm.setName("이름")
        vm.setPrice("1000"); vm.setSalePrice("2000")
        val ev = async { vm.events.first() }
        vm.submit()
        advanceUntilIdle()
        assertEquals(ShopManageEditEvent.ScrollTo(ShopManageField.IMAGES), ev.await())
        assertEquals(listOf(ShopManageField.IMAGES, ShopManageField.CATEGORY, ShopManageField.SALE_PRICE, ShopManageField.URL), vm.state.value.errors.keys.toList())
        assertTrue(repo.saves.isEmpty())
        // 고친 칸의 오류는 지운다
        vm.setSalePrice("500")
        assertNull(vm.state.value.errors[ShopManageField.SALE_PRICE])
    }

    @Test fun `서버 400 — 그 칸 아래 서버 문구`() = runTest(dispatcher) {
        val repo = Repo().apply { saveResult = ShopManageSaveResult.Invalid("url", "주소가 이상해요") }
        val vm = edit(repo)
        advanceUntilIdle(); fill(vm)
        vm.submit(); advanceUntilIdle()
        val e = vm.state.value.errors[ShopManageField.URL]!!
        assertEquals(ShopManageError.SERVER, e.kind)
        assertEquals("주소가 이상해요", e.serverMessage)
        assertFalse(vm.state.value.saving)
    }

    @Test fun `사진 — 올리는 중엔 저장 꺼짐 · 실패하면 다시 올리기 · 10장까지`() = runTest(dispatcher) {
        uploadFails = setOf("content://m/2")
        val vm = edit()
        advanceUntilIdle(); fill(vm)
        vm.addPicked(listOf("content://m/2"))
        advanceTimeBy(10)
        assertTrue(vm.state.value.form.uploading)
        assertFalse(vm.state.value.canSave)
        advanceUntilIdle()
        val failed = vm.state.value.form.photos.last()
        assertEquals(ShopManagePhoto.State.FAILED, failed.state)
        assertFalse(vm.state.value.canSave) // 실패한 사진이 있으면 저장 꺼짐(다시 올리거나 빼야 한다)
        uploadFails = emptySet()
        vm.retryPhoto(failed.key); advanceUntilIdle()
        assertEquals(listOf("https://cdn/1", "https://cdn/2"), vm.state.value.form.uploadedImages)
        // 순서 바꾸기(대표로)
        vm.movePhoto(1, 0)
        assertEquals(listOf("https://cdn/2", "https://cdn/1"), vm.state.value.form.uploadedImages)
        // 남은 자리만큼만
        vm.addPicked((3..20).map { "content://m/$it" }); advanceUntilIdle()
        assertEquals(10, vm.state.value.form.photos.size)
    }

    @Test fun `앱이 죽었다 다시 열면 임시 저장본을 이어 쓴다(새 상품)`() = runTest(dispatcher) {
        val drafts = MemDrafts()
        val vm1 = edit(drafts = drafts)
        advanceUntilIdle(); fill(vm1)
        vm1.toggleGender("K")
        // 프로세스 종료 → 새 ViewModel(같은 자리)
        val vm2 = edit(drafts = drafts)
        advanceUntilIdle()
        val f = vm2.state.value.form
        assertEquals("새 레오타드", f.name)
        assertEquals("39000", f.price)
        assertEquals(setOf("K"), f.gender)
        assertEquals(listOf("https://cdn/1"), f.uploadedImages)

        assertTrue(vm2.state.value.dirty)
        // [삭제하고 나가기]
        vm2.discardDraft()
        assertFalse(drafts.map.containsKey("5.1.new"))
    }

    @Test fun `수정 — 서버 값으로 시작 · 처음 값으로 되돌리면 저장본 지움 · 상품마다 따로`() = runTest(dispatcher) {
        val drafts = MemDrafts()
        val vm = edit(drafts = drafts, product = 7)
        advanceUntilIdle()
        assertEquals("원래 이름", vm.state.value.form.name)
        assertEquals("민소매", vm.state.value.form.categoryName) // 카테고리 이름은 목록에서 채운다
        assertFalse(vm.state.value.dirty)
        vm.setName("바꾼 이름")
        assertTrue(drafts.map.containsKey("5.1.7"))
        assertFalse(drafts.map.containsKey("5.1.new"))
        vm.setName("원래 이름")
        assertFalse(drafts.map.containsKey("5.1.7"))
        assertFalse(vm.state.value.dirty)
    }

    @Test fun `수정 저장은 PUT(id 포함) · 결과는 수정`() = runTest(dispatcher) {
        val repo = Repo().apply { saveResult = ShopManageSaveResult.Saved(7) }
        val vm = edit(repo, product = 7)
        advanceUntilIdle()
        vm.setName("바꾼 이름")
        val ev = async { vm.events.first { it is ShopManageEditEvent.Done } }
        vm.submit(); advanceUntilIdle()
        assertEquals(7L, repo.saves.single().id)
        assertEquals(ShopManageEditEvent.Done(ShopManageResult(7, created = false)), ev.await())
    }

    @Test fun `브랜드 — 여러 개고 진입 브랜드가 없으면 골라야 저장 · 하나뿐이면 고정`() = runTest(dispatcher) {
        val vm = edit(brand = null)
        advanceUntilIdle()
        assertFalse(vm.state.value.brandFixed)
        assertNull(vm.state.value.form.brandId)
        fill(vm)
        assertFalse(vm.state.value.canSave)
        vm.setBrand(2)
        assertTrue(vm.state.value.canSave)
        val one = edit(Repo().apply { brands = listOf(ShopManageBrand(3, "C")) }, brand = null)
        advanceUntilIdle()
        assertTrue(one.state.value.brandFixed)
        assertEquals(3L, one.state.value.form.brandId)
        assertEquals("C", one.state.value.brandName)
    }

    @Test fun `사이즈 — 직접 넣기 · 자주 쓰는 칩 넣고 빼기 · 순서 · 품절`() = runTest(dispatcher) {
        val vm = edit()
        advanceUntilIdle()
        vm.setSizeInput("  Free "); vm.addSize(vm.state.value.sizeInput)
        assertEquals("", vm.state.value.sizeInput)
        vm.toggleQuickSize("M"); vm.toggleQuickSize("230")
        assertEquals(listOf("Free", "M", "230"), vm.state.value.form.sizes.map { it.label })
        vm.toggleQuickSize("m")
        assertEquals(listOf("Free", "230"), vm.state.value.form.sizes.map { it.label })
        vm.moveSize("230", -1)
        assertEquals(listOf("230", "Free"), vm.state.value.form.sizes.map { it.label })
        vm.toggleSizeSoldOut("Free")
        assertTrue(vm.state.value.form.sizes.last().soldOut)
        // 겹치는 이름은 넣지 않고 입력 칸은 그대로
        vm.setSizeInput("free"); vm.addSize("free")
        assertEquals("free", vm.state.value.sizeInput)
    }

    @Test fun `운영자 잠금 — 읽기 전용 · 고쳐도 안 바뀜 · 저장 안 함 · 임시 저장 안 남김(예전 것도 지움)`() = runTest(dispatcher) {
        val repo = Repo().apply { lockedIds = setOf(7L) }
        val drafts = MemDrafts().apply { map["5.1.7"] = "예전 임시 저장" }
        val vm = edit(repo, drafts, product = 7)
        advanceUntilIdle()
        assertTrue(vm.state.value.locked)
        assertFalse(drafts.map.containsKey("5.1.7"))
        vm.setName("바꾼 이름"); vm.toggleColor("red"); vm.addPicked(listOf("content://m/9")); vm.toggleQuickSize("XL")
        advanceUntilIdle()
        assertEquals("원래 이름", vm.state.value.form.name)
        assertTrue(vm.state.value.form.colors.isEmpty())
        assertEquals(1, vm.state.value.form.photos.size)
        assertFalse(vm.state.value.canSave)
        assertFalse(vm.state.value.dirty) // 나가기 팝업 없음
        assertTrue(drafts.map.isEmpty())
        vm.submit(); advanceUntilIdle()
        assertTrue(repo.saves.isEmpty())
    }

    @Test fun `저장 403 SHOP_MANAGE_LOCKED — 서버 문구 · 읽기 전용 · 처음 값으로 · 임시 저장 지움`() = runTest(dispatcher) {
        val repo = Repo().apply { saveResult = ShopManageSaveResult.Locked("운영자가 숨긴 상품이라 바꿀 수 없어요.") }
        val drafts = MemDrafts()
        val vm = edit(repo, drafts, product = 7)
        advanceUntilIdle()
        vm.setName("바꾼 이름")
        assertTrue(drafts.map.containsKey("5.1.7"))
        val events = mutableListOf<ShopManageEditEvent>()
        val job = launch { vm.events.toList(events) }
        vm.submit(); advanceUntilIdle()
        assertEquals(
            listOf(ShopManageEditEvent.Toast(text = "운영자가 숨긴 상품이라 바꿀 수 없어요."), ShopManageEditEvent.Changed(ShopManageResult(7, created = false, changedOnly = true))),
            events,
        )
        job.cancel()
        assertTrue(vm.state.value.locked)
        assertFalse(vm.state.value.saving)
        assertEquals("원래 이름", vm.state.value.form.name)
        assertFalse(drafts.map.containsKey("5.1.7"))
    }

    @Test fun `목록 — 잠긴 줄은 상태 메뉴가 안 열림 · 상태 바꾸기 403 잠금이면 서버 문구 + 그 줄 새로 읽기`() = runTest(dispatcher) {
        val repo = Repo()
        repo.rows[0] = repo.rows[0].copy(adminLocked = true)
        val vm = list(repo)
        advanceUntilIdle()
        val lockedRow = vm.state.value.rows.first { it.adminLocked }
        vm.openStatusSheet(lockedRow)
        assertNull(vm.state.value.statusSheet)
        vm.changeStatus(lockedRow, ShopManageStatus.HIDDEN); advanceUntilIdle()
        assertTrue(lockedRow in vm.state.value.rows) // 부르지도 않음
        // 그사이 운영자가 잠근 줄
        val target = vm.state.value.rows.first { !it.adminLocked }
        repo.statusLocked = true
        repo.lockedIds = setOf(target.id)
        vm.changeStatus(target, ShopManageStatus.SOLD_OUT); advanceUntilIdle()
        assertEquals("운영자가 숨긴 상품이라 바꿀 수 없어요.", vm.state.value.message?.text)
        val now = vm.state.value.rows.first { it.id == target.id }
        assertTrue(now.adminLocked)
        assertEquals(ShopManageStatus.ON_SALE, now.status)
        assertTrue(vm.state.value.busyIds.isEmpty())
    }

    @Test fun `목록 — 수정 화면 잠금 결과(changedOnly)면 토스트 없이 그 줄만 다시 읽기`() = runTest(dispatcher) {
        val repo = Repo()
        val vm = list(repo)
        advanceUntilIdle()
        val target = vm.state.value.rows[2]
        repo.lockedIds = setOf(target.id)
        val calls = repo.productCalls.size
        val r = ShopManageResult.decode(ShopManageResult(target.id, created = false, changedOnly = true).encode())!!
        assertTrue(r.changedOnly)
        vm.applyResult(r); advanceUntilIdle()
        assertTrue(vm.state.value.rows.first { it.id == target.id }.adminLocked)
        assertNull(vm.state.value.message)
        assertEquals(calls, repo.productCalls.size) // 목록 전체는 다시 읽지 않음
    }

    @Test fun `없는 상품 — 404 표시`() = runTest(dispatcher) {
        val vm = edit(product = 404)
        advanceUntilIdle()
        assertNotNull(vm.state.value.loadError)
        assertTrue(vm.state.value.loadErrorNotFound)
    }

    // === 목록 ===
    private fun list(repo: Repo, brand: String? = null) = ShopManageListViewModel(SavedStateHandle(mapOf(ShopManageListViewModel.ARG_BRAND to brand)), repo)

    @Test fun `목록 — 진입 브랜드 · 판매중 탭부터 · 더 읽기 · 상태 탭`() = runTest(dispatcher) {
        val repo = Repo()
        val vm = list(repo, brand = "2")
        advanceUntilIdle()
        assertEquals(2L, vm.state.value.brandId)
        assertEquals(Triple(2L, ShopManageStatus.ON_SALE, ""), repo.productCalls.last())
        assertEquals(20, vm.state.value.rows.size)
        assertEquals(20, vm.state.value.total)
        vm.selectStatus(ShopManageStatus.HIDDEN); advanceUntilIdle()
        assertEquals(Triple(2L, ShopManageStatus.HIDDEN, ""), repo.productCalls.last())
        assertEquals(5, vm.state.value.rows.size)
        // 전체 칩(null) — 모든 브랜드
        vm.selectBrand(null); advanceUntilIdle()
        assertEquals(Triple(null, ShopManageStatus.HIDDEN, ""), repo.productCalls.last())
    }

    @Test fun `목록 — 더 읽기는 겹치는 줄 없이 붙인다`() = runTest(dispatcher) {
        val repo = Repo().apply { rows.replaceAll { it.copy(status = ShopManageStatus.ON_SALE) } }
        val vm = list(repo)
        advanceUntilIdle()
        assertEquals(20, vm.state.value.rows.size)
        vm.loadMore(); advanceUntilIdle()
        assertEquals(25, vm.state.value.rows.size)
        assertNull(vm.state.value.nextCursor)
    }

    @Test fun `목록 — 진입 브랜드가 내 것이 아니면 전체 · 하나뿐이면 그 브랜드`() = runTest(dispatcher) {
        val a = list(Repo(), brand = "77"); advanceUntilIdle()
        assertNull(a.state.value.brandId)
        val b = list(Repo().apply { brands = listOf(ShopManageBrand(3, "C")) }); advanceUntilIdle()
        assertEquals(3L, b.state.value.brandId)
    }

    @Test fun `목록 — 검색은 0_3초 기다렸다 한 번`() = runTest(dispatcher) {
        val repo = Repo()
        val vm = list(repo)
        advanceUntilIdle()
        val before = repo.productCalls.size
        vm.setQuery("상"); vm.setQuery("상품"); vm.setQuery("상품 1")
        advanceTimeBy(250)
        assertEquals(before, repo.productCalls.size)
        advanceUntilIdle()
        assertEquals(before + 1, repo.productCalls.size)
        assertEquals("상품 1", repo.productCalls.last().third)
    }

    @Test fun `목록 — 상태 바꾸기 · 탭 조건과 안 맞으면 뺀다 · 실패하면 그대로`() = runTest(dispatcher) {
        val repo = Repo()
        val vm = list(repo)
        advanceUntilIdle()
        val row = vm.state.value.rows.first()
        val n = vm.state.value.rows.size
        vm.changeStatus(row, ShopManageStatus.SOLD_OUT)
        vm.changeStatus(row, ShopManageStatus.SOLD_OUT) // 두 번째는 버림
        advanceUntilIdle()
        assertEquals(n - 1, vm.state.value.rows.size)
        assertTrue(vm.state.value.busyIds.isEmpty())
        assertEquals(com.muyeon.app.R.string.shop_manage_status_sold_out, vm.state.value.message?.argRes)
        repo.failStatus = true
        val r2 = vm.state.value.rows.first()
        vm.changeStatus(r2, ShopManageStatus.HIDDEN); advanceUntilIdle()
        assertEquals(ShopManageStatus.ON_SALE, vm.state.value.rows.first().status)
        assertEquals("실패", vm.state.value.message?.text)
    }

    @Test fun `목록 — 브랜드가 없으면 빈 화면 · 등록 결과면 다시 읽기`() = runTest(dispatcher) {
        val empty = list(Repo().apply { brands = emptyList() })
        advanceUntilIdle()
        assertTrue(empty.state.value.noBrand)

        val repo = Repo()
        val vm = list(repo)
        advanceUntilIdle()
        val before = repo.productCalls.size
        vm.applyResult(ShopManageResult(99, created = true)); advanceUntilIdle()
        assertEquals(before + 1, repo.productCalls.size)
        assertEquals(com.muyeon.app.R.string.shop_manage_saved_new, vm.state.value.message?.res)
    }

    @Test fun `결과 글자 왕복`() {
        assertEquals(ShopManageResult(5, true), ShopManageResult.decode(ShopManageResult(5, true).encode()))
        assertNull(ShopManageResult.decode("x"))
    }
}
