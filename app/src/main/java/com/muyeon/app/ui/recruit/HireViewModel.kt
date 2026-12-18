package com.muyeon.app.ui.recruit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.auth.onAccountChanged
import com.muyeon.app.navigation.collectAppResults
import com.muyeon.app.result.ResultKeys
import com.muyeon.app.ui.state.PagedList
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.KeyValueStore
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.common.fetchCursorPages
import com.muyeon.domain.common.mergeCursorPage
import com.muyeon.domain.common.refetchCursorPages
import com.muyeon.domain.model.recruit.JobCard
import com.muyeon.domain.model.recruit.JobFilter
import com.muyeon.domain.model.recruit.RecruitCategory
import com.muyeon.domain.model.recruit.RecruitRegion
import com.muyeon.domain.model.scrap.ScrapTarget
import com.muyeon.domain.usecase.recruit.JobListUseCase
import com.muyeon.domain.usecase.scrap.GetLikedIdsUseCase
import com.muyeon.domain.usecase.scrap.ToggleScrapResult
import com.muyeon.domain.usecase.scrap.ToggleScrapUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ★ 12-11 채용 탭 — 공고 전체를 카테고리(서버)·지역·경력·급여로 함께 거른다. 카테고리마다 목록을 따로 든다.
 *   지역은 앱을 켜 둔 동안만 기억하고 MY 관심 지역은 건드리지 않는다.
 */
