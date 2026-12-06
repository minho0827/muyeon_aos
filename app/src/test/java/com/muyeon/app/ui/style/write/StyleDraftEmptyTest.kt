package com.muyeon.app.ui.style.write

import com.muyeon.domain.model.style.StyleImage
import com.muyeon.domain.model.style.StylePhoto
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * ★ 12-06 [삭제하고 나가기] 뒤 다음 [+]에 빈 쓰던 글로 이어 쓰기를 묻던 문제.
 *   1) 나간 뒤에는 어떤 저장도 다시 쓰던 글을 만들지 않는다(문지기).
 *   2) 넘긴 사진이 0장인 쓰던 글은 저장하지 않고(있던 것도 지움), 읽을 때 JSON 이 깨졌거나 남은 사진 파일이 0장이면
 *      없는 글로 보고 폴더째 지운다(iOS a4b8a61 과 같게).
 *   3) 넘긴 사진이 없으면 나가기 창은 "작성 중인 내용이 사라져요"(남긴다고 말하지 않는다).
 */
class StyleDraftEmptyTest {
    private lateinit var base: File
    private lateinit var files: StyleWriteFiles

    @Before fun setUp() {
        base = Files.createTempDirectory("style_draft_test").toFile()
        files = StyleWriteFiles(null, { base }, { it.removePrefix("file://") })
    }

    @After fun tearDown() { base.deleteRecursively() }

    private fun draftDir() = base.walkTopDown().first { it.isDirectory && it.name == "draft" }

    private fun empty() = StyleDraftSnapshot(
        StyleWriteStep.PICK, StyleRatio.PORTRAIT, emptyList(), StylePickSelection.EMPTY, null,
        emptyList(), emptyList(), "", "", null, emptyList(), null, null,
    )

    /** 실제 사진 파일 1장(src + crop)을 만든 쓰던 글. */
    private fun withPhoto(): StyleDraftSnapshot {
        files.hasDraft() // 계정 폴더 만들기
        val dir = draftDir()
        val src = File(dir, "src_0.jpg").apply { writeBytes(byteArrayOf(1)) }
        val crop = File(dir, "crop_0_portrait.jpg").apply { writeBytes(byteArrayOf(1)) }
        return empty().copy(
            step = StyleWriteStep.TAG,
            picks = listOf(StylePick("0", src.absolutePath, 30, 40)),
            selection = StylePickSelection(listOf("0"), "0", false),
            croppedRatio = StyleRatio.PORTRAIT,
            sources = listOf("0"),
            images = listOf(StyleImage(StylePhoto(fileUri(crop.absolutePath), 30, 40), emptyList())),
        )
    }

    private fun gate(): StyleDraftGate {
        var owned = false
        return StyleDraftGate({ owned }, { owned = it })
    }

    // ── 1) 나가기 뒤 다시 만들지 않기 ──

    @Test fun 삭제하고_나가기_뒤에는_저장이_다시_오지_않는다() {
        val g = gate()
        g.owned = true
        val snap = withPhoto()
        assertEquals(StyleDraftGate.Action.SAVE, g.persistAction(false, snap))
        assertEquals(StyleDraftGate.Action.DELETE, g.leaveAction(isEdit = false, keep = false, snap = snap))
        // 화면이 내려가는 사이 ON_STOP · 늦게 끝난 사진 작업 → persist()
        assertEquals(StyleDraftGate.Action.NONE, g.persistAction(false, snap))
        // 사진 결과가 늦게 와서 다시 맡아도 나간 화면은 저장하지 않는다
        g.owned = true
        assertEquals(StyleDraftGate.Action.NONE, g.persistAction(false, snap))
        // 나가기를 두 번 눌러도 한 번만
        assertEquals(StyleDraftGate.Action.NONE, g.leaveAction(false, true, snap))
    }

    @Test fun 나가기는_넘긴_사진이_있을_때만_남긴다() {
        val g1 = gate().apply { owned = true }
        assertEquals(StyleDraftGate.Action.SAVE, g1.leaveAction(false, true, withPhoto()))
        val g2 = gate().apply { owned = true }
        assertEquals(StyleDraftGate.Action.DELETE, g2.leaveAction(false, true, empty().copy(title = "글만")))
        // 고르기만 하고 [다음]을 안 누름 — 고른 사진 파일은 있어도 남기지 않는다
        val g3 = gate().apply { owned = true }
        assertEquals(StyleDraftGate.Action.DELETE, g3.leaveAction(false, true, withPhoto().copy(images = emptyList(), sources = emptyList())))
    }

    @Test fun 맡지_않은_화면이나_고치기는_건드리지_않는다() {
        assertEquals(StyleDraftGate.Action.NONE, gate().leaveAction(false, false, withPhoto()))
        assertEquals(StyleDraftGate.Action.NONE, gate().apply { owned = true }.leaveAction(true, false, withPhoto()))
        assertEquals(StyleDraftGate.Action.NONE, gate().apply { owned = true }.persistAction(true, withPhoto()))
    }

