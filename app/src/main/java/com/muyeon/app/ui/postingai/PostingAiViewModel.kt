package com.muyeon.app.ui.postingai

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.app.ui.points.followBalance
import com.muyeon.app.ui.quote.ai.QuoteAiTone
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.model.points.PointShortage
import com.muyeon.domain.repository.PointsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class PostingAiView { CLOSED, PICK, LOADING, RESULT }

data class PostingAiUi(
    /** 켜짐 — 아직 모르면 null(버튼 자리만). */
    val enabled: Boolean? = null,
    val cost: Long = 0,
    /** 칩 — 불러오는 중 · 내용 · 빈 화면(칩 없음, 직접 추가만) · 오류. */
    val chips: PointsUiState<List<PostingChipGroup>> = PointsUiState.Loading,
    val pager: ChipPager = ChipPager(),
    val selected: List<Int> = emptyList(),
    val custom: List<String> = emptyList(),
    val tone: QuoteAiTone = QuoteAiTone.POLITE,
    val context: PostingAiContext = PostingAiContext(),
    val bundle: PostingAiBundle? = null,
    val view: PostingAiView = PostingAiView.CLOSED,
    val again: Boolean = false,
    val replaceAsk: Boolean = false,
    val balance: Long? = null,
) {
    val groups: List<PostingChipGroup> get() = (chips as? PointsUiState.Content)?.data.orEmpty()
    val total: Int get() = groups.sumOf { it.chips.size }
    val picked: Int get() = selected.size + custom.size
    val canMake: Boolean get() = picked > 0 || context.facts.isNotEmpty()
}

sealed interface PostingAiEffect {
    data class Fill(val title: String, val text: String, val runId: Int) : PostingAiEffect
    data class Shortage(val shortage: PointShortage) : PostingAiEffect
    /** [message] 없으면 화면 기본 문구(미차감 안내). */
    data class Failed(val message: String?, val again: Boolean) : PostingAiEffect
    data object LimitChips : PostingAiEffect
}

/**
 * ★ 2026-12-24 공고 한 건의 AI 쓰기(Koin, 종류별) — 시트 하나에 고르기 · 만드는 중 · 결과.
 *  포인트는 서버가 성공했을 때만 뺀다. 작성 하나 = [clientKey] 하나 — 다시 만들기 1번은 이 작성 안에서만.
 */
