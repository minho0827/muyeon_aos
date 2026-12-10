package com.muyeon.app.ui.style.debug

import android.content.Context
import android.util.Log
import com.muyeon.app.ui.common.AppHttp
import com.muyeon.app.ui.common.NativeHttp
import com.muyeon.domain.common.TokenStore
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONArray
import org.json.JSONObject
import org.koin.core.context.GlobalContext
import org.koin.dsl.module

/**
 * 디버그 전용 가짜 서버 — 진짜 앱 화면에서 스타일 흐름(목록·상세·고치기·태그·종류 팝업)을 돌린다. [install] 뒤의 앱 요청(사용 기록 포함)에 직접 답한다 — 그 앞, 앱이 켜질 때 나가는 요청은 막지 못한다.
 *  앱을 완전히 끌 때까지 유지된다. 모르는 주소는 404.
 */
object StyleFlowStub {
    data class Config(
        val loggedIn: Boolean = true,
        /** two(대분류·소분류) | flat(예전 서버 6개) | fail | slow */
        val categories: String = "two",
        /** 글 7 의 첫 태그 종류 칸(JSON 조각). */
        val tagCategory: String = """"category":"SHOES","categoryCode":"SHOES_POINTE"""",
    )

    @Volatile var config = Config()
    /** 들어온 요청 "METHOD /path 본문". */
    val calls: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())

    const val LONG_TITLE = "오늘 연습실에서 입은 검정 레오타드와 하늘색 랩스커트 조합을 자세히 소개합니다요"
    const val LONG_WORD = "Supercalifragilisticexpialidociousdanceh"
    const val EMOJI_TITLE = "🩰✨💃🕺🎀👗🧦🎽🩱🧥🩰✨💃🕺🎀👗🧦🎽🩱🧥🩰✨💃🕺🎀👗🧦🎽🩱🧥🩰✨💃🕺🎀👗🧦🎽🩱🧥"
    private val TITLES = listOf(LONG_TITLE, "짧은 제목", LONG_WORD, null, EMOJI_TITLE)
    private const val TAG = "StyleFlowStub"
    private const val ME = 9
    private var cover = ""
    private var installed = false

    @Synchronized fun install(context: Context) {
        if (installed) return
        installed = true
        cover = "file://" + StyleCropSamples.file(context.cacheDir, StyleCropSamples.Kind.PORTRAIT).path
        val koin = GlobalContext.get()
        koin.loadModules(listOf(module {
            single<TokenStore> {
                object : TokenStore {
                    override fun accessToken() = if (config.loggedIn) "debug" else null
                    override fun myUserId(): Long? = if (config.loggedIn) ME.toLong() else null
                }
            }
        }), allowOverride = true)
        // 사용 기록(Analytics)은 자기 통신 객체로 운영 서버에 보낸다 — 시험 중 기록이 섞이지 않게 함께 막는다.
        val analytics = com.muyeon.app.analytics.Analytics::class.java.getDeclaredField("http").apply { isAccessible = true }.get(com.muyeon.app.analytics.Analytics) as OkHttpClient
        for (c in listOf(AppHttp.client, NativeHttp.sharedClient, koin.get<OkHttpClient>(), analytics)) {
            OkHttpClient::class.java.getDeclaredField("interceptors").apply { isAccessible = true }.set(c, listOf(Interceptor(::answer)))
        }
    }

    fun reset(c: Config) { config = c; calls.clear() }

    private fun answer(chain: Interceptor.Chain): Response {
        val req = chain.request()
        val path = req.url.encodedPath.removePrefix("/api")
        val sent = req.body?.let { b -> Buffer().also(b::writeTo).readUtf8() }.orEmpty()
        calls += "${req.method} $path $sent".trim()
        Log.i(TAG, "${req.method} $path $sent")
        val (code, text) = route(req.method, path, req.url.queryParameter("cursor"))
        return Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(code).message("stub")
            .body(text.toResponseBody("application/json".toMediaType())).build()
    }

    private val POST = Regex("/style/posts/(\\d+)")
    private val UNDER = Regex("/style/posts/(\\d+)/(.+)")

    private fun route(method: String, path: String, cursor: String?): Pair<Int, String> {
        POST.matchEntire(path)?.let { return 200 to post(it.groupValues[1].toInt()) }
        UNDER.matchEntire(path)?.let { m -> return 200 to if (m.groupValues[2].startsWith("comments")) """{"items":[],"hasMore":false}""" else """{"liked":true,"likeCount":3}""" }
        return when (path) {
            "/style/posts" -> 200 to if (method == "POST") post(99) else page(cursor)
            "/style/categories" -> categories()
            "/style/brands" -> 200 to """{"items":[{"brand":"레페토","count":12},{"brand":"카페지오","count":3}]}"""
            "/style/link-check" -> 200 to """{"status":"ok"}"""
            "/style/users/$ME", "/style/users/5" -> 200 to """{"user":{"id":${path.substringAfterLast('/')},"name":"시험작성자"},"postCount":30,"productCount":2,"isMe":${path.endsWith("$ME")},"blockedByMe":false}"""
            "/style/users/$ME/products", "/style/users/5/products" -> 200 to """{"items":[],"hasMore":false,"categories":[]}"""
            "/auth/me" -> 200 to """{"id":$ME,"activeType":"GENERAL","memberTypes":["GENERAL"],"name":"시험"}"""
            "/jobs/page" -> 200 to """{"items":[],"hasMore":false}"""
            else -> 404 to """{"message":"stub"}"""
        }
    }

    private fun categories(): Pair<Int, String> = when (config.categories) {
        "flat" -> 200 to JSONObject().put("items", pairs("LEOTARD" to "레오타드", "SKIRT" to "스커트", "TIGHTS" to "타이츠", "SHOES" to "슈즈", "WARMER" to "워머", "ACC" to "액세서리")).toString()
        "fail" -> 500 to "{}"
        "slow" -> { Thread.sleep(6000); 200 to twoLevel() }
        else -> 200 to twoLevel()
    }

    private val MAJORS = listOf("TOP" to "상의", "BOTTOM" to "하의", "DRESS" to "원피스·의상", "OUTER" to "아우터", "LEOTARD" to "레오타드", "SKIRT" to "스커트",
        "TIGHTS" to "타이츠·언더", "WARMER" to "워머", "SHOES" to "슈즈", "HAT" to "모자", "BAG" to "가방", "ACC" to "액세서리")

    private fun twoLevel(): String {
        val groups = JSONArray(MAJORS.map { (c, l) ->
            val kids = when (c) {
                "SHOES" -> arrayOf("POINTE" to "토슈즈", "SOFT" to "천슈즈", "LEATHER" to "가죽슈즈", "JAZZ" to "재즈화", "SNEAKERS" to "댄스 스니커즈", "CHARACTER" to "캐릭터슈즈", "HEEL" to "댄스 힐",
                    "FLAT" to "플랫", "TAP" to "탭슈즈", "BOOTS" to "워밍업 부츠", "HALF" to "하프슈즈", "SOCK" to "양말형 슈즈", "ETC" to "기타 신발")
                "HAT" -> emptyArray()
                else -> arrayOf("LONG" to "긴 $l", "SHORT" to "짧은 $l")
            }
            JSONObject().put("code", c).put("label", l).put("children", pairs(*kids.map { "${c}_${it.first}" to it.second }.toTypedArray()))
        })
        return JSONObject().put("items", pairs(*MAJORS.toTypedArray())).put("groups", groups).toString()
    }

    private fun pairs(vararg p: Pair<String, String>) = JSONArray(p.map { JSONObject().put("code", it.first).put("label", it.second) })
    private fun author() = JSONObject().put("id", 5).put("name", "시험작성자")

    private fun page(cursor: String?): String {
        val from = cursor?.toInt() ?: 101
        val more = from + 20 < 141
        return JSONObject().put("items", JSONArray((from until from + 20).map { id ->
            JSONObject().put("id", id).put("cover", JSONObject().put("url", cover).put("width", 2400).put("height", if (id % 3 == 0) 2400 else 3200))
                .put("photoCount", 1).put("tagCount", 1).put("bodyPreview", "글 $id").put("likeCount", id).put("author", author()).put("title", TITLES[(id - 101) % TITLES.size] ?: JSONObject.NULL)
        })).put("hasMore", more).put("nextCursor", if (more) (from + 20).toString() else JSONObject.NULL).toString()
    }

    private fun post(id: Int): String = """{"id":$id,"body":"${(1..30).joinToString("\\n") { "본문 $it 줄" }}","title":"${if (id == 7) "" else LONG_TITLE}","isMine":${id == 7},
        "images":[{"url":"$cover","width":2400,"height":3200,"tags":[
          {"id":1,"name":"시험 상품","brand":"레페토","url":"https://muyeon.co.kr/a","x":0.4,"y":0.4,"price":39000,${config.tagCategory}},
          {"id":2,"name":"모르는 종류 상품","url":"https://muyeon.co.kr/b","x":0.6,"y":0.7,"category":"SWIM","categoryCode":"SWIM_WEAR"}]}],
        "likeCount":2,"commentCount":0,"author":${author()}}"""
}
