package com.muyeon.app.ui.ailesson

import android.content.Context

/**
 * 새 레슨 임시 저장 — 앱이 꺼져도(프로세스 종료) 다시 열면 그대로. 값은 화면 상태 JSON 한 덩어리.
 *   [나가기] = 남김 · [삭제하고 나가기] · 등록 완료 = 지움.
 */
interface AiLessonDraftStore {
    fun load(): String?
    fun save(json: String)
    fun clear()
}

class PrefsAiLessonDraftStore(context: Context) : AiLessonDraftStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    override fun load(): String? = prefs.getString(KEY, null)
    override fun save(json: String) { prefs.edit().putString(KEY, json).apply() }
    override fun clear() { prefs.edit().remove(KEY).apply() }

    companion object {
        const val PREFS = "muyeon.aiLesson"
        private const val KEY = "flow"
    }
}
