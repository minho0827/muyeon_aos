package com.muyeon.app.ui.portfolio

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.muyeon.domain.model.video.VideoGeometry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** 고른 영상의 길이·크기(회전 적용 뒤). */
data class SourceVideoInfo(val seconds: Double, val width: Int, val height: Int) {
    val aspect: Double get() = width.toDouble() / height
}

/** 올릴 준비가 끝난 파일 — 구간만 담겨 있다. 크기는 회전을 적용한 값. */
data class EncodedVideo(val file: File, val seconds: Double, val width: Int, val height: Int)

/** 영상 가공 — 화면·업로드 흐름은 이 약속만 안다(시험에서 가짜로 바꾼다). */
interface PortfolioVideoProcessor {
    suspend fun info(source: String): SourceVideoInfo?
    /** [startSec]~[endSec] 만 mp4 로 다시 쓴다. [onProgress] 0~100. 취소하면 만들던 파일을 지운다. */
    suspend fun encode(source: String, startSec: Double, endSec: Double, onProgress: (Int) -> Unit): EncodedVideo
    /** 표지 — [atSec] 장면을 [aspect]·자리대로 잘라 긴 변 1080 JPEG 로. 못 뽑으면 null. */
    suspend fun cover(source: String, atSec: Double, aspect: Double, cropX: Double, cropY: Double): File?
    /** 구간 띠에 깔 작은 그림 [count] 장(차례로 [onFrame]). */
    suspend fun strip(source: String, seconds: Double, count: Int, onFrame: (Int, Bitmap) -> Unit)
}

/**
 * ★ 2026-12-23 포트폴리오 영상 가공 — PACERA imageeditor/StoryVideoProcessor.kt 이식.
 *   더한 것: 시작~끝 구간, 진행률, 취소, 표지 장면 고르기·비율 자르기. 상한 40MiB(서버 50MB), 표지 긴 변 1080.
 *   iOS 와 값을 맞춘다 — 한쪽만 바꾸면 같은 영상이 두 앱에서 다르게 올라간다.
 */
@OptIn(UnstableApi::class)
class MediaPortfolioVideoProcessor(private val context: Context) : PortfolioVideoProcessor {

    class TooLargeException(bytes: Long) : Exception("변환 뒤에도 $bytes 바이트")

    override suspend fun info(source: String): SourceVideoInfo? = withContext(Dispatchers.IO) { read(source) }

    override suspend fun encode(source: String, startSec: Double, endSec: Double, onProgress: (Int) -> Unit): EncodedVideo =
        withContext(Dispatchers.IO) {
            val src = read(source)
            val seconds = endSec - startSec
            val short = src?.let { min(it.width, it.height) }
            val hdr = isHdr(source)
            var lastBytes = 0L
            for (plan in VideoEncodePlan.attempts(seconds, MAX_BYTES, short)) {
                val out = PortfolioVideoCache.newFile(context, "mp4")
                var keep = false
                try {
                    // 원본 크기를 모르면 크기는 건드리지 않는다(작은 영상을 키우지 않게).
                    val height = src?.takeIf { short != null && plan.shortSide < short }
                        ?.let { even(it.height.toDouble() * plan.shortSide / min(it.width, it.height)) }
                    transform(source, out, startSec, endSec, height, plan.videoBitrate, hdr, onProgress)
                    if (out.length() <= MAX_BYTES) {
                        val made = read(out.absolutePath) ?: throw IllegalStateException("변환 결과를 읽지 못함")
                        keep = true
                        return@withContext EncodedVideo(out, made.seconds, made.width, made.height)
                    }
                    lastBytes = out.length()
                } finally {
                    if (!keep) out.delete()
                }
            }
            throw TooLargeException(lastBytes)
        }

