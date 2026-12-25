package com.muyeon.app.ui.bit

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import kotlin.random.Random

/**
 * ★ 2026-12-15 힌트 칩 뽑기(계약 '인기 가중치') — 순수 Kotlin, Random 주입(시험은 씨앗 고정).
 *   ★ 12-25 먼저 [LEAD_SLOTS] 칸까지는 맞춘 칩(첫 묶음 = front, 새로고침 = 고른 칩의 related) — 웹 pickHintPage 와 같다.
 *   빈자리 [need] 개 중 약 75%(8칸이면 6칸)는 weight 비례 뽑기(중복 없음 · 한 화면에 같은 group 없음),
 *   나머지는 덜 보인 칩 중 무작위(새 칩·낮은 weight 칩도 기회).
 */
class BitHintPicker(private val random: Random = Random.Default) {

    /** 75% 반올림(웹 Math.round 와 같게). */
    fun weightedSlots(need: Int): Int = (need * 3 + 2) / 4

    /**
     * @param exclude 이번에 고르면 안 되는 칩(선택된 칩·화면에 남는 칩·방금 보이던 칩).
     * @param screenGroups 화면에 이미 있는 group.
     * @param shownCounts 지금까지 보여 준 횟수(없으면 0).
     */
    fun pick(
        pool: List<BitHint>,
        need: Int,
        exclude: Set<String>,
        screenGroups: Set<String>,
        shownCounts: Map<String, Int>,
        lead: Set<String> = emptySet(),
    ): List<BitHint> {
        if (need <= 0) return emptyList()
        val candidates = pool.filter { it.id !in exclude }.toMutableList()
        val groups = screenGroups.toMutableSet()
        val chosen = mutableListOf<BitHint>()

        fun take(h: BitHint) {
            chosen += h
            candidates.remove(h)
            h.group?.let(groups::add)
        }
        fun groupOk(h: BitHint) = h.group == null || h.group !in groups

        // 0) 맞춘 칩 — 무리가 겹쳐도 먼저.
        while (chosen.size < minOf(LEAD_SLOTS, need)) {
            weighted(candidates.filter { it.id in lead })?.let(::take) ?: break
        }
        // 1) weight 비례 — group 이 겹치지 않는 후보 안에서. 그런 후보가 없으면 group 조건을 푼다.
        repeat((minOf(weightedSlots(need), chosen.size + candidates.size) - chosen.size).coerceAtLeast(0)) {
            val open = candidates.filter(::groupOk).ifEmpty { candidates }
            weighted(open)?.let(::take)
        }
        // 2) 덜 보인 칩 — 가장 적게 보인 칸에서 무작위(group 겹치지 않는 것 먼저).
        while (chosen.size < need && candidates.isNotEmpty()) {
            val open = candidates.filter(::groupOk).ifEmpty { candidates }
            val least = open.minOf { shownCounts[it.id] ?: 0 }
            val bucket = open.filter { (shownCounts[it.id] ?: 0) == least }
            take(bucket[random.nextInt(bucket.size)])
        }
        return chosen
    }

    private fun weighted(list: List<BitHint>): BitHint? {
        if (list.isEmpty()) return null
        val total = list.sumOf { it.weight.coerceAtLeast(0.0) }
        if (total <= 0.0) return list[random.nextInt(list.size)]
        var r = random.nextDouble() * total
        for (h in list) {
            r -= h.weight.coerceAtLeast(0.0)
            if (r < 0) return h
        }
        return list.last()
    }

    companion object { const val LEAD_SLOTS = 2 }
}

/**
 * ★ 2026-12-15 힌트 칩 덱 — 풀(약 200개)에서 한 번에 [BitHintPool.pageSize] 개.
 *   - 선택된 칩([selectedIds] = 보낼 hintIds)은 맨 앞 고정(주황). [새로고침]은 선택 안 된 자리만 바꾼다(네트워크 없음).
 *   - 보여 준 칩은 [shownLog] 에 쌓는다 → 덜 보인 칩 계산 · 보낼 shownHintIds(중복 없이 최대 300).
 *   - 칸에서 문장을 직접 지우면 선택 해제([syncWithText]).
 *   상태는 문자열 목록뿐이라 rememberSaveable([SAVER])로 회전·프로세스 종료 뒤 같은 칩 그대로.
 */