class HireViewModel(
    private val saved: SavedStateHandle,
    private val jobs: JobListUseCase,
    private val getLikedIds: GetLikedIdsUseCase,
    private val toggleScrap: ToggleScrapUseCase,
    private val prefs: KeyValueStore,
    private val tokens: TokenStore,
) : ViewModel() {
    private val _state = MutableStateFlow(restore())
    val state: StateFlow<HireUiState> = _state.asStateFlow()
    private val _events = MutableSharedFlow<RecruitEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<RecruitEvent> = _events.asSharedFlow()

    /** 지역 시트가 지역 목록을 받을 때 쓴다(비회원은 null). */
    val token: String? get() = tokens.accessToken()

    private val loads = HashMap<String?, Job>()
    /** 카테고리별 마지막으로 받은 시각 — 없으면 다시 받아야 한다. */
    private val loadedAt = HashMap<String?, Long>()
    private val likeBusy = HashSet<Long>()

    init {
        loadCategories()
        ensureLoaded(_state.value.selected)
        loadSide()
        loadPower()
        // 공고를 고치거나 마감·삭제하고 돌아왔다 — 보던 만큼 조용히 다시 받는다(자리 그대로).
        viewModelScope.collectAppResults(ResultKeys.JOB_POSTINGS) { reload() }
        // 계정 바뀜 — 지원함·열람함·찜을 비우고 다시.
        onAccountChanged { _state.update { it.copy(applied = emptySet(), viewed = emptySet(), liked = emptySet()) }; loadSide() }
    }

    // ── 화면이 다시 보일 때 ──

    /** 다른 탭에서 옮겨 왔다 — 카테고리와 목록을 다시. */
    fun onTabSelected() { loadCategories(); reload(); loadSide(); loadPower() }

    /** 상세에서 돌아왔다 — 목록은 그대로(위치 유지), 표시만. */
    fun onReturn() = loadSide()

    /** 앱이 다시 켜졌다 — 받은 지 30초가 지났으면 다시. */
    fun onResume() {
        loadCategories()
        val at = loadedAt[_state.value.selected] ?: 0L
        if (System.currentTimeMillis() - at > STALE_AFTER_MS) { reload(); loadPower() }
        loadSide()
    }

    /** 보고 있는 장은 바로, 나머지 장은 다음에 볼 때 다시 받는다. */
    private fun reload() { loadedAt.clear(); load(_state.value.selected) }

    // ── 카테고리 ──

    fun select(code: String?) {
        if (_state.value.selected != code) { saved[K_CATEGORY] = code; _state.update { it.copy(selected = code) } }
        ensureLoaded(code)
    }

    fun setRail(open: Boolean) { saved[K_RAIL] = open; _state.update { it.copy(railOpen = open) } }

    /** 실패하면 지금 값을 그대로 둔다. 고른 카테고리가 숨겨졌으면 전체로. */
    private fun loadCategories() {
        viewModelScope.launch {
            val list = (jobs.categories() as? ApiResult.Success)?.data ?: return@launch
            prefs.putString(K_CATEGORIES, RecruitCategory.encode(list))
            _state.update { it.copy(categories = list) }
            if (_state.value.selected !in _state.value.codes) select(null)
        }
    }

    // ── 조건 ──

    fun setRegion(region: RecruitRegion?) {
        if (_state.value.region == region) return
        saved[K_REGION] = region?.let { arrayListOf(it.code, it.name) }
        changeCondition { it.copy(region = region) }
    }

    fun applyFilter(f: JobFilter) {
        if (_state.value.filter == f) return
        saveFilter(f)
        changeCondition { it.copy(filter = f) }
    }

    /** 카테고리·지역·필터를 모두 처음으로. */
    fun resetConditions() {
        saved[K_CATEGORY] = null
        saved[K_REGION] = null
        saveFilter(JobFilter())
        changeCondition { it.copy(selected = null, region = null, filter = JobFilter()) }
    }

    private fun changeCondition(change: (HireUiState) -> HireUiState) {
        loads.values.forEach { it.cancel() }
        loads.clear()
        loadedAt.clear()
        _state.update { change(it).copy(pages = emptyMap(), epoch = it.epoch + 1) }
        load(_state.value.selected)
    }

    fun setGrid(grid: Boolean) { prefs.putString(K_VIEW, if (grid) "half" else "basic"); _state.update { it.copy(grid = grid) } }

    // ── 목록 ──

    /** 화면에 보이는 장 — 아직 안 받았으면 받는다. */
    fun ensureLoaded(code: String?) { if (loadedAt[code] == null && loads[code]?.isActive != true && _state.value.page(code).list.errorMessage == null) load(code) }

    fun refresh(code: String?) { load(code, pull = true); loadPower(force = true) }

    // ── ★ 12-18 파워 공고 줄 ──

    private var powerJob: Job? = null
    private var powerAt = 0L

    /**
     * 서버가 DB 노출 횟수로 정한 순서 그대로(앱에서 섞거나 정렬하지 않는다). 부를 때마다 횟수가 세지므로
     *  화면 열 때 한 번 — 30초 안에 또 부르지 않는다(처음 열기 + 탭 선택이 겹쳐도 한 번). 당겨서 새로고침만 예외.
     *  실패 · 꺼짐이면 줄을 숨긴다.
     */
    private fun loadPower(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && (powerJob?.isActive == true || now - powerAt < POWER_MIN_GAP_MS)) return
        powerAt = now
        powerJob?.cancel()
        powerJob = viewModelScope.launch { val p = jobs.power(); _state.update { it.copy(power = p, powerReady = true) } }
    }

    fun retry(code: String?) {
        setPage(code) { JobPage() }
        load(code)
    }

    private fun load(code: String?, pull: Boolean = false) {
        loads[code]?.cancel()
        val keep = if (pull) 0 else _state.value.page(code).list.items.size
        setPage(code) { it.copy(refreshing = pull, list = it.list.copy(isLoadingMore = false, isInitialLoading = it.list.items.isEmpty())) }
        val query = _state.value.query(code)
        run(code) { mine ->
            val r = refetchCursorPages(keep, { c: JobCard -> c.id }) { cursor -> jobs.page(query, cursor) }
            if (!mine()) return@run
            val ok = r.pages > 0
            if (ok) loadedAt[code] = System.currentTimeMillis()
            if (!ok && _state.value.page(code).list.items.isNotEmpty()) r.error?.let { _events.tryEmit(RecruitEvent.Message(it)) }
            setPage(code) { p ->
                p.copy(refreshing = false, list = p.list.copy(
                    items = if (ok) r.items else p.list.items, cursor = p.list.cursor.applied(r),
                    isInitialLoading = false, errorMessage = r.error.takeIf { !ok }, moreError = null,
                ))
            }
        }
    }

    fun loadMore(code: String?) {
        val l: PagedList<JobCard> = _state.value.page(code).list
        if (l.isLoadingMore || l.isInitialLoading || !l.cursor.hasMore || loads[code]?.isActive == true) return
        setPage(code) { it.copy(list = it.list.copy(isLoadingMore = true, moreError = null, cursor = it.list.cursor.retrying())) }
        val query = _state.value.query(code)
        run(code) { mine ->
            val r = fetchCursorPages(l.cursor.nextCursor, l.items.mapTo(HashSet()) { it.id }, { it.id }) { cursor -> jobs.page(query, cursor) }
            if (!mine()) return@run
            setPage(code) { p ->
                p.copy(list = p.list.copy(items = mergeCursorPage(p.list.items, r.items, false) { it.id },
                    cursor = p.list.cursor.applied(r), isLoadingMore = false, moreError = r.error))
            }
        }
    }

    /** 장마다 요청은 하나 — 늦게 온 옛 요청은 [mine] 이 false 라 버린다. */
    private fun run(code: String?, work: suspend (mine: () -> Boolean) -> Unit) {
        lateinit var job: Job
        job = viewModelScope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) { work { loads[code] === job } }
        loads[code] = job
        job.start()
    }

    private fun setPage(code: String?, change: (JobPage) -> JobPage) =
        _state.update { it.copy(pages = it.pages + (code to change(it.page(code)))) }

    // ── 지원함·열람함·찜(로그인 회원만) ──

    private fun loadSide() {
        if (!tokens.isLoggedIn) { _state.update { it.copy(applied = emptySet(), viewed = emptySet(), liked = emptySet()) }; return }
        val epoch = com.muyeon.app.auth.accountEpochNow()
        viewModelScope.launch {
            val applied = jobs.appliedIds()
            val viewed = jobs.viewedIds()
            val liked = getLikedIds(ScrapTarget.JOB)
            if (epoch == com.muyeon.app.auth.accountEpochNow()) _state.update { it.copy(applied = applied, viewed = viewed, liked = liked) }
        }
    }

    fun toggleLike(id: Long) {
        if (!likeBusy.add(id)) return
        val was = id in _state.value.liked
        if (tokens.isLoggedIn) setLiked(id, !was)
        viewModelScope.launch {
            when (val r = toggleScrap(ScrapTarget.JOB, id, was)) {
                is ToggleScrapResult.Done -> _events.tryEmit(RecruitEvent.ScrapToast(r.liked))
                is ToggleScrapResult.Failed -> { setLiked(id, was); _events.tryEmit(RecruitEvent.Message(r.message)) }
                ToggleScrapResult.LoginRequired -> { setLiked(id, was); _events.tryEmit(RecruitEvent.LoginRequired) }
            }
            likeBusy.remove(id)
        }
    }

    private fun setLiked(id: Long, liked: Boolean) = _state.update { it.copy(liked = if (liked) it.liked + id else it.liked - id) }

    // ── 되살리기(화면이 꺼졌다 다시 만들어질 때) ──

    private fun restore(): HireUiState {
        val region = saved.get<ArrayList<String>>(K_REGION)?.takeIf { it.size == 2 }?.let { RecruitRegion(it[0], it[1]) }
        val categories = RecruitCategory.decode(prefs.getString(K_CATEGORIES))
        return HireUiState(
            categories = categories,
            selected = saved.get<String?>(K_CATEGORY)?.takeIf { c -> categories.any { it.code == c } },
            region = region,
            filter = JobFilter(saved.get<ArrayList<String>>(K_CAREERS)?.toSet().orEmpty(), saved.get<ArrayList<String>>(K_SALARIES)?.toSet().orEmpty()),
            grid = prefs.getString(K_VIEW) != "basic",
            railOpen = saved[K_RAIL] ?: false,
        )
    }

    private fun saveFilter(f: JobFilter) { saved[K_CAREERS] = ArrayList(f.careers); saved[K_SALARIES] = ArrayList(f.salaries) }

    private companion object {
        private const val POWER_MIN_GAP_MS = 30_000L
        const val K_VIEW = "recruit.hire.view"
        const val K_CATEGORIES = "recruit.hire.categories"
        const val K_CATEGORY = "category"
        const val K_REGION = "region"
        const val K_RAIL = "rail"
        const val K_CAREERS = "careers"
        const val K_SALARIES = "salaries"
        const val STALE_AFTER_MS = 30_000L
    }
}
