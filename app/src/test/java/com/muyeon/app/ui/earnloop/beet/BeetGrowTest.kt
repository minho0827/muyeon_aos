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
    private fun bag(vararg s: Pair<String, Int>) = BeetSnacks(s.sumOf { it.second }, s.map { BeetSnack(it.first, it.first, it.second, if (it.first == "cake") 7 else 1) })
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
        val orders = mutableListOf<String?>()
        override suspend fun beetAct(action: String, snack: String?, order: String?) = act.also { sent += "$action:$snack"; orders += order }
        override suspend fun beetEvolve(to: String) = evolved.also { sent += "evolve:$to" }
        override suspend fun beetName(name: String) = named.also { sent += "name:$name" }
        override suspend fun beetLearn(have: Int) = learned.also { sent += "learn:$have" }
        override suspend fun beetDex() = dex.also { sent += "dex" }
        var buys = mutableListOf<Result<BeetBuyResult>>()
        override suspend fun beetBuy(packId: Int, price: Long, order: String) = (if (buys.size > 1) buys.removeAt(0) else buys.first()).also { sent += "buy:$packId:$price"; orders += order }
        var invites: Result<SnackInvites?> = Result.success(null)
        override suspend fun snackInvites() = invites.also { sent += "invites" }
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
        assertTrue("못 바꾸는 날에도 간식은 줄 수 있다", BeetSnackSlot.of(beet(week, 7, harvest = false), week) is BeetSnackSlot.Give)
    }

    @Test fun 간식_버튼() {
        val slot = { s: BeetSnacks?, fed: Boolean -> grow(3, snacks = s).let { BeetSnackSlot.of(beet(it, fed = fed), it) } }
        assertEquals(BeetSnackSlot.Give(BeetText(R.string.beet_grow_snack_count, 5)), slot(bag("jelly" to 3, "cake" to 2), false))
        assertEquals("오늘 줬어도 또 준다", BeetSnackSlot.Give(BeetText(R.string.beet_grow_snack_count, 1)), slot(bag("jelly" to 1), true)); assertEquals(BeetSnackSlot.Shop, slot(bag(), false))
        assertEquals("간식 표가 없으면 하루 한 번", BeetSnackSlot.Give(BeetText(R.string.beet_grow_snack)), slot(null, false)); assertEquals(BeetSnackSlot.Shop, slot(null, true))
    }

    @Test fun 이름은_보이는_글자로_여섯까지() {
        assertEquals("가나다라마바", BeetNames.limit("가나다라마바사")); assertEquals("몽글이", BeetNames.limit("몽<글>\"이&"))
        assertEquals("e\u0301e\u0301e\u0301e\u0301e\u0301e\u0301", BeetNames.limit("e\u0301".repeat(7))); assertEquals("", BeetNames.limit(""))
    }

    // ── 감정 고르기 ──
    @Test fun 배운_감정만_나온다() {
        val all = names.toSet()
        assertEquals(BeetAct.FEED, BeetMood.pick(BeetMood.Cue.SNACK, emptySet())); assertEquals(BeetAct.JOY, BeetMood.pick(BeetMood.Cue.SNACK, all))
        assertEquals(BeetAct.FLUTTER, BeetMood.pick(BeetMood.Cue.SNACK, all, oneLeft = true)); assertEquals(BeetAct.JOY, BeetMood.pick(BeetMood.Cue.SNACK, setOf("JOY"), oneLeft = true))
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

    // ── 간식 · 하트 ──
    @Test fun 간식은_두_번_눌러도_한_번_끝나면_또_준다() = runTest(dispatcher) {
        val r = room(beet(grow(3), fed = true)); r.serve(beet(grow(3, 2, snacks = bag("jelly" to 2)), 4, fed = true))
        r.vm.beetGrow.snack(); r.vm.beetGrow.snack(); advanceUntilIdle(); assertEquals(listOf("nutrient:jelly"), r.earn.sent); assertEquals(BeetAct.FEED, r.state.beetAnim?.act); assertNull(r.state.beetBusy)
        r.vm.beetGrow.snack(); advanceUntilIdle(); assertEquals(2, r.earn.sent.size); assertEquals("누를 때마다 다른 번호", 2, r.earn.orders.toSet().size)
        assertTrue(r.earn.orders.all { Regex("^[A-Za-z0-9-]{8,40}$").matches(it.orEmpty()) })
    }

    @Test fun 답을_못_들으면_같은_번호로_다시_보내고_이미_들어갔으면_준_것으로_본다() = runTest(dispatcher) {
        val earn = Earn().apply { act = Result.failure(java.io.IOException("끊김")) }
        val r = room(beet(grow(3, snacks = bag("jelly" to 1))), earn); r.vm.beetGrow.snack(); advanceUntilIdle(); assertNull(r.state.beetAnim); assertEquals(1, r.said.size)
        for (late in listOf("already", "no_snack")) {
            earn.act = Result.failure(java.io.IOException("끊김")); if (late == "no_snack") { r.vm.beetGrow.snack(); advanceUntilIdle() }
            earn.act = Result.success(BeetActResult(late, null, null, null, false, 0, null)); val before = r.said.size; r.vm.beetGrow.snack(); advanceUntilIdle()
            assertEquals(earn.orders[earn.orders.size - 2], earn.orders.last()); assertEquals("jelly", r.state.beetAnim?.snack); assertEquals("없다고 말하지 않는다", before, r.said.size)
        }
        earn.act = Result.failure(com.muyeon.app.ui.common.ApiMessageError("x", 400)); r.vm.beetGrow.snack(); advanceUntilIdle(); r.vm.beetGrow.snack(); advanceUntilIdle()
        assertNotEquals("서버가 거절한 것은 새 번호로", earn.orders[earn.orders.size - 2], earn.orders.last())
    }

    @Test fun 하트_케이크는_한_번에_일곱_칸이고_넘치지_않는다() = runTest(dispatcher) {
        val earn = Earn().apply { act = Result.success(BeetActResult("ok", null, 7, 0, true, 0, null)) }
        val r = room(beet(grow(3, 15, 20, snacks = bag("cake" to 1))), earn); r.serve(beet(grow(3), 7)); var seen: BenefitBeet? = null
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { r.vm.state.collect { s -> if (s.beetAnim != null && seen == null) seen = (s.content as PointsUiState.Content).data.beet } }
        r.vm.beetGrow.snack(); advanceUntilIdle()
        assertEquals(7, seen!!.cells); assertEquals(20, seen!!.growth!!.waters); assertEquals(0, seen!!.growth!!.snacks!!.total)
    }

    @Test fun 하트가_꽉_차도_못_바꾸는_날이면_간식을_주고_물은_없다() = runTest(dispatcher) {
        val r = room(beet(grow(3, block = BeetHarvestBlock.WEEK), 7)); r.vm.beet("harvest"); r.vm.beet("water"); r.vm.beetGrow.snack(); advanceUntilIdle(); assertEquals(listOf("nutrient:jelly"), r.earn.sent)
        val full = room(beet(grow(3), 7)); full.vm.beet("nutrient", "jelly"); advanceUntilIdle(); assertEquals("바꿀 수 있으면 먼저 바꾼다", emptyList<String>(), full.earn.sent)
        val old = room(beet(null, 3)); old.vm.beet("water"); advanceUntilIdle(); assertEquals("예전 카드는 그대로", listOf("water:null"), old.earn.sent)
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

    // ── 포인트로 간식 사기 ──
    private val pack = BeetPack(2, "star", "별사탕", 5, 450)
    private class Shop(val vm: BeetStoreViewModel, val earn: Earn, val events: List<BeetStoreEvent>) { val ui get() = vm.state.value; val said get() = events.filterIsInstance<BeetStoreEvent.Say>().map { it.res } }
    private fun TestScope.shop(buys: List<Result<BeetBuyResult>>): Shop {
        val earn = Earn().apply { this.buys = buys.toMutableList(); stores = mutableListOf(Result.success(BeetStore(bag("jelly" to 1), listOf(good()), listOf(pack)))) }
        val vm = BeetStoreViewModel(earn, FakeBenefitsRepo()) { ApiResult.Success("u") }; val events = mutableListOf<BeetStoreEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.collect { events += it } }; advanceUntilIdle()
        return Shop(vm, earn, events)
    }
    private fun bought(status: String = "ok") = Result.success(BeetBuyResult(status, null, 790))

    @Test fun 간식_사기는_두_번_눌러도_한_번() = runTest(dispatcher) {
        val s = shop(listOf(bought())); assertEquals(1240L, s.ui.balance); s.vm.buy(pack); s.vm.pay(); s.vm.pay(); s.vm.closeBuy(); assertNotNull("보내는 동안은 닫히지 않는다", s.ui.buying); advanceUntilIdle()
        assertEquals(1, s.earn.sent.count { it == "buy:2:450" }); assertNull(s.ui.buying); assertFalse(s.ui.paying); assertEquals(listOf(R.string.beet_store_bought), s.said); assertEquals("다시 받는다", 2, s.earn.sent.count { it == "store" })
        s.vm.buy(pack); s.vm.pay(); advanceUntilIdle(); assertEquals("또 사면 새 주문", 2, s.earn.orders.toSet().size)
    }

    @Test fun 간식_사기_답을_못_들으면_시트가_남고_같은_주문으로_다시() = runTest(dispatcher) {
        val s = shop(listOf(Result.failure(java.io.IOException()), bought("changed"), bought())); s.vm.buy(pack); s.vm.pay(); advanceUntilIdle()
        assertEquals(pack, s.ui.buying); assertFalse(s.ui.paying); assertEquals(R.string.beet_store_buy_failed, s.said.last())
        s.vm.pay(); advanceUntilIdle(); assertNull(s.ui.buying); assertEquals(R.string.beet_store_changed, s.said.last())
        s.vm.buy(pack.copy(price = 500)); s.vm.pay(); advanceUntilIdle(); assertEquals("값이 바뀌어도 답을 못 들은 주문은 같은 번호", 1, s.earn.orders.toSet().size); assertEquals("buy:2:500", s.earn.sent.last { it.startsWith("buy") })
    }

    @Test fun 간식_사기_포인트가_모자라면_모으고_와서_이어_산다() = runTest(dispatcher) {
        val short = PointShortage("BEET_SNACK", 450, 50, 400, emptyList())
        val s = shop(listOf(Result.failure(com.muyeon.app.ui.common.ApiMessageError("부족", 402, "POINT_INSUFFICIENT", shortage = short)), bought())); s.vm.buy(pack); s.vm.pay(); advanceUntilIdle()
        assertNull(s.ui.buying); assertEquals(short, (s.events.single() as BeetStoreEvent.Short).shortage)
        s.vm.continueBuying(); advanceUntilIdle(); assertEquals(pack, s.ui.buying); s.vm.pay(); advanceUntilIdle(); assertEquals(R.string.beet_store_bought, s.said.last()); assertEquals("모자란 주문은 끝난 것", 2, s.earn.orders.toSet().size)
        s.vm.continueBuying(); advanceUntilIdle(); assertNull(s.ui.buying)
    }

    @Test fun 간식_사기가_닫혔으면_알려_주고_다시_받는다() = runTest(dispatcher) {
        for (r in listOf(bought("closed"), Result.failure(com.muyeon.app.ui.common.ApiMessageError("x", 404)))) { val s = shop(listOf(r)); s.vm.buy(pack); s.vm.pay(); advanceUntilIdle(); assertNull(s.ui.buying); assertEquals(listOf(R.string.beet_store_closed), s.said); assertEquals(2, s.earn.sent.count { it == "store" }) }
    }

    @Test fun 하트_케이크는_시트_없이_초대_화면으로() = runTest(dispatcher) {
        val s = shop(listOf(bought())); s.vm.join(good().copy(code = "cake", how = BeetGood.How.FRIENDS)); advanceUntilIdle(); assertEquals(listOf<BeetStoreEvent>(BeetStoreEvent.Invite), s.events); assertNull(s.ui.joining)
        s.vm.onResumed(); advanceUntilIdle(); assertEquals("돌아오면 다시 받는다", 2, s.earn.sent.count { it == "store" })
    }

    // ── 간식 친구 초대 ──
    @Test fun 간식_초대_상태() = runTest(dispatcher) {
        val body = """{"active":true,"code":"AB3DEF","link":"https://muyeon.co.kr/snack/AB3DEF","snack":{"code":"cake","name":"하트 케이크","power":7},"every":2,"count":3,"cakes":1,"towardNext":1,"monthCount":3,"monthMax":10,"friends":[{"name":"봄이","joinedAt":"2026-12-20T16:00:00.000Z","state":"done"},{"name":"","joinedAt":null,"state":"new"}]}"""
        val d = SnackInvites.parse(body)!!; assertEquals(7, d.snack.power); assertEquals(listOf(SnackInvites.State.DONE, SnackInvites.State.EXCLUDED), d.friends.map { it.state }); assertNull(SnackInvites.parse("""{"active":false,"link":"x","snack":null}"""))
        assertEquals("한국 날짜", java.time.LocalDate.of(2026, 12, 21), com.muyeon.app.ui.earnloop.beet.invite.joinedDay(d.friends[0].joinedAt)); assertNull(com.muyeon.app.ui.earnloop.beet.invite.joinedDay("x"))
        val earn = Earn().apply { invites = Result.failure(IllegalStateException("x")) }; val vm = com.muyeon.app.ui.earnloop.beet.invite.SnackInviteViewModel(earn); advanceUntilIdle(); assertTrue(vm.state.value.content is PointsUiState.Error); assertNull(vm.state.value.link)
        earn.invites = Result.success(d); vm.load(); advanceUntilIdle(); assertEquals(d.link, vm.state.value.link)
        earn.invites = Result.failure(IllegalStateException("x")); vm.onResumed(); vm.onShared(); vm.onResumed(); advanceUntilIdle(); assertEquals("공유하고 온 뒤 한 번만", 3, earn.sent.size); assertTrue("실패해도 보던 화면 그대로", vm.state.value.content is PointsUiState.Content)
        earn.invites = Result.success(d.copy(active = false)); vm.refresh(); vm.refresh(); advanceUntilIdle(); assertNull("쉬는 동안에는 공유하지 않는다", vm.state.value.link); assertEquals(4, earn.sent.size)
        earn.invites = Result.success(null); vm.refresh(); advanceUntilIdle(); assertEquals(PointsUiState.Empty, vm.state.value.content)
    }

    @Test fun 서버_글을_그대로_읽는다() {
        val s = BeetStore.parse("""{"snacks":{"total":1,"items":[{"code":"jelly","name":"물방울 젤리","count":1}]},"goods":[{"code":"pudding","name":"꿀 푸딩","amount":5,"event":"e","appName":"카카오톡","action":"추가하기","often":"한 번","how":"PROOF","missionCode":"sns_kakao","state":"rejected"},{"code":"x","how":"NEW"},{"code":"y","how":"EACH"}]}"""); assertTrue("묶음이 없으면 빈 목록", s.packs.isEmpty()); assertEquals("하트 수가 없으면 하나", 1, s.goods[0].power)
        assertEquals(1, s.goods.size); assertEquals(BeetGood.State.REJECTED, s.goods[0].state); assertEquals("물방울 젤리", s.snacks.items[0].name)
        val d = BeetDex.parse("""{"items":[{"stage":1,"code":"EGG","path":null,"name":"알 비트"},{"stage":2,"code":null,"path":null,"name":null}],"have":1,"total":5}"""); assertNull(d.items[0].form?.path); assertNull(d.items[1].form)
        assertEquals("좋아요 🤍", BeetLearnResult.parse("""{"status":"ok","emotion":{"code":"JOY","name":"기쁨","hint":"h","line":"좋아요 🤍"}}""").line)
    }
}
