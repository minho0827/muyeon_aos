package com.muyeon.app.ui.postingdetail

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.R
import com.muyeon.app.auth.accountEpochNow
import com.muyeon.app.auth.onAccountChanged
import com.muyeon.app.navigation.AppResults
import com.muyeon.app.navigation.collectAppResults
import com.muyeon.app.result.ResultKeys
import com.muyeon.app.ui.castingstage.CastingStageSession
import com.muyeon.app.ui.castingstage.data.CastingStageApi
import com.muyeon.app.ui.castingstage.model.StageMessageException
import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.app.ui.common.jInt
import com.muyeon.app.ui.jobposting.JobPostingApi
import com.muyeon.app.ui.jobposting.PostingApiException
import com.muyeon.app.ui.jobposting.PostingChange
import com.muyeon.app.ui.jobposting.SubDispatch
import com.muyeon.app.ui.resume.ResumeApi
import com.muyeon.app.ui.resume.ResumeListItem
import com.muyeon.app.ui.resume.ResumeMode
import com.muyeon.app.util.runCatchingCancellable
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.ActiveTypeStore
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.usecase.safety.ReportUseCase
import com.muyeon.domain.usecase.scrap.GetLikedIdsUseCase
import com.muyeon.domain.usecase.scrap.ToggleScrapResult
import com.muyeon.domain.usecase.scrap.ToggleScrapUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject

/** 화면 위에 떠 있는 것 하나. */
sealed interface PostingOverlay {
    /** 이력서 고르기. [pay] 가 있으면 긴급 대타(타임당 금액). */
    data class PickResume(val resumes: List<ResumeListItem>, val pay: String?) : PostingOverlay
    data class CancelConfirmed(val applicationId: Int) : PostingOverlay
    data object Withdraw : PostingOverlay
    data object Report : PostingOverlay
    data object DispatchHelp : PostingOverlay
    data class PayHistory(val lines: List<String>) : PostingOverlay
    data class Notice(val title: String, val body: String) : PostingOverlay
}

data class PostingDetailState(
    val content: PostingContent = PostingContent.Loading,
    val liked: Boolean = false,
    val applied: Boolean = false,
    val refreshing: Boolean = false,
    val busy: Boolean = false,
    val overlay: PostingOverlay? = null,
)

sealed interface PostingEvent {
    data class Toast(@StringRes val res: Int) : PostingEvent
    data class Message(val text: String) : PostingEvent
    data object Login : PostingEvent
    data class OpenRoom(val roomId: Int) : PostingEvent
    data object Close : PostingEvent
}

/**
 * 공고 상세(보는 사람) — 내비 기록 한 칸에 하나. 받은 공고를 여기 쥐어, 다른 화면에 다녀와도 다시 받지 않고 보던 자리가 그대로다.
 *   다시 받는 때: 공고가 바뀌었다는 결과(수정·마감) · 계정 바뀜 · 당겨서 새로고침 · 30초 넘게 지나 돌아왔을 때(보던 화면은 그대로 두고 조용히).
 */
