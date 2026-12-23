package com.muyeon.app.ui.portfolio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.muyeon.domain.model.video.PortfolioVideo
import com.muyeon.domain.model.video.PortfolioVideoLimits
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

enum class SlotState { OK, ENCODING, UPLOADING, FAILED }

/** 편집 화면의 영상 한 칸. */
data class VideoSlot(
    val video: PortfolioVideo,
    val state: SlotState = SlotState.OK,
    /** 0~100 */
    val progress: Int = 0,
    /** 아직 서버에 없는 표지(또는 방금 바꾼 표지) — 있으면 이걸 그린다. */
    val localPoster: File? = null,
    /** 새로 고른 원본(content://). null 이면 이미 올린 영상. */
    val source: String? = null,
    /** 원본 기준 구간·표지(초) — [source] 가 있을 때만. 올린 뒤에는 파일 기준으로 바뀐다. */
    val cut: SourceCut? = null,
    /** 표지를 다시 올리는 중이면 되돌릴 이전 값. */
    val before: PortfolioVideo? = null,
) {
    val busy: Boolean get() = state == SlotState.ENCODING || state == SlotState.UPLOADING
    /** 화면에 그릴 표지 — 파일이면 file://, 아니면 서버 주소. */
    val poster: String get() = localPoster?.let { "file://" + it.absolutePath } ?: video.posterUrl
}

data class SourceCut(val start: Double, val end: Double, val coverAt: Double)

/** 편집기가 돌려주는 값. 새 영상이면 [source] 가 있고 [video] 의 초 값은 원본 기준이다. */
data class VideoDraft(val video: PortfolioVideo, val source: String?, val poster: File?)

/**
 * ★ 2026-12-23 편집 화면 영상 칸 상태 — 변환 → 올리기 → 완료, 취소·실패·다시 올리기.
 *   이력서 편집 ViewModel 안에 산다. 화면을 나가면([close]) 진행 중인 일을 멈추고 임시 파일을 지운다.
 */
