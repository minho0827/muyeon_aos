package com.muyeon.app.ui.quote

import com.muyeon.domain.model.member.LessonProviders
import com.muyeon.app.util.optStringOrNull

import com.muyeon.app.webview.withActiveType
import com.muyeon.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * 견적요청 REST — iOS `QuoteService.swift` 1:1 이식.
 *  엔드포인트·HTTP 메서드·페이로드 키를 iOS 와 동일하게 유지해야 한다(서버 무변경).
 *
 *  iOS 는 URLSession + JWT 수동 헤더. Android 는 기존 ui/quote 패턴(OkHttp + org.json) 유지.
 *  결과는 Kotlin Result 로 감싸 호출부가 서버 거절 사유(4xx message)를 그대로 노출할 수 있게 한다
 *  (iOS APIMessageError 대응).
 */

/** 서버 거절 사유(HTTP 4xx 의 message)를 그대로 노출하는 예외 — 일반 문구로 뭉개지 않게. */
class ApiMessageException(
    override val message: String,
    // ★ 2026-11-07 서버 거절 코드(RECRUIT_CHECK·RECRUIT_REDIRECT 등) — 문구만으로는 화면이 갈래를 못 나눠서 같이 싣는다.
    val code: String? = null,
    // ★ 2026-11-07 RECRUIT_REDIRECT 의 data.paths(SUB·JOB → "/subs/create?prefill=<id>" 등) — 공고 작성 화면을 레슨 요청 답으로 미리 채운다.
    //  다른 거절에선 null(기존 호출부 그대로).
    val paths: Map<String, String>? = null,
    // ★ 2026-11-08 거절 본문의 data 전체 — QUOTE_CHAT_EXISTS 의 roomId, LESSON_REQUEST_LIMIT 의 limit·used·tier.
    val data: JSONObject? = null,
    /** ★ 2026-12-16 402 POINT_INSUFFICIENT 본문(모자란 포인트 · 빠른 미션). */
    val shortage: com.muyeon.domain.model.points.PointShortage? = null,
) : Exception(message) {
    /** ★ 2026-11-27 403 LESSON_REQUEST_LIMIT 가 일반 회원 한도(월 2회)로 막힌 것 — 공고 버튼을 띄우지 않는다. */
    val generalLessonLimit: Boolean get() = data?.optString("audience") == "GENERAL"
    /** 409 QUOTE_CHAT_EXISTS — 이어서 이야기할 채팅방. */
    val roomId: Int? get() = data?.optInt("roomId")?.takeIf { it > 0 }
}

/**
 * ★ 2026-11-08 GET /quotes/request-quota — 원장·공연팀 보유자의 이번 달 레슨 요청 남은 횟수.
 *  applies=false(학생·무제한 멤버십)면 화면은 줄을 숨긴다. chatRoomId 는 ?teacherId= 를 줬을 때 이어서 이야기할 방.
 */
data class LessonRequestQuota(
    val applies: Boolean,
    val limit: Int,
    val used: Int,
    val remaining: Int,
    val chatRoomId: Int?,
    /** ★ 2026-11-23 false = 학원 원장 회원 — 강사를 고르지 않는(여러 강사에게) 요청 불가, 1:1만. 예전 서버는 칸이 없어 true. */
    val broadcastAllowed: Boolean = true,
)

/** ★ 11-10 채택 응답 — 구서버는 roomId 만 준다(afterAccept=null → 레슨, openCrossPosts 비어 있음). */
data class AcceptQuoteResult(
    val roomId: Int,
    val afterAccept: String?,                 // HIRE | LESSON
    val openCrossPosts: List<QuoteCrossPost>,
) {
    val isHire: Boolean get() = afterAccept == "HIRE"

    companion object {
        fun from(o: JSONObject) = AcceptQuoteResult(
            roomId = o.effectiveRoomId(),
            afterAccept = o.stringOrNull("afterAccept"),
            openCrossPosts = o.optJSONArray("openCrossPosts")?.let { arr ->
                (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let(QuoteCrossPost::from) }
                    .filter { it.id > 0 }
            } ?: emptyList(),
        )
    }
}

/** ★ 11-10 레슨 요청과 같이 올린 공고(지금은 채용 공고 JOB 만). */
data class QuoteCrossPost(val kind: String?, val id: Int, val title: String?) {
    companion object {
        fun from(o: JSONObject) = QuoteCrossPost(o.stringOrNull("kind"), o.optInt("id"), o.stringOrNull("title"))
    }
}

class QuoteApi(private val token: String?) {