data class BitHintDeck(
    val selectedIds: List<String> = emptyList(),
    /** 지금 보이는 '선택 안 된' 칩. */
    val shownIds: List<String> = emptyList(),
    /** 보여 준 칩 기록(보여 줄 때마다 한 번씩, 최근 [LOG_CAP] 개). */
    val shownLog: List<String> = emptyList(),
    /** ★ 12-25 지금 묶음을 뽑은 풀([BitHintPool.key]) — 답이 바뀌어 다른 풀이 오면 새로 뽑는다. */
    val poolKey: String = "",
) {
    /** POST /quotes 의 hintIds. */
    val hintIds: List<String> get() = selectedIds

    /** POST /quotes 의 shownHintIds — 보여 준 칩 전부(중복 없이, 최대 300). */
    val shownHintIds: List<String> get() = (selectedIds + shownLog).distinct().take(MAX_SHOWN_SENT)

    /** 화면에 그릴 칩 — 선택(앞, 고른 순서) + 나머지. */
    fun visible(pool: BitHintPool): List<BitHint> {
        val byId = pool.hints.associateBy { it.id }
        return (selectedIds + shownIds).distinct().mapNotNull { byId[it] }
    }

    fun isSelected(id: String): Boolean = id in selectedIds

    /** 풀이 도착하면(또는 복원 뒤) 빈자리만 채운다 — 이미 보이던 칩은 그대로(회전 뒤 같은 칩). */
    fun filled(pool: BitHintPool, picker: BitHintPicker): BitHintDeck {
        if (pool.hints.isEmpty()) return this
        val ids = pool.hints.map { it.id }.toSet()
        // 답을 바꿔 새 풀에 없는 칩도 고른 것은 그대로 둔다(글이 칸에 남아 있다) — 자리는 차지하지 않는다.
        val room = (pool.pageSize - selectedIds.count { it in ids }).coerceAtLeast(0)
        val shown = if (poolKey == pool.key) shownIds.filter { it in ids && it !in selectedIds }.take(room) else emptyList()
        val base = copy(shownIds = shown, poolKey = pool.key)
        val need = room - shown.size
        val lead = if (shown.isEmpty()) pool.hints.filter { it.front }.map { it.id }.toSet() else emptySet()
        return if (need <= 0) base else base.fill(pool, picker, need, keep = shown, avoid = emptySet(), lead = lead)
    }

    /** [새로고침] — 선택 안 된 자리를 새 칩으로(방금 보이던 칩은 풀이 모자랄 때만 다시). */
    fun refreshed(pool: BitHintPool, picker: BitHintPicker): BitHintDeck {
        if (pool.hints.isEmpty()) return this
        val picked = pool.hints.filter { it.id in selectedIds }
        val need = (pool.pageSize - picked.size).coerceAtLeast(0)
        return fill(pool, picker, need, keep = emptyList(), avoid = shownIds.toSet(), lead = picked.flatMap { it.related }.toSet())
    }

    private fun fill(pool: BitHintPool, picker: BitHintPicker, need: Int, keep: List<String>, avoid: Set<String>, lead: Set<String>): BitHintDeck {
        val byId = pool.hints.associateBy { it.id }
        val onScreen = (selectedIds + keep).toSet()
        val groups = onScreen.mapNotNull { byId[it]?.group }.toSet()
        val counts = shownLog.groupingBy { it }.eachCount()
        var chosen = picker.pick(pool.hints, need, onScreen + avoid, groups, counts, lead)
        if (chosen.size < need) {
            // 풀이 작다 — 방금 보이던 칩도 다시.
            chosen = chosen + picker.pick(pool.hints, need - chosen.size, onScreen + chosen.map { it.id }, groups + chosen.mapNotNull { it.group }, counts)
        }
        val ids = chosen.map { it.id }
        return copy(shownIds = keep + ids, shownLog = (shownLog + ids).takeLast(LOG_CAP))
    }

    /**
     * 칩 탭 — 선택 안 됨: 선택 + 칸 끝에 문장(한도를 넘으면 아무것도 안 함). 선택됨: 해제 + 문장 삭제(칩은 선택 안 된 자리 맨 앞으로).
     * @return 새 덱과 새 칸 글.
     */
    fun toggle(hint: BitHint, text: String, max: Int = BitDetailRules.MAX_LEN): Pair<BitHintDeck, String> =
        if (isSelected(hint.id)) {
            copy(selectedIds = selectedIds - hint.id, shownIds = listOf(hint.id) + (shownIds - hint.id)) to BitDetailRules.removeHint(text, hint)
        } else {
            val next = BitDetailRules.appendHint(text, hint, max)
            if (next == null) this to text
            else copy(selectedIds = selectedIds + hint.id, shownIds = shownIds - hint.id) to next
        }

    /** 칸 글이 바뀌면 — 문장이 칸에 없어진 선택은 해제(칩은 선택 안 된 자리 맨 앞으로). 풀을 아직 못 받았으면 미룬다. */
    fun syncWithText(text: String, pool: BitHintPool): BitHintDeck {
        if (selectedIds.isEmpty()) return this
        val byId = pool.hints.associateBy { it.id }
        if (byId.isEmpty()) return this
        val gone = selectedIds.filter { id -> byId[id]?.let { !text.contains(it.text) } ?: false }
        if (gone.isEmpty()) return this
        return copy(selectedIds = selectedIds - gone.toSet(), shownIds = gone.filter { it in byId } + (shownIds - gone.toSet()))
    }

    companion object {
        const val MAX_SHOWN_SENT = 300
        const val LOG_CAP = 600

        /** 임시 저장에서 이어 쓰기 — 고른 칩 · 보여 준 칩(풀이 오면 새 묶음을 뽑는다). */
        fun restored(ids: RequestHintIds): BitHintDeck = BitHintDeck(selectedIds = ids.picked, shownLog = ids.shown)

        /** rememberSaveable — 문자열 목록 넷(Bundle 에 그대로 들어간다). */
        val SAVER: Saver<BitHintDeck, Any> = listSaver(
            save = { listOf(ArrayList(it.selectedIds), ArrayList(it.shownIds), ArrayList(it.shownLog), arrayListOf(it.poolKey)) },
            restore = {
                @Suppress("UNCHECKED_CAST")
                BitHintDeck(it[0] as List<String>, it[1] as List<String>, it[2] as List<String>, (it.getOrNull(3) as? List<String>)?.firstOrNull().orEmpty())
            },
        )
    }
}
