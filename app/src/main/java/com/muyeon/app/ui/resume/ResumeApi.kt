package com.muyeon.app.ui.resume

import com.muyeon.app.util.optStringOrNull

import com.muyeon.app.BuildConfig
import com.muyeon.app.ui.quote.boolOrNull
import com.muyeon.app.ui.quote.map
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * 이력서/공개프로필/지원자 REST — iOS `ResumeService`(ResumeModels.swift) 1:1.
 *  엔드포인트·페이로드 키를 iOS 와 동일하게 유지(서버 무변경).
 */
data class VisibilitySettings(
    val flags: FieldVisibilityFlags,
    val profileHidden: Boolean,
    val sourceId: Int?,
    val sourceRole: String?,
    val sourceData: ResumeData?,
)

/** 403 VERIFICATION_REQUIRED — 인증(학원)을 마쳐야 열 수 있다. [path] 는 인증 화면 경로(서버 data.path). */
class VerificationRequiredException(message: String, val path: String?) : IllegalStateException(message) {
    companion object { const val CODE = "VERIFICATION_REQUIRED" }
}

/** ★ 2026-11-19 404 MEMBER_WITHDRAWN — 탈퇴한 강사·무용수 상세. 화면은 '탈퇴한 회원' 안내 + 찜 빼기로 분기한다. */
class MemberWithdrawnException(message: String) : IllegalStateException(message) {
    companion object { const val CODE = "MEMBER_WITHDRAWN" }
}

/**
 * 이력서 저장 body — { title, data, publishSeek, roleIntent }.
 *  ★ 2026-12-20 레슨 스타일은 사람 한 명당 하나라 이력서 body 에 넣지 않는다([ResumeData.toJson] 이 뺀다).
 *   읽기·쓰기 모두 프로필(GET·PATCH /auth/me/profile)로만 — [ResumeApi.getProfileLessonStyles]·[ResumeApi.setProfileLessonStyles].
 */
internal fun resumeSaveBody(title: String, data: ResumeData, mode: ResumeMode, publishSeek: Boolean): JSONObject {
    val tagged = data.copy(roleIntent = mode.roleIntent)
    return JSONObject()
        .put("title", title)
        .put("data", tagged.toJson())
        .put("publishSeek", publishSeek)
        .put("roleIntent", mode.roleIntent)
}

/** PATCH /auth/me/profile body — { lessonStyles: [...] }(서버 400 = 목록 밖 값·4개 이상이라 앱에서 먼저 정리). */
internal fun profileLessonStylesBody(styles: List<String>): JSONObject =
    JSONObject().put("lessonStyles", JSONArray(com.muyeon.app.ui.lessonstyle.LessonStyles.normalize(styles)))

class ResumeApi(internal val token: String?) {

    private val client = com.muyeon.app.ui.common.AppHttp.client
    private val apiBase = BuildConfig.API_BASE_URL + "/api"

    // ── 이력서 CRUD ──

    /** GET /resumes?roleIntent= — 강사/무용수 이력서를 섞지 않는다(iOS ResumeService.list). */
    suspend fun list(mode: ResumeMode = ResumeMode.TEACHER): Result<List<ResumeListItem>> =
        call("/resumes?roleIntent=${mode.roleIntent}")
            .map { JSONArray(it.ifBlank { "[]" }).map(ResumeListItem::from) }

    suspend fun getOne(id: Int): Result<ResumeDetail> =
        call("/resumes/$id").map { ResumeDetail.from(JSONObject(it)) }

    /** 이력서 기본정보에 표시할 NICE 본인확인 이름·생년월일. */
    suspend fun getEditorIdentity(): ResumeEditorIdentity? =
        call("/auth/me").getOrNull()?.let { text ->
            runCatching { ResumeEditorIdentity.from(JSONObject(text.ifBlank { "{}" })) }.getOrNull()
        }

    /**
     * 저장 — 서버가 data 를 spread 병합하므로 편집 화면의 전체 스냅샷을 보낸다.
     *  ResumeData.toJson() 이 raw(미지 키 포함) 위에 아는 키만 덮어쓴다.
     */
    suspend fun save(
        id: Int?,
        title: String,
        data: ResumeData,
        mode: ResumeMode = ResumeMode.TEACHER,
        publishSeek: Boolean = true,
    ): Result<Int> {
        return saveWithReward(id, title, data, mode, publishSeek).map { it.id }
    }

