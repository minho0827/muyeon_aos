package com.muyeon.app.ui.portfolio

import android.graphics.Bitmap
import com.muyeon.app.ui.resume.ResumeData
import com.muyeon.data.common.PortfolioVideoJson
import com.muyeon.domain.model.video.PortfolioVideo
import com.muyeon.domain.model.video.ThumbFit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** ★ 2026-12-23 포트폴리오 영상 — 올리기 상태(취소·실패·다시·표지만 바꾸기) · 인코딩 계획 · 이력서 저장 왕복. */
@OptIn(ExperimentalCoroutinesApi::class)
class PortfolioVideoSlotsTest {
    private fun tmp(ext: String) = File.createTempFile("pvtest", ".$ext").apply { writeText("x"); deleteOnExit() }

    private class Fake(val tmp: (String) -> File) : PortfolioVideoProcessor, PortfolioVideoUploader {
        var encodes = 0; var uploads = 0; var posters = 0
        var fail = false
        var gate: CompletableDeferred<Unit>? = null
        var lastFile: File? = null
        override suspend fun info(source: String) = SourceVideoInfo(75.0, 540, 960)
        override suspend fun encode(source: String, startSec: Double, endSec: Double, onProgress: (Int) -> Unit): EncodedVideo {
            encodes++; onProgress(40); gate?.await()
            return EncodedVideo(tmp("mp4").also { lastFile = it }, endSec - startSec, 540, 960)
        }
        override suspend fun cover(source: String, atSec: Double, aspect: Double, cropX: Double, cropY: Double) = tmp("jpg")
        override suspend fun strip(source: String, seconds: Double, count: Int, onFrame: (Int, Bitmap) -> Unit) = Unit
        override suspend fun upload(video: File, poster: File, onProgress: (Int) -> Unit): UploadedVideo {
            uploads++; if (fail) throw java.io.IOException("끊김"); onProgress(100)
            return UploadedVideo("/v", "/p")
        }
        override suspend fun uploadPoster(poster: File): String { posters++; if (fail) throw java.io.IOException("끊김"); return "/p2" }
    }

    private fun TestScope.make(f: Fake) = PortfolioVideoSlots(this, f, f)
    private fun draft(id: String = "new-00001") = VideoDraft(
        PortfolioVideo(id, "content://x", "", duration = 75.0, start = 10.0, end = 40.0, coverAt = 12.0, width = 540, height = 960), "content://x", tmp("jpg"),
    )
    private val saved = PortfolioVideo("old-00001", "/v0", "/p0", duration = 20.0)

    @Test fun `올리면 파일 기준 초로 바뀌고 표지 장면도 옮겨진다`() = runTest(StandardTestDispatcher()) {
        val f = Fake(::tmp); val s = make(f)
        s.load(emptyList()); s.add(draft()); assertTrue(s.busy && s.changed)
        runCurrent()
        val v = s.videos().single()
        assertEquals(listOf(0.0, 30.0, 30.0, 2.0), listOf(v.start, v.end, v.duration, v.coverAt))
        assertEquals("/v" to "/p", v.url to v.posterUrl)
        assertFalse(f.lastFile!!.exists())
    }

    @Test fun `취소하면 칸이 비고 저장 목록에 없다`() = runTest(StandardTestDispatcher()) {
        val f = Fake(::tmp).apply { gate = CompletableDeferred() }; val s = make(f)
        s.load(listOf(saved)); s.add(draft()); runCurrent()
        assertEquals(40, s.slots[1].progress)
        s.cancel("new-00001"); f.gate!!.complete(Unit); runCurrent()
        assertEquals(listOf(saved), s.videos()); assertEquals(0, f.uploads); assertFalse(s.changed)
    }

    @Test fun `전송만 실패하면 다시 올릴 때 변환을 또 하지 않는다`() = runTest(StandardTestDispatcher()) {
        val f = Fake(::tmp).apply { fail = true }; val s = make(f)
        s.load(emptyList()); s.add(draft()); runCurrent()
        assertTrue(s.failed && !s.busy && s.changed); assertTrue(s.videos().isEmpty())
        f.fail = false; s.retry("new-00001"); runCurrent()
        assertEquals(1, f.encodes); assertEquals(2, f.uploads); assertEquals(1, s.videos().size)
    }

