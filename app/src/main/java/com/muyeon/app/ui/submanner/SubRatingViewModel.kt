package com.muyeon.app.ui.submanner

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.R
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.account.SubRatingForm
import com.muyeon.domain.repository.SubRatingRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-21 대타 평가(웹 /sub-rating/:applicationId · SubRating.js).
 *   - 지원 번호는 내비 인자(SavedStateHandle "id").
 *   - 고른 값(기분 · 좋았던 점 · 아쉬운 점 · 페이 답)은 SavedStateHandle — 회전해도 그대로. 처음 받을 때만 서버 값(mine)으로 채운다.
 *   - 보내는 동안 다시 보내지 않는다(버튼도 막힌다). 저장되면 응답(평가 화면 값)으로 다시 채운다.
 *   - 평가 기간이 지나도 대타 강사는 페이 답만 따로 고칠 수 있다(canEditPaid) — 누르는 즉시 저장.
 */
class SubRatingViewModel(private val saved: SavedStateHandle, private val repo: SubRatingRepository) : ViewModel() {
    val applicationId: Long = saved.get<Long>(ARG_ID) ?: saved.get<String>(ARG_ID)?.toLongOrNull() ?: 0L

    private val _state = MutableStateFlow(SubRatingScreenUi(draft = readDraft()))
    val state: StateFlow<SubRatingScreenUi> = _state.asStateFlow()

    private val _events = MutableSharedFlow<SubRatingEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<SubRatingEvent> = _events.asSharedFlow()

    init { load() }

    fun load() {
        _state.update { it.copy(ui = SubRatingUiState.Loading) }
        viewModelScope.launch {
            when (val r = repo.form(applicationId)) {
                is ApiResult.Success -> {
                    // 회전·복원으로 살아난 고른 값이 있으면 그것을 쓴다.
                    if (saved.get<Boolean>(K_INIT) != true) setDraft(draftOf(r.data))
                    saved[K_INIT] = true
                    _state.update { it.copy(ui = SubRatingUiState.Content(r.data)) }
                }
                is ApiResult.Error -> _state.update { it.copy(ui = SubRatingUiState.Error(r.message)) }
            }
        }
    }

    private fun form(): SubRatingForm? = (_state.value.ui as? SubRatingUiState.Content)?.form

    fun pickMood(code: String) {
        val f = form() ?: return
        if (!f.canRate || _state.value.busy) return
        setDraft(_state.value.draft.copy(mood = code))
    }

    fun toggleGood(code: String) {
        val f = form() ?: return
        if (!f.canRate || _state.value.busy) return
        val d = _state.value.draft
        setDraft(d.copy(good = d.good.toggle(code)))
    }

    fun toggleBad(code: String) {
        val f = form() ?: return
        val d = _state.value.draft
        if (!f.canRate || _state.value.busy || d.mood == SubRatingForm.MOOD_GOOD) return
        setDraft(d.copy(bad = d.bad.toggle(code)))
    }

    /** 페이 답 — 평가를 고칠 수 있으면 고른 값만, 기간이 지났고 페이 답만 고칠 수 있으면 바로 저장. */
    fun pickPaid(v: String) {
        val f = form() ?: return
        if (_state.value.busy || (!f.canRate && !f.canEditPaid)) return
        setDraft(_state.value.draft.copy(paid = v))
        if (f.canRate) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            when (val r = repo.answerPaid(applicationId, v)) {
                is ApiResult.Success -> {
                    setDraft(draftOf(r.data))
                    _state.update { it.copy(ui = SubRatingUiState.Content(r.data), busy = false) }
                    _events.emit(SubRatingEvent.Toast(if (v == SubRatingForm.PAID_YES) R.string.subrating_toast_paid_yes else R.string.subrating_toast_paid_not_yet))
                    _events.emit(SubRatingEvent.Saved)
                }
                is ApiResult.Error -> {
                    _state.update { it.copy(busy = false) }
                    _events.emit(SubRatingEvent.Toast(R.string.subrating_toast_paid_failed, r.message))
                }
            }
        }
    }

    fun submit() {
        val f = form() ?: return
        val d = _state.value.draft
        val mood = d.mood ?: return
        if (!f.canRate || _state.value.busy) return
        val edited = f.mine != null
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val r = repo.submit(
                applicationId, mood, d.good,
                if (mood == SubRatingForm.MOOD_GOOD) emptyList() else d.bad,
                if (f.isTeacher) d.paid else null,
            )
            when (r) {
                is ApiResult.Success -> {
                    setDraft(draftOf(r.data))
                    _state.update { it.copy(ui = SubRatingUiState.Content(r.data), busy = false) }
                    _events.emit(SubRatingEvent.Toast(if (edited) R.string.subrating_toast_edited else R.string.subrating_toast_saved))
                    _events.emit(SubRatingEvent.Saved)
                }
                is ApiResult.Error -> {
                    _state.update { it.copy(busy = false) }
                    _events.emit(SubRatingEvent.Toast(R.string.subrating_toast_failed, r.message))
                }
            }
        }
    }

    private fun draftOf(f: SubRatingForm) = SubRatingDraft(f.mine?.mood, f.mine?.goodTags.orEmpty(), f.mine?.badTags.orEmpty(), f.mine?.paid)

    private fun setDraft(d: SubRatingDraft) {
        saved[K_MOOD] = d.mood
        saved[K_GOOD] = ArrayList(d.good)
        saved[K_BAD] = ArrayList(d.bad)
        saved[K_PAID] = d.paid
        _state.update { it.copy(draft = d) }
    }

    private fun readDraft() = SubRatingDraft(
        saved.get<String>(K_MOOD), saved.get<ArrayList<String>>(K_GOOD).orEmpty(), saved.get<ArrayList<String>>(K_BAD).orEmpty(), saved.get<String>(K_PAID),
    )

    private fun List<String>.toggle(code: String) = if (code in this) this - code else this + code

    companion object {
        const val ARG_ID = "id"
        private const val K_INIT = "subRating.init"
        private const val K_MOOD = "subRating.mood"
        private const val K_GOOD = "subRating.good"
        private const val K_BAD = "subRating.bad"
        private const val K_PAID = "subRating.paid"
    }
}
