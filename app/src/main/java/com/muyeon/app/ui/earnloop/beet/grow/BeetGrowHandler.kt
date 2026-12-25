package com.muyeon.app.ui.earnloop.beet.grow

import androidx.annotation.StringRes
import com.muyeon.app.R
import com.muyeon.app.ui.earnloop.BeetNameResult
import com.muyeon.app.ui.earnloop.EarnLoopRepository
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetAct
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetMood
import com.muyeon.domain.model.points.BeetGrowth
import com.muyeon.domain.model.points.BenefitsInfo
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-25 비트 키우기에서 일어나는 일 — 자라기 · 이름 · 감정 · 도감 · 간식 고르기. 상태는 혜택 화면 하나([Host])에만 둔다.
 *   자랐다 · 배웠다는 서버가 말한 뒤에만 장면을 연다. 보내는 동안(busy)은 다시 눌러도 보내지 않는다.
 */
class BeetGrowHandler internal constructor(private val scope: CoroutineScope, private val earn: EarnLoopRepository, private val memory: BeetMemory, private val host: Host) {
    internal interface Host {
        val info: BenefitsInfo?
        val ui: BeetGrowUi
        /** 간식 · 하트를 보내는 중. */
        val caring: Boolean
        fun update(f: (BeetGrowUi) -> BeetGrowUi)
        fun say(@StringRes res: Int)
        fun say(text: String)
        fun react(act: BeetAct)
        fun feed(snack: String?)
        fun openStore()
        suspend fun reload()
    }

    /** 지금(시험에서 바꾼다). */
    internal var clock: () -> LocalDateTime = { LocalDateTime.now(ZoneId.of("Asia/Seoul")) }
    private var met = false
    private val growth: BeetGrowth? get() = host.info?.beet?.growth

    // ── 자라기 ──

    /** 큰 버튼 — 감정 배우기 · 길 고르기 · 바로 자라기. */
    fun grow() {
        val g = growth ?: return
        val choices = BeetLook.usable(g.choices)
        when {
            !BeetCare.canGrow(g) -> Unit
            BeetCare.canLearn(g) -> learn(g)
            choices.size == 1 -> evolve(choices.first().to)
            else -> host.update { it.copy(picking = it.picking ?: choices.first().to) }
        }
    }
    fun pick(to: String) = host.update { if (it.picking == null || it.busy) it else it.copy(picking = to) }
    fun closePick() = host.update { if (it.busy) it else it.copy(picking = null) }

    fun evolve(to: String) = send { g ->
        earn.beetEvolve(to).onSuccess { r ->
            val next = r.to
            if (r.ok && next != null) open(BeetSceneUi.Evolve(g.form, next, g.owner, BeetNaming().takeIf { next.stage == NAMING_STAGE && g.petName == null }))
            else { host.update { it.copy(picking = null) }; host.say(R.string.beet_grow_retry) }
            host.reload()
        }
    }

    private fun learn(g: BeetGrowth) {
        val have = g.emotions?.have ?: return
        send {
            earn.beetLearn(have).onSuccess { r ->
                val e = r.emotion
                if (r.status == OK && e != null) open(BeetSceneUi.Learn(g.form, e, r.line)) else host.say(R.string.beet_grow_retry_feel)
                host.reload()
            }
        }
    }

    /** 장면을 열고, 화면을 다 덮은 뒤에 카드를 바꾼다 — 자란 모습이 먼저 비치지 않게. */
    private suspend fun open(scene: BeetSceneUi) { host.update { it.copy(picking = null, scene = scene) }; delay(COVER_MS) }

    private fun send(call: suspend (BeetGrowth) -> Result<*>) {
        val g = growth ?: return
        if (host.ui.busy || host.ui.scene != null || host.caring) return
        host.update { it.copy(busy = true) }
        scope.launch {
            call(g).onFailure { e -> e.message?.takeIf { it.isNotBlank() }?.let(host::say) ?: host.say(R.string.beet_grow_retry) }
            host.update { it.copy(busy = false) }
        }
    }

    // ── 이름 ──

    fun typeName(text: String) = naming { if (it.saving) it else it.copy(text = BeetNames.limit(text), problem = null) }

