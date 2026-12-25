package com.muyeon.app.ui.lessonstyle

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-24 레슨 스타일 목록 — 응답 읽기 · 전공별 차례 · 새로고침 · 못 받았을 때. */
class LessonStyleCatalogTest {
    private fun styles(prefix: String, n: Int) = (1..n).joinToString(",") { """{"code":"${prefix}_$it","label":"$prefix $it"}""" }
    private val json = """{"max":3,"groups":[
        {"key":"ballet","title":"발레","genre":"발레","styles":[${styles("B", 10)}]},
        {"key":"pilates","title":"필라테스","genre":"필라테스","styles":[${styles("P", 6)}]},
        {"key":"METHOD","title":"수업 방식","genre":null,"styles":[${styles("M", 3)}]},
        {"key":"MOOD","title":"분위기","genre":null,"styles":[${styles("O", 3)}]}]}"""
    private val catalog = LessonStyleCatalog.parse(json)!!

    @Test fun `고른 전공과 공통만 보인다`() {
        assertEquals(listOf("발레", "수업 방식", "분위기"), catalog.groupsFor(listOf("발레")).map { it.title })
        assertEquals(listOf("수업 방식", "분위기"), catalog.groupsFor(emptyList()).map { it.title })
        assertEquals(16, catalog.pool(listOf("발레")).size)
        assertEquals(22, catalog.pool(listOf("발레", "필라테스")).size)
    }

    @Test fun `첫 장은 전공 4개와 공통 4개`() {
        assertEquals(listOf("B_1", "B_2", "B_3", "B_4", "M_1", "O_1", "M_2", "O_2"), LessonStylePage.first(catalog.pool(listOf("발레")), emptyList()).shown)
    }

    @Test fun `새로고침 - 고른 것은 맨 앞에 남고 모든 문구가 한 번씩 나온다`() {
        val pool = catalog.pool(listOf("발레"))
        val picked = listOf("B_3", "O_1")
        var page = LessonStylePage.first(pool, picked)
        val seen = mutableSetOf<String>()
        repeat(4) {
            assertEquals(picked, page.shown.take(2))
            assertEquals(8, page.shown.distinct().size)
            seen += page.shown
            page = page.refresh(pool, picked)
        }
        assertEquals(pool.toSet(), seen)
    }

    @Test fun `문구가 8개보다 적으면 있는 만큼만`() {
        val pool = LessonStyleCatalog.FALLBACK.pool(listOf("발레"))
        val page = LessonStylePage.first(pool, listOf("KIND"))
        assertEquals(7, page.shown.size)
        assertEquals(7, page.refresh(pool, emptyList()).shown.distinct().size)
        assertEquals(emptyList<String>(), LessonStylePage.first(emptyList(), emptyList()).shown)
    }

    @Test fun `전체 보기에서 고르고 오면 고른 것이 앞으로`() {
        val page = LessonStylePage.first(catalog.pool(listOf("발레")), emptyList()).keep(listOf("B_9"))
        assertEquals("B_9", page.shown.first())
        assertEquals(8, page.shown.size)
    }

    @Test fun `글자 - 예전 코드도 읽고 모르는 코드는 뺀다`() {
        assertEquals(listOf("B 1", "공간이 깔끔해요", "친절한 설명"), catalog.labels(listOf("B_1", "CLEAN", "NOPE", "KIND")))
        assertFalse(LessonStyleCatalog.FALLBACK.groups.flatMap { it.styles }.any { it.code == "CLEAN" })
    }

    @Test fun `못 읽는 응답은 버린다`() {
        assertNull(LessonStyleCatalog.parse("oops"))
        assertNull(LessonStyleCatalog.parse("""{"groups":[]}"""))
    }

    @Test fun `못 받으면 기본 7개로 두고 다음에 다시 받는다 - 받은 뒤엔 다시 부르지 않는다`() = runBlocking {
        var calls = 0
        val store = LessonStyleStore { calls++; if (calls == 1) Result.failure(Exception("x")) else Result.success(json) }
        store.load()
        assertFalse(store.catalog.value.ready)
        assertEquals("열정적인 수업", store.catalog.value.label("PASSION"))
        store.load(); store.load()
        assertTrue(store.catalog.value.ready)
        assertEquals(2, calls)
    }
}
