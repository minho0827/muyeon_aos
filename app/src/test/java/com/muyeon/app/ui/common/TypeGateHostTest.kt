package com.muyeon.app.ui.common

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 유형 관문을 쓰는 화면은 창(TypeGateHost)도 그려야 한다 — 빠지면 버튼을 눌러도 아무 일이 없다(2026-12-25 레슨을 찾는 회원 목록). */
class TypeGateHostTest {
    @Test fun `관문을 만든 화면은 창도 그린다`() {
        val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val users = root.walk().filter { it.extension == "kt" }.map { it to it.readText() }.filter { (_, t) -> "rememberTypeGate()" in t }.toList()
        assertTrue("관문을 쓰는 화면을 찾지 못했다", users.size > 5)
        assertEquals(emptyList<String>(), users.filter { (_, t) -> "TypeGateHost(" !in t }.map { (f, _) -> f.name })
    }
}