    private val client = com.muyeon.app.ui.common.AppHttp.client
    private val apiBase = BuildConfig.API_BASE_URL + "/api"

    // MARK: - 요청 생성

    /** 견적요청 생성. POST /quotes → { id, crossPosts? }(★ 2026-11-10 공고 같이 올리기 결과). */
    suspend fun createQuote(body: JSONObject): Result<CreatedQuote> =
        call("/quotes", "POST", body).map { CreatedQuote.from(it.asObject()) }

    // MARK: - ★ 2026-11-10 레슨 요청 설문(서버 동적) — 본문 문자열 그대로(파싱·캐시는 QuestionnaireRepository).

    /** 0단계. GET /quote-questionnaire/entry (선택적 인증 · X-Active-Type 으로 preselect). */
    suspend fun questionnaireEntry(targetTeacherId: String? = null): Result<String> =
        call("/quote-questionnaire/entry" + (targetTeacherId?.let { "?targetTeacherId=$it" } ?: "")).map { it.raw }

    /** 유형의 질문 세트. GET /quote-questionnaire?requesterType=&categoryId=&direct= */
    suspend fun questionnaireSet(requesterType: String, categoryId: String, direct: Boolean): Result<String> =
        call(
            "/quote-questionnaire?requesterType=" + URLEncoder.encode(requesterType, "UTF-8") +
                "&categoryId=" + URLEncoder.encode(categoryId, "UTF-8") + (if (direct) "&direct=1" else ""),
        ).map { it.raw }

    /** ★ 2026-11-08 이번 달 레슨 요청 남은 횟수(+ teacherId 를 주면 그 강사와 이어서 이야기할 방). */
    suspend fun requestQuota(teacherId: Int? = null): Result<LessonRequestQuota> =
        call("/quotes/request-quota" + (teacherId?.takeIf { it > 0 }?.let { "?teacherId=$it" } ?: "")).map {
            val o = it.asObject()
            LessonRequestQuota(
                applies = o.optBoolean("applies", false),
                limit = o.optInt("limit", -1),
                used = o.optInt("used", 0),
                remaining = o.optInt("remaining", -1),
                chatRoomId = if (o.isNull("chatRoomId")) null else o.optInt("chatRoomId").takeIf { id -> id > 0 },
                broadcastAllowed = o.optBoolean("broadcastAllowed", true),
            )
        }

    // MARK: - 받은견적(고객)

    /** 내 견적요청 목록. GET /quotes/me */
    suspend fun getMyQuotes(): Result<List<MyQuoteSummary>> =
        call("/quotes/me").map { it.asArray().map(MyQuoteSummary::from) }

    data class MyQuotePage(val items: List<MyQuoteSummary>, val nextCursor: String?)
    suspend fun getMyQuotesPage(cursor: String? = null, filter: com.muyeon.app.ui.common.ListFilter = com.muyeon.app.ui.common.ListFilter()): Result<MyQuotePage> {
        val suffix = cursor?.let { "&cursor=" + java.net.URLEncoder.encode(it, "UTF-8") } ?: ""
        // ★ 2026-11-06 목록 필터 — period·status 는 서버 커서 scope 에 들어간다(조건이 바뀌면 화면이 커서를 버린다).
        val f = filter.queryString().takeIf { it.isNotEmpty() }?.let { "&$it" } ?: ""
        return call("/quotes/me/page?limit=30$f$suffix").map {
            val obj = it.asObject()
            MyQuotePage(obj.getJSONArray("items").map(MyQuoteSummary::from),
                if (obj.isNull("nextCursor")) null else obj.getString("nextCursor"))
        }
    }

    data class SentQuotePage(val items: List<SentQuoteItem>, val nextCursor: String?)
    suspend fun getSentQuotesPage(cursor: String? = null, filter: com.muyeon.app.ui.common.ListFilter = com.muyeon.app.ui.common.ListFilter()): Result<SentQuotePage> {
        val suffix = cursor?.let { "&cursor=" + java.net.URLEncoder.encode(it, "UTF-8") } ?: ""
        // ★ 2026-11-06 목록 필터 — period·status 는 서버 커서 scope 에 들어간다(조건이 바뀌면 화면이 커서를 버린다).
        val f = filter.queryString().takeIf { it.isNotEmpty() }?.let { "&$it" } ?: ""
        return call("/quotes/sent/page?limit=30$f$suffix").map {
            val obj = it.asObject()
            SentQuotePage(obj.getJSONArray("items").map(SentQuoteItem::from),
                if (obj.isNull("nextCursor")) null else obj.getString("nextCursor"))
        }
    }

