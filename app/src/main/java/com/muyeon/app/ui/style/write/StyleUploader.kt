package com.muyeon.app.ui.style.write

import com.muyeon.app.ui.jobposting.JobPostingApi
import com.muyeon.app.ui.style.StyleResults
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.ErrorKind
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.style.StyleDraft
import com.muyeon.domain.usecase.style.WriteStylePostUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/** 띠 한 줄 상태 — 사진 올리는 중 → 게시 중 → 완료 / 실패. */
data class StyleUploadState(
    val thumb: String?,
    val phase: Phase,
    /** 올린 사진 수 / 전체 사진 수. */
    val done: Int,
    val total: Int,
    /** 실패 문구(서버가 거절한 이유). null 이면 앱 문구. */
    val error: String? = null,
) {
    enum class Phase { PHOTOS, POSTING, DONE, FAILED }

    /** 진행 막대 0~1 = (올린 장 수 + 게시 끝 1) / (전체 + 1). */
    val progress: Float
        get() = when (phase) {
            Phase.DONE -> 1f
            else -> ((done + if (phase == Phase.POSTING) 0.5f else 0f) / (total + 1f)).coerceIn(0f, 1f)
        }
}

/**
 * ★ 2026-12-06 스타일 [등록] 뒤 올리기 — 앱 전체에 하나(Koin single), 자기 CoroutineScope 를 쥔다(화면이 닫혀도 계속).
 *   사진을 한 장씩 POST /uploads/image → 글 POST /style/posts. 성공하면 스타일 탭 맨 위에 새 글(StyleResults.publishCreated).
 *   실패하면 띠에 [다시 시도] — 이미 올린 사진은 다시 올리지 않는다. ✕ 는 그만두기(쓰던 글로 되돌려 다음 [+]에 이어 쓰기).
 */
class StyleUploader(
    private val write: WriteStylePostUseCase,
    private val tokens: TokenStore,
    private val files: StyleWriteFiles,
    private val upload: suspend (token: String?, bytes: ByteArray) -> Result<String> = { t, b -> JobPostingApi(t).uploadImage(b) },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val doneHoldMs: Long = DONE_HOLD_MS,
) {
    private val _state = MutableStateFlow<StyleUploadState?>(null)
    val state: StateFlow<StyleUploadState?> = _state.asStateFlow()

    /** ★ 12-18 새 글 포인트(서버 reward) — 스타일 탭이 적립 팝업을 띄우고 [consumeReward] 로 비운다. */
    private val _reward = MutableStateFlow<com.muyeon.domain.model.style.StyleReward?>(null)
    val reward: StateFlow<com.muyeon.domain.model.style.StyleReward?> = _reward.asStateFlow()

    fun consumeReward() { _reward.value = null }

    private var job: Job? = null
    private var draft: StyleDraft? = null
    private var dir: File? = null

    val busy: Boolean get() = job?.isActive == true

    /** [등록] — 앞 올리기가 남아 있으면(실패한 채 띠가 떠 있음) 그것은 쓰던 글로 되돌리고 새로 시작한다. */
    fun start(d: StyleDraft, uploadDir: File?) {
        val previous = dir
        job?.cancel()
        if (previous != null && previous != uploadDir) scope.launch { files.restoreFromUpload(previous) }
        draft = d
        dir = uploadDir
        _state.value = StyleUploadState(d.images.firstOrNull()?.photo?.url, StyleUploadState.Phase.PHOTOS, countUploaded(d), d.images.size)
        run()
    }

    fun retry() {
        if (draft == null || busy) return
        _state.value = _state.value?.copy(phase = StyleUploadState.Phase.PHOTOS, error = null)
        run()
    }

    /** ✕ — 올리는 중이면 그만두고, 끝났으면 띠만 닫는다. 끝나지 않은 글은 쓰던 글로 되돌린다. */
    fun dismiss() {
        val finished = _state.value?.phase == StyleUploadState.Phase.DONE
        job?.cancel()
        job = null
        val d = dir
        draft = null
        dir = null
        _state.value = null
        if (!finished) scope.launch { files.restoreFromUpload(d) }
    }

    private fun countUploaded(d: StyleDraft) = d.images.count { !isLocalPhoto(it.photo.url) }

    private fun run() {
        job = scope.launch {
            var d = draft ?: return@launch
            val token = tokens.accessToken()
            for (i in d.images.indices) {
                val img = d.images[i]
                if (!isLocalPhoto(img.photo.url)) continue
                val bytes = files.bytesOf(img.photo.url)
                val url = bytes?.let { upload(token, it).getOrNull() }
                if (url == null) { fail(null); return@launch }
                d = d.copy(images = d.images.mapIndexed { j, im -> if (j == i) im.copy(photo = im.photo.copy(url = url)) else im })
                draft = d
                _state.value = _state.value?.copy(done = countUploaded(d))
            }
            _state.value = _state.value?.copy(phase = StyleUploadState.Phase.POSTING, done = d.images.size)
            when (val r = write.save(null, d)) {
                is ApiResult.Success -> {
                    StyleResults.publishCreated(r.data.id)
                    r.data.reward?.let { _reward.value = it }
                    _state.value = _state.value?.copy(phase = StyleUploadState.Phase.DONE)
                    // 폴더를 옮기지 못했으면(dir == null) 쓰던 글 자리에 남아 있다 — 이어 쓰기로 다시 묻지 않게 지운다.
                    if (dir == null) files.deleteDraft() else files.deleteUpload(dir)
                    draft = null
                    dir = null
                    delay(doneHoldMs)
                    if (_state.value?.phase == StyleUploadState.Phase.DONE) _state.value = null
                }
                is ApiResult.Error -> fail(r.message.takeIf { r.kind == ErrorKind.REJECTED })
            }
        }
    }

    private fun fail(message: String?) {
        _state.value = _state.value?.copy(phase = StyleUploadState.Phase.FAILED, error = message)
    }

    companion object {
        /** "완료"를 보여 주는 시간. */
        const val DONE_HOLD_MS = 1_500L
    }
}
