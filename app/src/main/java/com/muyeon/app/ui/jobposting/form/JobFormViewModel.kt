package com.muyeon.app.ui.jobposting.form

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.R
import com.muyeon.app.ui.blocks.ContentBlock
import com.muyeon.app.ui.blocks.ContentBlocks
import com.muyeon.app.ui.common.UploadImagePreparer
import com.muyeon.app.ui.jobposting.IMAGES_MAX
import com.muyeon.app.ui.jobposting.JobForm
import com.muyeon.app.ui.jobposting.JobPostingApi
import com.muyeon.app.ui.jobposting.PostingLimitException
import com.muyeon.app.ui.points.shortage.PointShortageState
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.academy.AcademyProfileForm
import com.muyeon.domain.model.points.PointShortage
import com.muyeon.domain.model.recruit.PowerStyle
import com.muyeon.domain.repository.AcademyProfileRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

sealed interface JobFormEvent {
    /** 저장됨 — [draft] 면 임시저장. */
    data class Saved(val draft: Boolean) : JobFormEvent
    data object Closed : JobFormEvent
    data class Shortage(val shortage: PointShortage) : JobFormEvent
    /** 쓰던 내용을 되살렸다 — AI 작성 번호도 이어 준다. */
    data class Restored(val aiKey: String?, val aiRunId: Int?) : JobFormEvent
}

/**
 * ★ 2026-12-24 채용공고 한 페이지 등록 · 수정(Koin). 회전에도 그대로, 새 공고는 [PostingDraftStore] 에 남아 앱이 꺼져도 이어 쓴다.
 *   나가기: 바뀐 게 없으면 바로. 새 공고 · 임시저장 = 임시저장/삭제, 올린 공고 = 저장/저장 안 함.
 */
