package com.muyeon.app.ui.bitconsult

import com.muyeon.app.ui.bit.character.BitMood
import com.muyeon.app.ui.bitconsult.model.ConsultChip
import com.muyeon.app.ui.bitconsult.model.ConsultItem
import com.muyeon.app.ui.bitconsult.model.ConsultJson
import com.muyeon.app.ui.bitconsult.model.Outbox
import com.muyeon.app.ui.bitconsult.model.Rating
import com.muyeon.app.ui.bitconsult.model.ReplyAction
import com.muyeon.app.ui.bitconsult.model.SendRequest
import com.muyeon.app.ui.bitconsult.model.SummaryState
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 규격(bit-consult-api.md) 모양 읽기. */
class ConsultJsonTest {
    @Test fun `꺼진 입구는 나머지가 null 이어도 읽는다`() {
        val e = ConsultJson.entry("""{"enabled":false,"popup":null,"button":null,"consent":null,"conversationId":null,"note":null}""")!!
        assertFalse(e.enabled); assertNull(e.popup); assertNull(e.conversationId); assertNull(e.note)
    }

    @Test fun `입구 전체`() {
        val e = ConsultJson.entry(
            """{"enabled":true,"popup":{"title":"t","body":"b","yes":"y","later":"l"},"button":{"title":"비트와 상담하기","sub":"s"},
            "consent":{"title":"c","body":"b","items":[{"label":"저장하는 내용","text":"x"}],"agree":"a","cancel":"n"},"conversationId":12,
            "note":{"title":"비트 상담 정리","sub":"회원이 직접 추가","rows":[{"key":"concern","label":"고민","value":"무릎"}],"updatedAt":"ISO"}}""",
        )!!
        assertEquals("y", e.popup?.yes); assertEquals(12, e.conversationId); assertEquals("무릎", e.note?.rows?.single()?.value); assertEquals("저장하는 내용", e.consent?.items?.single()?.label)
    }

    @Test fun `깨진 글은 null`() { assertNull(ConsultJson.room("<html>")); assertNull(ConsultJson.reply("")) }

    @Test fun `모르는 type 은 건너뛰고 나머지는 차례대로`() {
        val r = ConsultJson.reply(
            """{"userItem":null,"updated":[{"id":"s-0","type":"summary","title":"t","rows":[],"state":"ADDED","editLabel":"e","addLabel":"a"}],
            "items":[{"id":"a1-0","type":"text","text":"**안녕**","rateable":true,"rating":"UP","delayMs":900,"status":"생각 중","steps":["하나","둘"],"mood":"empathy"},
            {"id":"a2-0","type":"hologram"},{"id":"a3-0","type":"pose","pose":"celebrate","mood":"wat"},
            {"id":"a4-0","type":"choice","question":"q","options":[{"id":"1","label":"L"}],"selectedId":null,"locked":false,"steps":null}],
            "chips":[{"id":"c","label":"칩"}],"quota":{"limit":30,"used":3},"action":"OPEN_QUOTE"}""",
        )!!
        assertNull(r.userItem)
        assertEquals(listOf("a1-0", "a3-0", "a4-0"), r.items.map { it.id })
        val t = r.items[0] as ConsultItem.Text
        assertEquals(Rating.UP, t.rating); assertEquals(900L, t.meta.delayMs); assertEquals(listOf("하나", "둘"), t.meta.steps); assertEquals(BitMood.EMPATHY, t.meta.mood)
        assertEquals(BitMood.IDLE, r.items[1].meta.mood)
        assertTrue((r.items[2] as ConsultItem.Choice).open); assertNull(r.items[2].meta.mood)
        assertEquals(SummaryState.ADDED, (r.updated.single() as ConsultItem.Summary).state)
        assertEquals(27, r.quota?.remaining); assertEquals(ReplyAction.OPEN_QUOTE, r.action)
    }

    @Test fun `강사 카드 — 빈 칸은 null`() {
        val p = (ConsultJson.item(JSONObject("""{"id":"p","type":"people","title":"t","note":null,"kind":"ACADEMY","people":[{"id":88,"name":"가온","title":"가온 강사","imageUrl":null,"sub":"s","reason":null,"detail":[],"missing":null,"requested":true,"requestLabel":"r","askLabel":"a","profilePath":null},{"name":"번호 없음"}]}""")) as ConsultItem.People).people
        assertEquals(1, p.size); assertNull(p[0].imageUrl); assertNull(p[0].missing); assertNull(p[0].profilePath); assertTrue(p[0].requested)
    }

    @Test fun `견적서 정리가 없거나 줄이 없으면 null`() {
        assertNull(ConsultJson.note(null)); assertNull(ConsultJson.note(JSONObject("""{"title":"t","rows":[]}""")))
    }

    @Test fun `보내기 본문과 보관`() {
        val all = listOf(SendRequest.Text("1", "글"), SendRequest.Chip("2", ConsultChip("concern:knee", "무릎")), SendRequest.Option("3", "a31-0", ConsultChip("2", "둘")), SendRequest.Ask("4", 88, "묻기"))
        assertEquals(listOf("TEXT", "CHIP", "OPTION", "ASK"), all.map { it.body().getString("kind") })
        assertEquals("concern:knee", all[1].body().getString("chipId")); assertEquals("a31-0", all[2].body().getString("itemId")); assertEquals(88, all[3].body().getInt("targetId"))
        all.forEach { assertEquals(Outbox(it, true), Outbox.decode(Outbox(it, true).encode())) }
        assertNull(Outbox.decode("{")); assertNull(Outbox.decode(null))
    }
}
