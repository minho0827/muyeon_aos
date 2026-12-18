package com.muyeon.app.ui.invite

import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

/** ★ 2026-12-18 친구 초대 팝업은 앱 시작·돌아올 때 저절로 띄우지 않는다 — MainActivity 가 check() 를 부르지 않는지 확인. */
class InvitePopupNoAutoShowTest {
    @Test fun `MainActivity 는 친구 초대 팝업을 저절로 확인하지 않는다`() {
        val f = listOf("src/main/java/com/muyeon/app/ui/main/MainActivity.kt", "app/src/main/java/com/muyeon/app/ui/main/MainActivity.kt")
            .map(::File).first { it.exists() }
        val code = f.readLines().filterNot { it.trim().startsWith("//") }.joinToString("\n")
        assertFalse(Regex("""invitePopup\s*\.\s*check\s*\(""").containsMatchIn(code))
    }
}
