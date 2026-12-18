package com.muyeon.domain.model.recruit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class PowerStyleTest {
    @Test fun 빈_값과_모르는_값은_기본값() {
        assertEquals(PowerStyle.DEFAULT, PowerStyle.fromMap(emptyMap()))
        val s = PowerStyle.fromMap(mapOf("anim" to "Z", "color" to "green", "icon" to "fire", "outline" to "red", "text" to "pink"))
        assertEquals(PowerStyle(PowerAnim.B, PowerColor.ORANGE, PowerIcon.MEGA, PowerOutline.DEEP, PowerText.WHITE), s)
    }

    @Test fun 서버_객체와_JSON_글자_모두_읽는다() {
        val want = PowerStyle(PowerAnim.C, PowerColor.SKY, PowerIcon.CROWN, PowerOutline.YELLOW, PowerText.CREAM)
        assertEquals(want, PowerStyle.fromRaw(mapOf("anim" to "C", "color" to "sky", "icon" to "crown", "outline" to "yellow", "text" to "cream")))
        assertEquals(want, PowerStyle.fromRaw("""{"anim":"c","color":"sky","icon":"crown","outline":"yellow","text":"cream"}"""))
        assertNull(PowerStyle.fromRaw(null))
        assertNull(PowerStyle.fromRaw("not json"))
    }

    @Test fun 보낼_때_글자_색은_C_일_때만() {
        val b = PowerStyle(anim = PowerAnim.B, outline = PowerOutline.BLACK).toMap()
        assertEquals(mapOf("anim" to "B", "color" to "orange", "icon" to "mega"), b)
        assertFalse("outline" in b)
        val c = PowerStyle(anim = PowerAnim.C, color = PowerColor.GOLD, outline = PowerOutline.NONE, text = PowerText.DEEP).toMap()
        assertEquals("none", c["outline"]); assertEquals("deep", c["text"]); assertEquals("gold", c["color"])
    }

    @Test fun 진한_같은_색은_카드_c0() {
        assertEquals(PowerColor.LAVENDER.c0, PowerOutline.DEEP.argbOn(PowerColor.LAVENDER))
        assertNull(PowerOutline.NONE.argbOn(PowerColor.LAVENDER))
        assertEquals(PowerColor.SKY.c0, PowerText.DEEP.argbOn(PowerColor.SKY))
        assertEquals(0xFFFFE45C, PowerText.YELLOW.argbOn(PowerColor.SKY))
    }

    @Test fun 색_6_아이콘_6_테두리_6_글자_5() {
        assertEquals(6, PowerColor.entries.size); assertEquals(6, PowerIcon.entries.size)
        assertEquals(6, PowerOutline.entries.size); assertEquals(5, PowerText.entries.size); assertEquals(3, PowerAnim.entries.size)
    }
}