    override suspend fun cover(source: String, atSec: Double, aspect: Double, cropX: Double, cropY: Double): File? =
        withContext(Dispatchers.IO) {
            val frame = withRetriever(source) { r -> frame(r, atSec, COVER_SOURCE_SIDE) } ?: return@withContext null
            ensureActive()
            val c = VideoGeometry.crop(frame.width.toDouble(), frame.height.toDouble(), aspect, cropX, cropY)
            val w = c.width.roundToInt().coerceIn(1, frame.width)
            val h = c.height.roundToInt().coerceIn(1, frame.height)
            val cut = Bitmap.createBitmap(frame, c.left.roundToInt().coerceIn(0, frame.width - w), c.top.roundToInt().coerceIn(0, frame.height - h), w, h)
            val scale = COVER_MAX_SIDE.toDouble() / max(w, h)
            val out = if (scale < 1) Bitmap.createScaledBitmap(cut, max(1, (w * scale).roundToInt()), max(1, (h * scale).roundToInt()), true) else cut
            PortfolioVideoCache.newFile(context, "jpg").also { f -> f.outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 88, it) } }
        }

    override suspend fun strip(source: String, seconds: Double, count: Int, onFrame: (Int, Bitmap) -> Unit) {
        withContext(Dispatchers.IO) {
            withRetriever(source) { r ->
                for (i in 0 until count) {
                    ensureActive()
                    val us = (seconds * (i + 0.5) / count * 1_000_000).toLong()
                    // 띠는 정확한 장면이 아니어도 된다 — 가까운 키프레임이 훨씬 빠르다.
                    val b = if (Build.VERSION.SDK_INT >= 27) r.getScaledFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, STRIP_SIDE, STRIP_SIDE)
                    else r.getFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    if (b != null) withContext(Dispatchers.Main) { onFrame(i, b) }
                }
            }
        }
    }

    // ── 안쪽 ──

    private fun frame(r: MediaMetadataRetriever, atSec: Double, side: Int): Bitmap? {
        val us = (atSec * 1_000_000).toLong().coerceAtLeast(0)
        fun at(option: Int): Bitmap? = if (Build.VERSION.SDK_INT >= 27) r.getScaledFrameAtTime(us, option, side, side) else r.getFrameAtTime(us, option)
        return at(MediaMetadataRetriever.OPTION_CLOSEST) ?: at(MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: r.frameAtTime
    }

    private inline fun <T> withRetriever(source: String, block: (MediaMetadataRetriever) -> T?): T? {
        val r = MediaMetadataRetriever()
        return try {
            when {
                source.startsWith("http") -> r.setDataSource(source, HashMap())
                source.startsWith("content:") || source.startsWith("file:") -> r.setDataSource(context, Uri.parse(source))
                else -> r.setDataSource(source)
            }
            block(r)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w(TAG, "영상 읽기 실패 ${e.message}")
            null
        } finally {
            runCatching { r.release() }
        }
    }

    private fun read(source: String): SourceVideoInfo? = withRetriever(source) { r ->
        fun int(key: Int) = r.extractMetadata(key)?.toIntOrNull()
        val ms = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        val w = int(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
        val h = int(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
        val turned = (int(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) ?: 0) % 180 != 0
        if (ms == null || ms <= 0 || w == null || h == null || w <= 0 || h <= 0) null
        else SourceVideoInfo(ms / 1000.0, if (turned) h else w, if (turned) w else h)
    }

    /** 밝기 범위가 넓은(HDR) 영상 — 그대로 두면 다른 기기·웹에서 못 열 수 있어 보통 영상으로 바꾼다. */
    private fun isHdr(source: String): Boolean = Build.VERSION.SDK_INT >= 30 && withRetriever(source) { r ->
        val t = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COLOR_TRANSFER)?.toIntOrNull()
        t == MediaFormat.COLOR_TRANSFER_ST2084 || t == MediaFormat.COLOR_TRANSFER_HLG
    } == true

    /**
     * ⚠️ Transformer 는 만든 스레드에서만 다룰 수 있다 — 메인에서 만들고 시작·진행률·취소도 메인에서 한다(PACERA 실기기 사고).
     *   실제 인코딩은 Transformer 가 제 스레드에서 한다.
     */
    private suspend fun transform(
        source: String, output: File, startSec: Double, endSec: Double,
        height: Int?, videoBitrate: Int?, hdr: Boolean, onProgress: (Int) -> Unit,
    ): Unit = withContext(Dispatchers.Main) {
        val item = MediaItem.Builder().setUri(if (source.startsWith("/")) Uri.fromFile(File(source)) else Uri.parse(source))
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs((startSec * 1000).toLong()).setEndPositionMs((endSec * 1000).toLong()).build(),
            ).build()
        val edited = EditedMediaItem.Builder(item)
            .apply { if (height != null) setEffects(Effects(emptyList(), listOf(Presentation.createForHeight(height)))) }
            .build()
        val composition = Composition.Builder(EditedMediaItemSequence(edited))
            .apply { if (hdr) setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL) }
            .build()
        coroutineScope {
            var transformer: Transformer? = null
            val ticker = launch {
                val holder = ProgressHolder()
                while (isActive) {
                    delay(150)
                    if (transformer?.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) onProgress(holder.progress)
                }
            }
            try {
                suspendCancellableCoroutine { cont ->
                    val t = Transformer.Builder(context)
                        .apply {
                            if (videoBitrate != null) setEncoderFactory(
                                DefaultEncoderFactory.Builder(context)
                                    .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(videoBitrate).build())
                                    .build(),
                            )
                        }
                        .setVideoMimeType(MimeTypes.VIDEO_H264)
                        .setAudioMimeType(MimeTypes.AUDIO_AAC)
                        .addListener(object : Transformer.Listener {
                            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                                if (cont.isActive) cont.resume(Unit)
                            }

                            override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                                if (cont.isActive) cont.resumeWithException(exportException)
                            }
                        })
                        .build()
                    transformer = t
                    t.start(composition, output.absolutePath)
                    cont.invokeOnCancellation {
                        // 취소가 다른 스레드에서 와도 메인에서 멈춘다.
                        android.os.Handler(android.os.Looper.getMainLooper()).post { runCatching { t.cancel() }; output.delete() }
                    }
                }
            } finally {
                ticker.cancel()
            }
        }
    }

    private fun even(v: Double): Int = ((v / 2).roundToInt() * 2).coerceAtLeast(2)

    private companion object {
        const val TAG = "PortfolioVideo"
        const val MAX_BYTES = 40L * 1024 * 1024
        const val COVER_MAX_SIDE = 1080
        /** 비율로 잘라도 1080 가까이 남게 조금 크게 뽑는다. */
        const val COVER_SOURCE_SIDE = 1920
        const val STRIP_SIDE = 160
    }
}

/** 영상 임시 파일 — PACERA ImageEditorCache 중 쓰는 부분만. 화면을 나갈 때 지우고, 남은 것은 하루 뒤 정리한다. */
object PortfolioVideoCache {
    private const val DIR = "portfolio_video"

    fun newFile(context: Context, ext: String): File = File(File(context.cacheDir, DIR).apply { mkdirs() }, "${UUID.randomUUID()}.$ext")

    /** 앱이 갑자기 꺼져 남은 파일 정리(편집 화면을 열 때). */
    fun prune(context: Context, olderThanMs: Long = 24L * 60 * 60 * 1000) {
        val cutoff = System.currentTimeMillis() - olderThanMs
        File(context.cacheDir, DIR).listFiles()?.forEach { if (it.lastModified() < cutoff) it.delete() }
    }
}
