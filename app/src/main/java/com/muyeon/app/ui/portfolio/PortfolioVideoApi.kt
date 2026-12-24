package com.muyeon.app.ui.portfolio

import android.content.Context
import com.muyeon.app.BuildConfig
import com.muyeon.app.ui.common.AppHttp
import com.muyeon.app.utils.TokenManager
import com.muyeon.data.common.PortfolioVideoJson
import com.muyeon.domain.model.video.VideoScrap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.BufferedSink
import okio.source
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class UploadedVideo(val url: String, val posterUrl: String)

/** 편집 화면이 쓰는 올리기 약속. */
interface PortfolioVideoUploader {
    /** 영상 + 표지. [onProgress] 0~100. 코루틴을 취소하면 전송도 끊는다. */
    suspend fun upload(video: File, poster: File, onProgress: (Int) -> Unit): UploadedVideo
    /** 표지만 — 올린 뒤 비율·자리·장면을 바꿨을 때. */
    suspend fun uploadPoster(poster: File): String
}

/** 찜한 영상 — 재생 화면·찜 화면이 쓴다. */
interface VideoScrapSource {
    suspend fun list(): Result<List<VideoScrap>>
    /** 이 회원 영상 중 내가 찜한 것. 비회원이면 빈 목록. */
    suspend fun ids(ownerId: Long): Set<String>
    suspend fun set(ownerId: Long, videoId: String, on: Boolean): Result<Unit>
}

/** ★ 2026-12-23 포트폴리오 영상 서버 호출 — 올리기(스트리밍·진행률·취소) + 찜. */
class PortfolioVideoApi(context: Context) : PortfolioVideoUploader, VideoScrapSource {
    private val app = context.applicationContext
    private fun token(): String? = TokenManager.getAccessToken(app)

    private val base = BuildConfig.API_BASE_URL.trimEnd('/') + "/api"

    /** 영상은 크다 — 느린 통신에서도 끊기지 않게 쓰기·읽기를 길게 둔다(서버가 S3 로 넘기는 동안 답이 늦다). */
    private val uploadClient by lazy {
        AppHttp.client.newBuilder().connectTimeout(20, TimeUnit.SECONDS).writeTimeout(90, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS).retryOnConnectionFailure(false).build()
    }

    override suspend fun upload(video: File, poster: File, onProgress: (Int) -> Unit): UploadedVideo {
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("video", "video.mp4", ProgressFileBody(video, "video/mp4".toMediaType(), onProgress))
            .addFormDataPart("poster", "poster.jpg", poster.asRequestBody("image/jpeg".toMediaType()))
            .build()
        val o = JSONObject(send(uploadClient, request("/uploads/portfolio-video").post(body).build()))
        val url = o.optString("url")
        val posterUrl = o.optString("posterUrl")
        if (url.isEmpty() || posterUrl.isEmpty()) throw IOException("올린 주소를 받지 못함")
        return UploadedVideo(url, posterUrl)
    }

    override suspend fun uploadPoster(poster: File): String {
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("file", "poster.jpg", poster.asRequestBody("image/jpeg".toMediaType())).build()
        return JSONObject(send(uploadClient, request("/uploads/image").post(body).build())).optString("url")
            .ifEmpty { throw IOException("올린 주소를 받지 못함") }
    }

    override suspend fun list(): Result<List<VideoScrap>> = call { PortfolioVideoJson.scraps(send(AppHttp.client, request("/me/video-scraps").get().build())) }

    override suspend fun ids(ownerId: Long): Set<String> {
        if (token().isNullOrBlank()) return emptySet()
        return call {
            val a = JSONObject(send(AppHttp.client, request("/portfolio-videos/$ownerId/scraps").get().build())).optJSONArray("ids")
            (0 until (a?.length() ?: 0)).map { a!!.optString(it) }.toSet()
        }.getOrDefault(emptySet())
    }

    override suspend fun set(ownerId: Long, videoId: String, on: Boolean): Result<Unit> = call {
        val r = request("/portfolio-videos/$ownerId/$videoId/scrap")
        send(AppHttp.client, (if (on) r.post("".toRequestBody(null)) else r.delete()).build())
        Unit
    }

    private suspend fun <T> call(block: suspend () -> T): Result<T> = withContext(Dispatchers.IO) {
        try {
            Result.success(block())
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun request(path: String) = Request.Builder().url(base + path)
        .apply { token()?.takeIf { it.isNotBlank() }?.let { addHeader("Authorization", "Bearer $it") } }

    private suspend fun send(client: okhttp3.OkHttpClient, req: Request): String = suspendCancellableCoroutine { cont ->
        val c = client.newCall(req)
        cont.invokeOnCancellation { runCatching { c.cancel() } }
        c.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { if (cont.isActive) cont.resumeWithException(e) }
            override fun onResponse(call: Call, response: Response) {
                val r = runCatching {
                    response.use {
                        val text = it.body?.string().orEmpty()
                        if (!it.isSuccessful) throw PortfolioVideoException(it.code, message(text) ?: "요청에 실패했습니다.")
                        text
                    }
                }
                if (cont.isActive) r.fold({ cont.resume(it) }, { cont.resumeWithException(it) })
            }
        })
    }

    private fun message(text: String): String? = runCatching {
        JSONObject(text).let { o -> o.optJSONArray("message")?.optString(0) ?: o.optString("message") }.takeIf { it.isNotBlank() && it != "null" }
    }.getOrNull()
}

/** 서버가 거절한 이유(문구 그대로 보여 준다). */
class PortfolioVideoException(val code: Int, message: String) : IOException(message)

/** 파일을 통째로 메모리에 올리지 않고 조금씩 보내며 진행률을 알린다. */
internal class ProgressFileBody(private val file: File, private val type: MediaType, private val onProgress: (Int) -> Unit) : RequestBody() {
    override fun contentType() = type
    override fun contentLength() = file.length()

    override fun writeTo(sink: BufferedSink) {
        val total = file.length().coerceAtLeast(1)
        var sent = 0L
        var last = -1
        file.source().use { src ->
            while (true) {
                val n = src.read(sink.buffer, 64L * 1024)
                if (n < 0) break
                sink.flush()
                sent += n
                val p = (sent * 100 / total).toInt()
                if (p != last) { last = p; onProgress(p) }
            }
        }
    }
}