    @Test fun 지우기는_JSON과_사진을_모두_지우고_그_뒤_차례의_저장은_없다() = runBlocking {
        val snap = withPhoto()
        files.saveDraft(snap)
        assertTrue(files.hasDraft())
        val g = gate().apply { owned = true }
        // VM 순서 그대로: leave → (나간 뒤 persist 는 문지기가 막는다)
        if (g.leaveAction(false, false, snap) == StyleDraftGate.Action.DELETE) files.deleteDraft()
        if (g.persistAction(false, snap) == StyleDraftGate.Action.SAVE) files.saveDraft(snap)
        assertFalse(files.hasDraft())
        assertTrue(draftDir().listFiles().orEmpty().isEmpty())
        assertNull(files.loadDraft())
    }

    // ── 2) 사진 없는 쓰던 글 ──

    @Test fun 사진_없는_쓰던_글은_저장하지_않고_있던_것도_지운다() = runBlocking {
        files.saveDraft(withPhoto())
        assertTrue(files.hasDraft())
        files.saveDraft(empty().copy(title = "제목만", body = "글만"))
        assertFalse(files.hasDraft())
        assertFalse(File(draftDir(), "draft.json").exists())
        // 고르기만 한 글(넘긴 사진 0장)도 저장하지 않는다 — 고른 사진 파일은 쓰는 중이라 그대로 둔다
        val pickOnly = withPhoto().copy(step = StyleWriteStep.PICK, images = emptyList(), sources = emptyList())
        files.saveDraft(pickOnly)
        assertFalse(File(draftDir(), "draft.json").exists())
        assertTrue(File(pickOnly.picks.first().path).exists())
        assertFalse(files.hasDraft())
    }

    @Test fun 깨진_JSON은_없는_글로_보고_폴더째_지운다() = runBlocking {
        files.saveDraft(withPhoto())
        val dir = draftDir()
        File(dir, "draft.json").writeText("{oops")
        assertFalse(files.hasDraft())
        assertFalse(File(dir, "src_0.jpg").exists())
        assertFalse(File(dir, "draft.json").exists())
    }

    @Test fun JSON이_없으면_고르는_중인_사진_파일은_지우지_않는다() {
        val snap = withPhoto()
        assertFalse(files.hasDraft())
        assertTrue(File(snap.picks.first().path).exists())
    }

    @Test fun 사진_파일이_사라진_JSON은_쓰던_글_없음_폴더도_지움() = runBlocking {
        // 예전 문제의 흔적 그대로: JSON 에는 사진이 있는데 파일은 지워진 상태
        val snap = withPhoto()
        files.saveDraft(snap)
        val dir = draftDir()
        dir.listFiles()!!.filter { it.name.startsWith("crop_") }.forEach { it.delete() }
        assertFalse(files.hasDraft())
        assertFalse(File(dir, "draft.json").exists())
        assertFalse(File(snap.picks.first().path).exists())
        assertNull(files.loadDraft())
    }

    // ── 3) 나가기 창 ──

    @Test fun 넘긴_사진이_없으면_남긴다는_창을_띄우지_않는다() {
        val snap = withPhoto()
        assertTrue(snap.canKeepDraft(isEdit = false))
        assertFalse(snap.canKeepDraft(isEdit = true))
        assertFalse(snap.copy(images = emptyList(), sources = emptyList()).canKeepDraft(isEdit = false))
        assertFalse(empty().copy(title = "제목").canKeepDraft(isEdit = false))
    }

    @Test fun 사진이_남아_있으면_이어_쓰기() = runBlocking {
        val snap = withPhoto()
        files.saveDraft(snap)
        assertTrue(files.hasDraft())
        val back = files.loadDraft()
        assertNotNull(back)
        assertEquals(snap, back)
    }

    @Test fun 사라진_사진만_빼고_남은_게_없으면_null() {
        val snap = empty().copy(
            step = StyleWriteStep.COMPOSE,
            picks = listOf(StylePick("0", "/gone/src_0.jpg", 1, 1)),
            selection = StylePickSelection(listOf("0"), "0", false),
            sources = listOf("0"),
            images = listOf(StyleImage(StylePhoto("file:///gone/crop_0.jpg", 1, 1), emptyList())),
            title = "제목",
        )
        assertNull(snap.withoutMissing({ false }, { false }))
        // 고른 사진 파일만 남고 넘긴 사진이 없어도 없는 글
        assertNull(snap.withoutMissing({ true }, { false }))
        // 서버 사진(고치기에서 넘어온 주소)은 파일 검사 없이 남는다
        val remote = snap.copy(images = listOf(StyleImage(StylePhoto("https://muyeon.co.kr/a.jpg", 1, 1), emptyList())))
        val kept = remote.withoutMissing({ false }, { false })!!
        assertEquals(1, kept.images.size)
        assertTrue(kept.picks.isEmpty())
        assertEquals(StyleWriteStep.COMPOSE, kept.step)
        // 사진이 하나도 안 남은 단계는 고르기로
        assertFalse(empty().hasPhotos)
    }
}