    /** 견적요청 상세 + 받은 견적. GET /quotes/:id */
    suspend fun getQuote(quoteId: Int): Result<QuoteDetailResponse> =
        call("/quotes/$quoteId").map { QuoteDetailResponse.from(it.asObject()) }

    /** 바로 채팅(채택 없이 방 생성). POST /quotes/:id/responses/:rid/chat → { roomId } */
    suspend fun startQuoteChat(quoteId: Int, responseId: Int): Result<Int> =
        call("/quotes/$quoteId/responses/$responseId/chat", "POST").map { it.asObject().effectiveRoomId() }

    /**
     * 견적 채택(1요청=1강사 → 요청 마감). POST /quotes/:id/responses/:rid/accept
     *  → { chatRoomId, roomId, afterAccept, openCrossPosts[] }
     *  ★ 11-10 afterAccept=HIRE(학원 요청) 이면 채용 확정 — openCrossPosts 는 같이 올려 아직 모집 중인 공고.
     */
    suspend fun acceptQuote(quoteId: Int, responseId: Int): Result<AcceptQuoteResult> =
        call("/quotes/$quoteId/responses/$responseId/accept", "POST").map { AcceptQuoteResult.from(it.asObject()) }

    /** ★ 11-10 같이 올린 채용 공고 마감(요청자만). POST /quotes/:id/cross-posts/:jobId/close → { kind, id, status } */
    suspend fun closeCrossPost(quoteId: Int, jobId: Int): Result<Unit> =
        call("/quotes/$quoteId/cross-posts/$jobId/close", "POST").map { }

    /** 내 견적요청 취소. PATCH /quotes/:id/cancel (진행중 OPEN → CANCELED). */
    /** ★ 2026-12-19 요청 마감하기(요청자 본인) — PATCH /quotes/:id/close · 이미 마감이면 그대로(두 번 눌러도 안전). */
    suspend fun closeQuote(quoteId: Int): Result<Unit> =
        call("/quotes/$quoteId/close", "PATCH").map { }

    suspend fun cancelQuote(quoteId: Int): Result<Unit> =
        call("/quotes/$quoteId/cancel", "PATCH").map { }

    /** 내 견적요청 삭제. DELETE /quotes/:id (취소/마감된 것만, 백엔드 권한 재검증). */
    suspend fun deleteQuote(quoteId: Int): Result<Unit> =
        call("/quotes/$quoteId", "DELETE").map { }

    // MARK: - 추천 강사(무응답 요청)

    /** 무응답 요청 강사 추천. GET /quotes/:id/recommendations?exclude= */
    suspend fun getQuoteRecommendations(quoteId: Int, excludeIds: List<Int> = emptyList()): Result<List<RecommendedTeacher>> {
        var path = "/quotes/$quoteId/recommendations"
        if (excludeIds.isNotEmpty()) path += "?exclude=" + excludeIds.joinToString(",")
        return call(path).map { res ->
            res.asObject().optJSONArray("teachers")?.map(RecommendedTeacher::from) ?: emptyList()
        }
    }

    /** 추천 강사에게 기존 요청 그대로 지정 재요청. POST /quotes/:id/re-request { teacherId, force } */
    suspend fun reRequestQuote(quoteId: Int, teacherId: Int, force: Boolean = false): Result<Unit> =
        call("/quotes/$quoteId/re-request", "POST",
            JSONObject().put("teacherId", teacherId).put("force", force)).map { }

    /** 강사 찜 토글(scraps TEACHER 재사용). POST/DELETE /teachers/:id/scrap */
    suspend fun setTeacherScrap(teacherId: Int, on: Boolean): Result<Unit> =
        call("/teachers/$teacherId/scrap", if (on) "POST" else "DELETE").map { }

    /** 다시는 추천받지 않기. POST /quotes/recommend-blocks { teacherId } */
    suspend fun blockRecommendation(teacherId: Int): Result<Unit> =
        call("/quotes/recommend-blocks", "POST", JSONObject().put("teacherId", teacherId)).map { }

    /** 추천에서 제외한 강사 목록. GET /quotes/recommend-blocks */
    suspend fun recommendBlocks(): Result<List<RecommendBlockedTeacher>> =
        call("/quotes/recommend-blocks").map { it.asArray().map(RecommendBlockedTeacher::from) }