    /** 장면 [확인] — 이름을 썼으면 저장하고, 비워 뒀으면 모습 이름 그대로 닫는다. */
    fun closeScene() {
        val n = (host.ui.scene as? BeetSceneUi.Evolve)?.naming
        when { n == null || n.text.isBlank() -> host.update { it.copy(scene = null) }; !n.saving -> saveName(n.text.trim()) }
    }

    private fun saveName(name: String) {
        naming { it.copy(saving = true, problem = null) }
        scope.launch {
            val problem = earn.beetName(name).fold({ problemOf(it) }, { BeetNaming.Problem.FAILED })
            if (problem != null) naming { it.copy(saving = false, problem = problem) }
            else { host.reload(); host.update { it.copy(scene = null) } }
        }
    }
    private fun problemOf(r: BeetNameResult) = when (r.status) { OK -> null; "bad_word" -> BeetNaming.Problem.BAD_WORD; "too_long" -> BeetNaming.Problem.TOO_LONG; else -> BeetNaming.Problem.FAILED }
    private fun naming(f: (BeetNaming) -> BeetNaming) = host.update { u ->
        val s = u.scene
        if (s is BeetSceneUi.Evolve && s.naming != null) u.copy(scene = s.copy(naming = f(s.naming))) else u
    }

    // ── 간식 ──

    /** 간식 버튼 — 없으면 스토어, 한 가지면 바로, 여러 가지면 고르기. */
    fun snack() {
        val b = host.info?.beet ?: return; val g = b.growth ?: return
        if (BeetSnackSlot.of(b, g) is BeetSnackSlot.Shop) return host.openStore()
        val bag = g.snacks ?: return host.feed(null)
        when (bag.items.size) { 0 -> host.openStore(); 1 -> host.feed(bag.items.first().code); else -> host.update { it.copy(feeding = true) } }
    }
    fun give(code: String) { closeFeed(); host.feed(code) }
    fun closeFeed() = host.update { it.copy(feeding = false) }

    // ── 도감 ──

    fun openDex() {
        if (host.ui.dex != null) return
        host.update { it.copy(dex = BeetDexUi.Loading) }
        scope.launch {
            val r = earn.beetDex()
            host.update { if (it.dex == null) it else it.copy(dex = r.fold({ d -> BeetDexUi.Content(d) }, { BeetDexUi.Error })) }
        }
    }
    fun closeDex() = host.update { it.copy(dex = null) }
    fun retryDex() { closeDex(); openDex() }

    // ── 감정 ──

    /** 배운 감정을 누르면 다시 보여 주고 언제 나오는지 알려 준다. */
    fun feel(code: String) {
        val e = growth?.emotions?.learned?.firstOrNull { it.code == code } ?: return
        BeetAct.ofEmotion(code)?.let(host::react)
        if (e.hint.isNotBlank()) host.say(e.hint)
    }

    /** 처음 보인 순간 한 번 — 반가움 · 신남 · 사랑 · 졸림 가운데 하나. */
    internal fun entered() {
        val info = host.info ?: return; val g = info.beet?.growth ?: return
        if (met) return
        met = true
        val now = clock(); val today = now.toLocalDate().toString(); val last = memory.metDay
        memory.metDay = today
        val entry = BeetMood.Entry(
            hour = now.hour, newDay = last != null && last != today, weekAttended = info.attendance?.let { it.checkedToday && weekDone(it.streak) } == true,
            allLearned = g.emotions != null && g.waterNeed == 0, loveToday = memory.loveDay != today,
        )
        val act = BeetMood.enter(entry, BeetCare.learned(g)) ?: return
        if (act == BeetAct.LOVE) memory.loveDay = today
        scope.launch { delay(COVER_MS); host.react(act) }
    }

    /** 방금 출석했다 — 7일째면 신난다. */
    internal fun attended(streak: Int) {
        val g = growth ?: return
        if (weekDone(streak) && BeetAct.EXCITED.name in BeetCare.learned(g)) host.react(BeetAct.EXCITED)
    }
    private fun weekDone(streak: Int) = streak > 0 && streak % 7 == 0

    private companion object {
        const val OK = "ok"
        const val COVER_MS = 400L
        const val NAMING_STAGE = 3
    }
}
