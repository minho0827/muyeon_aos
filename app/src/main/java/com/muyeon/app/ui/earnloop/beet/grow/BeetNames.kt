package com.muyeon.app.ui.earnloop.beet.grow

import java.text.BreakIterator

/** 비트 이름 규칙 — 서버와 같은 글자만 받고, 화면에 보이는 글자로 6자까지. */
internal object BeetNames {
    const val MAX = 6
    private val BANNED = Regex("[<>&\"\\p{Cntrl}]")

    fun limit(raw: String): String {
        val text = raw.replace(BANNED, "")
        val at = BreakIterator.getCharacterInstance().apply { setText(text) }
        repeat(MAX) { if (at.next() == BreakIterator.DONE) return text }
        return text.substring(0, at.current())
    }
}
