package com.muyeon.app.ui.earnloop.qna

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.R
import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.app.ui.earnloop.DanceQnaRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject

/** 쓰기 대상 — [questionId] 가 null 이면 질문 올리기, 있으면 그 질문에 답변. */
data class QnaWriteTarget(val questionId: Int?) {
    val key: String get() = questionId?.let { "a$it" } ?: "q"
}

/** 임시 저장(앱이 꺼져도 남는다). */
data class QnaDraft(val title: String = "", val body: String = "", val genre: String? = null) {
    val isBlank: Boolean get() = title.isBlank() && body.isBlank() && genre == null
}

interface QnaDraftStore {
    fun read(key: String): QnaDraft?
    fun write(key: String, draft: QnaDraft?)
}

class PrefsQnaDraftStore(context: Context) : QnaDraftStore {
    private val prefs = context.applicationContext.getSharedPreferences("qna_draft", Context.MODE_PRIVATE)
    override fun read(key: String): QnaDraft? = prefs.getString(key, null)?.let { runCatching {
        val o = JSONObject(it)
        QnaDraft(o.optString("title"), o.optString("body"), if (o.isNull("genre")) null else o.optString("genre").ifBlank { null })
    }.getOrNull() }?.takeUnless { it.isBlank }
    override fun write(key: String, draft: QnaDraft?) {
        prefs.edit().apply {
            if (draft == null || draft.isBlank) remove(key)
            else putString(key, JSONObject().put("title", draft.title).put("body", draft.body).put("genre", draft.genre ?: JSONObject.NULL).toString())
        }.apply()
    }
}

data class QnaWriteUi(
    val draft: QnaDraft = QnaDraft(),
    val submitting: Boolean = false,
    /** 나가기 확인 팝업(나가기 · 삭제하고 나가기 · 취소). */
    val askExit: Boolean = false,
    /** 답변이 올라갔는데 적립이 안 되는 까닭(short|contact|copy|ineligible) — 팝업 뒤 닫는다. */
    val noReward: String? = null,
    val error: String? = null,
)

sealed interface QnaWriteEvent {
    /** 올렸다 — 닫고 앞 화면을 다시 받게. */
    data class Done(val id: Int) : QnaWriteEvent
}

/**
 * ★ 2026-12-17 무용 질문 올리기 · 답변 쓰기 — 쓰는 내용은 SavedStateHandle(회전 · 프로세스 종료) + 기기 임시 저장(앱 종료).
 *   나가기: 비어 있으면 바로, 아니면 팝업 3버튼(나가기 = 임시 저장 그대로 · 삭제하고 나가기 = 지움 · 취소).
 *   검사: 질문 제목 2~60 · 내용 10~2000 · 답변 1~2000(서버와 같다). 429 = 오늘 개수 다 씀.
 */
class QnaWriteViewModel(
    val target: QnaWriteTarget,
    private val saved: SavedStateHandle,
    private val repo: DanceQnaRepository,
    private val drafts: QnaDraftStore,
) : ViewModel() {
    private val _state = MutableStateFlow(QnaWriteUi(draft = restore()))
    val state: StateFlow<QnaWriteUi> = _state.asStateFlow()
    private val _events = MutableSharedFlow<QnaWriteEvent>(extraBufferCapacity = 2)
    val events: SharedFlow<QnaWriteEvent> = _events.asSharedFlow()

    val isQuestion: Boolean get() = target.questionId == null

    private fun restore(): QnaDraft {
        val t = saved.get<String>(K_TITLE); val b = saved.get<String>(K_BODY)
        if (t != null || b != null) return QnaDraft(t.orEmpty(), b.orEmpty(), saved.get<String>(K_GENRE))
        return drafts.read(target.key) ?: QnaDraft()
    }

    fun title(v: String) = edit { it.copy(title = v.take(TITLE_MAX)) }
    fun body(v: String) = edit { it.copy(body = v.take(BODY_MAX)) }
    /** 장르 칩 — 다시 누르면 해제. */
    fun genre(code: String) = edit { it.copy(genre = if (it.genre == code) null else code) }

    private fun edit(f: (QnaDraft) -> QnaDraft) {
        val d = f(_state.value.draft)
        saved[K_TITLE] = d.title; saved[K_BODY] = d.body; saved[K_GENRE] = d.genre
        drafts.write(target.key, d)
        _state.update { it.copy(draft = d, error = null) }
    }

    val canSubmit: Boolean get() = _state.value.draft.let { d ->
        if (isQuestion) d.title.trim().length in TITLE_MIN..TITLE_MAX && d.body.trim().length in Q_BODY_MIN..BODY_MAX
        else d.body.isNotBlank()
    }

    fun submit() {
        val s = _state.value
        if (s.submitting || !canSubmit) return
        _state.update { it.copy(submitting = true, error = null) }
        viewModelScope.launch {
            val d = s.draft
            if (isQuestion) {
                repo.createQuestion(d.title.trim(), d.body.trim(), d.genre).onSuccess { id -> clear(); _events.tryEmit(QnaWriteEvent.Done(id)) }.onFailure(::fail)
            } else {
                repo.answer(target.questionId!!, d.body.trim()).onSuccess { r ->
                    clear()
                    if (!r.rewardable && r.reason != null) _state.update { it.copy(noReward = r.reason) }
                    else _events.tryEmit(QnaWriteEvent.Done(r.id))
                }.onFailure(::fail)
            }
            _state.update { it.copy(submitting = false) }
        }
    }

    /** 적립 안 됨 팝업 [확인] → 닫는다. */
    fun noRewardSeen() {
        _state.update { it.copy(noReward = null) }
        _events.tryEmit(QnaWriteEvent.Done(0))
    }

    /** 뒤로 — true 면 바로 나간다(쓴 게 없음). */
    fun requestExit(): Boolean {
        if (_state.value.submitting) return false
        if (_state.value.draft.isBlank) return true
        _state.update { it.copy(askExit = true) }
        return false
    }
    fun keepAndExit() { _state.update { it.copy(askExit = false) } }
    fun deleteAndExit() { clear(); _state.update { it.copy(askExit = false) } }
    fun cancelExit() { _state.update { it.copy(askExit = false) } }

    private fun clear() {
        drafts.write(target.key, null)
        saved[K_TITLE] = null; saved[K_BODY] = null; saved[K_GENRE] = null
        _state.update { it.copy(draft = QnaDraft()) }
    }

    private fun fail(e: Throwable) {
        val err = e as? ApiMessageError
        _state.update { it.copy(error = if (err?.status == 429) TOO_MANY else e.message) }
    }

    companion object {
        private const val K_TITLE = "qna.title"
        private const val K_BODY = "qna.body"
        private const val K_GENRE = "qna.genre"
        const val TITLE_MIN = 2
        const val TITLE_MAX = 60
        const val Q_BODY_MIN = 10
        const val BODY_MAX = 2000
        /** 화면이 문구 자원으로 바꾸는 표시. */
        const val TOO_MANY = "\u0000too_many"
        fun reasonText(reason: String): Int = when (reason) {
            "short" -> R.string.qna_reason_short
            "contact" -> R.string.qna_reason_contact
            "copy" -> R.string.qna_reason_copy
            "role" -> R.string.qna_reason_role
            else -> R.string.qna_reason_ineligible
        }
    }
}
