package com.muyeon.app.ui.ailesson

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.R
import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.app.ui.lesson.LessonOptions
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import com.muyeon.app.ui.blocks.ContentBlock
import com.muyeon.app.ui.blocks.ContentBlocks
import org.json.JSONObject
import com.muyeon.app.ui.cover.CoverImage
import com.muyeon.app.ui.cover.CoverUiState
import com.muyeon.app.ui.cover.DefaultCoverRepository
import com.muyeon.app.ui.cover.DefaultCovers

/** 본문을 한 글로 묶을 때 쓰는 머리말(문자열 리소스 — 화면이 넘긴다). */
data class AiBodyLabels(val who: String, val curriculum: String, val preparation: (String) -> String)

/**
 * ★ 2026-12-16 AI 레슨 만들기 흐름 하나(템플릿 → 내 정보 확인 → 만드는 중 → AI 초안 → 새 레슨).
 *   값은 바뀔 때마다 SavedStateHandle(회전·프로세스 종료)에, 새 레슨 글쓰기 중이면 임시 저장소(앱 종료)에도 남긴다.
 */
class AiLessonViewModel(
    private val saved: SavedStateHandle,
    private val repo: AiLessonRepository,
    private val store: AiLessonDraftStore,
    /** ★ 12-17 비트 기본 이미지(AI 레슨 개설 전용) — 스위치 default_cover 꺼짐 · 오류면 지금과 같다(비트 없음). */
    private val covers: DefaultCoverRepository? = null,
    private val today: () -> String = { AiLessonSchedule.todayKst() },
) : ViewModel() {

    private val restored: AiFlowState? = (saved.get<String>(K_FLOW) ?: store.load())?.let { runCatching { decode(JSONObject(it)) }.getOrNull() }

    /** 앱을 껐다 켜서 임시 저장 글로 바로 여는 경우 — 첫 화면을 새 레슨으로. */
    val resumeCompose: Boolean = saved.get<String>(K_FLOW) == null && restored?.compose != null && restored.pick != null

    private val _state = MutableStateFlow(restored ?: AiFlowState())
    val state: StateFlow<AiFlowState> = _state.asStateFlow()

    private val _toast = MutableStateFlow<AiToast?>(null)
    val toast: StateFlow<AiToast?> = _toast.asStateFlow()

    private val _events = Channel<AiEvent>(Channel.BUFFERED)
    val events: Flow<AiEvent> = _events.receiveAsFlow()

    private var genJob: Job? = null
    private var lastRedoOf: String? = null
    private var seq = 0L

    /** ★ 12-17 비트 기본 이미지 목록 — 4상태(불러오는 중 · 켜짐 · 꺼짐 · 오류). 켜짐일 때만 붙여넣기에 쓴다. */
    private val _beet = MutableStateFlow<CoverUiState>(if (covers == null) CoverUiState.Off else CoverUiState.Loading)
    val beet: StateFlow<CoverUiState> = _beet.asStateFlow()

    init {
        covers?.let { repo ->
            viewModelScope.launch {
                _beet.value = repo.catalog().fold({ c -> c?.let { CoverUiState.Ready(it) } ?: CoverUiState.Off }, { CoverUiState.Error(it.message) })
            }
        }
        if (_state.value.catalog !is AiUiState.Content) loadTemplates()
        // 프로세스 종료 뒤 '만드는 중' 이었으면 다시 만든다.
        val s = _state.value
        if (s.pick != null && s.info is AiUiState.Loading) loadInfo()
    }

    private fun set(block: (AiFlowState) -> AiFlowState) {
        _state.update(block)
        persist()
    }

    private fun persist() {
        // 붙여넣는 중에는 다 붙인 글을 남긴다(앱이 꺼졌다 켜지면 다시 붙이지 않고 완성본으로).
        val s = _state.value.let { cur -> pasteTarget?.let { cur.copy(compose = it) } ?: cur }
        val json = encode(s).toString()
        saved[K_FLOW] = json
        if (s.compose != null) store.save(json)
    }

    fun toast(res: Int, vararg args: Any, undo: AiUndo? = null) {
        _toast.value = AiToast(++seq, res, args.toList(), undo)
    }

    private fun toastRaw(message: String) {
        _toast.value = AiToast(++seq, R.string.ai_lesson_failed, raw = message)
    }

    private fun errorOf(e: Throwable): AiUiState.Error =
        if (e is ApiMessageError) AiUiState.Error(e.message, offline = false) else AiUiState.Error(null, offline = true)

    private fun toastError(e: Throwable) {
        val err = errorOf(e)
        if (err.message != null) toastRaw(err.message) else toast(R.string.ai_lesson_offline)
    }

    // ── 1 템플릿 ──

    fun loadTemplates() {
        set { it.copy(catalog = AiUiState.Loading) }
        viewModelScope.launch {
            val started = System.currentTimeMillis()
            val r = repo.templates()
            // 회색 자리를 0.4초는 보여 준다(깜빡임 방지).
            val wait = AiLessonLimits.SKELETON_MS - (System.currentTimeMillis() - started)
            if (wait > 0) delay(wait)
            r.onSuccess { c ->
                val genres = c.visibleGenres
                set { it.copy(catalog = if (genres.isEmpty()) AiUiState.Empty else AiUiState.Content(genres), needsProfile = !c.profileReady,
                    genreIndex = it.genreIndex.coerceIn(0, (genres.size - 1).coerceAtLeast(0))) }
            }.onFailure { e -> if (!roleBlocked(e)) set { it.copy(catalog = errorOf(e)) } }
        }
    }

    /** 전환 팝업을 거쳐 다시 부른 횟수 — 전환했는데도 또 막히면(서버 · 앱 판정이 어긋남) 팝업을 되풀이하지 않고 서버 문구를 보인다. */
    private var switchRetries = 0

    /**
     * ★ 2026-12-19 403 SWITCH_REQUIRED · ROLE_REQUIRED → 전환 팝업(네트워크 오류 문구 금지). 처리했으면 true.
     */
    private fun roleBlocked(e: Throwable): Boolean {
        if (!com.muyeon.app.ui.common.RoleGateErrors.isRoleBlocked(e)) return false
        if (switchRetries >= 1) { set { it.copy(needsSwitch = false, catalog = errorOf(e)) }; return true }
        set { it.copy(needsSwitch = true, catalog = AiUiState.Loading) }
        return true
    }

    /** 전환 팝업에서 유형을 바꿨다 — 템플릿을 다시 받는다. */
    fun switched() {
        switchRetries++
        set { it.copy(needsSwitch = false) }
        loadTemplates()
    }

    /** 당겨서 새로고침 — 목록은 그대로 두고 받아 오면 바꾼다. 실패는 토스트만. */
    fun refreshTemplates(done: () -> Unit) {
        viewModelScope.launch {
            repo.templates().onSuccess { c ->
                val genres = c.visibleGenres
                set {
                    val keep = it.selectedId?.takeIf { id -> genres.any { g -> g.templates.any { t -> t.id == id } } }
                    it.copy(catalog = if (genres.isEmpty()) AiUiState.Empty else AiUiState.Content(genres), selectedId = keep, needsProfile = !c.profileReady,
                        genreIndex = it.genreIndex.coerceIn(0, (genres.size - 1).coerceAtLeast(0)))
                }
            }.onFailure { e -> if (!roleBlocked(e)) toastError(e) }
            done()
        }
    }

    fun selectGenre(index: Int) = set { if (it.genreIndex == index) it else it.copy(genreIndex = index, selectedId = null) }

    fun selectTemplate(id: String) = set { it.copy(selectedId = id) }

    /** [이 템플릿으로 만들기] — 내 정보를 새로 읽는다. */
    fun confirmTemplate(): Boolean {
        val s = _state.value
        if (s.needsProfile) return false
        val genres = s.catalog.valueOrNull() ?: return false
        val genre = genres.getOrNull(s.genreIndex) ?: return false
        val t = genre.templates.firstOrNull { it.id == s.selectedId } ?: return false
        set {
            it.copy(
                pick = PickedTemplate(t, genre.name), info = AiUiState.Loading, excluded = emptySet(), rows = emptyList(),
                repeat = RepeatSpec(), price = PriceChoice.None, gen = AiUiState.Loading, edited = false, editing = false,
                editBuf = emptyMap(), picks = emptyList(), album = emptyList(), feedback = null,
            )
        }
        loadInfo()
        return true
    }

    // ── 2 내 정보 확인 ──

    fun loadInfo() {
        val pick = _state.value.pick ?: return
        set { it.copy(info = AiUiState.Loading) }
        viewModelScope.launch {
            repo.myInfo(pick.template.durationMin)
                .onSuccess { info -> set { it.copy(info = AiUiState.Content(info), rows = AiLessonSchedule.sortRows(info.schedule)) } }
                .onFailure { e -> set { it.copy(info = errorOf(e)) } }
        }
    }

    fun removeChip(chip: InfoChip) {
        set { it.copy(excluded = it.excluded + chip.key) }
        toast(R.string.ai_lesson_removed, chip.label, undo = AiUndo.Chip(chip.key))
    }

    fun restoreAllChips() = set { it.copy(excluded = emptySet()) }

    fun removeRow(index: Int, label: String) {
        val row = _state.value.rows.getOrNull(index) ?: return
        set { it.copy(rows = it.rows.toMutableList().apply { removeAt(index) }) }
        toast(R.string.ai_lesson_removed, label, undo = AiUndo.Row(index, row))
    }

    /** index < 0 = 추가. */
    fun saveRow(index: Int, row: TimeRow) {
        if (!AiLessonSchedule.validRange(row.start, row.end)) return
        set {
            val list = it.rows.toMutableList()
            if (index in list.indices) list[index] = row else list += row
            it.copy(rows = AiLessonSchedule.sortRows(list), compose = it.compose?.copy(dirty = true))
        }
    }

    fun setRepeatMode(mode: RepeatMode) {
        set { it.copy(repeat = it.repeat.copy(mode = mode, end = if (mode == RepeatMode.WEEKLY && it.repeat.mode != RepeatMode.WEEKLY) RepeatEnd.Weeks(4) else it.repeat.end), compose = it.compose?.copy(dirty = true)) }
        toast(if (mode == RepeatMode.NONE) R.string.ai_lesson_repeat_none else R.string.ai_lesson_repeat_weekly_toast)
    }

    fun setRepeatEnd(end: RepeatEnd) = set { it.copy(repeat = it.repeat.copy(end = end), compose = it.compose?.copy(dirty = true)) }

    fun setPrice(p: PriceChoice) = set { it.copy(price = p, compose = it.compose?.copy(dirty = it.compose.dirty || it.price != p)) }

    fun undo(u: AiUndo) {
        _toast.value = null
        when (u) {
            is AiUndo.Chip -> set { it.copy(excluded = it.excluded - u.key) }
            is AiUndo.Row -> set { s -> s.copy(rows = s.rows.toMutableList().apply { add(u.index.coerceIn(0, size), u.row) }) }
            is AiUndo.Blocks -> set { s -> s.compose?.let { c -> s.copy(compose = c.copy(blocks = u.snapshot, dirty = true)) } ?: s }
        }
    }

    // ── 3 만드는 중 ──

    private var lastRedoAt = 0L

    /** [다시 만들기] — 연타로 새 초안 화면의 같은 자리 버튼까지 눌려도 1.5초 안 두 번째는 무시. */
    fun redo(): Boolean {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastRedoAt < 1_500) return false
        lastRedoAt = now
        generate(redo = true)
        return true
    }

    fun generate(redo: Boolean = false) {
        val s = _state.value
        val pick = s.pick ?: return
        // 연타 방지 — 이미 만드는 중이면 요청을 다시 보내지 않는다.
        if (s.gen is AiUiState.Loading && genJob?.isActive == true) return
        val redoOf = if (redo) s.gen.valueOrNull()?.draftId ?: lastRedoOf else null
        lastRedoOf = redoOf
        genJob?.cancel()
        set { it.copy(gen = AiUiState.Loading) }
        genJob = viewModelScope.launch {
            repo.draft(pick.template.id, s.excluded.toList().sorted(), redoOf)
                .onSuccess { d ->
                    set { it.copy(gen = AiUiState.Content(d), edited = false, editing = false, editBuf = emptyMap(), rewriting = emptySet(), feedback = null) }
                }
                .onFailure { e -> if (e !is kotlinx.coroutines.CancellationException) set { it.copy(gen = errorOf(e)) } }
        }
    }

    /** 만드는 중 화면 — 프로세스 종료 뒤 복원 등으로 요청이 없으면 다시 보낸다. 오류 [다시 시도]도 이것. */
    fun ensureGenerating() {
        if (_state.value.gen is AiUiState.Loading && genJob?.isActive != true) generate(redo = lastRedoOf != null)
    }

    fun retryGenerate() = generate(redo = lastRedoOf != null)

    fun cancelGenerate() {
        genJob?.cancel()
        genJob = null
    }

    // ── 4 AI 초안 ──

    private fun AiDraft.fieldText(f: DraftField): String = when (f) {
        DraftField.TITLE -> title
        DraftField.DESCRIPTION -> description
        DraftField.RECOMMEND_FOR -> recommendFor.joinToString("\n")
        DraftField.CURRICULUM -> curriculum.joinToString("\n")
        DraftField.PREPARATION -> preparation
    }

    private fun AiDraft.with(f: DraftField, v: String): AiDraft {
        val lines = v.lines().map { it.trim() }.filter { it.isNotEmpty() }
        return when (f) {
            DraftField.TITLE -> copy(title = v.trim().take(AiLessonLimits.TITLE_MAX))
            DraftField.DESCRIPTION -> copy(description = v.trim())
            DraftField.RECOMMEND_FOR -> copy(recommendFor = lines)
            DraftField.CURRICULUM -> copy(curriculum = lines)
            DraftField.PREPARATION -> copy(preparation = v.trim())
        }
    }

    fun startEdit() = set { s ->
        val d = s.gen.valueOrNull() ?: return@set s
        s.copy(editing = true, editBuf = DraftField.entries.associateWith { d.fieldText(it) })
    }

    fun editField(f: DraftField, v: String) = set { it.copy(editBuf = it.editBuf + (f to if (f == DraftField.TITLE) v.take(AiLessonLimits.TITLE_MAX) else v)) }

    /** [완료] — 제목이 비면 머문다. */
    fun finishEdit(): Boolean {
        val s = _state.value
        val d = s.gen.valueOrNull() ?: return true
        if (!s.editing) return true
        if (s.editBuf[DraftField.TITLE].isNullOrBlank()) { toast(R.string.ai_lesson_need_title); return false }
        val next = DraftField.entries.fold(d) { acc, f -> s.editBuf[f]?.let { acc.with(f, it) } ?: acc }
        set { it.copy(gen = AiUiState.Content(next), editing = false, editBuf = emptyMap(), edited = it.edited || next != d) }
        toast(R.string.ai_lesson_edit_saved)
        return true
    }

    fun rewrite(f: DraftField) {
        val s = _state.value
        val d = s.gen.valueOrNull() ?: return
        if (f in s.rewriting) return
        val current = if (s.editing) s.editBuf[f] ?: d.fieldText(f) else d.fieldText(f)
        set { it.copy(rewriting = it.rewriting + f) }
        viewModelScope.launch {
            repo.rewrite(d.draftId, f, current)
                .onSuccess { v ->
                    set { st ->
                        val cur = st.gen.valueOrNull() ?: return@set st.copy(rewriting = st.rewriting - f)
                        st.copy(
                            gen = AiUiState.Content(cur.with(f, v)),
                            editBuf = if (st.editing) st.editBuf + (f to v) else st.editBuf,
                            rewriting = st.rewriting - f, edited = true,
                        )
                    }
                    toast(R.string.ai_lesson_rewrite_done)
                }
                .onFailure { e -> set { it.copy(rewriting = it.rewriting - f) }; toastError(e) }
        }
    }

    fun sendFeedback(good: Boolean) {
        val d = _state.value.gen.valueOrNull() ?: return
        if (_state.value.feedback == good) return
        set { it.copy(feedback = good) }
        viewModelScope.launch { repo.feedback(d.draftId, good) }
        toast(R.string.ai_lesson_feedback_sent)
    }

    /** 사진 누름 — 고른 순서 번호(1번 = 대표). 다시 누르면 빠지고 뒤 번호가 당겨진다. */
    fun togglePick(src: String) {
        val s = _state.value
        if (src in s.picks) { set { it.copy(picks = it.picks - src) }; return }
        if (s.picks.size >= AiLessonLimits.MAX_PHOTOS) { toast(R.string.ai_lesson_photos_max); return }
        set { it.copy(picks = it.picks + src) }
    }

    fun addAlbum(uris: List<String>) {
        if (uris.isEmpty()) return
        val s = _state.value
        val room = AiLessonLimits.MAX_PHOTOS - s.picks.size
        if (room <= 0) { toast(R.string.ai_lesson_photos_max); return }
        val add = uris.filter { it !in s.album }.take(room)
        set { it.copy(album = add.reversed() + it.album, picks = it.picks + add) }
        toast(R.string.ai_lesson_photos_added, add.size)
        if (add.size < uris.size) toast(R.string.ai_lesson_photos_max)
    }

    /** [레슨으로 등록] → 새 레슨 화면 값. 같은 초안을 임시 저장해 둔 글이 있으면 그것을 연다. */
    fun openCompose(labels: AiBodyLabels): Boolean {
        if (!finishEdit()) return false
        val s = _state.value
        val d = s.gen.valueOrNull() ?: return false
        if (s.compose?.draftId == d.draftId) return true
        val texts = pasteTexts(d, labels)
        // ★ 12-17 고른 사진이 없으면 첫 사진 자리에 고른 분야의 비트 이미지(꺼짐 · 오류 · 목록 없음이면 지금과 같음).
        val beet = if (s.picks.isEmpty()) beetPool().firstOrNull() else null
        val blocks = beet?.let { ContentBlocks.aiPlanWithBeet(texts, it.url, it.id) } ?: ContentBlocks.aiPlan(texts, s.picks)
        val final = ComposeState(draftId = d.draftId, title = d.title, blocks = blocks)
        startPaste(final)
        return true
    }

    /** 붙여 넣을 글 — 소개 · "이런 분께\n…" · "커리큘럼\n…" · "준비물 …"(빈 칸은 건너뜀, 사진 자리는 그대로). */
    internal fun pasteTexts(d: AiDraft, labels: AiBodyLabels): List<String> = listOf(
        d.description.trim(),
        if (d.recommendFor.isEmpty()) "" else labels.who + "\n" + d.recommendFor.joinToString("\n") { "· $it" },
        if (d.curriculum.isEmpty()) "" else labels.curriculum + "\n" + d.curriculum.joinToString("\n"),
        if (d.preparation.isBlank()) "" else labels.preparation(d.preparation.trim()),
    )

    // ── AI 초안 붙여넣기(시안 pasteDraft) ──

    private var pasteTarget: ComposeState? = null
    private var pasteJob: Job? = null

    /** 완성본을 먼저 남기고(임시 저장 · 복원용) 화면에는 제목 → 블록 차례로 쳐 넣는다. 그동안 입력 잠금. */
    private fun startPaste(final: ComposeState) {
        pasteTarget = final
        _state.update { it.copy(compose = final.copy(title = "", blocks = emptyList()), pasting = true) }
        persist()
        pasteJob?.cancel()
        pasteJob = viewModelScope.launch {
            val title = final.title
            var i = 0
            while (i < title.length) {
                i = minOf(title.length, i + 2)
                val t = title.take(i)
                showPaste { it.copy(title = t) }
                delay(PASTE_TITLE_MS)
            }
            delay(200)
            for (b in final.blocks) {
                when (b) {
                    is ContentBlock.Text -> {
                        showPaste { it.copy(blocks = it.blocks + b.copy(value = "")) }
                        if (b.value.isEmpty()) { delay(120); continue }
                        var j = 0
                        while (j < b.value.length) {
                            j = minOf(b.value.length, j + 4)
                            val v = b.value.take(j)
                            showPaste { c -> c.copy(blocks = c.blocks.dropLast(1) + b.copy(value = v)) }
                            delay(PASTE_TEXT_MS)
                        }
                        delay(180)
                    }
                    is ContentBlock.Image -> { showPaste { it.copy(blocks = it.blocks + b) }; delay(420) }
                }
            }
            finishPaste()
        }
    }

    private fun showPaste(block: (ComposeState) -> ComposeState) = _state.update { s -> s.compose?.let { s.copy(compose = block(it)) } ?: s }

    /** 붙여넣기 끝(또는 뒤로 눌러 건너뜀) — 완성본으로 바꾸고 잠금을 푼다. */
    fun finishPaste() {
        val target = pasteTarget ?: return
        pasteJob?.cancel()
        pasteJob = null
        pasteTarget = null
        set { it.copy(compose = target, pasting = false) }
        toast(R.string.block_ai_pasted)
    }

    // ── ★ 12-17 비트 기본 이미지(AI 레슨 개설 전용) ──

    /** 고른 분야의 비트 이미지(sort 순) — 켜짐이 아니면 빈 목록. */
    fun beetPool(): List<CoverImage> {
        val cat = (_beet.value as? CoverUiState.Ready)?.catalog ?: return emptyList()
        return cat.pool(DefaultCovers.genreCode(_state.value.pick?.genreName))
    }

    /** [다른 비트 이미지] — 같은 분야 다음 장(끝이면 처음으로). [afterMs] 뒤 바로 바뀐다(시트가 사라진 다음). */
    fun nextBeet(blockId: String, afterMs: Long = 0L) {
        if (afterMs > 0) { viewModelScope.launch { delay(afterMs); nextBeet(blockId) }; return }
        if (_state.value.pasting) return
        val b = _state.value.compose?.blocks?.firstOrNull { it.id == blockId } as? ContentBlock.Image ?: return
        val pool = beetPool()
        if (pool.isEmpty() || b.beetId == null) return
        val i = pool.indexOfFirst { it.id == b.beetId }
        val n = pool[(i + 1) % pool.size]
        editCompose { it.copy(blocks = ContentBlocks.swapBeet(it.blocks, blockId, n.url, n.id)) }
    }

    /** [앨범에서 선택] · [사진 촬영] — 비트 자리를 고른 사진으로(같은 자리). */
    fun replaceBeet(blockId: String, src: String) {
        if (_state.value.pasting) return
        editCompose { it.copy(blocks = ContentBlocks.replaceImage(it.blocks, blockId, src)) }
    }

    // ── 5 새 레슨 ──

    private fun editCompose(block: (ComposeState) -> ComposeState) = set { s -> s.compose?.let { s.copy(compose = block(it).copy(dirty = true)) } ?: s }

    fun setTitle(v: String) = if (_state.value.pasting) Unit else editCompose { it.copy(title = v.replace("\n", "").take(AiLessonLimits.TITLE_MAX)) }

    /** 블록 글쓰기가 바꾼 목록(글 · 사진 넣기 · 지우기 · 순서). 붙여넣는 중에는 무시. */
    fun setBlocks(list: List<ContentBlock>) {
        if (_state.value.pasting) return
        editCompose { it.copy(blocks = list) }
    }

    /** 블록 알림 — 지우기면 [되돌리기](4초). */
    fun blockToast(t: com.muyeon.app.ui.blocks.BlockToast) {
        _toast.value = AiToast(++seq, R.string.ai_lesson_failed, undo = t.undo?.let { AiUndo.Blocks(it) }, raw = t.message)
    }

    fun setPublic(on: Boolean) = editCompose { it.copy(isPublic = on) }
    fun setAcceptRequests(on: Boolean) = editCompose { it.copy(acceptRequests = on) }

    /** [나가기] — 임시 저장은 그대로(다시 열면 이어서). */
    fun keepAndLeave() {
        persist()
        toast(R.string.ai_lesson_saved_draft)
    }

    /** [삭제하고 나가기] — 새 레슨 글을 버린다. */
    fun discardCompose() {
        pasteJob?.cancel(); pasteJob = null; pasteTarget = null
        store.clear()
        set { it.copy(compose = null, pasting = false) }
    }

    /** 빠진 것 — null 이면 올릴 수 있음. */
    fun missing(): Int? {
        val s = _state.value
        return when {
            s.compose?.title.isNullOrBlank() -> R.string.ai_lesson_need_title
            AiLessonPrice.value(s.price) == null -> R.string.ai_lesson_need_price
            s.rows.isEmpty() -> R.string.ai_lesson_need_time
            else -> null
        }
    }

    fun submit(context: Context) {
        val s = _state.value
        if (s.submitting || s.pasting || !s.canSubmit) return
        val c = s.compose ?: return
        val pick = s.pick ?: return
        set { it.copy(submitting = true) }
        viewModelScope.launch {
            run {
                // 앨범 사진부터 올린다 — 하나라도 실패하면 멈춘다(빠진 사진으로 올리지 않는다).
                val uploaded = mutableMapOf<String, String>()
                for (b in c.blocks.filterIsInstance<ContentBlock.Image>()) {
                    val local = b.local ?: continue
                    val url = repo.upload(context, local).getOrElse { e -> set { it.copy(submitting = false) }; toastError(e); return@launch }
                    uploaded[b.id] = url
                }
                val done = c.copy(blocks = ContentBlocks.withUploaded(c.blocks, uploaded))
                if (uploaded.isNotEmpty()) set { st -> st.copy(compose = st.compose?.copy(blocks = ContentBlocks.withUploaded(st.compose.blocks, uploaded))) }
                val images = ContentBlocks.imageUrls(done.blocks)
                val payload = payload(s, done, pick, images)
                repo.create(payload)
                    .onSuccess { reward ->
                        store.clear()
                        set { it.copy(submitting = false, compose = null) }
                        _events.send(AiEvent.Created(reward))
                    }
                    .onFailure { e -> set { it.copy(submitting = false) }; toastError(e) }
            }
        }
    }

    internal fun payload(s: AiFlowState, c: ComposeState, pick: PickedTemplate, images: List<String>): JSONObject {
        val o = JSONObject()
            .put("title", c.title.trim())
            .put("description", c.bodyText)
            .put("genre", pick.genreName)
            .put("images", JSONArray(images))
            // ★ 12-17 쓴 순서 그대로(글 · 사진) — 서버가 예전 칸(description · detailImages)도 같이 채운다.
            .put("contentBlocks", ContentBlocks.toServer(c.blocks) ?: JSONArray())
            .put("price", AiLessonPrice.value(s.price))
            .put("templateId", AiLessonJson.idValue(pick.template.id))
            .put("aiDraftId", c.draftId)
            .put("acceptRequests", c.acceptRequests)
            .put("status", if (c.isPublic) "PUBLIC" else "PRIVATE")
        pick.template.level?.let { o.put("level", it) }
        AiLessonSchedule.applyTo(o, s.rows, s.repeat, today())
        val rows = AiLessonSchedule.sortRows(s.rows).joinToString(" · ") { "${LessonOptions.dayLabel(it.day)} ${it.start}~${it.end}" }
        if (s.repeat.mode == RepeatMode.WEEKLY && rows.isNotEmpty()) o.put("scheduleText", "매주 $rows")
        return o
    }

    fun todayYmd(): String = today()

    // ── 저장 형식 ──

    private fun encode(s: AiFlowState): JSONObject = JSONObject().apply {
        put("genreIndex", s.genreIndex)
        s.selectedId?.let { put("selectedId", it) }
        s.pick?.let { put("pick", AiLessonJson.encodeTemplate(it.template).put("genreName", it.genreName)) }
        s.info.valueOrNull()?.let { put("info", AiLessonJson.encodeInfo(it)) }
        put("excluded", JSONArray(s.excluded.toList()))
        put("rows", AiLessonJson.encodeRows(s.rows))
        put("repeat", AiLessonJson.encodeRepeat(s.repeat))
        put("price", AiLessonJson.encodePrice(s.price))
        s.gen.valueOrNull()?.let { put("draft", AiLessonJson.encodeDraft(it)) }
        put("edited", s.edited)
        put("picks", JSONArray(s.picks))
        put("album", JSONArray(s.album))
        s.compose?.let { put("compose", AiLessonJson.encodeCompose(it)) }
    }

    private fun decode(o: JSONObject): AiFlowState {
        fun strs(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
        val pick = o.optJSONObject("pick")?.let { PickedTemplate(AiLessonJson.template(it), it.optString("genreName")) }
        return AiFlowState(
            genreIndex = o.optInt("genreIndex", 0),
            selectedId = o.optString("selectedId").takeIf { it.isNotEmpty() },
            pick = pick,
            info = o.optJSONObject("info")?.let { AiUiState.Content(AiLessonJson.decodeInfo(it)) } ?: AiUiState.Loading,
            excluded = strs("excluded").toSet(),
            rows = AiLessonJson.decodeRows(o.optJSONArray("rows")),
            repeat = AiLessonJson.decodeRepeat(o.optString("repeat")),
            price = AiLessonJson.decodePrice(o.optString("price")),
            gen = o.optJSONObject("draft")?.let { AiUiState.Content(AiLessonJson.draft(it.toString())) } ?: AiUiState.Loading,
            edited = o.optBoolean("edited"),
            picks = strs("picks"),
            album = strs("album"),
            compose = o.optJSONObject("compose")?.let { AiLessonJson.decodeCompose(it) },
        )
    }

    private companion object {
        const val K_FLOW = "aiLesson.flow"
        const val PASTE_TITLE_MS = 22L
        const val PASTE_TEXT_MS = 14L
    }
}
