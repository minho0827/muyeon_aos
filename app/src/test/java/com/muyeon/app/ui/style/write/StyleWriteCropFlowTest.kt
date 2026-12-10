package com.muyeon.app.ui.style.write

import androidx.lifecycle.SavedStateHandle
import com.muyeon.app.ui.style.StyleWriteViewModel
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.style.StyleImage
import com.muyeon.domain.model.style.StylePhoto
import com.muyeon.domain.model.style.StyleTag
import com.muyeon.domain.repository.StyleRepository
import com.muyeon.domain.usecase.style.StyleComposeUseCase
import com.muyeon.domain.usecase.style.StylePostUseCase
import com.muyeon.domain.usecase.style.WriteStylePostUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.lang.reflect.Proxy
import java.nio.file.Files

/** ★ 2026-12-10 고르기 → 태그 → 뒤로 → 확대 → [다음] — 다시 자르기·태그 옮기기·비율 바꾸기·캡슐 강조 한 번. */
@OptIn(ExperimentalCoroutinesApi::class)
class StyleWriteCropFlowTest {
    private lateinit var base: File
    private lateinit var files: StyleWriteFiles
    private val exports = mutableListOf<StyleCropState>()

    private val repo = Proxy.newProxyInstance(StyleRepository::class.java.classLoader, arrayOf(StyleRepository::class.java)) { _, _, _ ->
        ApiResult.Error(java.io.IOException("offline"), "offline")
    } as StyleRepository
    private val tokens = object : TokenStore {
        override fun accessToken(): String? = null
        override fun myUserId(): Long? = null
    }

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        base = Files.createTempDirectory("style_crop_flow").toFile()
        files = StyleWriteFiles(null, { base }, { it.removePrefix("file://") }, { pick, aspect, state, out ->
            exports += state
            out.writeBytes(byteArrayOf(1))
            cropRect(pick.width, pick.height, aspect, state).toPixels(pick.width, pick.height).let { it[2] to it[3] }
        })
    }

    @After fun tearDown() {
        Dispatchers.resetMain()
        base.deleteRecursively()
    }

    /** 고르기 단계에서 나갔던 쓰던 글(3:4, 태그 하나)로 연다. */
    private suspend fun open(step: StyleWriteStep = StyleWriteStep.PICK): StyleWriteViewModel {
        files.hasDraft()
        val dir = base.walkTopDown().first { it.isDirectory && it.name == "draft" }
        val src = File(dir, "src_0_a.jpg").apply { writeBytes(byteArrayOf(1)) }
        val crop = File(dir, "crop_0_portrait.jpg").apply { writeBytes(byteArrayOf(1)) }
        val tag = StyleTag(null, "n", "b", "https://a.com", 0.4f, 0.6f)
        files.saveDraft(
            StyleDraftSnapshot(
                step, StyleRatio.PORTRAIT, listOf(StylePick("0", src.absolutePath, 1536, 2048)), StylePickSelection(listOf("0"), "0", false),
                StyleRatio.PORTRAIT, listOf("0"), listOf(StyleImage(StylePhoto(fileUri(crop.absolutePath), 1536, 2048), listOf(tag))),
                "", "", null, emptyList(), null, null,
            ),
        )
        val write = WriteStylePostUseCase(repo)
        val vm = StyleWriteViewModel(
            null, true, SavedStateHandle(), StylePostUseCase(repo), write, StyleComposeUseCase(repo), tokens, files, StyleUploader(write, tokens, files),
        )
        waitUntil { !vm.state.value.loading }
        return vm
    }

    private suspend fun waitUntil(f: suspend () -> Boolean) = withTimeout(5_000) { while (!f()) delay(10) }
    private suspend fun next(vm: StyleWriteViewModel) {
        vm.pickNext()
        waitUntil { vm.state.value.step == StyleWriteStep.TAG && !vm.state.value.cropping }
    }

    @Test fun 그대로면_다시_자르지_않는다() = runBlocking {
        val vm = open()
        val before = vm.state.value.images
        next(vm)
        assertEquals(before, vm.state.value.images)
        assertTrue(exports.isEmpty())
    }

    @Test fun 확대하면_다시_자르고_태그는_같은_점으로() = runBlocking {
        val vm = open()
        val before = vm.state.value.images.single()
        vm.setCrop("0", StyleCropState(2f, 0.5f, 0.5f))
        next(vm)
        val after = vm.state.value.images.single()
        assertEquals(listOf(StyleCropState(2f, 0.5f, 0.5f)), exports)
        assertNotEquals("주소가 달라야 캐시가 옛 그림을 안 보여 준다", before.photo.url, after.photo.url)
        assertEquals(768, after.photo.width)
        assertEquals(0.3f, after.tags.single().x, 0.001f)
        assertEquals(0.7f, after.tags.single().y, 0.001f)
        waitUntil { !File(before.photo.url.removePrefix("file://")).exists() }
        assertTrue(File(after.photo.url.removePrefix("file://")).exists())
        // 되돌리면 또 자르고 태그도 제자리로
        assertTrue(vm.stepBack())
        assertEquals(2f, vm.state.value.cropOf("0").scale)
        vm.setCrop("0", StyleCropState.DEFAULT)
        next(vm)
        assertEquals(2, exports.size)
        assertEquals(0.4f, vm.state.value.images.single().tags.single().x, 0.001f)
    }

    @Test fun 자른_상태가_쓰던_글에_남는다() = runBlocking {
        val vm = open()
        vm.setCrop("0", StyleCropState(2f, 0.5f, 0.5f))
        next(vm)
        waitUntil { files.loadDraft()?.appliedCrops?.isNotEmpty() == true }
        val d = files.loadDraft()!!
        assertEquals(StyleCropState(2f, 0.5f, 0.5f), d.crops["0"])
        assertEquals(d.crops, d.appliedCrops)
    }

    @Test fun 비율을_바꾸면_모두_처음으로_태그는_남는다() = runBlocking {
        val vm = open()
        vm.setCrop("0", StyleCropState(2f, 0.5f, 0.5f))
        vm.setRatio(StyleRatio.PORTRAIT) // 같은 비율 — 그대로
        assertEquals(2f, vm.state.value.cropOf("0").scale)
        vm.setRatio(StyleRatio.SQUARE)
        assertEquals(StyleCropState.DEFAULT, vm.state.value.cropOf("0"))
        next(vm)
        assertEquals(1, vm.state.value.images.single().tags.size)
        assertEquals(1f, vm.state.value.images.single().photo.aspect, 0.001f)
    }

    @Test fun 캡슐_강조는_열_때_한_번_태그에서_돌아와도_없다() = runBlocking {
        val vm = open()
        assertTrue(vm.claimRatioPop())
        assertFalse(vm.claimRatioPop())
        val touched = open()
        touched.setRatio(StyleRatio.PORTRAIT)
        assertFalse(touched.claimRatioPop())
        val back = open()
        next(back)
        back.stepBack()
        assertFalse(back.claimRatioPop())
        val resumedOnTag = open(StyleWriteStep.TAG)
        resumedOnTag.stepBack()
        assertFalse(resumedOnTag.claimRatioPop())
    }
}