    /**
     * ★ 2026-12-16 저장 + 포인트 적립 — 서버가 강사·무용수 프로필 첫 저장 때 reward:{ points, code } 를 함께 준다(없으면 null).
     */
    suspend fun saveWithReward(
        id: Int?,
        title: String,
        data: ResumeData,
        mode: ResumeMode = ResumeMode.TEACHER,
        publishSeek: Boolean = true,
    ): Result<ResumeSaved> {
        val path = if (id != null) "/resumes/$id" else "/resumes"
        val method = if (id != null) "PATCH" else "POST"
        val body = resumeSaveBody(title, data, mode, publishSeek)
        return call(path, method, body).map { text ->
            val o = JSONObject(text.ifBlank { "{}" })
            ResumeSaved(o.optInt("id", id ?: 0), com.muyeon.app.ui.points.reward.PointReward.from(o.optJSONObject("reward")))
        }
    }

    suspend fun setDefault(id: Int): Result<Unit> = call("/resumes/$id/default", "PATCH").map { }

    suspend fun remove(id: Int): Result<Unit> = call("/resumes/$id", "DELETE").map { }

    /** 복사하기 — 서버가 '제목 사본' 으로 새 이력서를 만든다(기본 아님). */
    suspend fun duplicate(id: Int): Result<Unit> = call("/resumes/$id/duplicate", "POST").map { }

    // ── 구직 프로필(열람 알림) — iOS ResumeService.get/setProfileViewAlert ──

    /**
     * GET /auth/me/profile → profileViewAlert(구 이름 resumeViewAlert). 실패 시 iOS 와 같이 true(기본 켜짐).
     *  예전엔 서버가 모르는 viewAlert 를 읽고 써서 앱에서 꺼도 실제로는 안 꺼졌다.
     */
    suspend fun getProfileViewAlert(): Boolean =
        call("/auth/me/profile").getOrNull()
            ?.let { text ->
                runCatching {
                    val o = JSONObject(text)
                    o.boolOrNull("profileViewAlert") ?: o.boolOrNull("resumeViewAlert") ?: true
                }.getOrNull()
            } ?: true

    /**
     * 구직 목록에 이미 올라가 있는지(users.profile.seekPublishedAt) — iOS ResumeService.getSeekPublished.
     *  화면 문구 '등록/수정' 분기용. 실패하면 false(문구만 '등록'으로 남는다).
     */
    suspend fun getSeekPublished(): Boolean =
        call("/auth/me/profile").getOrNull()
            ?.let { text -> runCatching { JSONObject(text).let { !it.isNull("seekPublishedAt") && it.optString("seekPublishedAt").isNotEmpty() } }.getOrNull() }
            ?: false

    /** ★ 2026-12-20 내 레슨 스타일 읽기 — GET /auth/me/profile 의 lessonStyles(없으면 빈 목록). */
    suspend fun getProfileLessonStyles(): Result<List<String>> =
        call("/auth/me/profile").map { text ->
            com.muyeon.app.ui.lessonstyle.LessonStyles.parse(JSONObject(text.ifBlank { "{}" }), "lessonStyles")
        }

    /** ★ 2026-12-20 내 레슨 스타일 저장 — PATCH /auth/me/profile { lessonStyles }. 서버가 강사 기본 이력서로도 옮긴다. */
    suspend fun setProfileLessonStyles(styles: List<String>): Result<Unit> =
        call("/auth/me/profile", "PATCH", profileLessonStylesBody(styles)).map { }

    suspend fun setProfileViewAlert(enabled: Boolean): Result<Unit> =
        call("/auth/me/profile", "PATCH", JSONObject().put("profileViewAlert", enabled)).map { }

    // ── 긴급 대타 알림 설정 — iOS ResumeService.get/setSubDispatchPrefs ──

    /** GET /me/sub-dispatch-prefs. 처음이면 서버가 기본값(꺼짐)을 준다. 실패 시 null. */
    suspend fun getSubDispatchPrefs(): SubDispatchPrefs? =
        call("/me/sub-dispatch-prefs").getOrNull()
            ?.let { runCatching { SubDispatchPrefs.from(JSONObject(it.ifBlank { "{}" })) }.getOrNull() }

    suspend fun setSubDispatchPrefs(prefs: SubDispatchPrefs): Result<Unit> =
        call("/me/sub-dispatch-prefs", "PUT", prefs.toJson()).map { }

    // ── 공개범위 ──

    /** GET /resumes/visibility → { flags, profileHidden }. */
    suspend fun getVisibility(): Result<VisibilitySettings> =
        call("/resumes/visibility").map { text ->
            val o = JSONObject(text.ifBlank { "{}" })
            val source = o.optJSONObject("sourceResume")
            VisibilitySettings(FieldVisibilityFlags.from(o.optJSONObject("flags")), o.optBoolean("profileHidden", false),
                source?.optInt("id"), source?.optString("roleIntent"), source?.optJSONObject("data")?.let(ResumeData::from))
        }

