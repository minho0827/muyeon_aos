package com.muyeon.app.ui.bitconsult

import com.muyeon.app.ui.bit.character.BitAct
import com.muyeon.app.ui.bit.character.BitMood
import com.muyeon.app.ui.bitconsult.room.head.HeadRules
import org.junit.Assert.assertEquals
import org.junit.Test

/** 상태 글자 → 표정 · 몸짓(site/phone.js HEAD). */
class HeadRulesTest {
    @Test fun `상태마다 표정과 몸짓`() {
        val expect = mapOf(
            null to (BitMood.THINK to BitAct.THINK), "생각 중" to (BitMood.THINK to BitAct.THINK), "입력 중" to (BitMood.IDLE to BitAct.TYPE),
            "확인 중" to (BitMood.WORRY to BitAct.THINK), "강사 찾는 중" to (BitMood.FIND to BitAct.FIND), "정리 중" to (BitMood.MEMO to BitAct.TYPE),
            "프로필 읽는 중" to (BitMood.WORK to BitAct.TYPE), "처음 보는 글자" to (BitMood.WORK to BitAct.TYPE),
        )
        expect.forEach { (s, m) -> assertEquals("$s", m, HeadRules.of(s).let { it.mood to it.act }) }
    }
}
