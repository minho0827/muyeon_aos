package com.muyeon.app.ui.ailesson

import android.content.Context
import com.muyeon.app.ui.common.NativeHttp
import org.json.JSONArray
import org.json.JSONObject

/** AI 레슨 만들기 서버 — 화면·ViewModel 은 이 인터페이스만 본다(기기 시험은 디버그 가짜 서버). */
interface AiLessonRepository {
    suspend fun templates(): Result<TemplateCatalog>
    suspend fun myInfo(defaultMinutes: Int): Result<MyInfo>
    suspend fun draft(templateId: String, exclude: List<String>, redoOf: String?): Result<AiDraft>
    suspend fun rewrite(draftId: String, field: DraftField, current: String): Result<String>
    suspend fun feedback(draftId: String, good: Boolean): Result<Unit>
    /** 레슨 등록(POST /lesson-products) — 성공하면 받은 포인트(없으면 null). */
    suspend fun create(payload: JSONObject): Result<Int?>
    /** 앨범 사진 올리기 → 서버 주소. */
    suspend fun upload(context: Context, uri: String): Result<String>
}

/** NativeHttp(토큰·활성유형 헤더·강제 로그아웃·서버 문구) 위의 구현 — Koin(appModule) 이 하나만 만든다. */
class AiLessonApi(private val http: NativeHttp) : AiLessonRepository {

    override suspend fun templates(): Result<TemplateCatalog> =
        http.get("/lesson-templates").mapCatching { AiLessonJson.catalog(it) }

    override suspend fun myInfo(defaultMinutes: Int): Result<MyInfo> =
        http.get("/lesson-templates/my-info").mapCatching { AiLessonJson.myInfo(it, defaultMinutes) }

    override suspend fun draft(templateId: String, exclude: List<String>, redoOf: String?): Result<AiDraft> {
        val body = JSONObject().put("exclude", JSONArray(exclude))
        redoOf?.let { body.put("redoOf", it) }
        return http.call("/lesson-templates/$templateId/draft", "POST", body).mapCatching { AiLessonJson.draft(it) }
    }

    override suspend fun rewrite(draftId: String, field: DraftField, current: String): Result<String> {
        val cur: Any = if (field == DraftField.RECOMMEND_FOR || field == DraftField.CURRICULUM) {
            JSONArray(current.lines().map { it.trim() }.filter { it.isNotEmpty() })
        } else current
        val body = JSONObject().put("field", field.key).put("current", cur)
        return http.call("/lesson-templates/drafts/$draftId/rewrite", "POST", body).mapCatching { AiLessonJson.rewriteValue(it) }
    }

    override suspend fun feedback(draftId: String, good: Boolean): Result<Unit> =
        http.call("/lesson-templates/drafts/$draftId/feedback", "POST", JSONObject().put("good", good)).map { }

    override suspend fun create(payload: JSONObject): Result<Int?> =
        http.call("/lesson-products", "POST", payload).map { AiLessonJson.rewardPoints(it) }

    override suspend fun upload(context: Context, uri: String): Result<String> {
        val bytes = com.muyeon.app.ui.common.UploadImagePreparer.prepare(context, android.net.Uri.parse(uri))
            ?: return Result.failure(IllegalStateException("image"))
        return http.uploadImage(bytes).mapCatching { it.ifEmpty { error("upload") } }
    }
}
