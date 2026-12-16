package com.muyeon.app.ui.cover

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** ★ 2026-12-17 대표 사진 기본 이미지(비트) — 목록 읽기 · 분야 코드 · 미리 채움 · 차례대로 · 비움 · 저장 값. */
@OptIn(ExperimentalCoroutinesApi::class)
class DefaultCoverViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun genre(code: String, vararg ids: Int) =
        """{"code":"$code","name":"$code","images":[${ids.joinToString(",") { """{"id":$it,"url":"/api/uploads/view?key=$it","sort":$it}""" }}]}"""
    private val on = """{"enabled":true,"version":3,"genres":[${genre("ballet", 1, 2, 3)},${genre("korean")},${genre("common", 9, 10)}]}"""

    private class Repo(val r: Result<CoverCatalog?>) : DefaultCoverRepository {
        override suspend fun catalog(force: Boolean) = r
    }
    private fun vm(r: Result<CoverCatalog?> = Result.success(CoverCatalog.parse(on)), saved: SavedStateHandle = SavedStateHandle()) =
        DefaultCoverViewModel(saved, Repo(r))

    @Test fun 목록읽기_꺼짐은null_빈분야는공통() {
        assertNull(CoverCatalog.parse("""{"enabled":false,"version":0,"genres":[]}"""))
        val c = CoverCatalog.parse(on)!!
        assertEquals(listOf(1, 2, 3), c.pool("ballet").map { it.id })
        assertEquals(listOf(9, 10), c.pool("korean").map { it.id })
        assertEquals(listOf(9, 10), c.pool("musical").map { it.id })
    }

    @Test fun 분야코드_실용무용은street() {
        assertEquals("ballet", DefaultCovers.genreCode("발레"))
        assertEquals("street", DefaultCovers.genreCode("실용무용"))
        assertEquals("street", DefaultCovers.genreCode("practical"))
        assertEquals("common", DefaultCovers.genreCode(null))
        assertEquals("common", DefaultCovers.genreCode("행사"))
    }

    @Test fun 새글_공통미리채움_분야바꾸면첫장_다른비트_차례대로() {
        val v = vm(); v.start(editing = false)
        assertEquals(9, v.state.value.pickedId)
        v.setGenre("발레", hasPhoto = false)
        assertEquals(1, v.state.value.pickedId)
        v.next(); v.next(); assertEquals(3, v.state.value.pickedId)
        v.next(); assertEquals(1, v.state.value.pickedId)
        assertEquals(CoverSave(1), v.saveValue(hasPhoto = false, editing = false))
    }

    @Test fun 사진있으면_분야바꿔도_그대로_저장값없음() {
        val v = vm(); v.start(false)
        v.onUserPhoto()
        v.setGenre("발레", hasPhoto = true)
        assertEquals(9, v.state.value.pickedId)
        assertNull(v.saveValue(hasPhoto = true, editing = false))
    }

    @Test fun 삭제하면_분야바꿔도빈칸_새글은안보냄_수정은null() {
        val v = vm(); v.start(false)
        v.remove(); v.setGenre("발레", false)
        assertNull(v.state.value.pickedId)
        assertNull(v.saveValue(false, editing = false))
        val e = vm(); e.start(editing = true); e.setExisting(2, hasPhoto = false)
        assertEquals(2, e.state.value.pickedId)
        e.remove()
        assertEquals(CoverSave(null), e.saveValue(false, editing = true))
    }

    @Test fun 꺼짐_오류는_저장값없음() {
        val off = vm(Result.success(null)); off.start(false)
        assertNull(off.state.value.ready); assertNull(off.saveValue(false, false))
        val err = vm(Result.failure(RuntimeException("x"))); err.start(false)
        assertTrue(err.state.value.catalog is CoverUiState.Error); assertNull(err.saveValue(false, true))
    }

    @Test fun 저장본문_coverDefaultId() {
        assertEquals(5, JSONObject().putCover(CoverSave(5)).getInt("coverDefaultId"))
        assertTrue(JSONObject().putCover(CoverSave(null)).isNull("coverDefaultId"))
        assertEquals(0, JSONObject().putCover(null).length())
    }

    @Test fun 화면복원_고른값유지() {
        val h = SavedStateHandle()
        val a = vm(saved = h); a.start(false); a.setGenre("발레", false); a.next()
        val b = vm(saved = h); b.start(false)
        assertEquals(2, b.state.value.pickedId)
        assertEquals("ballet", b.state.value.genre)
    }
}
