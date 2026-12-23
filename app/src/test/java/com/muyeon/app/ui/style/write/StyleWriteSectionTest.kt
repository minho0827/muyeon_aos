package com.muyeon.app.ui.style.write

import androidx.lifecycle.SavedStateHandle
import com.muyeon.app.R
import com.muyeon.app.ui.style.StyleWriteEvent
import com.muyeon.app.ui.style.StyleWriteViewModel
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.style.StyleAuthor
import com.muyeon.domain.model.style.StyleComposeOption
import com.muyeon.domain.model.style.StyleComposeOptions
import com.muyeon.domain.model.style.StyleDraft
import com.muyeon.domain.model.style.StyleImage
import com.muyeon.domain.model.style.StylePhoto
import com.muyeon.domain.model.style.StylePost
import com.muyeon.domain.repository.StyleRepository
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.usecase.style.StyleComposeUseCase
import com.muyeon.domain.usecase.style.StylePostUseCase
import com.muyeon.domain.usecase.style.WriteStylePostUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.lang.reflect.Proxy
import java.nio.file.Files

/** ★ 2026-12-23 글쓰기 카테고리 — 미리 고르기 · 쓰는 사이 닫힘 · 고치기는 바꿨을 때만 보낸다. */
@OptIn(ExperimentalCoroutinesApi::class)
class StyleWriteSectionTest {
    private val base = StyleComposeOption("", "스타일")
    private val clothing = StyleComposeOption("CLOTHING", "의류")
    private var sections: List<StyleComposeOption>? = listOf(base, clothing) // null = 못 받음
    private var postSection: String? = null
    private val updated = mutableListOf<StyleDraft>()
    private lateinit var dir: File
    private lateinit var files: StyleWriteFiles

    private fun post() = StylePost(
        9, "b", listOf(StyleImage(StylePhoto("https://a.com/1.jpg", 3, 4), emptyList())), 0, 0, false, false, true, null,
        StyleAuthor(null, null, null), null, null, section = postSection,
    )
    private val repo = Proxy.newProxyInstance(StyleRepository::class.java.classLoader, arrayOf(StyleRepository::class.java)) { _, m, args ->
        when (m.name) {
            "composeOptions" -> sections?.let { ApiResult.Success(StyleComposeOptions(emptyList(), emptyList(), it)) }
            "post" -> ApiResult.Success(post())
            "update" -> { updated += args.filterIsInstance<StyleDraft>(); ApiResult.Success(post()) }
            else -> null
        } ?: ApiResult.Error(java.io.IOException("offline"), "offline")
    } as StyleRepository
    private val tokens = object : TokenStore {
        override fun accessToken(): String? = null
        override fun myUserId(): Long? = null
    }

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        dir = Files.createTempDirectory("style_section").toFile()
        files = StyleWriteFiles(null, { dir }, { it.removePrefix("file://") })
    }

    @After fun tearDown() { Dispatchers.resetMain(); dir.deleteRecursively() }

    private fun vm(editId: Long? = null, resume: Boolean = false, wanted: String? = null): StyleWriteViewModel {
        val write = WriteStylePostUseCase(repo)
        return StyleWriteViewModel(
            editId, resume, SavedStateHandle(), StylePostUseCase(repo), write, StyleComposeUseCase(repo), tokens, files,
            StyleUploader(write, tokens, files), wantedSection = wanted,
        )
    }
    private suspend fun until(f: () -> Boolean) = withTimeout(5_000) { while (!f()) delay(10) }

    @Test fun 보던_게시판을_미리_고르고_없는_값이면_스타일() {
        assertEquals("CLOTHING", vm(wanted = "CLOTHING").state.value.section)
        assertEquals("", vm(wanted = "LEOTARD").state.value.section)
        assertEquals("", vm().state.value.section)
    }

    @Test fun 쓰는_사이_닫히면_올리지_않고_스타일로_되돌린다() = runBlocking {
        files.hasDraft()
        val photo = File(dir.walkTopDown().first { it.isDirectory && it.name == "draft" }, "crop_0_portrait.jpg").apply { writeBytes(byteArrayOf(1)) }
        files.saveDraft(StyleDraftSnapshot(
            StyleWriteStep.COMPOSE, StyleRatio.PORTRAIT, emptyList(), StylePickSelection.EMPTY, StyleRatio.PORTRAIT, emptyList(),
            listOf(StyleImage(StylePhoto(fileUri(photo.absolutePath), 3, 4), emptyList())), "제목", "본문", null, emptyList(), null, null, section = "CLOTHING",
        ))
        val vm = vm(resume = true)
        until { !vm.state.value.loading }
        assertEquals("CLOTHING", vm.state.value.section)
        val events = mutableListOf<StyleWriteEvent>()
        val job = CoroutineScope(Dispatchers.Main).launch { vm.events.collect { events += it } }
        sections = listOf(base, StyleComposeOption("SHOES_BOARD", "슈즈"))
        vm.submit()
        until { events.isNotEmpty() && !vm.state.value.submitting }
        job.cancel()
        assertEquals(listOf<StyleWriteEvent>(StyleWriteEvent.ToastRes(R.string.style_section_closed)), events)
        assertEquals("", vm.state.value.section)
        assertEquals("본문", vm.state.value.body)
        assertTrue(photo.exists())
    }

    @Test fun 고치기는_바꿨을_때만_보낸다() = runBlocking {
        postSection = "CLOTHING"
        val same = vm(editId = 9)
        until { !same.state.value.loading }
        assertEquals("CLOTHING", same.state.value.section)
        same.submit(); until { updated.size == 1 }
        assertNull(updated[0].section)
        val moved = vm(editId = 9)
        until { !moved.state.value.loading }
        moved.pickSection("")
        moved.submit(); until { updated.size == 2 }
        assertEquals("", updated[1].section)
    }

    @Test fun 목록을_못_받으면_칸을_숨기고_보내지_않는다() = runBlocking {
        sections = null
        val vm = vm(editId = 9)
        until { !vm.state.value.loading }
        assertFalse(vm.state.value.options.showsSections)
        vm.submit(); until { updated.size == 1 }
        assertNull(updated[0].section)
    }
}