class PostingAiViewModel(
    private val kind: PostingAiKind,
    private val saved: SavedStateHandle,
    private val source: PostingAiSource,
    private val points: PointsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(PostingAiUi())
    val state: StateFlow<PostingAiUi> = _state.asStateFlow()
    private val _effects = Channel<PostingAiEffect>(Channel.BUFFERED)
    val effects: Flow<PostingAiEffect> = _effects.receiveAsFlow()

    var clientKey: String = saved[KEY] ?: UUID.randomUUID().toString().also { saved[KEY] = it }
        private set
    /** 공고에 넣은 AI 글 번호 — 저장 본문 aiRunId. */
    var runId: Int? = saved[RUN]
        private set
    private val seenEver = LinkedHashSet<Int>()
    private var loading: Job? = null
    private var loadedFor: Pair<String?, List<String>>? = null
    private var busy = false

    init {
        followBalance(this, points) { b -> _state.update { it.copy(balance = b) } }
        viewModelScope.launch { (points.me() as? ApiResult.Success)?.let { r -> _state.update { it.copy(balance = r.data.balance) } } }
    }

    /** 이어 쓰기 — 그때의 작성 번호로 돌아간다(남은 다시 만들기도 이어진다). */
    fun restore(key: String?, run: Int?) {
        if (key.isNullOrBlank()) return
        clientKey = key; saved[KEY] = key
        setRun(run)
        loadedFor = null
        load(_state.value.context)
    }

    private fun setRun(id: Int?) { runId = id; saved[RUN] = id }

    /** 화면의 고른 값이 바뀔 때마다 — 장르 · 대상 · 분야가 달라졌을 때만 칩을 다시 받는다. */
    fun contextChanged(c: PostingAiContext) {
        _state.update { it.copy(context = c) }
        if (loadedFor != c.genre to c.codes) load(c)
    }

    fun retry() { loadedFor = null; load(_state.value.context) }

    private fun load(c: PostingAiContext) {
        loadedFor = c.genre to c.codes
        loading?.cancel()
        loading = viewModelScope.launch {
            _state.update { it.copy(chips = PointsUiState.Loading) }
            source.info(kind, c, clientKey).fold(
                onSuccess = { applyInfo(it) },
                onFailure = { e ->
                    loadedFor = null
                    // 처음부터 못 읽으면 버튼을 숨기고(등록은 그대로), 켜져 있던 뒤라면 시트에서 다시 시도.
                    _state.update { it.copy(enabled = it.enabled ?: false, chips = PointsUiState.Error(e.message)) }
                },
            )
        }
    }

    private fun applyInfo(i: PostingAiInfo) {
        val ids = i.groups.flatMap { g -> g.chips.map { it.id } }.toSet()
        _state.update { s ->
            val sel = s.selected.filter { it in ids }
            val pager = ChipPager().nextAll(i.groups, sel.toSet())
            markSeen(pager)
            s.copy(
                enabled = i.enabled, cost = i.cost, selected = sel, pager = pager,
                chips = if (i.groups.isEmpty()) PointsUiState.Empty else PointsUiState.Content(i.groups),
                bundle = i.bundle ?: s.bundle, tone = i.bundle?.tone ?: s.tone,
            )
        }
    }

    private fun markSeen(p: ChipPager) { p.shown.values.forEach { seenEver += it } }

    /** 맨 위 [새로고침] — 모든 묶음을 다음 칩으로. */
    fun refreshAll() = _state.update { s -> s.copy(pager = s.pager.nextAll(s.groups, s.selected.toSet()).also(::markSeen)) }
    /** 묶음 옆 [다른 칩]. */
    fun refresh(key: String) = _state.update { s ->
        s.groups.firstOrNull { it.key == key }?.let { g -> s.copy(pager = s.pager.next(g, s.selected.toSet()).also(::markSeen)) } ?: s
    }

    fun toggle(id: Int) {
        val s = _state.value
        if (id !in s.selected && s.selected.size >= PostingAi.MAX_CHIPS) { _effects.trySend(PostingAiEffect.LimitChips); return }
        _state.update { it.copy(selected = if (id in it.selected) it.selected - id else it.selected + id) }
    }
    fun addCustom(text: String) = _state.update { it.copy(custom = PostingAi.addCustom(it.custom, text)) }
    fun removeCustom(text: String) = _state.update { it.copy(custom = it.custom - text) }
    fun tone(t: QuoteAiTone) = _state.update { it.copy(tone = t) }

    fun open() {
        val s = _state.value
        if (s.enabled != true || busy) return
        if (s.bundle != null) { _state.update { it.copy(view = PostingAiView.RESULT) }; return }
        startPick()
    }

    /** 결과에서 [칩 다시 고르기] · 처음 열기. */
    fun startPick() {
        val s = _state.value
        PostingAi.precheckShortage(s.cost, s.balance, s.bundle, kind.feature)?.let { _effects.trySend(PostingAiEffect.Shortage(it)); return }
        if (s.chips is PointsUiState.Error) retry()
        _state.update { it.copy(view = PostingAiView.PICK) }
    }

    fun close() {
        if (_state.value.view == PostingAiView.LOADING) return
        _state.update { it.copy(view = PostingAiView.CLOSED, replaceAsk = false) }
    }

    fun make() {
        val s = _state.value
        if (busy || !s.canMake) return
        busy = true
        val again = (s.bundle?.left ?: 0) > 0
        val prev = s.view
        val before = s.bundle?.runId
        _state.update { it.copy(view = PostingAiView.LOADING, again = again) }
        viewModelScope.launch {
            try {
                val r = source.make(kind, PostingAiMakeRequest(clientKey, s.tone, s.context, s.selected, s.custom, seenEver.toList()))
                r.getOrNull()?.let { done(it.bundle, it.balance); return@launch }
                when (val x = r.exceptionOrNull()?.let { PostingAi.errorOf(it, kind.feature) } ?: PostingAiError.Failed(null)) {
                    is PostingAiError.Shortage -> back(PostingAiView.CLOSED, PostingAiEffect.Shortage(x.shortage))
                    is PostingAiError.Busy -> back(prev, PostingAiEffect.Failed(x.message, again))
                    is PostingAiError.Failed -> back(prev, PostingAiEffect.Failed(x.message, again))
                    PostingAiError.Disabled -> _state.update { it.copy(view = PostingAiView.CLOSED, enabled = false) }
                    PostingAiError.Unknown -> {
                        val late = source.info(kind, s.context, clientKey).getOrNull()?.bundle?.takeIf { it.runId != before }
                        if (late != null) done(late, null) else back(prev, PostingAiEffect.Failed(null, again))
                    }
                }
            } finally { busy = false }
        }
    }

    private fun done(b: PostingAiBundle, balance: Long?) =
        _state.update { it.copy(bundle = b, view = PostingAiView.RESULT, balance = balance ?: it.balance) }

    private fun back(view: PostingAiView, e: PostingAiEffect) { _state.update { it.copy(view = view) }; _effects.trySend(e) }

    /** [공고에 넣기] — 이미 쓴 다른 내용이 있으면 바꿀지 먼저 묻는다. */
    fun put(current: String) {
        val b = _state.value.bundle ?: return
        if (current.isNotBlank() && current.trim() != b.text.trim()) _state.update { it.copy(replaceAsk = true) } else fill()
    }
    fun cancelReplace() = _state.update { it.copy(replaceAsk = false) }
    fun fill() {
        val b = _state.value.bundle ?: return
        setRun(b.runId)
        // 남은 번이 없으면 묶음을 닫는다 — 다음 누름은 새로 만들기.
        _state.update { it.copy(replaceAsk = false, view = PostingAiView.CLOSED, bundle = b.takeIf { x -> x.left > 0 }) }
        _effects.trySend(PostingAiEffect.Fill(b.title, b.text, b.runId))
        viewModelScope.launch { source.inserted(b.runId) }
    }

    private companion object { const val KEY = "postingAi.key"; const val RUN = "postingAi.run" }
}