    suspend fun setVisibility(flags: FieldVisibilityFlags, profileHidden: Boolean? = null, sourceResumeId: Int? = null): Result<Unit> {
        val body = flags.toJson()
        if (profileHidden != null) body.put("profileHidden", profileHidden)
        if (sourceResumeId != null) body.put("sourceResumeId", sourceResumeId)
        return call("/resumes/visibility", "PATCH", body).map { }
    }

    // ── UI 안내 플래그(계정 기준 1회 노출) — 웹 tutorialFlags 와 동일 저장소 ──

    suspend fun uiFlagSeen(key: String): Boolean =
        call("/auth/me/ui-flags").getOrNull()
            ?.let { runCatching { JSONObject(it).optJSONObject("flags")?.optBoolean(key, false) }.getOrNull() } == true

    /** GET /auth/me/ui-flags 원문(실패면 null) — ★ 12-19 quoteIntroDue 읽기. */
    suspend fun uiFlagsRaw(): String? = call("/auth/me/ui-flags").getOrNull()

    suspend fun markUiFlag(key: String) { call("/auth/me/ui-flags", "PATCH", JSONObject().put(key, true)) }

    // ── ★ 2026-12-19 공연 이력 펼침 · 정보 수정 요청(dev-1219-api 4절) ──

    /** GET /performances/works?ids=&userId= — 연결된 작품 요약(없는 id 는 빠진다 · 최대 30). */
    suspend fun careerWorks(ids: List<Int>, userId: Int): Result<List<CareerWork>> {
        if (ids.isEmpty()) return Result.success(emptyList())
        return call("/performances/works?ids=${ids.distinct().take(30).joinToString(",")}&userId=$userId").map(CareerWork::list)
    }

    /** GET /me/profile-fix-requests — 내가 보낸 요청(최근 50). */
    suspend fun myFixRequests(): Result<List<FixRequest>> = call("/me/profile-fix-requests").map(FixRequest::list)

    /** POST /me/profile-fix-requests — 429 FIX_REQUEST_DAILY_LIMIT 는 같은 줄 하루 한 번. */
    suspend fun sendFixRequest(d: FixRequestDraft): Result<Unit> = call("/me/profile-fix-requests", "POST", d.toJson()).map { }

    /** GET /performances/link-search?q= — 강사 본인 [작품 연결] 검색(2자 이상). */
    suspend fun linkSearch(q: String): Result<List<CareerWork>> =
        call("/performances/link-search?q=" + URLEncoder.encode(q.trim(), "UTF-8")).map(CareerWork::list)

    /** PUT /me/performance-links — 내 이력 줄(연도 + 제목)에 작품 연결 · null 이면 끊기. */
    suspend fun linkPerformance(year: String, title: String, performanceId: Int?): Result<Unit> =
        call("/me/performance-links", "PUT", JSONObject().put("year", year).put("title", title).put("performanceId", performanceId ?: JSONObject.NULL)).map { }

    // ── 공개 프로필 ──

    /** GET /teachers/:id (preview=본인이 일반회원 시점으로 확인). */
    suspend fun publicProfile(userId: Int, preview: Boolean = false, src: String? = null): Result<PublicProfile> {
        val q = buildList {
            if (preview) add("preview=1")
            if (!src.isNullOrEmpty()) add("src=" + URLEncoder.encode(src, "UTF-8"))
        }
        val qs = if (q.isEmpty()) "" else "?" + q.joinToString("&")
        return call("/teachers/$userId$qs").map { PublicProfile.from(JSONObject(it)) }
    }

    suspend fun setScrap(teacherId: Int, on: Boolean): Result<Unit> =
        call("/teachers/$teacherId/scrap", if (on) "POST" else "DELETE").map { }

    suspend fun report(teacherId: Int, reason: String): Result<Unit> =
        call(
            "/reports", "POST",
            JSONObject().put("targetType", "TEACHER").put("targetId", teacherId).put("reason", reason),
        ).map { }

    // ── 원장: 지원자 이력서 열람 + 합불 ──

    suspend fun applicant(
        postingId: Int,
        applicationId: Int,
        kind: ApplicantPostingKind = ApplicantPostingKind.JOB,
    ): Result<Applicant> =
        call("/${kind.apiPath}/$postingId/applicants/$applicationId").map { Applicant.from(JSONObject(it)) }

    /** 합불 처리 → { remainingReviewingCount } (남은 검토중 지원자 수). */
    suspend fun decide(
        applicationId: Int,
        status: String,
        kind: ApplicantPostingKind = ApplicantPostingKind.JOB,
        /** ★ 2026-12-21 일반 대타 확정 때 두 사람이 정한 금액(타임당, 선택) — null 이면 보내지 않는다. */
        agreedPay: Int? = null,
    ): Result<Int> =
        call(
            "/${kind.apiPath}/applications/$applicationId/status", "PATCH",
            JSONObject().put("status", status).apply { if (agreedPay != null) put("agreedPay", agreedPay) },
        )
            .map { JSONObject(it.ifBlank { "{}" }).optInt("remainingReviewingCount", 0) }

