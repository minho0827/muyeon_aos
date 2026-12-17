package com.muyeon.app.ui.lesson

import android.content.Context
import androidx.compose.runtime.saveable.Saver
import com.google.gson.Gson
import com.muyeon.app.ui.blocks.ContentBlocks
import org.json.JSONObject

/**
 * ★ 2026-12-17 레슨 쓰기 임시 저장 — 앱이 꺼져도(프로세스 종료 포함) 다시 열면 쓰던 그대로.
 *   키 = 개설("new") · 수정(레슨 번호). [나가기] = 남김 · [삭제하고 나가기] · 저장 완료 = 지움.
 *   글 · 사진 블록은 ContentBlocks 형식으로 따로(봉인 인터페이스라 Gson 으로 못 읽음).
 */
object LessonWizardDraftCodec {
    private val gson = Gson()

    fun encode(d: LessonWizardDraft, step: Int): String = JSONObject()
        .put("draft", gson.toJson(d))
        .put("blocks", ContentBlocks.encode(d.blocks))
        .put("step", step)
        .toString()

    /** (draft, step) — 깨졌으면 null. */
    fun decode(s: String?): Pair<LessonWizardDraft, Int>? = runCatching {
        val o = JSONObject(s ?: return null)
        val d = gson.fromJson(o.getString("draft"), LessonWizardDraft::class.java)
        val blocks = ContentBlocks.decode(o.optJSONArray("blocks"))
        // ★ 12-17 예전 임시 저장 글의 대표 사진(images) → 블록 맨 앞 사진으로(1번 = 대표).
        val moved = if (d.images.isEmpty()) blocks else ContentBlocks.withCovers(blocks, null, d.images, null)
        d.copy(blocks = moved, images = emptyList()) to o.optInt("step", 0)
    }.getOrNull()

    /** 화면 회전 · 프로세스 종료 복원(rememberSaveable). */
    val Saver: Saver<LessonWizardDraft, String> = Saver(
        save = { encode(it, 0) },
        restore = { decode(it)?.first ?: LessonWizardDraft() },
    )
}

class LessonWizardDraftStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("muyeon.lessonWizard", Context.MODE_PRIVATE)
    private fun key(lessonId: Int?) = "draft." + (lessonId?.toString() ?: "new")

    fun load(lessonId: Int?): Pair<LessonWizardDraft, Int>? = LessonWizardDraftCodec.decode(prefs.getString(key(lessonId), null))
    fun save(lessonId: Int?, d: LessonWizardDraft, step: Int) { prefs.edit().putString(key(lessonId), LessonWizardDraftCodec.encode(d, step)).apply() }
    fun clear(lessonId: Int?) { prefs.edit().remove(key(lessonId)).apply() }
}