class JobFormViewModel(
    private val app: Context,
    private val api: JobPostingApi,
    val jobId: Int?,
    private val prefillId: String?,
    private val drafts: PostingDraftStore,
    private val academies: AcademyProfileRepository,
) : ViewModel() {
    val isEdit: Boolean get() = jobId != null
    // 새 공고는 상시 모집이 기본.
    var form by mutableStateOf(JobForm(deadline = if (jobId == null) "-" else null).withBlocks()); private set
    private var baseline = form
    var loading by mutableStateOf(jobId != null || prefillId != null); private set
    var loadFailed by mutableStateOf(false); private set
    var saving by mutableStateOf(false); private set
    var uploading by mutableStateOf(false); private set
    var askExit by mutableStateOf(false); private set
    var askResume by mutableStateOf(false); private set
    /** 이미지로 완성하는 중 — 결과를 받을 때까지 나가지 않는다. */
    var imageBusy = false
    var error by mutableStateOf<String?>(null)
    var limit by mutableStateOf<PostingLimitException?>(null)
    /** AI 작성 번호 · 넣은 AI 글 번호 — 화면이 AI 쪽 값을 넘긴다. */
    var aiIds: () -> Pair<String?, Int?> = { null to null }
    private val _events = Channel<JobFormEvent>(Channel.BUFFERED)
    val events: Flow<JobFormEvent> = _events.receiveAsFlow()

    val dirty: Boolean get() = form != baseline
    val exitMode: PostingExitMode get() = PostingExitMode.of(isEdit, form.status)
    private fun title(head: String) = app.getString(R.string.job_form_auto_title, head)
    /** 직접 쓴 제목인가 — 비었거나 자동 제목이면 AI 제목으로 바꿔도 된다. */
    private val ownTitle: Boolean get() = form.title.isNotBlank() && form.title != form.autoTitleHead().let { if (it.isEmpty()) "" else title(it) }

    init {
        when {
            jobId != null -> load()
            drafts.read(PrefsPostingDraftStore.JOB) != null -> { askResume = true; loading = false }
            else -> prefill()
        }
        if (jobId == null) fillAcademy()
    }

    private var mine: AcademyProfileForm? = null
    /** 학원 이름 · 주소 자동 채움 — 못 받으면 빈 칸 그대로. 자동으로 찬 것은 '바뀐 내용'으로 보지 않는다. */
    private fun fillAcademy() {
        viewModelScope.launch {
            val p = (academies.load() as? ApiResult.Success)?.data ?: return@launch
            mine = p; baseline = baseline.withAcademy(p); form = form.withAcademy(p)
        }
    }

    fun load() {
        val id = jobId ?: return
        loading = true; loadFailed = false
        viewModelScope.launch {
            api.loadJob(id).onSuccess { f ->
                val placeholder = f.status == "DRAFT" && f.title == app.getString(R.string.posting_draft_title)
                form = (if (placeholder) f.copy(title = "") else f).withBlocks(); baseline = form
            }.onFailure { loadFailed = true }
            loading = false
        }
    }

    private fun prefill() {
        val id = prefillId ?: return
        loading = true
        viewModelScope.launch {
            // 실패(만료 · 권한 · 네트워크)는 조용히 빈 폼. 채워진 내용도 '작성 중'으로 본다.
            api.recruitPrefillJob(id).onSuccess { job -> form = form.copy(deadline = null).let { applyRecruitPrefill(it, job) }.let { it.copy(deadline = it.deadline ?: "-") }.withBlocks(); keep() }
            loading = false
        }
    }

    fun resume() {
        val d = drafts.read(PrefsPostingDraftStore.JOB)
        askResume = false
        if (d != null) { form = jobFormFromLocal(d.form).let { f -> mine?.let(f::withAcademy) ?: f }; _events.trySend(JobFormEvent.Restored(d.aiKey, d.aiRunId)) }
    }
    fun startNew() { askResume = false; drafts.write(PrefsPostingDraftStore.JOB, null); prefill() }

    fun edit(f: (JobForm) -> JobForm) {
        form = autoTitled(form, f(form), ::title)
        keep()
    }
    fun autofill(d: JSONObject) = edit { f -> applyJobAiDraft(f.copy(deadline = f.deadline?.takeIf { it != "-" }), d).let { it.copy(deadline = it.deadline ?: "-") }
        .let { n -> if (ContentBlocks.hasContent(n.blocks.orEmpty())) n else n.copy(blocks = null).withBlocks() } }
    fun putAi(aiTitle: String, text: String) { form = form.withAiText(aiTitle, text, ownTitle); keep() }

    /** 새 공고만 기기에 남긴다. 바뀐 게 없으면 지운다. */
    private fun keep() {
        if (isEdit || askResume) return
        val (key, run) = aiIds()
        drafts.write(PrefsPostingDraftStore.JOB, if (dirty) PostingLocalDraft(form.toLocalJson(), key, run) else null)
    }
    private fun forget() { if (!isEdit) drafts.write(PrefsPostingDraftStore.JOB, null) }

    fun addPhotos(uris: List<Uri>) {
        if (uris.isEmpty() || uploading) return
        uploading = true
        viewModelScope.launch {
            var failed = false
            for (u in uris.take((IMAGES_MAX - form.photos.size).coerceAtLeast(0))) {
                val url = UploadImagePreparer.prepare(app, u)?.let { api.uploadImage(it).getOrNull() }
                if (url == null) failed = true else edit { it.withPhotos(it.photos + url) }
            }
            if (failed) error = app.getString(R.string.job_form_photo_failed)
            uploading = false
        }
    }
    fun removePhoto(i: Int) = edit { it.withPhotos(it.photos.filterIndexed { n, _ -> n != i }) }

    fun requestExit() { if (saving) return; if (imageBusy) { error = app.getString(R.string.ai_image_wait); return }; if (dirty) askExit = true else _events.trySend(JobFormEvent.Closed) }
    fun cancelExit() { askExit = false }
    fun saveAndExit() { askExit = false; save(asDraft = exitMode == PostingExitMode.DRAFT) }
    fun discardAndExit() {
        askExit = false
        // 임시저장해 둔 공고면 그 임시저장만 지운다. 올린 공고는 손대지 않는다.
        if (jobId == null || exitMode == PostingExitMode.PUBLISHED) { forget(); _events.trySend(JobFormEvent.Closed); return }
        saving = true
        viewModelScope.launch {
            api.remove("JOB", jobId).onSuccess { _events.trySend(JobFormEvent.Saved(draft = false)) }.onFailure { error = it.message }
            saving = false
        }
    }

    /** [power] = 새 공고 [등록]에서만. */
    fun save(asDraft: Boolean, power: PowerStyle? = null, onDone: () -> Unit = {}) {
        if (saving || uploading) return
        saving = true
        viewModelScope.launch {
            try {
                if (!uploadBlockImages()) { error = app.getString(R.string.block_upload_failed); return@launch }
                val body = form.copy(
                    title = form.title.trim().ifEmpty { if (asDraft) app.getString(R.string.posting_draft_title) else "" },
                    status = postingStatusToSave(asDraft, form.status), aiRunId = aiIds().second,
                )
                api.saveJob(jobId, body, power = power)
                    .onSuccess { baseline = form; forget(); onDone(); _events.trySend(JobFormEvent.Saved(asDraft)) }
                    .onFailure { onDone(); fail(it) }
            } finally { saving = false }
        }
    }

    /** 본문 사이 앨범 사진(예전 방식 글)부터 올린다 — 하나라도 실패하면 멈춘다. */
    private suspend fun uploadBlockImages(): Boolean {
        val up = mutableMapOf<String, String>()
        for (b in form.blocks.orEmpty().filterIsInstance<ContentBlock.Image>()) {
            val local = b.local ?: continue
            up[b.id] = UploadImagePreparer.prepare(app, Uri.parse(local))?.let { api.uploadImage(it).getOrNull() } ?: return false
        }
        if (up.isNotEmpty()) form = form.setBlocks(ContentBlocks.withUploaded(form.blocks.orEmpty(), up))
        return true
    }

    private fun fail(e: Throwable) {
        val short = PointShortageState.shortageOf(e)
        when {
            short != null -> _events.trySend(JobFormEvent.Shortage(short))
            e is PostingLimitException -> limit = e
            e.message.orEmpty().contains(PostingLimitException.CODE) -> limit = PostingLimitException(null, false, null, null, null)
            else -> error = e.message?.ifBlank { null } ?: app.getString(R.string.job_form_save_failed)
        }
    }
}
