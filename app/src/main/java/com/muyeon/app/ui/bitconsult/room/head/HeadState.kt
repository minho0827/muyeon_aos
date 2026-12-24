package com.muyeon.app.ui.bitconsult.room.head

import com.muyeon.app.ui.bit.character.BitAct
import com.muyeon.app.ui.bit.character.BitMood
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 머리의 비트와 이름표 — [pops] 가 오를 때마다 폴짝. */
data class HeadState(
    val mood: BitMood = BitMood.IDLE,
    val act: BitAct = BitAct.NONE,
    val label: HeadLabel = HeadLabel.None,
    val pops: Int = 0,
)

/** 이름 아래 한 줄. */
sealed interface HeadLabel {
    /** 쉴 때 — 이름만. */
    data object None : HeadLabel
    /** 첫 화면 — '대화 가능'. */
    data object Ready : HeadLabel
    /** 기다리는 중 — 서버 글(null = '생각 중'). */
    data class Waiting(val status: String?) : HeadLabel
}

/** 상태 글자 → 표정과 몸짓(site/phone.js HEAD). 새 상태 = 줄 하나. */
object HeadRules {
    data class Look(val mood: BitMood, val act: BitAct)

    fun of(status: String?): Look = if (status == null) THINKING else TABLE.firstOrNull { (word, _) -> word in status }?.second ?: OTHER

    private val THINKING = Look(BitMood.THINK, BitAct.THINK)
    private val OTHER = Look(BitMood.WORK, BitAct.TYPE)
    private val TABLE = listOf(
        "생각" to THINKING,
        "입력" to Look(BitMood.IDLE, BitAct.TYPE),
        "확인" to Look(BitMood.WORRY, BitAct.THINK),
        "찾는" to Look(BitMood.FIND, BitAct.FIND),
        "정리" to Look(BitMood.MEMO, BitAct.TYPE),
    )
}

/**
 * 대화 중 머리의 순서 — 보냄 → 0.45초 뒤 상태 글자 + 몸짓 → 답 도착 0.12초 뒤 이름표가 줄고 폴짝 + 답의 표정 4초 → 가만히.
 *   할 일은 늘 하나([job]) — 새 일이 오면 앞의 기다림은 버린다.
 */
class HeadDirector(private val scope: CoroutineScope, private val onChange: (HeadState) -> Unit) {
    private var now = HeadState()
    private var job: Job? = null
    /** 상태 글자를 보이려고 기다리는 중(아직 안 바뀜). */
    private var opening = false
    private var status: String? = null

    /** 가만히 — [ready] 면 첫 화면. */
    fun rest(ready: Boolean) {
        cancel()
        set(now.copy(mood = BitMood.IDLE, act = BitAct.NONE, label = if (ready) HeadLabel.Ready else HeadLabel.None))
    }

    /** [text] 이 없으면 이미 보이던 상태를 그대로 둔다(그림처럼 글자가 없는 칸에서 깜빡이지 않게). */
    fun waiting(text: String?) {
        if (text == null && (opening || now.label is HeadLabel.Waiting)) return
        status = text
        if (opening) return
        if (now.label is HeadLabel.Waiting) { cancel(); showWaiting(); return }
        cancel()
        opening = true
        job = scope.launch { delay(OPEN_MS); opening = false; showWaiting() }
    }

    fun answered(mood: BitMood, pop: Boolean = true) {
        cancel()
        job = scope.launch {
            delay(CLOSE_MS)
            set(HeadState(mood, pops = now.pops + if (pop) 1 else 0))
            if (mood == BitMood.IDLE) return@launch
            delay(MOOD_MS)
            set(now.copy(mood = BitMood.IDLE))
        }
    }

    private fun showWaiting() = HeadRules.of(status).let { set(now.copy(mood = it.mood, act = it.act, label = HeadLabel.Waiting(status))) }

    private fun cancel() { job?.cancel(); opening = false }

    private fun set(next: HeadState) { now = next; onChange(next) }

    companion object {
        const val OPEN_MS = 450L
        const val CLOSE_MS = 120L
        const val MOOD_MS = 4_000L
    }
}