class PostingDetailViewModel(
    val kind: DetailKind,
    val id: Int,
    private val api: PostingDetailApi,
    private val getLikedIds: GetLikedIdsUseCase,
    private val toggleScrap: ToggleScrapUseCase,
    private val report: ReportUseCase,
    private val tokens: TokenStore,
    private val activeType: ActiveTypeStore,
) : ViewModel() {
    private val _state = MutableStateFlow(PostingDetailState())
    val state: StateFlow<PostingDetailState> = _state.asStateFlow()
    private val _events = Channel<PostingEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var job: Job? = null
    private var likeJob: Job? = null
    private var loadedAt = 0L
    private var viewRecorded = false
    private var closing = false

    /** 상세 이미지 세로 비율(주소 → 폭/높이) — 돌아왔을 때 사진을 기다리며 화면이 줄었다 늘지 않게. */
    val imageRatios = HashMap<String, Float>()

    init {
        load()
        viewModelScope.collectAppResults(ResultKeys.JOB_POSTINGS) { if (!closing) load() }
        onAccountChanged {
            _state.update { it.copy(liked = false, applied = false, overlay = null) }
            viewRecorded = false
            load()
        }
    }

    val loggedIn: Boolean get() = tokens.isLoggedIn
    fun isOwner(d: JSONObject): Boolean = d.jInt("authorId")?.let { it.toLong() == tokens.myUserId() } ?: false

    fun load(pull: Boolean = false) {
        job?.cancel()
        _state.update { it.copy(refreshing = pull, content = if (it.content is PostingContent.Failed) PostingContent.Loading else it.content) }
        val epoch = accountEpochNow()
        job = viewModelScope.launch {
            api.detail(kind, id)
                .onSuccess { d ->
                    loadedAt = System.currentTimeMillis()
                    _state.update { s ->
                        val old = s.content as? PostingContent.Loaded
                        s.copy(
                            content = old?.copy(json = d) ?: PostingContent.Loaded(d),
                            liked = if (likeJob?.isActive != true && d.has("scrapped")) d.optBoolean("scrapped") else s.liked,
                        )
                    }
                    loadSides(d, epoch)
                }
                .onFailure { e -> if (PostingDetailApi.isGone(e)) gone(e.message.orEmpty()) else failed(e) }
            _state.update { it.copy(refreshing = false) }
        }
    }

    private suspend fun gone(message: String) {
        val similar = api.similar(kind, id).orEmpty()
        _state.update { it.copy(content = PostingContent.Gone(message, similar), overlay = null) }
    }

    /** 보던 공고가 있으면 그대로 둔다 — 처음부터 못 받았을 때만 다시 시도 화면. */
    private fun failed(e: Throwable) {
        val text = (e as? ApiMessageError)?.message
        if (_state.value.content is PostingContent.Loaded) text?.let { send(PostingEvent.Message(it)) }
        else _state.update { it.copy(content = PostingContent.Failed(text)) }
    }

    /** 본문 아래에 딸린 것 — 하나가 실패해도 본문은 그대로. */
    private fun loadSides(d: JSONObject, epoch: Int) {
        fun put(block: (PostingContent.Loaded) -> PostingContent.Loaded) = _state.update { s ->
            val c = s.content as? PostingContent.Loaded
            if (c == null || epoch != accountEpochNow()) s else s.copy(content = block(c))
        }
        viewModelScope.launch { api.similar(kind, id)?.let { l -> put { it.copy(similar = l) } } }
        if (kind == DetailKind.JOB) d.jInt("authorId")?.let { author ->
            viewModelScope.launch { val a = api.academy(author); put { it.copy(academy = a ?: it.academy) } }
        }
        if (!tokens.isLoggedIn) return
        if (isOwner(d)) {
            if (kind != DetailKind.CASTING) viewModelScope.launch { val n = api.applicantCount(kind, id); put { it.copy(applicantCount = n) } }
            return
        }
        viewModelScope.launch {
            api.applied(kind, id)?.let { on -> if (epoch == accountEpochNow()) _state.update { it.copy(applied = on) } }
        }
        // 로그인 전에 누른 찜도 여기서 저장된다(GetLikedIds) — 상세 응답의 scrapped 는 하트를 먼저 맞추는 값.
        viewModelScope.launch {
            val on = id.toLong() in getLikedIds(kind.scrap)
            if (epoch == accountEpochNow() && likeJob?.isActive != true) _state.update { it.copy(liked = on) }
        }
        if (!viewRecorded && kind != DetailKind.SUB) {
            viewRecorded = true
            viewModelScope.launch { api.recordView(kind, id) }
        }
    }

    /** 화면이 다시 보인다 — 막 받은 것이면 아무것도 하지 않는다. */
    fun onResume() {
        if (loadedAt > 0 && System.currentTimeMillis() - loadedAt > STALE_MS) load()
    }

    fun toggleLike() {
        if (likeJob?.isActive == true) return
        val was = _state.value.liked
        if (tokens.isLoggedIn) _state.update { it.copy(liked = !was) }
        likeJob = viewModelScope.launch {
            when (val r = toggleScrap(kind.scrap, id.toLong(), was)) {
                is ToggleScrapResult.Done -> {
                    _state.update { it.copy(liked = r.liked) }
                    send(PostingEvent.Toast(if (r.liked) R.string.common_scrap_added else R.string.common_scrap_removed))
                }
                is ToggleScrapResult.Failed -> { _state.update { it.copy(liked = was) }; send(PostingEvent.Message(r.message)) }
                ToggleScrapResult.LoginRequired -> send(PostingEvent.Login)
            }
        }
    }

    fun show(overlay: PostingOverlay?) = _state.update { it.copy(overlay = overlay) }

    fun askReport() { if (tokens.isLoggedIn) show(PostingOverlay.Report) else send(PostingEvent.Login) }

    fun submitReport(reason: String, detail: String) = busy {
        val r = report(kind.code, id.toLong(), reason, detail)
        show(null)
        when (r) {
            is ApiResult.Success -> send(PostingEvent.Toast(R.string.report_done))
            is ApiResult.Error -> send(PostingEvent.Message(r.message))
        }
    }

    /** 지원하기 — 로그인 → 이력서 목록 → 고르기. */
    fun startApply(pay: String?) {
        if (!tokens.isLoggedIn) { send(PostingEvent.Login); return }
        busy {
            val mode = if (kind == DetailKind.CASTING) ResumeMode.DANCER else ResumeMode.forActiveType(activeType.current())
            ResumeApi(tokens.accessToken()).list(mode)
                .onSuccess { show(PostingOverlay.PickResume(it, pay)) }
                .onFailure { send(PostingEvent.Toast(R.string.posting_apply_failed)) }
        }
    }

    fun apply(resumeId: Int?, dispatch: Boolean) = busy {
        val token = tokens.accessToken()
        val result: Result<Int?> = when {
            dispatch -> api.acceptDispatch(id, resumeId).map { null }
            kind == DetailKind.CASTING -> runCatchingCancellable { CastingStageApi(token).apply(id, resumeId); null }
            else -> JobPostingApi(token).apply(kind.code, id, resumeId)
        }
        show(null)
        result.onSuccess { roomId ->
            _state.update { it.copy(applied = true) }
            send(PostingEvent.Toast(if (dispatch) R.string.posting_accept_done else R.string.posting_apply_done))
            if (kind == DetailKind.SUB) load()
            // 대타 지원은 원장님과의 채팅방이 바로 열린다.
            roomId?.let { send(PostingEvent.OpenRoom(it)) }
        }.onFailure { fail(it, R.string.posting_apply_failed) }
    }

    /** 긴급 대타 지원 취소(확정 전). */
    fun withdraw() = busy {
        val r = api.withdrawDispatch(id)
        show(null)
        r.onSuccess {
            _state.update { it.copy(applied = false) }
            send(PostingEvent.Toast(R.string.posting_withdraw_done))
            AppResults.publish(setOf(ResultKeys.JOB_POSTINGS))
        }.onFailure { fail(it, R.string.posting_withdraw_failed) }
    }

    /** 확정된 대타를 취소했다. */
    fun onConfirmedCanceled(message: String) {
        show(null)
        send(PostingEvent.Message(message))
        AppResults.publish(setOf(ResultKeys.JOB_POSTINGS))
    }

    /** 작성자가 마감·삭제했다 — 목록들이 다시 읽고, 삭제면 이 화면은 닫는다. */
    fun onOwnerChange(change: PostingChange) {
        closing = change == PostingChange.DELETED
        if (kind == DetailKind.CASTING) CastingStageSession.reloadKey++
        AppResults.publish(setOf(ResultKeys.JOB_POSTINGS))
        if (closing) { send(PostingEvent.Toast(R.string.owner_posting_deleted)); send(PostingEvent.Close) }
    }

    private fun fail(e: Throwable, @StringRes fallback: Int) {
        val typed = (e as? ApiMessageError)?.let { PostingApiException(it.code, it.message.orEmpty(), null) } ?: e
        val dialog = SubDispatch.errorDialog(typed)
        // 서버가 준 문구만 그대로 보여 준다(연결 실패의 영어 문구는 뺀다).
        val text = typed.message?.takeIf { it.isNotBlank() && (typed is PostingApiException || typed is StageMessageException) }
        when {
            dialog != null -> show(PostingOverlay.Notice(dialog.title, dialog.body))
            text != null -> send(PostingEvent.Message(text))
            else -> send(PostingEvent.Toast(fallback))
        }
    }

    private fun busy(block: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch { try { block() } finally { _state.update { it.copy(busy = false) } } }
    }

    private fun send(e: PostingEvent) { _events.trySend(e) }

    private companion object { const val STALE_MS = 30_000L }
}