    /** 추천 제외 해제. DELETE /quotes/recommend-blocks/:teacherId
     *  ⚠️ 제외만 되고 푸는 곳이 없으면 실수로 누른 사용자가 영영 되돌리지 못한다(채팅 차단도 해제가 있다). */
    suspend fun unblockRecommendation(teacherId: Int): Result<Unit> =
        call("/quotes/recommend-blocks/$teacherId", "DELETE").map { }

    /** 강사의 공개 레슨 목록(추천 카드 '레슨 보기'). GET /lesson-products?creatorId= */
    suspend fun getTeacherLessons(teacherId: Int): Result<List<TeacherLessonItem>> =
        call("/lesson-products?creatorId=$teacherId").map { it.asArray().map(TeacherLessonItem::from) }

    // MARK: - 보낸견적 / 모아보기(강사)

    /** 내가 보낸 견적 목록. GET /quotes/sent */
    suspend fun getSentQuotes(): Result<List<SentQuoteItem>> =
        call("/quotes/sent").map { it.asArray().map(SentQuoteItem::from) }

    /** 응답 가능한 견적요청 목록. GET /quotes/available?categoryId=&page=&applyPrefs= */
    suspend fun getAvailableQuotes(categoryId: String? = null, page: Int = 0, applyPrefs: Boolean = true): Result<AvailableQuotesResponse> {
        var path = "/quotes/available?page=$page"
        if (!categoryId.isNullOrEmpty()) path += "&categoryId=" + URLEncoder.encode(categoryId, "UTF-8")
        if (!applyPrefs) path += "&applyPrefs=0"   // 모아보기에서 조건 임시 해제(전체 보기)
        return call(path).map { AvailableQuotesResponse.from(it.asObject()) }
    }

    /**
     * 견적 보내기(응답). POST /quotes/:id/responses
     *  { message, attachmentType, priceAmount, priceUnit, paymentMode, depositAmount }
     *  attachmentType 에 따라 견적 카드에 기본 이력서(TEACHER) 또는 학원 기본정보(ACADEMY)가 붙는다.
     *  보유하지 않은 역할을 보내면 서버가 403 이므로 myAttachmentType() 으로 정한다.
     */
    suspend fun sendQuoteResponse(
        quoteId: Int,
        price: com.muyeon.app.ui.quote.price.QuotePriceInput,
        depositAmount: Int?,
        message: String,
        attachmentType: String,
        terms: com.muyeon.app.ui.quote.respond.QuoteLessonTermsInput? = null,
    ): Result<Unit> {
        val body = com.muyeon.app.ui.quote.respond.QuoteRespondApi.responseBody(price, depositAmount, message, attachmentType, terms)
        return call("/quotes/$quoteId/responses", "POST", body).map { }
    }

    /**
     * 첨부할 내 프로필 종류 — iOS `RoleGate.activeType == "ACADEMY" ? ACADEMY : TEACHER`.
     *  AOS 에는 activeType 캐시가 없어 GET /auth/me 로 읽고,
     *  활동유형이 GENERAL 이면 보유 역할로 보정한다(학원만 보유한 계정의 403 방지).
     *  ★ 2026-11-16 레슨 제공 유형 명부([LessonProviders]) 기준 — 무용수 제공자는 개인 이력서("TEACHER")를 붙인다.
     */
    suspend fun myAttachmentType(): String = call("/auth/me").map { res ->
        val o = res.asObject()
        o.optJSONArray("lessonProviderTypes").let { a -> LessonProviders.update(a?.let { (0 until it.length()).map { i -> it.optString(i) } }) }
        val active = o.optString("activeType")
        if (LessonProviders.canProvide(active)) LessonProviders.attachmentType(active)
        else {
            val types = o.optJSONArray("memberTypes")
            val has = (0 until (types?.length() ?: 0)).map { i -> types?.optString(i).orEmpty() }
            // 보유 유형 중 첫 제공자(강사 → 학원 → 그 밖 명부 순)
            val pick = listOf("TEACHER", "ACADEMY").firstOrNull { it in has && LessonProviders.canProvide(it) }
                ?: has.firstOrNull { LessonProviders.canProvide(it) }
            LessonProviders.attachmentType(pick)
        }
    }.getOrDefault("TEACHER")

    /** 열람 기록(N 배지 제거). POST /quotes/browse/seen/:id — 실패해도 UI 영향 없음. */
    suspend fun markQuoteBrowseSeen(quoteId: Int) { call("/quotes/browse/seen/$quoteId", "POST") }

    /** 방문 종료(다음 N 기준 시각 갱신). POST /quotes/browse/visit */
    suspend fun endQuoteBrowseVisit() { call("/quotes/browse/visit", "POST") }

