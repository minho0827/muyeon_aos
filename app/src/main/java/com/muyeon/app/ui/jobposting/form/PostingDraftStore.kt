package com.muyeon.app.ui.jobposting.form

import android.content.Context
import com.muyeon.app.ui.common.NativeHttp
import org.json.JSONObject

/** 쓰던 새 공고 한 벌 — [form] 칸 값 · AI 작성 번호 · 넣은 AI 글 번호. */
data class PostingLocalDraft(val form: JSONObject, val aiKey: String?, val aiRunId: Int?)

/** ★ 2026-12-24 앱이 갑자기 꺼져도 남는 새 공고 내용(회원별 · 종류별 하나). 등록 · 임시저장 · 삭제하면 지운다. */
interface PostingDraftStore {
    fun read(kind: String): PostingLocalDraft?
    fun write(kind: String, draft: PostingLocalDraft?)
}

class PrefsPostingDraftStore(context: Context) : PostingDraftStore {
    private val prefs = context.applicationContext.getSharedPreferences("posting_draft", Context.MODE_PRIVATE)
    private val http = NativeHttp(context)
    private fun key(kind: String) = "${http.myUserId() ?: 0}.$kind"

    override fun read(kind: String): PostingLocalDraft? = prefs.getString(key(kind), null)?.let { raw ->
        runCatching {
            val o = JSONObject(raw)
            PostingLocalDraft(o.getJSONObject("form"), o.optString("aiKey").ifBlank { null }, o.optInt("aiRunId", 0).takeIf { it > 0 })
        }.getOrNull()
    }

    override fun write(kind: String, draft: PostingLocalDraft?) {
        prefs.edit().apply {
            if (draft == null) remove(key(kind))
            else putString(key(kind), JSONObject().put("form", draft.form).put("aiKey", draft.aiKey.orEmpty()).put("aiRunId", draft.aiRunId ?: 0).toString())
        }.apply()
    }

    companion object { const val JOB = "job"; const val SUB = "sub" }
}
