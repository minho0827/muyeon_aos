package com.muyeon.app.ui.earnloop.beet

import androidx.lifecycle.SavedStateHandle
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.BenefitsAccess
import com.muyeon.app.ui.benefits.BenefitsEvent
import com.muyeon.app.ui.benefits.BenefitsToast
import com.muyeon.app.ui.benefits.BenefitsViewModel
import com.muyeon.app.ui.benefits.FakeBenefitsRepo
import com.muyeon.app.ui.benefits.FakePointsRepo
import com.muyeon.app.ui.benefits.FakeTokens
import com.muyeon.app.ui.benefits.ProofImageUploader
import com.muyeon.app.ui.benefits.RewardAnchor
import com.muyeon.app.ui.earnloop.*
import com.muyeon.app.ui.earnloop.beet.grow.*
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetAct
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetMood
import com.muyeon.app.ui.earnloop.beet.grow.store.BeetStoreEvent
import com.muyeon.app.ui.earnloop.beet.grow.store.BeetStoreViewModel
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.points.*
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/** 비트 키우기의 상태 — 단계마다 보이는 글과 버튼, 두 번 누르기, 실패했을 때, 감정 고르기, 스토어. */
@OptIn(ExperimentalCoroutinesApi::class)
class BeetGrowTest {
    private val dispatcher = StandardTestDispatcher()
    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    // ── 재료 ──
    private fun form(stage: Int, path: String? = if (stage > 2) "SKY" else null) = BeetForm(listOf("EGG", "DROP", "${path}_BEAT", "${path}_MATE", "${path}_MASTER")[stage - 1], stage, path, "스카이 $stage")
    private fun choice(path: String, stage: Int = 3) = form(stage, path).let { BeetChoice(it.code, path, null, it) }
    private val names = listOf("JOY", "GLAD", "SHY", "PROUD", "FLUTTER", "SLEEPY", "EXCITED", "LOVE")
    private fun feelings(n: Int, can: Boolean = false) = BeetEmotions(n, 8, names.take(n).map { BeetEmotion(it, it, "$it 때 나와요") }, can)
    private fun grow(stage: Int, waters: Int = 1, need: Int = 5, choices: List<BeetChoice> = emptyList(), emotions: BeetEmotions? = null, snacks: BeetSnacks? = bag("jelly" to 3), block: BeetHarvestBlock? = null, name: String? = null) =
        BeetGrowth(form(stage), name, waters, need, choices.isNotEmpty(), choices, emotions, "봄이", stage, 5, snacks, block)
    private fun bag(vararg s: Pair<String, Int>) = BeetSnacks(s.sumOf { it.second }, s.map { BeetSnack(it.first, it.first, it.second) })
    private fun beet(g: BeetGrowth?, cells: Int = 3, watered: Boolean = false, fed: Boolean = false, harvest: Boolean = cells >= 7) =
        BenefitBeet(cells, 7, 0, 0, watered, fed, true, harvest, 300, 0, 2, emptyList(), null, g)

    @Test fun `알은 절반을 채우면 금이 간다`() {
        for ((w, need, whole) in listOf(Triple(0, 3, true), Triple(1, 3, true), Triple(2, 3, false), Triple(3, 3, false), Triple(1, 4, true), Triple(2, 4, false), Triple(0, 0, false)))
            assertEquals("$w/$need", if (whole) BeetLook.EGG_WHOLE else BeetLook.EGG, BeetLook.of(grow(1, w, need)))
        assertEquals(BeetLook.DROP, BeetLook.of(grow(2, 0, 5))); assertEquals("깨우기 장면", BeetLook.EGG, BeetLook.of(form(1))); assertEquals("도감", BeetLook.EGG_WHOLE, BeetLook.first(form(1)))
    }