    // MARK: - 자동견적 발송 내역(강사·원장)

    /**
     * 자동견적으로 나간 견적(커서 페이지). GET /quotes/auto-sent?month=YYYY-MM&before=&size=
     *  요약(used/limit/remaining/skippedCount)은 첫 페이지(before 없음)에만 온다.
     */
    suspend fun getAutoSentQuotes(month: String, before: Int? = null, size: Int = 20): Result<AutoSentPage> {
        var path = "/quotes/auto-sent?month=" + URLEncoder.encode(month, "UTF-8") + "&size=$size"
        if (before != null) path += "&before=$before"
        return call(path).map { AutoSentPage.from(it.asObject()) }
    }

    /** 횟수 소진으로 못 보낸 요청(커서 페이지). GET /quotes/auto-skipped?month=&before=&size= */
    suspend fun getAutoSkippedQuotes(month: String, before: Int? = null, size: Int = 20): Result<AutoSkippedPage> {
        var path = "/quotes/auto-skipped?month=" + URLEncoder.encode(month, "UTF-8") + "&size=$size"
        if (before != null) path += "&before=$before"
        return call(path).map { AutoSkippedPage.from(it.asObject()) }
    }

    // MARK: - 대시보드

    /** 견적관리 허브 대시보드(타일 카운트 + 다가오는 일정). GET /quotes/dashboard?role= */
    suspend fun getQuoteDashboard(role: String): Result<QuoteDashboardData> =
        call("/quotes/dashboard?role=$role").map { QuoteDashboardData.from(it.asObject()) }

    // MARK: - 공통 호출

    /** 성공 본문(JSON 문자열) 래퍼 — 배열/객체 어느 쪽이든 받는다. */
    @JvmInline
    value class Body(val raw: String) {
        fun asObject(): JSONObject = if (raw.isBlank()) JSONObject() else JSONObject(raw)
        fun asArray(): JSONArray = if (raw.isBlank()) JSONArray() else JSONArray(raw)
    }

    private suspend fun call(path: String, method: String = "GET", body: JSONObject? = null): Result<Body> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload: RequestBody? = when {
                    body != null -> body.toString().toRequestBody(JSON)
                    method != "GET" && method != "DELETE" -> "".toRequestBody(JSON)   // POST/PATCH 는 본문 필수
                    else -> null
                }
                val req = Request.Builder()
                    .url(apiBase + path)
                    .method(method, payload)
                    .addHeader("Content-Type", "application/json")
                    .apply { if (!token.isNullOrEmpty()) addHeader("Authorization", "Bearer $token") }.withActiveType()
                    .build()
                client.newCall(req).execute().use { res ->
                    val text = res.body?.string().orEmpty()
                    if (!res.isSuccessful) throw ApiMessageException(serverMessage(text) ?: "요청에 실패했어요.", serverCode(text), serverPaths(text), serverData(text), com.muyeon.app.ui.common.NativeHttp.shortageOf(text))
                    Body(text)
                }
            }
        }

    /** 4xx 본문에서 message 추출 — 문자열/배열 양쪽 허용(NestJS ValidationPipe 는 배열). */
    private fun serverMessage(text: String): String? = runCatching {
        val o = JSONObject(text)
        o.optJSONArray("message")
            ?.let { arr -> (0 until arr.length()).joinToString("\n") { arr.optString(it) } }
            ?.ifEmpty { null }
            ?: o.stringOrNull("message")
    }.getOrNull()

    /** ★ 2026-11-07 4xx 본문의 code — ChatApi 와 같이 최상위 code, 없으면 data.code. */
    private fun serverCode(text: String): String? = runCatching {
        val o = JSONObject(text)
        o.optStringOrNull("code") ?: o.optJSONObject("data")?.optString("code")?.ifEmpty { null }
    }.getOrNull()

    /** ★ 2026-11-07 4xx 본문의 data.paths(문자열 값만) — 없거나 비면 null. */
    private fun serverPaths(text: String): Map<String, String>? = runCatching {
        val p = JSONObject(text).optJSONObject("data")?.optJSONObject("paths") ?: return@runCatching null
        p.keys().asSequence().mapNotNull { k -> p.optString(k).ifEmpty { null }?.let { k to it } }.toMap().ifEmpty { null }
    }.getOrNull()

    /** ★ 2026-11-08 4xx 본문의 data 객체 — 없으면 null. */
    private fun serverData(text: String): JSONObject? = runCatching { JSONObject(text).optJSONObject("data") }.getOrNull()

    private companion object {
        val JSON = "application/json".toMediaType()
    }
}
