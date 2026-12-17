package com.muyeon.app.ui.blocks.debug

import android.content.Context
import com.muyeon.app.ui.blocks.BlockPhotoSource
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * ★ 2026-12-17 디버그 전용 — 글 · 사진 블록 화면(레슨 · 채용 쓰기, 레슨 상세)용 가짜 서버 + 가짜 사진 고르기.
 *   PointsStub 이 CoverStub 다음에 여기에 묻는다. 모르는 길이면 null.
 *   사진 = 기기 안 디버그 자산(beet/NN.jpg). 고르기는 캐시 폴더로 복사한 file:// 주소(올리기 때 그대로 읽힌다).
 */
object BlocksStub {
    /** 레슨 501 · 채용 601 — legacy=true 면 contentBlocks 없는 예전 글(소개 + 상세 이미지). */
    @Volatile var legacy: Boolean = false

    fun asset(n: Int) = "file:///android_asset/beet/%02d.jpg".format(n)

    /** 고를 때마다 다음 사진 n 장(00 · 02 · 03 …). */
    private var next = 0
    private val FILES = listOf(0) + (2..45).toList()

    fun reset(legacy: Boolean) { this.legacy = legacy; next = 0 }

    /** 가짜 사진 고르기 — 사진 [count] 장을 캐시로 복사해 file:// 로 돌려준다. */
    fun installPicker(count: Int) {
        BlockPhotoSource.debugFake = { ctx: Context, room: Int ->
            (0 until minOf(count, room)).map { copy(ctx, FILES[(next++) % FILES.size]) }
        }
    }

    private fun copy(ctx: Context, n: Int): String {
        val out = File(ctx.cacheDir, "blocks-debug-%02d.jpg".format(n))
        if (!out.exists()) ctx.assets.open("beet/%02d.jpg".format(n)).use { i -> out.outputStream().use { i.copyTo(it) } }
        return android.net.Uri.fromFile(out).toString()
    }

    val LONG_TEXT = (1..12).joinToString("\n") { "${it}번째 줄 — 발레 기초 스트레칭과 바 워크를 차근차근 익혀요" }

    fun blocksJson(): JSONArray = JSONArray()
        .put(JSONObject().put("type", "text").put("text", "레슨 첫 글\n" + LONG_TEXT))
        .put(JSONObject().put("type", "image").put("url", asset(2)))
        .put(JSONObject().put("type", "text").put("text", "사진 사이 글"))
        .put(JSONObject().put("type", "image").put("url", asset(3)))
        .put(JSONObject().put("type", "text").put("text", "마지막 글"))

    fun route(method: String, path: String): Pair<Int, String>? {
        if (method != "GET") return null
        return when {
            path == "/lesson-products/501" -> 200 to lesson().toString()
            path == "/lesson-products/501/available-slots" -> 200 to "[]"
            path == "/lesson-products/501/similar" -> 200 to "[]"
            path == "/jobs/601" -> 200 to job().toString()
            else -> null
        }
    }

    private fun lesson(): JSONObject = JSONObject()
        .put("id", 501).put("title", "블록 시험 레슨").put("genre", "발레").put("level", "입문")
        .put("lessonKind", "REGULAR").put("description", if (legacy) "예전 소개 글" else "레슨 첫 글\n" + LONG_TEXT)
        // 예전 글 = 대표 사진(00) + 상세 이미지(04 · 05) 따로 · 새 글 = 대표 사진이 블록 첫 사진(02)
        .put("images", JSONArray().put(if (legacy) asset(0) else asset(2)))
        .put("detailType", if (legacy) "IMAGE" else "TEXT")
        .put("detailImages", JSONArray().put(asset(4)).put(asset(5)))
        .put("contentBlocks", if (legacy) JSONObject.NULL else blocksJson())
        .put("place", "무용연 스튜디오").put("address", "서울 강남구").put("region", "서울")
        .put("schedule", JSONArray().put(JSONObject().put("dayOfWeek", 1).put("startTime", "19:00")))
        .put("duration", 60).put("maxParticipants", 8).put("price", 20000)
        .put("status", "ACTIVE").put("teacher", JSONObject().put("id", 7).put("name", "시험 강사"))

    private fun job(): JSONObject = JSONObject()
        .put("id", 601).put("title", "블록 시험 공고").put("genre", "발레").put("job", "강사").put("region", "서울")
        .put("fields", JSONArray().put("ballet")).put("status", "OPEN")
        .put("description", if (legacy) "예전 공고 설명" else "레슨 첫 글")
        .put("detailType", if (legacy) "IMAGE" else "TEXT")
        .put("detailImages", JSONArray().put(asset(4)))
        .put("contentBlocks", if (legacy) JSONObject.NULL else blocksJson())
}