class PortfolioVideoSlots(
    private val scope: CoroutineScope,
    private val processor: PortfolioVideoProcessor,
    private val uploader: PortfolioVideoUploader,
) {
    var slots by mutableStateOf(listOf<VideoSlot>())
        private set
    /** 한 번 띄우고 지울 안내. */
    var notice by mutableStateOf<String?>(null)
    private var initial: List<PortfolioVideo> = emptyList()
    private val jobs = HashMap<String, Job>()
    /** 변환은 끝났는데 올리기만 실패한 파일 — [다시 올리기]가 변환을 또 하지 않게. */
    private val encoded = HashMap<String, EncodedVideo>()

    val busy: Boolean get() = slots.any { it.busy }
    val failed: Boolean get() = slots.any { it.state == SlotState.FAILED }
    val room: Boolean get() = slots.size < PortfolioVideoLimits.MAX_COUNT
    /** 바꾼 내용이 있나 — 올리는 중·실패한 칸도 바뀐 것으로 본다. */
    val changed: Boolean get() = busy || failed || videos() != initial

    fun load(list: List<PortfolioVideo>) {
        initial = list
        slots = list.map { VideoSlot(it) }
    }

    /** 저장에 실을 목록(올리기가 끝난 것만 — 진행·실패 중에는 저장 자체를 막는다). */
    fun videos(): List<PortfolioVideo> = slots.filter { it.state == SlotState.OK }.map { it.video }

    fun get(id: String): VideoSlot? = slots.firstOrNull { it.video.id == id }

    fun add(d: VideoDraft) {
        if (!room || d.source == null) return
        val v = d.video
        slots = slots + VideoSlot(v, SlotState.ENCODING, 0, d.poster, d.source, SourceCut(v.start, v.end, v.coverAt))
        run(v.id) { uploadNew(v.id) }
    }

    /** 올린 영상 고치기 — 영상은 다시 올리지 않는다. 표지 장면·비율·자리가 바뀐 때만 표지를 새로 올린다. */
    fun apply(d: VideoDraft) {
        val old = get(d.video.id) ?: return
        if (d.poster == null || !d.video.coverDiffers(old.video)) {
            d.poster?.delete()
            update(d.video.id) { it.copy(video = d.video.copy(posterUrl = old.video.posterUrl)) }
            return
        }
        old.localPoster?.delete()
        update(d.video.id) { it.copy(video = d.video, state = SlotState.UPLOADING, progress = 0, localPoster = d.poster, before = old.video) }
        run(d.video.id) { uploadCover(d.video.id) }
    }

    fun retry(id: String) {
        val s = get(id)?.takeIf { it.state == SlotState.FAILED } ?: return
        if (s.before != null) {
            update(id) { it.copy(state = SlotState.UPLOADING, progress = 0) }
            run(id) { uploadCover(id) }
        } else {
            update(id) { it.copy(state = if (encoded[id] != null) SlotState.UPLOADING else SlotState.ENCODING, progress = 0) }
            run(id) { uploadNew(id) }
        }
    }

    /** 진행 취소·실패한 칸 지우기 — 새 영상은 칸을 비우고, 표지만 바꾸던 영상은 바꾸기 전으로 되돌린다. */
    fun cancel(id: String) {
        val s = get(id) ?: return
        jobs.remove(id)?.cancel()
        if (s.before != null) {
            s.localPoster?.delete()
            update(id) { VideoSlot(s.before) }
        } else {
            drop(s)
        }
    }

    fun remove(id: String) {
        val s = get(id) ?: return
        jobs.remove(id)?.cancel()
        drop(s)
    }

    fun moveFirst(id: String) {
        val s = get(id) ?: return
        slots = listOf(s) + slots.filter { it.video.id != id }
    }

    fun setHidden(id: String, hidden: Boolean) = update(id) { it.copy(video = it.video.copy(hidden = hidden)) }

    fun close() {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        encoded.values.forEach { it.file.delete() }
        encoded.clear()
        slots.forEach { it.localPoster?.delete() }
    }

    private fun drop(s: VideoSlot) {
        encoded.remove(s.video.id)?.file?.delete()
        s.localPoster?.delete()
        slots = slots.filter { it.video.id != s.video.id }
    }

    private fun run(id: String, work: suspend () -> Unit) {
        jobs[id]?.cancel()
        jobs[id] = scope.launch {
            try {
                work()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                update(id) { it.copy(state = SlotState.FAILED) }
                (e as? PortfolioVideoException)?.let { notice = it.message }
            }
        }
    }

    private suspend fun uploadNew(id: String) {
        val s = get(id) ?: return
        val src = s.source ?: return
        val cut = s.cut ?: return
        val made = encoded[id] ?: processor.encode(src, cut.start, cut.end) { p -> progress(id, SlotState.ENCODING, p) }.also {
            // 변환이 끝나는 순간 취소됐으면 파일을 남기지 않는다.
            if (get(id) == null) { it.file.delete(); return }
            encoded[id] = it
        }
        update(id) { it.copy(state = SlotState.UPLOADING, progress = 0) }
        val coverAt = (cut.coverAt - cut.start).coerceIn(0.0, made.seconds)
        // 표지는 미리보기 때 만든 그림 그대로. 못 만들었으면 결과물에서 다시 뽑는다.
        val poster = s.localPoster?.takeIf { it.exists() }
            ?: processor.cover(made.file.absolutePath, coverAt, s.video.ratio?.let { s.video.frameAspect } ?: (made.width.toDouble() / made.height), s.video.cropX, s.video.cropY)
                ?.also { f -> update(id) { it.copy(localPoster = f) } }
            ?: throw IllegalStateException("표지를 만들지 못함")
        val up = uploader.upload(made.file, poster) { p -> progress(id, SlotState.UPLOADING, p) }
        encoded.remove(id)?.file?.delete()
        update(id) {
            it.copy(
                video = it.video.copy(
                    url = up.url, posterUrl = up.posterUrl, duration = made.seconds, start = 0.0, end = made.seconds,
                    coverAt = coverAt, width = made.width, height = made.height,
                ).normalized(),
                state = SlotState.OK, progress = 100, source = null, cut = null,
            )
        }
        notice = "영상을 올렸어요."
    }

    private suspend fun uploadCover(id: String) {
        val s = get(id) ?: return
        val poster = s.localPoster ?: throw IllegalStateException("표지 없음")
        val url = uploader.uploadPoster(poster)
        update(id) { it.copy(video = it.video.copy(posterUrl = url), state = SlotState.OK, progress = 100, before = null) }
    }

    /** 전송 스레드에서 불린다 — 화면 상태는 [scope](메인)에서만 바꾼다. */
    private fun progress(id: String, state: SlotState, p: Int) {
        scope.launch { update(id) { if (it.state == state && p > it.progress) it.copy(progress = p) else it } }
    }

    private fun update(id: String, f: (VideoSlot) -> VideoSlot) {
        slots = slots.map { if (it.video.id == id) f(it) else it }
    }
}
