package com.muyeon.app.ui.postingdetail

import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.app.ui.common.NativeHttp
import com.muyeon.app.ui.common.jObjects
import org.json.JSONArray
import org.json.JSONObject

/** 공고 상세 조회 — 상태 코드(404)를 구분해야 해서 [NativeHttp] 를 쓴다. 지원하기는 기존 JobPostingApi · CastingStageApi 그대로. */
class PostingDetailApi(private val http: NativeHttp) {
    suspend fun detail(kind: DetailKind, id: Int): Result<JSONObject> = http.get("/${kind.path}/$id").mapCatching { JSONObject(it) }

    /** 비슷한 공고 — 자기 자신은 뺀다. 실패는 null(부르는 쪽이 보던 것을 둔다). */
    suspend fun similar(kind: DetailKind, id: Int): List<JSONObject>? =
        http.get("/${kind.path}/$id/similar?limit=$SIMILAR_LIMIT").mapCatching { t -> JSONArray(t).jObjects().filter { it.optInt("id") != id } }.getOrNull()

    /** 학원 요약 — 학원이 아니면 404(null). */
    suspend fun academy(authorId: Int): JSONObject? = http.get("/academies/$authorId?src=jobs").mapCatching { JSONObject(it) }.getOrNull()

    suspend fun applied(kind: DetailKind, id: Int): Boolean? =
        http.get("/${kind.path}/$id/applied").mapCatching { JSONObject(it).optBoolean("applied") }.getOrNull()

    /** 작성자 — 받은 지원자 수. */
    suspend fun applicantCount(kind: DetailKind, id: Int): Int =
        http.get("/${kind.path}/$id/applicants").mapCatching { JSONArray(it).length() }.getOrDefault(0)

    /** 열람 기록(목록 '본 공고') — 실패해도 무시. */
    suspend fun recordView(kind: DetailKind, id: Int) { http.call("/${kind.path}/$id/view", "POST") }

    /** 긴급 대타 지원·지원 취소. */
    suspend fun acceptDispatch(id: Int, resumeId: Int?): Result<Unit> =
        http.call("/subs/$id/accept-offer", "POST", JSONObject().apply { resumeId?.let { put("resumeId", it) } }).map { }

    suspend fun withdrawDispatch(id: Int): Result<Unit> = http.call("/subs/$id/accept-offer", "DELETE").map { }

    companion object {
        private const val SIMILAR_LIMIT = 6
        fun isGone(e: Throwable) = (e as? ApiMessageError)?.status == 404
    }
}
