package com.muyeon.app.ui.bitconsult

import com.muyeon.app.ui.bit.character.BitMood
import com.muyeon.app.ui.bitconsult.FakeConsultRepository.Companion.text
import com.muyeon.app.ui.bitconsult.FakeConsultRepository.Companion.user
import com.muyeon.app.ui.bitconsult.model.ConsultChip
import com.muyeon.app.ui.bitconsult.model.ConsultItem
import com.muyeon.app.ui.bitconsult.model.ItemMeta
import com.muyeon.app.ui.bitconsult.model.SendRequest
import com.muyeon.app.ui.bitconsult.room.BoldText
import com.muyeon.app.ui.bitconsult.room.ConsultRow
import com.muyeon.app.ui.bitconsult.room.ConsultTimeline
import com.muyeon.app.ui.bitconsult.room.LocalState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConsultTimelineTest {
    private fun choice(id: String, selected: String? = null) = ConsultItem.Choice(ItemMeta(id), "q", listOf(ConsultChip("1", "하나"), ConsultChip("2", "둘")), selected, false)

    @Test fun `굵게 — 짝이 맞는 것만`() {
        assertEquals(listOf("가 " to false, "나" to true, " 다" to false), BoldText.parts("가 **나** 다").map { it.text to it.bold })
        assertEquals(listOf("가 ** 나" to false), BoldText.parts("가 ** 나").map { it.text to it.bold })
        assertEquals(emptyList<Any>(), BoldText.parts(""))
    }

    @Test fun `새로 보내면 고르지 않은 카드만 잠근다`() {
        val rows = ConsultTimeline.lockOpenChoices(ConsultTimeline.of(listOf(choice("a"), choice("b", "1"))))
        assertEquals(listOf(true, false), rows.map { ((it as ConsultRow.Server).item as ConsultItem.Choice).locked })
    }

    @Test fun `이미 있는 칸은 다시 붙이지 않는다`() {
        val rows = ConsultTimeline.append(ConsultTimeline.of(listOf(text("a"), text("b"))), listOf(text("b"), text("c"), text("c")))
        assertEquals(listOf("a", "b", "c"), rows.map { it.key })
    }

    @Test fun `보내는 중 말풍선은 열쇠를 지킨 채 서버 말로 바뀐다`() {
        val local = ConsultRow.Local(SendRequest.Text("uuid", "안녕"), "안녕", LocalState.SENDING)
        val rows = ConsultTimeline.confirm(listOf(local), "uuid", user("a9-0", "안녕"))
        assertEquals("uuid", rows.single().key)
        assertEquals("a9-0", (rows.single() as ConsultRow.Server).item.id)
        // 복원 — 방에 이미 있으면 겹치지 않는다.
        assertEquals(1, ConsultTimeline.confirm(ConsultTimeline.of(listOf(user("a9-0", "안녕"))), "uuid", user("a9-0", "안녕")).size)
        // 더 물어보기 — 말풍선이 없었으면 뒤에 붙는다.
        assertEquals(2, ConsultTimeline.confirm(ConsultTimeline.of(listOf(text("a"))), "x", user("a9-0", "물음")).size)
    }

    @Test fun `기다리는 동안 표정`() {
        val expect = mapOf("생각 중" to BitMood.THINK, "입력 중" to BitMood.CURIOUS, "정리 중" to BitMood.MEMO, "프로필 읽는 중" to BitMood.WORK, "강사 찾는 중" to BitMood.FIND, "확인 중" to BitMood.WORRY, "처음 보는 글자" to BitMood.THINK)
        expect.forEach { (s, m) -> assertEquals(s, m, ConsultTimeline.waitingMood(s)) }
        assertEquals(BitMood.THINK, ConsultTimeline.waitingMood(null))
    }

    @Test fun `새 글 알약 — 18자까지, 내 말과 그림은 없음`() {
        val long = ConsultItem.Text(ItemMeta("a"), "**가나다라마바사아자차카타파하**가나다라마바사", false, null)
        assertEquals("가나다라마바사아자차카타파하가나다라…", ConsultTimeline.preview(ConsultRow.Server(long)))
        assertNull(ConsultTimeline.preview(ConsultRow.Server(user("u", "나"))))
        assertNull(ConsultTimeline.preview(ConsultRow.Server(ConsultItem.Pose(ItemMeta("p")))))
    }
}
