package com.muyeon.app.ui.bit

import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** ★ 2026-12-15 힌트 칩 덱 — 새로고침(네트워크 없음)·고정 선택·글 동기화·회전 복원·인기 가중 뽑기. */
class BitHintDeckTest {

    private fun pool(n: Int = 40, groups: Int = 10, weight: (Int) -> Double = { 1.0 }) = BitHintPool(
        (0 until n).map { BitHint("h$it", "칩$it", "문장$it.", group = "g${it % groups}", weight = weight(it)) },
        pageSize = 8,
    )

    private fun picker(seed: Int = 1) = BitHintPicker(Random(seed))

    @Test fun `처음 채우면 8개 - 한 화면에 group 이 겹치지 않는다`() {
        val p = pool()
        val d = BitHintDeck().filled(p, picker())
        val vis = d.visible(p)
        assertEquals(8, vis.size)
        assertEquals(8, vis.map { it.group }.toSet().size)
        assertEquals(8, d.shownHintIds.size)
    }

    @Test fun `새로고침 - 선택된 칩은 맨 앞 고정, 선택 안 된 자리만 새 칩으로`() {
        val p = pool()
        val pk = picker()
        var d = BitHintDeck().filled(p, pk)
        val first = d.visible(p)
        val chosen = first[3]
        val (d2, text) = d.toggle(chosen, "무릎이 아파요")
        d = d2
        assertEquals("무릎이 아파요 ${chosen.text}", text)
        repeat(5) {
            val before = d.shownIds.toSet()
            d = d.refreshed(p, pk)
            val vis = d.visible(p)
            assertEquals(chosen.id, vis.first().id)        // 맨 앞 고정
            assertEquals(8, vis.size)
            assertTrue(d.isSelected(chosen.id))
            assertTrue(d.shownIds.none { it in before })     // 바뀐 자리는 새 칩
            assertFalse(chosen.id in d.shownIds)
        }
        assertEquals(listOf(chosen.id), d.hintIds)
    }

    @Test fun `다시 탭하면 해제 + 문장 삭제, 직접 지우면 선택 해제`() {
        val p = pool()
        var d = BitHintDeck().filled(p, picker())
        val a = d.visible(p)[0]
        val b = d.visible(p)[1]
        var text = "처음 글"
        d.toggle(a, text).let { d = it.first; text = it.second }
        d.toggle(b, text).let { d = it.first; text = it.second }
        assertEquals("처음 글 ${a.text} ${b.text}", text)
        assertEquals(listOf(a.id, b.id), d.selectedIds)
        // 다시 탭 → 해제 + 삭제
        d.toggle(a, text).let { d = it.first; text = it.second }
        assertEquals("처음 글 ${b.text}", text)
        assertEquals(listOf(b.id), d.selectedIds)
        assertTrue(a.id in d.shownIds) // 칩은 화면에 남는다
        // 손으로 b 문장을 지움 → 선택 해제
        text = "처음 글"
        d = d.syncWithText(text, p)
        assertTrue(d.selectedIds.isEmpty())
        assertEquals(8, d.visible(p).size)
    }

    @Test fun `500자를 넘기면 붙이지도 선택하지도 않는다`() {
        val p = pool()
        val d = BitHintDeck().filled(p, picker())
        val full = "가".repeat(BitDetailRules.MAX_LEN - 2)
        val (d2, t2) = d.toggle(d.visible(p)[0], full)
        assertEquals(full, t2)
        assertTrue(d2.selectedIds.isEmpty())
    }

    @Test fun `회전·프로세스 종료 - SAVER 로 저장·복원하면 같은 칩·같은 hintIds·shownHintIds`() {
        val p = pool()
        var d = BitHintDeck().filled(p, picker())
        d = d.toggle(d.visible(p)[2], "").first
        d = d.refreshed(p, picker(9))
        val scope = SaverScope { true }
        val saved = with(BitHintDeck.SAVER) { scope.save(d) }!!
        val restored = BitHintDeck.SAVER.restore(saved)!!
        assertEquals(d, restored)
        // 복원 뒤 풀이 다시 와도(filled) 보이던 칩 그대로 — 다시 뽑지 않는다.
        assertEquals(d.visible(p), restored.filled(p, picker(123)).visible(p))
        assertEquals(d.hintIds, restored.hintIds)
        assertEquals(d.shownHintIds, restored.shownHintIds)
    }

    @Test fun `가중 뽑기 - weight 높은 칩이 훨씬 자주 나온다`() {
        // h0 만 weight 5, 나머지 0.2 — 같은 group 없이.
        val p = BitHintPool((0 until 30).map { BitHint("h$it", "칩$it", "문장$it.", group = "g$it", weight = if (it == 0) 5.0 else 0.2) })
        val pk = BitHintPicker(Random(42))
        var heavy = 0
        var light = 0
        val draws = 2000
        // need=4 → 가중 3칸 + 탐색 1칸. 첫 칸(가중)만 센다.
        repeat(draws) {
            val got = pk.pick(p.hints, need = 4, exclude = emptySet(), screenGroups = emptySet(), shownCounts = emptyMap())
            if (got.first().id == "h0") heavy++ else light++
        }
        // 기대값: 5 / (5 + 29*0.2) = 0.46 — 균등(1/30=0.033)보다 훨씬 크다.
        val rate = heavy.toDouble() / draws
        assertTrue("h0 rate=$rate", rate in 0.38..0.55)
    }

    @Test fun `탐색 칸 - 낮은 weight 칩도 덜 보였으면 나온다`() {
        // 10개는 weight 5(이미 많이 보임), 10개는 weight 0.2(한 번도 안 보임).
        val hints = (0 until 20).map { BitHint("h$it", "칩$it", "문장$it.", group = "g$it", weight = if (it < 10) 5.0 else 0.2) }
        val counts = (0 until 10).associate { "h$it" to 5 }
        val pk = BitHintPicker(Random(7))
        var lowSeen = 0
        repeat(300) {
            val got = pk.pick(hints, need = 8, exclude = emptySet(), screenGroups = emptySet(), shownCounts = counts)
            assertEquals(8, got.size)
            assertEquals(8, got.map { it.id }.toSet().size) // 중복 없음
            // 마지막 2칸(탐색)은 덜 보인 칩(=낮은 weight 쪽) 중에서.
            got.takeLast(2).forEach { assertTrue(it.id, it.weight == 0.2) }
            lowSeen += got.count { it.weight == 0.2 }
        }
        assertTrue(lowSeen >= 600)
    }

    @Test fun `8칸 중 6칸이 가중 뽑기`() {
        assertEquals(6, BitHintPicker().weightedSlots(8))
        assertEquals(5, BitHintPicker().weightedSlots(7))
    }

    @Test fun `shownHintIds 는 최대 300`() {
        val p = pool(n = 400, groups = 400)
        var d = BitHintDeck().filled(p, picker())
        repeat(60) { d = d.refreshed(p, picker(it)) }
        assertTrue(d.shownHintIds.size <= 300)
        assertEquals(d.shownHintIds.size, d.shownHintIds.toSet().size)
    }

    @Test fun `풀이 작아도 새로고침이 멈추지 않는다`() {
        val p = BitHintPool((0 until 9).map { BitHint("h$it", "칩$it", "문장$it.", group = "same") })
        var d = BitHintDeck().filled(p, picker())
        repeat(10) { d = d.refreshed(p, picker(it)); assertEquals(8, d.visible(p).size) }
    }
}