    /** 공고 마감 + 남은 지원자 일괄 미선정 → rejectedCount. */
    suspend fun finalizePosting(postingId: Int, kind: ApplicantPostingKind): Result<Int> =
        call("/${kind.apiPath}/$postingId/close", "PATCH", JSONObject().put("rejectPending", true))
            .map { JSONObject(it.ifBlank { "{}" }).optInt("rejectedCount", 0) }

    /** 지원자와 1:1 채팅방 생성 → roomId. */
    suspend fun directRoom(
        targetUserId: Int,
        applicationKind: String? = null,
        applicationId: Int? = null,
    ): Result<Int> {
        val body = JSONObject().put("targetUserId", targetUserId)
        if (applicationKind != null) body.put("applicationKind", applicationKind)
        if (applicationId != null) body.put("applicationId", applicationId)
        return call("/chat/rooms/direct", "POST", body)
            .map { JSONObject(it.ifBlank { "{}" }).optInt("roomId", 0) }
    }

    // ── 업로드(사진/포트폴리오) ──

    suspend fun uploadImage(bytes: ByteArray): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val body = MultipartBody.Builder().setType(MultipartBody.FORM)
                .addFormDataPart("file", "image.jpg", bytes.toRequestBody("image/jpeg".toMediaType()))
                .build()
            val req = Request.Builder().url("$apiBase/uploads/image").post(body)
                .apply { if (!token.isNullOrEmpty()) addHeader("Authorization", "Bearer $token") }
                .build()
            client.newCall(req).execute().use { res ->
                val text = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw IllegalStateException("업로드 실패(${res.code})")
                JSONObject(text).optString("url")
            }
        }
    }

    private suspend fun call(path: String, method: String = "GET", body: JSONObject? = null): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload: RequestBody? = when {
                    body != null -> body.toString().toRequestBody(JSON)
                    method != "GET" && method != "DELETE" -> "".toRequestBody(JSON)
                    else -> null
                }
                val req = Request.Builder().url(apiBase + path).method(method, payload)
                    .addHeader("Content-Type", "application/json")
                    .apply { if (!token.isNullOrEmpty()) addHeader("Authorization", "Bearer $token") }
                    .build()
                client.newCall(req).execute().use { res ->
                    val text = res.body?.string().orEmpty()
                    if (!res.isSuccessful) {
                        // 이번 달 새 강사·무용수 채팅 한도(403) — 화면이 팝업으로 분기하게 형을 나눠 던진다.
                        val obj = runCatching { JSONObject(text) }.getOrNull()
                        if (obj?.optString("code") == RecruitChatLimitException.CODE) {
                            throw RecruitChatLimitException.from(serverMessage(text), obj.optJSONObject("data"))
                        }
                        // ★ 2026-11-26 원장 '레슨요청 먼저'(403 LESSON_REQUEST_REQUIRED) — 화면이 레슨요청으로 보낸다.
                        if (obj?.optString("code") == AcademyLessonRequest.REQUIRED_CODE) {
                            throw LessonRequestRequiredException(serverMessage(text))
                        }
                        // ★ 2026-11-10 레슨 요청으로 인증 없이 올린 공고의 지원자 상세(403) — 학원 인증 안내로 분기.
                        if (res.code == 403 && obj?.optString("code") == VerificationRequiredException.CODE) {
                            throw VerificationRequiredException(
                                serverMessage(text) ?: "학원 인증을 마치면 지원자 이력서를 볼 수 있어요.",
                                obj.optJSONObject("data")?.optStringOrNull("path")?.takeIf { it.startsWith("/") },
                            )
                        }
                        // ★ 2026-11-19 탈퇴한 회원 상세(404) — 일반 실패와 구분되게 형을 나눠 던진다.
                        if (res.code == 404 && obj?.optString("code") == MemberWithdrawnException.CODE) {
                            throw MemberWithdrawnException(serverMessage(text) ?: "탈퇴한 회원이에요.")
                        }
                        throw IllegalStateException(serverMessage(text) ?: "요청에 실패했어요.")
                    }
                    text
                }
            }
        }

    private fun serverMessage(text: String): String? = runCatching {
        val o = JSONObject(text)
        o.optJSONArray("message")
            ?.let { arr -> (0 until arr.length()).joinToString("\n") { arr.optString(it) } }?.ifEmpty { null }
            ?: o.optStringOrNull("message")
    }.getOrNull()

    private companion object { val JSON = "application/json".toMediaType() }
}

/** ★ 2026-12-16 저장 결과 — 새 id + 포인트 적립(없으면 null). */
data class ResumeSaved(val id: Int, val reward: com.muyeon.app.ui.points.reward.PointReward?)