    @Test fun `썸네일·제목·구간만 바꾸면 표지를 올리지 않고 비율을 바꾸면 표지만 올린다`() = runTest(StandardTestDispatcher()) {
        val f = Fake(::tmp); val s = make(f); s.load(listOf(saved))
        s.apply(VideoDraft(saved.copy(title = "새 제목", thumbZoom = 2.0, end = 10.0), null, null)); runCurrent()
        assertEquals(0, f.posters); assertEquals("/p0", s.videos().single().posterUrl)
        s.apply(VideoDraft(s.videos().single().copy(ratio = "1:1"), null, tmp("jpg"))); assertTrue(s.busy); runCurrent()
        assertEquals(1, f.posters); assertEquals(0, f.uploads); assertEquals("/p2", s.videos().single().posterUrl)
    }

    @Test fun `표지 올리기가 실패한 뒤 취소하면 바꾸기 전으로 돌아간다`() = runTest(StandardTestDispatcher()) {
        val f = Fake(::tmp).apply { fail = true }; val s = make(f); s.load(listOf(saved))
        s.apply(VideoDraft(saved.copy(ratio = "1:1"), null, tmp("jpg"))); runCurrent()
        assertTrue(s.failed); s.cancel(saved.id)
        assertEquals(listOf(saved), s.videos()); assertFalse(s.changed)
    }

    @Test fun `세 개가 차면 더 넣지 않고 순서·숨김은 바뀐 것으로 본다`() = runTest(StandardTestDispatcher()) {
        val s = make(Fake(::tmp)); val three = listOf(saved, saved.copy(id = "old-00002"), saved.copy(id = "old-00003")); s.load(three)
        s.add(draft()); assertEquals(3, s.slots.size); assertFalse(s.changed)
        s.moveFirst("old-00003"); assertEquals("old-00003", s.videos().first().id); assertTrue(s.changed)
        s.load(three); s.setHidden(saved.id, true); assertTrue(s.changed)
    }

    @Test fun `인코딩 계획 — 60초 40MiB 는 1080p, 원본보다 키우지 않고 너무 길면 고정 단계만`() {
        val max = 40L * 1024 * 1024
        val p = VideoEncodePlan.make(60.0, max, 1080)!!
        assertEquals(1080, p.shortSide); assertTrue(p.videoBitrate!! in 4_500_000..5_000_000)
        assertEquals(8_000_000, VideoEncodePlan.make(10.0, max, 1080)!!.videoBitrate)
        assertEquals(480, VideoEncodePlan.make(60.0, max, 480)!!.shortSide)
        assertEquals(540, VideoEncodePlan.make(300.0, max, 1080)!!.shortSide)
        assertNull(VideoEncodePlan.make(3600.0, max, 1080)); assertNull(VideoEncodePlan.make(0.0, max, 1080))
        assertEquals(listOf(720, 480), VideoEncodePlan.attempts(3600.0, max, 1080).map { it.shortSide })
        assertEquals(4, VideoEncodePlan.attempts(60.0, max, 1080).size)
    }

    @Test fun `이력서 왕복 — 모든 값이 남고 빈 목록은 실리고 못 읽었으면 키가 없다`() {
        val v = saved.copy(title = "작품", start = 1.5, end = 9.0, coverAt = 3.25, width = 1280, height = 720, ratio = "9:16", cropX = 0.2, cropY = 0.7,
            thumbX = 0.1, thumbY = 0.9, thumbZoom = 2.5, thumbFit = ThumbFit.FIT, hidden = true, createdAt = "2026-12-23T00:00:00.000Z")
        val back = ResumeData.from(JSONObject(ResumeData(portfolioVideos = listOf(v)).toJson().toString()))
        assertEquals(listOf(v), back.portfolioVideos)
        assertEquals(0, ResumeData(portfolioVideos = emptyList()).toJson().getJSONArray(PortfolioVideoJson.KEY).length())
        assertFalse(ResumeData(portfolioVideos = null).toJson().has(PortfolioVideoJson.KEY))
    }

    @Test fun `못 뽑은 장면 칸은 가까운 칸으로 채운다`() {
        assertEquals(null, nearestFrame(emptyMap<Int, String>(), 3))
        assertEquals("a", nearestFrame(mapOf(0 to "a", 9 to "b"), 3))
        assertEquals("b", nearestFrame(mapOf(0 to "a", 9 to "b"), 7))
        assertEquals("c", nearestFrame(mapOf(0 to "a", 3 to "c"), 3))
    }
}
