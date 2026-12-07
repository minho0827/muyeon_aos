package com.muyeon.app.ui.shop.manage

import androidx.lifecycle.SavedStateHandle
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.shop.ShopBrandProfile
import com.muyeon.domain.model.shop.ShopBrandProfileSaveResult
import com.muyeon.domain.repository.ShopBrandProfileRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** ★ 2026-12-07 내 브랜드 정보 ViewModel — 가짜 저장소 · 메모리 임시 저장 · 가상 시간. */
@OptIn(ExperimentalCoroutinesApi::class)
class ShopBrandProfileViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private class MemDrafts : ShopManageDraftStore {
        val map = HashMap<String, String>()
        override fun read(key: String) = map[key]
        override fun write(key: String, value: String?) { if (value == null) map.remove(key) else map[key] = value }
    }

    private class Repo : ShopBrandProfileRepository {
        var profile = ShopBrandProfile(1, "Adagio", nameKo = "아다지오", logoUrl = "/api/uploads/view?key=logo", story = "소개", shopUrl = "https://adagio.com", instagram = "adagio")
        var getError: ApiResult.Error? = null
        var getCalls = 0
        val saves = mutableListOf<ShopBrandProfile>()
        var saveResult: ShopBrandProfileSaveResult? = null
        var saveGate: CompletableDeferred<Unit>? = null
        override suspend fun profile(brandId: Long): ApiResult<ShopBrandProfile> {
            getCalls++
            delay(50)
            return getError ?: ApiResult.Success(profile.copy(id = brandId))
        }
        override suspend fun save(p: ShopBrandProfile): ShopBrandProfileSaveResult {
            saves += p
            saveGate?.await()
            delay(100)
            // 서버처럼 인스타그램 · 빈 값을 정리해서 돌려준다.
            return saveResult ?: ShopBrandProfileSaveResult.Saved(p.copy(name = "Adagio"))
        }
    }

    private val uploads = mutableListOf<String>()
    private var uploadFails = setOf<String>()
    private val uploader = ShopImageUploader { uri -> delay(200); uploads += uri; if (uri in uploadFails) Result.failure(IllegalStateException()) else Result.success("/api/uploads/view?key=${uri.substringAfterLast('/')}") }

    private val tokens = object : com.muyeon.domain.common.TokenStore {
        override fun accessToken(): String? = "t"
        override fun myUserId(): Long? = 5
    }

    private fun vm(repo: Repo = Repo(), drafts: MemDrafts = MemDrafts(), brand: String? = "1", handle: SavedStateHandle = SavedStateHandle(mapOf(ShopBrandProfileViewModel.ARG_BRAND to brand))) =
        ShopBrandProfileViewModel(handle, repo, drafts, uploader, tokens)

    private fun ShopBrandProfileViewModel.content() = state.value as ShopBrandProfileUiState.Content

    // === 상태 4가지 ===
    @Test fun `로딩 → 내용(서버 값) · 처음엔 저장 꺼짐`() = runTest(dispatcher) {
        val vm = vm()
        assertEquals(ShopBrandProfileUiState.Loading, vm.state.value)
        advanceUntilIdle()
        val c = vm.content()
        assertEquals("Adagio", c.form.name)
        assertEquals("아다지오", c.form.nameKo)
        assertEquals("/api/uploads/view?key=logo", c.form.logo?.url)
        assertNull(c.form.banner)
        assertFalse(c.dirty)
        assertFalse(c.canSave)
    }

    @Test fun `브랜드 없음 — 인자 없음 · 403 · 404 는 빈 화면`() = runTest(dispatcher) {
        assertEquals(ShopBrandProfileUiState.Empty, vm(brand = null).state.value)
        val r403 = Repo().apply { getError = ApiResult.Error(IllegalStateException(), "내 브랜드가 아니에요", 403, "SHOP_MANAGE_FORBIDDEN") }
        val a = vm(r403); advanceUntilIdle()
        assertEquals(ShopBrandProfileUiState.Empty, a.state.value)
        val r404 = Repo().apply { getError = ApiResult.Error(IllegalStateException(), "없음", 404, "BRAND_NOT_FOUND") }
        val b = vm(r404); advanceUntilIdle()
        assertEquals(ShopBrandProfileUiState.Empty, b.state.value)
    }

    @Test fun `오류 — 다시 시도하면 다시 읽는다`() = runTest(dispatcher) {
        val repo = Repo().apply { getError = ApiResult.Error(IllegalStateException(), "연결 실패", 500) }
        val vm = vm(repo); advanceUntilIdle()
        assertEquals(ShopBrandProfileUiState.Error("연결 실패"), vm.state.value)
        repo.getError = null
        vm.load(); advanceUntilIdle()
        assertTrue(vm.state.value is ShopBrandProfileUiState.Content)
        assertEquals(2, repo.getCalls)
    }

    // === 고치기 · 임시 저장 ===
    @Test fun `고치면 저장 켜짐 · 임시 저장 · 처음 값으로 되돌리면 지움`() = runTest(dispatcher) {
        val drafts = MemDrafts(); val handle = SavedStateHandle(mapOf(ShopBrandProfileViewModel.ARG_BRAND to "1"))
        val vm = vm(drafts = drafts, handle = handle); advanceUntilIdle()
        vm.setNameKo("새 이름")
        assertTrue(vm.content().canSave)
        assertTrue(drafts.map.containsKey("5.brandProfile.1"))
        assertTrue(handle.get<String>(ShopBrandProfileViewModel.KEY_FORM)!!.contains("새 이름"))
        vm.setNameKo("아다지오")
        assertFalse(vm.content().dirty)
        assertFalse(drafts.map.containsKey("5.brandProfile.1"))
        assertNull(handle.get<String>(ShopBrandProfileViewModel.KEY_FORM))
    }

    @Test fun `글자 수 — 한글명 60 · 스토리 500 · 한글명 줄바꿈은 빈칸`() = runTest(dispatcher) {
        val vm = vm(); advanceUntilIdle()
        vm.setNameKo("가".repeat(80))
        assertEquals(60, vm.content().form.nameKo.length)
        vm.setNameKo("가\n나")
        assertEquals("가 나", vm.content().form.nameKo)
        vm.setStory("a".repeat(600))
        assertEquals(500, vm.content().form.story.length)
    }

    @Test fun `스토리 10줄 이상 — 줄바꿈 그대로 저장`() = runTest(dispatcher) {
        val repo = Repo(); val vm = vm(repo); advanceUntilIdle()
        val story = (1..12).joinToString("\n") { "줄 $it" }
        vm.setStory(story)
        vm.submit(); advanceUntilIdle()
        assertEquals(story, repo.saves.single().story)
        assertEquals(story, vm.content().form.story)
    }

    @Test fun `앱이 죽었다 다시 열면 임시 저장본을 이어 쓴다 · 브랜드마다 따로`() = runTest(dispatcher) {
        val drafts = MemDrafts()
        val first = vm(drafts = drafts); advanceUntilIdle()
        first.setStory("고치던 소개")
        val events = mutableListOf<ShopBrandProfileEvent>()
        val again = vm(drafts = drafts)
        val job = launch { again.events.toList(events) }
        advanceUntilIdle()
        assertEquals("고치던 소개", again.content().form.story)
        assertTrue(again.content().dirty)
        assertTrue(events.any { it is ShopBrandProfileEvent.Toast })
        val other = vm(drafts = drafts, brand = "2"); advanceUntilIdle()
        assertEquals("소개", other.content().form.story)
        job.cancel()
    }

    @Test fun `SavedStateHandle 에 남은 값이 먼저(회전 · 프로세스 종료)`() = runTest(dispatcher) {
        val f = ShopBrandProfileForm(brandId = 1, name = "Adagio", nameKo = "핸들 값", story = "소개", shopUrl = "https://adagio.com", instagram = "adagio",
            logo = ShopManagePhoto("x", url = "/api/uploads/view?key=logo"))
        val handle = SavedStateHandle(mapOf(ShopBrandProfileViewModel.ARG_BRAND to "1", ShopBrandProfileViewModel.KEY_FORM to ShopBrandProfileFormRules.toJson(f)))
        val vm = vm(handle = handle); advanceUntilIdle()
        assertEquals("핸들 값", vm.content().form.nameKo)
    }

    @Test fun `삭제하고 나가기 — 임시 저장 지움`() = runTest(dispatcher) {
        val drafts = MemDrafts(); val vm = vm(drafts = drafts); advanceUntilIdle()
        vm.setShopUrl("https://new.com")
        assertTrue(drafts.map.isNotEmpty())
        vm.discardDraft()
        assertTrue(drafts.map.isEmpty())
    }

    // === 사진 ===
    @Test fun `로고 · 배너 — 올리는 중엔 저장 꺼짐 · 실패하면 다시 올리기 · 빼기`() = runTest(dispatcher) {
        uploadFails = setOf("content://m/b1")
        val vm = vm(); advanceUntilIdle()
        vm.pickBanner("content://m/b1")
        assertEquals(ShopManagePhoto.State.UPLOADING, vm.content().form.banner?.state)
        assertFalse(vm.content().canSave)
        advanceUntilIdle()
        assertEquals(ShopManagePhoto.State.FAILED, vm.content().form.banner?.state)
        uploadFails = emptySet()
        vm.retryBanner(); advanceUntilIdle()
        assertEquals("/api/uploads/view?key=b1", vm.content().form.banner?.url)
        assertTrue(vm.content().canSave)
        vm.removeLogo()
        assertNull(vm.content().form.logo)
    }

    @Test fun `올리는 사이 다른 사진으로 바꾸면 앞 결과는 버린다`() = runTest(dispatcher) {
        val vm = vm(); advanceUntilIdle()
        vm.pickLogo("content://m/old")
        advanceTimeBy(100)
        vm.pickLogo("content://m/new")
        advanceUntilIdle()
        assertEquals("/api/uploads/view?key=new", vm.content().form.logo?.url)
    }

    // === 저장 ===
    @Test fun `저장 — 보낸 값 · 서버 값으로 보여 줌 · 임시 저장 지움 · 바뀜 결과`() = runTest(dispatcher) {
        val repo = Repo(); val drafts = MemDrafts()
        val vm = vm(repo, drafts); advanceUntilIdle()
        vm.removeLogo()
        vm.setInstagram("https://www.instagram.com/new.id/")
        vm.setNameKo("  ")
        val events = mutableListOf<ShopBrandProfileEvent>()
        val job = launch { vm.events.toList(events) }
        vm.submit(); advanceUntilIdle()
        val sent = repo.saves.single()
        assertNull(sent.logoUrl)
        assertNull(sent.nameKo)
        assertEquals("new.id", sent.instagram)
        assertEquals("https://adagio.com", sent.shopUrl)
        val c = vm.content()
        assertFalse(c.saving); assertFalse(c.dirty)
        assertEquals("new.id", c.form.instagram)
        assertTrue(drafts.map.isEmpty())
        assertEquals(ShopBrandProfileEvent.Saved(1), events.last())
        job.cancel()
    }

    @Test fun `두 번 눌러도 한 번만 보낸다 · 저장 중엔 못 고친다`() = runTest(dispatcher) {
        val repo = Repo().apply { saveGate = CompletableDeferred() }
        val vm = vm(repo); advanceUntilIdle()
        vm.setStory("새 소개")
        vm.submit(); advanceTimeBy(10)
        assertTrue(vm.content().saving)
        assertFalse(vm.content().canSave)
        vm.submit()
        vm.setStory("또 고침")
        assertEquals("새 소개", vm.content().form.story)
        repo.saveGate!!.complete(Unit); advanceUntilIdle()
        assertEquals(1, repo.saves.size)
    }

    @Test fun `앱 검사 오류 — 칸 오류 · 첫 오류 칸으로 스크롤 · 저장소는 부르지 않음`() = runTest(dispatcher) {
        val repo = Repo(); val vm = vm(repo); advanceUntilIdle()
        vm.setShopUrl("www.example.com")
        vm.setInstagram("한글")
        val events = mutableListOf<ShopBrandProfileEvent>()
        val job = launch { vm.events.toList(events) }
        vm.submit(); advanceUntilIdle()
        assertEquals(setOf(ShopBrandProfileField.SHOP_URL, ShopBrandProfileField.INSTAGRAM), vm.content().errors.keys)
        assertEquals(ShopBrandProfileEvent.ScrollTo(ShopBrandProfileField.SHOP_URL), events.last())
        assertTrue(repo.saves.isEmpty())
        // 고친 칸의 오류는 지운다.
        vm.setShopUrl("https://ok.com")
        assertEquals(setOf(ShopBrandProfileField.INSTAGRAM), vm.content().errors.keys)
        job.cancel()
    }

    @Test fun `서버 400 — 그 칸 아래 서버 문구`() = runTest(dispatcher) {
        val repo = Repo().apply { saveResult = ShopBrandProfileSaveResult.Invalid("shopUrl", "주소를 확인해 주세요") }
        val vm = vm(repo); advanceUntilIdle()
        vm.setShopUrl("https://bad.example.com")
        vm.submit(); advanceUntilIdle()
        val err = vm.content().errors[ShopBrandProfileField.SHOP_URL]!!
        assertEquals(ShopBrandProfileError.SERVER, err.kind)
        assertEquals("주소를 확인해 주세요", err.serverMessage)
        assertFalse(vm.content().saving)
        assertTrue(vm.content().dirty)
    }

    @Test fun `임시 저장 JSON — 다 올린 사진만 남긴다`() {
        val f = ShopBrandProfileForm(brandId = 3, name = "N", nameKo = "가", story = "a\nb",
            logo = ShopManagePhoto("l", url = "/u/l"), banner = ShopManagePhoto("b", localUri = "content://x", state = ShopManagePhoto.State.UPLOADING),
            shopUrl = "https://a.com", instagram = "@id")
        val back = ShopBrandProfileFormRules.fromJson(ShopBrandProfileFormRules.toJson(f))!!
        assertEquals(3L, back.brandId)
        assertEquals("a\nb", back.story)
        assertEquals("/u/l", back.logo?.url)
        assertNull(back.banner)
        assertEquals("@id", back.instagram)
        assertNull(ShopBrandProfileFormRules.fromJson("깨진 값"))
    }
}