    private class Earn : EarnLoopRepository by NoEarnLoop {
        val sent = mutableListOf<String>()
        var act = Result.success(BeetActResult("ok", 4, 7, 0, false, 0, null))
        var evolved = Result.success(BeetGrowResult("ok", null))
        var named = Result.success(BeetNameResult("ok", "몽글이", null))
        var learned = Result.success(BeetLearnResult("ok", BeetEmotion("JOY", "기쁨", "물을 줄 때"), "좋아요"))
        var dex = Result.success(BeetDex(emptyList(), 1, 5))
        var stores = mutableListOf<Result<BeetStore>>()
        override suspend fun beetAct(action: String, snack: String?) = act.also { sent += "$action:$snack" }
        override suspend fun beetEvolve(to: String) = evolved.also { sent += "evolve:$to" }
        override suspend fun beetName(name: String) = named.also { sent += "name:$name" }
        override suspend fun beetLearn(have: Int) = learned.also { sent += "learn:$have" }
        override suspend fun beetDex() = dex.also { sent += "dex" }
        override suspend fun beetStore() = (if (stores.size > 1) stores.removeAt(0) else stores.first()).also { sent += "store" }
    }

    private class Room(val vm: BenefitsViewModel, val repo: FakeBenefitsRepo, val earn: Earn, val events: List<BenefitsEvent>) {
        val state get() = vm.state.value
        val said get() = events.filterIsInstance<BenefitsEvent.Toast>().map { it.toast }
        fun serve(b: BenefitBeet) { repo.info = ApiResult.Success(BenefitsInfo(balance = 1000, beet = b)) }
    }
    private fun TestScope.room(b: BenefitBeet, earn: Earn = Earn(), memory: BeetMemory = BeetMemory.Brief(), at: LocalDateTime = LocalDateTime.of(2026, 12, 25, 14, 0), attendance: BenefitAttendance? = null): Room {
        val repo = FakeBenefitsRepo().apply { info = ApiResult.Success(BenefitsInfo(balance = 1000, beet = b, attendance = attendance)) }
        val vm = BenefitsViewModel(SavedStateHandle(), repo, BenefitsAccess(FakePointsRepo(), repo, FakeTokens()), ProofImageUploader { ApiResult.Success("u") }, earn, flowOf("MEMBER"), memory)
        vm.beetGrow.clock = { at }
        val events = mutableListOf<BenefitsEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.collect { events += it } }
        advanceUntilIdle()
        return Room(vm, repo, earn, events)
    }

    // ── 카드 글 ──
    @Test fun 단계마다_글과_큰_버튼() {
        val sub = { g: BeetGrowth -> BeetCare.sub(g) }
        assertEquals(BeetText(R.string.beet_grow_sub_egg), sub(grow(1)))
        assertEquals(BeetText(R.string.beet_grow_sub_drop, 4), sub(grow(2)))
        assertEquals(BeetText(R.string.beet_grow_sub_grow, 4), sub(grow(3)))
        assertEquals(BeetText(R.string.beet_grow_sub_feel, 4), sub(grow(5, emotions = feelings(3))))
        assertEquals(BeetText(R.string.beet_grow_ready_feel), sub(grow(5, 5, 5, emotions = feelings(3, true))))
        assertEquals(BeetText(R.string.beet_grow_all_feel), sub(grow(5, 0, 0, emotions = feelings(8))))
        val buttons = listOf(R.string.beet_grow_btn_egg, R.string.beet_grow_btn_drop, R.string.beet_grow_btn_mate, R.string.beet_grow_btn_master)
        for (stage in 1..4) { assertFalse(BeetCare.canGrow(grow(stage))); val g = grow(stage, choices = listOf(choice("SKY", stage + 1))); assertTrue(BeetCare.canGrow(g)); assertEquals(buttons[stage - 1], BeetCare.growButton(g)) }
        assertFalse("감정을 다 배우면 큰 버튼이 없다", BeetCare.canGrow(grow(5, 0, 0, emotions = feelings(8))))
    }

    @Test fun 하트가_다_찬_세_경우() {
        val open = grow(3); val week = grow(3, block = BeetHarvestBlock.WEEK); val month = grow(3, block = BeetHarvestBlock.MONTH)
        assertTrue(BeetCare.canHarvest(beet(open, 7), open)); assertFalse(BeetCare.canHarvest(beet(week, 7, harvest = false), week)); assertFalse("이번 달 한도여도 막는다", BeetCare.canHarvest(beet(month, 7), month))
        assertEquals(R.string.beet_grow_heart_full, BeetCare.heartNote(beet(open, 7), open).res); assertEquals(R.string.beet_grow_heart_week, BeetCare.heartNote(beet(week, 7), week).res)
        assertEquals(R.string.beet_grow_heart_month, BeetCare.heartNote(beet(month, 7), month).res); assertEquals(BeetText(R.string.beet_grow_heart_left, 4), BeetCare.heartNote(beet(open), open))
        assertTrue("꽉 차도 물은 줄 수 있다", BeetCare.canWater(beet(week, 7)))
        assertFalse("간식은 못 준다", BeetSnackSlot.of(beet(week, 7), week).enabled)
    }

    @Test fun 간식_버튼() {
        val slot = { s: BeetSnacks?, fed: Boolean -> grow(3, snacks = s).let { BeetSnackSlot.of(beet(it, fed = fed), it) } }
        assertEquals(BeetText(R.string.beet_grow_snack_count, 5), slot(bag("jelly" to 3, "cake" to 2), false).text)
        assertEquals(BeetSnackSlot.Shop, slot(bag(), false)); assertEquals(BeetSnackSlot.Done, slot(bag("jelly" to 1), true)); assertEquals(R.string.beet_grow_snack, slot(null, false).text.res)
    }

    @Test fun 이름은_보이는_글자로_여섯까지() {
        assertEquals("가나다라마바", BeetNames.limit("가나다라마바사")); assertEquals("몽글이", BeetNames.limit("몽<글>\"이&"))
        assertEquals("e\u0301e\u0301e\u0301e\u0301e\u0301e\u0301", BeetNames.limit("e\u0301".repeat(7))); assertEquals("", BeetNames.limit(""))
    }

    // ── 감정 고르기 ──
    @Test fun 배운_감정만_나온다() {
        val all = names.toSet()
        assertEquals(BeetAct.FEED, BeetMood.pick(BeetMood.Cue.WATER, emptySet())); assertEquals(BeetAct.JOY, BeetMood.pick(BeetMood.Cue.SNACK, all))
        assertEquals(BeetAct.FLUTTER, BeetMood.pick(BeetMood.Cue.WATER, all, oneLeft = true)); assertEquals(BeetAct.JOY, BeetMood.pick(BeetMood.Cue.WATER, setOf("JOY"), oneLeft = true))
        assertEquals(BeetAct.PET, BeetMood.pick(BeetMood.Cue.STROKE, emptySet())); assertEquals(BeetAct.SHY, BeetMood.pick(BeetMood.Cue.STROKE, all)); assertEquals(BeetAct.PROUD, BeetMood.pick(BeetMood.Cue.HARVEST, all))
        val e = { hour: Int, day: Boolean, week: Boolean, love: Boolean -> BeetMood.enter(BeetMood.Entry(hour, day, week, true, love), all) }
        assertEquals(BeetAct.GLAD, e(23, true, true, true)); assertEquals(BeetAct.EXCITED, e(23, false, true, true)); assertEquals(BeetAct.LOVE, e(23, false, false, true)); assertEquals(BeetAct.SLEEPY, e(23, false, false, false)); assertEquals(BeetAct.SLEEPY, e(5, false, false, false))
        assertNull(e(6, false, false, false)); assertNull(BeetMood.enter(BeetMood.Entry(23, true, true, false, true), emptySet()))
    }

    @Test fun 하루_만에_다시_오면_반가워하고_같은_날에는_다시_하지_않는다() = runTest(dispatcher) {
        val memory = BeetMemory.Brief("2026-12-24"); val b = beet(grow(5, emotions = feelings(8)))
        assertEquals(BeetAct.GLAD, room(b, memory = memory).state.beetAnim?.act); assertEquals("2026-12-25", memory.metDay)
        assertNull(room(b, memory = memory).state.beetAnim)
    }

    // ── 물 · 간식 · 하트 ──
    @Test fun 물은_두_번_눌러도_한_번() = runTest(dispatcher) {
        val r = room(beet(grow(3)))
        r.serve(beet(grow(3, 2), 4, watered = true))
        r.vm.beet("water"); r.vm.beet("water"); r.vm.beetGrow.snack(); advanceUntilIdle()
        assertEquals(listOf("water:null"), r.earn.sent); assertEquals(BeetAct.FEED, r.state.beetAnim?.act); assertNull(r.state.beetBusy)
    }

    @Test fun 하트가_꽉_차도_물은_주고_예전_카드에서는_막힌다() = runTest(dispatcher) {
        val r = room(beet(grow(3, block = BeetHarvestBlock.WEEK), 7)); r.vm.beet("harvest"); r.vm.beet("nutrient", "jelly"); r.vm.beet("water"); advanceUntilIdle(); assertEquals(listOf("water:null"), r.earn.sent)
        val old = room(beet(null, 7)); old.vm.beet("water"); advanceUntilIdle(); assertEquals(emptyList<String>(), old.earn.sent)
    }

    @Test fun 간식은_한_가지면_바로_두_가지면_고르고_없으면_스토어로() = runTest(dispatcher) {
        val one = room(beet(grow(3))); one.vm.beetGrow.snack(); advanceUntilIdle(); assertEquals(listOf("nutrient:jelly"), one.earn.sent); assertEquals("jelly", one.state.beetAnim?.snack)
        val two = room(beet(grow(3, snacks = bag("jelly" to 1, "cake" to 1)))); two.vm.beetGrow.snack(); assertTrue(two.state.beetGrow.feeding)
        two.vm.beetGrow.give("cake"); two.vm.beetGrow.give("cake"); advanceUntilIdle(); assertFalse(two.state.beetGrow.feeding); assertEquals(listOf("nutrient:cake"), two.earn.sent)
        val none = room(beet(grow(3, snacks = bag()))); none.vm.beetGrow.snack(); advanceUntilIdle(); assertTrue(BenefitsEvent.OpenBeetStore in none.events); assertEquals(emptyList<String>(), none.earn.sent)
    }

    @Test fun 간식을_주지_못하면_그대로_두고_알려_준다() = runTest(dispatcher) {
        val earn = Earn().apply { act = Result.success(BeetActResult("no_snack", 3, 7, 0, false, 0, null)) }
        val r = room(beet(grow(3)), earn); r.vm.beetGrow.snack(); advanceUntilIdle()
        assertEquals(listOf(BenefitsToast.Res(R.string.beet_grow_no_snack)), r.said); assertNull(r.state.beetAnim); assertNull(r.state.beetBusy)
    }

    @Test fun 하트를_포인트로_바꾸면_하트가_날아간다() = runTest(dispatcher) {
        val earn = Earn().apply { act = Result.success(BeetActResult("ok", 0, 7, 1, false, 300, 1300)) }
        val r = room(beet(grow(5, emotions = feelings(8)), 7), earn); r.serve(beet(grow(5, emotions = feelings(8)), 0)); r.vm.beet("harvest"); advanceUntilIdle()
        assertEquals(RewardAnchor.HEARTS, r.state.reward?.from); assertEquals(BeetAct.PROUD, r.state.beetAnim?.act); assertEquals(1000L, r.state.shownBalance)
        assertEquals(BenefitsToast.Res(R.string.beet_grow_harvested, "300"), r.said.last())
    }

    // ── 자라기 · 이름 · 감정 ──
    @Test fun 길이_여럿이면_고르고_하나면_바로_자란다() = runTest(dispatcher) {
        val earn = Earn().apply { evolved = Result.success(BeetGrowResult("ok", form(3))) }
        val r = room(beet(grow(2, 5, 5, listOf(choice("PEACH"), choice("SKY"), choice("NEW")))), earn); val g = r.vm.beetGrow
        g.grow(); assertEquals("PEACH_BEAT", r.state.beetGrow.picking); g.pick("SKY_BEAT"); g.evolve("SKY_BEAT"); g.evolve("SKY_BEAT"); g.closePick(); advanceUntilIdle()
        assertEquals(listOf("evolve:SKY_BEAT"), earn.sent); val s = r.state.beetGrow.scene as BeetSceneUi.Evolve
        assertNull(r.state.beetGrow.picking); assertNotNull("3단계는 이름 짓기", s.naming); assertFalse(r.state.beetGrow.busy)
        val egg = Earn().apply { evolved = Result.success(BeetGrowResult("ok", form(2))) }
        val e = room(beet(grow(1, 3, 3, listOf(BeetChoice("DROP", "방울 비트", null, form(2))))), egg); e.vm.beetGrow.grow(); advanceUntilIdle()
        assertEquals(listOf("evolve:DROP"), egg.sent); assertNull((e.state.beetGrow.scene as BeetSceneUi.Evolve).naming)
    }

    @Test fun 자라지_못하면_장면_없이_다시_누를_수_있다() = runTest(dispatcher) {
        val earn = Earn().apply { evolved = Result.failure(IllegalStateException("잠시 뒤")) }
        val r = room(beet(grow(3, 7, 7, listOf(choice("SKY", 4)))), earn); r.vm.beetGrow.grow(); advanceUntilIdle()
        assertNull(r.state.beetGrow.scene); assertFalse(r.state.beetGrow.busy); assertEquals(BenefitsToast.Say("잠시 뒤"), r.said.single())
        earn.evolved = Result.success(BeetGrowResult("not_ready", null)); r.vm.beetGrow.grow(); advanceUntilIdle(); assertNull(r.state.beetGrow.scene); assertEquals(BenefitsToast.Res(R.string.beet_grow_retry), r.said.last())
    }

    @Test fun 이름을_저장하지_못해도_쓴_이름은_남는다() = runTest(dispatcher) {
        val earn = Earn().apply { evolved = Result.success(BeetGrowResult("ok", form(3))); named = Result.failure(IllegalStateException("x")) }
        val r = room(beet(grow(2, 5, 5, listOf(choice("SKY")))), earn); val g = r.vm.beetGrow; val naming = { (r.state.beetGrow.scene as? BeetSceneUi.Evolve)?.naming }
        g.grow(); advanceUntilIdle(); g.typeName("몽글이"); g.closeScene(); g.closeScene(); assertTrue(naming()!!.saving); advanceUntilIdle()
        assertEquals(BeetNaming("몽글이", false, BeetNaming.Problem.FAILED), naming()); assertEquals(1, earn.sent.count { it.startsWith("name") })
        earn.named = Result.success(BeetNameResult("bad_word", null, null)); g.closeScene(); advanceUntilIdle(); assertEquals(BeetNaming.Problem.BAD_WORD, naming()?.problem)
        g.typeName("몽글"); assertNull(naming()?.problem); earn.named = Result.success(BeetNameResult("ok", "몽글", null)); g.closeScene(); advanceUntilIdle(); assertNull(r.state.beetGrow.scene)
    }

    @Test fun 이름을_비워_두면_보내지_않는다() = runTest(dispatcher) {
        val earn = Earn().apply { evolved = Result.success(BeetGrowResult("ok", form(3))) }
        val r = room(beet(grow(2, 5, 5, listOf(choice("SKY")))), earn); r.vm.beetGrow.grow(); advanceUntilIdle(); r.vm.beetGrow.typeName("  "); r.vm.beetGrow.closeScene(); advanceUntilIdle()
        assertNull(r.state.beetGrow.scene); assertTrue(earn.sent.none { it.startsWith("name") })
    }

    @Test fun 감정은_본_개수를_보내고_한_번만_배운다() = runTest(dispatcher) {
        val r = room(beet(grow(5, 5, 5, emotions = feelings(3, true)))); r.vm.beetGrow.grow(); r.vm.beetGrow.grow(); advanceUntilIdle()
        assertEquals(listOf("learn:3"), r.earn.sent); assertEquals("좋아요", (r.state.beetGrow.scene as BeetSceneUi.Learn).line)
        r.vm.beetGrow.closeScene(); r.vm.beetGrow.feel("GLAD"); assertEquals(BeetAct.GLAD, r.state.beetAnim?.act); r.vm.beetGrow.feel("LOVE"); assertEquals(BeetAct.GLAD, r.state.beetAnim?.act); advanceUntilIdle(); assertEquals(BenefitsToast.Say("GLAD 때 나와요"), r.said.last())
    }

    @Test fun 도감_실패하면_다시_시도() = runTest(dispatcher) {
        val earn = Earn().apply { dex = Result.failure(IllegalStateException()) }; val r = room(beet(grow(1)), earn)
        r.vm.beetGrow.openDex(); r.vm.beetGrow.openDex(); advanceUntilIdle(); assertEquals(BeetDexUi.Error, r.state.beetGrow.dex); assertEquals(1, earn.sent.size)
        earn.dex = Result.success(BeetDex(emptyList(), 1, 5)); r.vm.beetGrow.retryDex(); advanceUntilIdle(); assertTrue(r.state.beetGrow.dex is BeetDexUi.Content)
    }

    // ── 스토어 ──
    private fun good(state: BeetGood.State = BeetGood.State.OPEN) = BeetGood("pudding", "꿀 푸딩", 5, "채널 추가", "카카오톡", "추가하기", "한 번", BeetGood.How.PROOF, "sns_kakao", state)

    @Test fun 스토어_캡처를_올리면_받은_개수를_알려_준다() = runTest(dispatcher) {
        val earn = Earn().apply { stores = mutableListOf(Result.success(BeetStore(bag("jelly" to 1), listOf(good()))), Result.success(BeetStore(bag("jelly" to 1, "pudding" to 1), listOf(good(BeetGood.State.WAITING))))) }
        val repo = FakeBenefitsRepo(); val vm = BeetStoreViewModel(earn, repo) { ApiResult.Success("u") }; val said = mutableListOf<BeetStoreEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.collect { said += it } }; advanceUntilIdle()
        vm.join(good(BeetGood.State.WAITING)); assertNull(vm.state.value.joining); vm.join(good()); vm.pick("content://1"); vm.upload(); vm.upload(); vm.closeJoin(); assertNotNull("올리는 동안은 닫히지 않는다", vm.state.value.joining); advanceUntilIdle()
        assertEquals(1, repo.proofCalls); assertNull(vm.state.value.joining); (said.single() as BeetStoreEvent.Say).let { assertEquals(R.string.beet_store_got, it.res); assertEquals(listOf("꿀 푸딩", 1), it.args.toList()) }
    }

    @Test fun 스토어_올리기_실패하면_고른_사진이_남고_목록_오류는_다시_시도() = runTest(dispatcher) {
        val earn = Earn().apply { stores = mutableListOf(Result.failure(IllegalStateException("x")), Result.success(BeetStore(bag(), listOf(good(BeetGood.State.REJECTED))))) }
        val vm = BeetStoreViewModel(earn, FakeBenefitsRepo()) { ApiResult.Error(IllegalStateException("x")) }; advanceUntilIdle(); assertTrue(vm.state.value.content is PointsUiState.Error)
        vm.load(); advanceUntilIdle(); vm.join(good(BeetGood.State.REJECTED)); vm.pick("content://1"); vm.upload(); advanceUntilIdle(); assertEquals("content://1", vm.state.value.picked); assertFalse(vm.state.value.uploading)
    }

    @Test fun 서버_글을_그대로_읽는다() {
        val s = BeetStore.parse("""{"snacks":{"total":1,"items":[{"code":"jelly","name":"물방울 젤리","count":1}]},"goods":[{"code":"pudding","name":"꿀 푸딩","amount":5,"event":"e","appName":"카카오톡","action":"추가하기","often":"한 번","how":"PROOF","missionCode":"sns_kakao","state":"rejected"},{"code":"x","how":"NEW"}]}""")
        assertEquals(1, s.goods.size); assertEquals(BeetGood.State.REJECTED, s.goods[0].state); assertEquals("물방울 젤리", s.snacks.items[0].name)
        val d = BeetDex.parse("""{"items":[{"stage":1,"code":"EGG","path":null,"name":"알 비트"},{"stage":2,"code":null,"path":null,"name":null}],"have":1,"total":5}"""); assertNull(d.items[0].form?.path); assertNull(d.items[1].form)
        assertEquals("좋아요 🤍", BeetLearnResult.parse("""{"status":"ok","emotion":{"code":"JOY","name":"기쁨","hint":"h","line":"좋아요 🤍"}}""").line)
    }
}
