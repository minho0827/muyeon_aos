package com.muyeon.domain.usecase

import com.muyeon.domain.usecase.style.WriteStylePostUseCase
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-05 상품 태그 쇼핑몰 주소 앱 쪽 검사 — 서버가 www.a.com 을 정리하므로 점 있는 주소면 통과, http(s) 아닌 스킴은 막는다. */
class StyleUrlRuleTest {
    @Test fun `주소 검사`() {
        assertTrue(WriteStylePostUseCase.looksLikeUrl("www.repetto.com"))
        assertTrue(WriteStylePostUseCase.looksLikeUrl("https://smartstore.naver.com/a/products/1"))
        assertFalse(WriteStylePostUseCase.looksLikeUrl("javascript:alert(1)"))
        assertFalse(WriteStylePostUseCase.looksLikeUrl("레페토"))
        assertFalse(WriteStylePostUseCase.looksLikeUrl(""))
        assertTrue(WriteStylePostUseCase.tagValid("레페토", "", "a.com"))
        assertFalse(WriteStylePostUseCase.tagValid("", " ", "a.com"))
        // ★ 12-11 주소는 선택
        assertTrue(WriteStylePostUseCase.tagValid("레페토", "", ""))
        assertFalse(WriteStylePostUseCase.tagValid("레페토", "", "레페토"))
    }
}
