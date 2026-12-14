package com.muyeon.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.navigation.collectAppResults
import com.muyeon.app.result.ResultKeys
import com.muyeon.domain.common.CursorState
import com.muyeon.domain.common.KeyValueStore
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.common.fetchCursorPages
import com.muyeon.domain.common.mergeCursorPage
import com.muyeon.domain.model.home.HomeLesson
import com.muyeon.domain.model.region.ActiveRegion
import com.muyeon.domain.model.scrap.ScrapTarget
import com.muyeon.domain.model.teacher.LessonGenres
import com.muyeon.domain.model.teacher.TeacherCard
import com.muyeon.domain.usecase.home.HomeArtistsUseCase
import com.muyeon.domain.usecase.home.HomeLessonsUseCase
import com.muyeon.domain.usecase.my.GetBadgeCountsUseCase
import com.muyeon.domain.usecase.region.ObserveActiveRegionUseCase
import com.muyeon.domain.usecase.scrap.GetLikedIdsUseCase
import com.muyeon.domain.usecase.scrap.ObserveScrapChangesUseCase
import com.muyeon.domain.usecase.scrap.ToggleScrapResult
import com.muyeon.domain.usecase.scrap.ToggleScrapUseCase
import com.muyeon.app.ui.state.PagedList
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.muyeon.app.auth.onAccountChanged

/** 홈 위 토글 — 강사(에이전시형 그리드) | 레슨(뷰티컬리 배치). */
enum class HomeMode { TEACHERS, LESSONS }

data class HomeUiState(
    val mode: HomeMode = HomeMode.TEACHERS,
    val isLoggedIn: Boolean = false,
    val region: ActiveRegion? = null,
    val unread: Int = 0,
    val isRefreshing: Boolean = false,
    // 강사
    val teacherGenre: String = HomeArtistsUseCase.ALL,
    /** ★ 2026-12-14 장르 탭마다 따로(좌우로 넘기는 화면 한 장씩) — 넘겨도 앞 장 목록·스크롤이 그대로. */
    val artistsBy: Map<String, PagedList<TeacherCard>> = emptyMap(),
    // 레슨 — 위 탭(추천 또는 장르). ★ 2026-11-09 장르 탭도 추천과 같은 칸들(그 장르로 거른다) — 아래 값은 지금 탭 것.
    val lessonTab: String = LESSON_RECOMMEND,
    /**
     * ★ 11-10 '레슨을 찾는 회원들' 아래 레슨 한 줄 목록(끝없이 내려 받기 — 사용자 결정).
     *   전체보기 레슨 목록과 같은 API(/lesson-products/page, type 없음) · 장르 = 지금 탭(추천 = 전체 장르).
     *   추천 레슨·체험·원데이·새로 열린 칸은 이 목록으로 바꿨다.
     */
    val lessonFeedBy: Map<String, PagedList<HomeLesson>> = emptyMap(),
    val likedLessons: Set<Long> = emptySet(),
    /**
     * ★ 2026-11-08 '레슨을 찾는 회원들' — 비회원·실패면 빈 목록(섹션 숨김, 웹과 같다).
     *   추천 탭 = 전체 최신 10건 · 장르 탭 = 그 장르만(QuoteFeedUseCase.section — 어디서 읽을지는 유스케이스가 고른다).
     */
    val quoteFeedBy: Map<String, List<com.muyeon.domain.model.quotefeed.QuoteFeedItem>> = emptyMap(),
    /** 강사·학원 활동 중 — 카드 '제안 보냄' 표시. */
    val quoteFeedPro: Boolean = false,
    /** 장르 순서(사용자가 정한 것 — 순서 편집). 위 탭이 이 순서. */
    val genres: List<String> = com.muyeon.domain.model.teacher.LessonGenres.ALL,
) {
    /** 지금 레슨 탭의 장르(추천이면 null). */
    val lessonGenre: String? get() = genreOf(lessonTab)
    val artists: PagedList<TeacherCard> get() = artistsOf(teacherGenre)
    val lessonFeed: PagedList<HomeLesson> get() = lessonsOf(lessonTab)
    val quoteFeed: List<com.muyeon.domain.model.quotefeed.QuoteFeedItem> get() = quotesOf(lessonTab)
    fun artistsOf(genre: String): PagedList<TeacherCard> = artistsBy[genre] ?: PagedList()
    fun lessonsOf(tab: String): PagedList<HomeLesson> = lessonFeedBy[tab] ?: PagedList()
    fun quotesOf(tab: String): List<com.muyeon.domain.model.quotefeed.QuoteFeedItem> = quoteFeedBy[tab].orEmpty()
    fun genreOf(tab: String): String? = tab.takeIf { it != LESSON_RECOMMEND }

    companion object { const val LESSON_RECOMMEND = "RECOMMEND" }
}

sealed interface HomeEvent {
    data class ScrapToast(val added: Boolean) : HomeEvent
    data class Message(val text: String) : HomeEvent
    data object LoginRequired : HomeEvent
}

/**
 * ★ 2026-11-08 홈(모든 회원·비회원 같은 화면) — 위 토글 [강사 | 레슨].
 *   강사: 에이전시형 큰 사진 그리드(커서, 장르 탭). 대표 지역은 가까운 순 정렬에만 쓴다(지역 고르기는 MY).
 *   레슨: 추천 탭 · 장르 탭 모두 '레슨을 찾는 회원들' 가로 줄 + 레슨 한 줄 목록(★ 11-10 — 장르 탭은 그 장르로 거른다).
 *         (★ 2026-11-09 배너·장르 그림 줄은 뺐다 — 장르는 위 탭 하나로.)
 *   토글·탭 선택은 기억한다(home.mode).
 */
class HomeViewModel(
    private val artists: HomeArtistsUseCase,
    private val lessons: HomeLessonsUseCase,
    observeRegion: ObserveActiveRegionUseCase,
    private val badges: GetBadgeCountsUseCase,
    private val getLikedIds: GetLikedIdsUseCase,
    private val toggleScrap: ToggleScrapUseCase,
    observeScrap: ObserveScrapChangesUseCase,
    private val prefs: KeyValueStore,
    private val tokens: TokenStore,
    private val quoteFeed: com.muyeon.domain.usecase.quotefeed.QuoteFeedUseCase,
) : ViewModel() {
    private val regionFlow = observeRegion()
    private val _state = MutableStateFlow(
        HomeUiState(
            mode = if (prefs.getString(K_MODE) == HomeMode.LESSONS.name) HomeMode.LESSONS else HomeMode.TEACHERS,
            isLoggedIn = tokens.isLoggedIn,
            region = regionFlow.value,
            genres = orderedGenres(prefs.getString(K_ORDER)),
        ),
    )
    val state: StateFlow<HomeUiState> = _state.asStateFlow()
    private val _events = MutableSharedFlow<HomeEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<HomeEvent> = _events.asSharedFlow()
    // ★ 2026-12-14 탭(장르)마다 따로 받는다 — 옆 장을 받는 동안 지금 장 받기를 끊지 않게.
    private val artistsJobs = HashMap<String, Job>()
    private val lessonsJobs = HashMap<String, Job>()
    private val quoteJobs = HashMap<String, Job>()

    init {
        refreshArtists()
        loadLessonHome()
        viewModelScope.launch {
            // 지역이 바뀌면 다른 장 것도 낡았다 — 비우고(다시 보일 때 받는다) 지금 장만 바로 받는다.
            regionFlow.drop(1).collect { r ->
                cancelAll()
                _state.update { it.copy(region = r, artistsBy = emptyMap(), lessonFeedBy = emptyMap(), quoteFeedBy = emptyMap()) }
                refreshArtists(); loadLessonHome()
            }
        }
        viewModelScope.launch { observeScrap(ScrapTarget.LESSON).collect { c -> setLiked(c.id, c.liked) } }
        // ★ 2026-11-08 실시간 — 소켓으로 서버 알림이 오면(또는 다시 붙으면) 알림 종 점을 바로 다시 읽는다.
        viewModelScope.launch {
            com.muyeon.app.chat.socket.ChatEventBus.events.collect { e ->
                if (e is com.muyeon.app.chat.socket.ChatEvent.ServerNotification || e is com.muyeon.app.chat.socket.ChatEvent.Reconnected) refreshUnread()
            }
        }
        viewModelScope.launch { HomeModeRequests.flow.collect { m -> HomeModeRequests.consumed(); setMode(m) } }
        viewModelScope.collectAppResults(ResultKeys.NOTIFICATIONS) { refreshUnread() }
        // ★ 11-10 레슨이 바뀌었다는 결과(개설·예약 등) — 이미 받은 레슨 목록·스크롤은 그대로 둔다(상세 갔다 와도 처음부터 다시 받지 않게 — 사용자 결정).
        //   목록이 비었거나 못 읽었을 때만 다시 받고, 아니면 찜·요청 칸만. 새로 받기는 당겨서 새로고침.
        viewModelScope.collectAppResults(ResultKeys.LESSONS) {
            // ★ 12-14 다른 장은 비운다(다시 보일 때 새로 받는다) — 지금 장은 위 규칙 그대로.
            val tab = _state.value.lessonTab
            _state.update { it.copy(lessonFeedBy = it.lessonFeedBy.filterKeys { k -> k == tab }, quoteFeedBy = it.quoteFeedBy.filterKeys { k -> k == tab }) }
            val l = _state.value.lessonFeed
            if (l.items.isEmpty() || l.errorMessage != null) loadLessonHome() else { loadLikes(); loadQuoteFeed() }
        }
        // ★ 2026-11-09 계정 바뀜(로그아웃·다른 계정) — 앞 계정 찜·알림 점·요청 칸을 비우고 다시 받는다.
        onAccountChanged { c ->
            _state.update { it.copy(isLoggedIn = c.loggedIn, likedLessons = emptySet(), unread = 0, quoteFeedBy = emptyMap(), quoteFeedPro = false) }
            loadLikes(); reloadQuotes(); refreshUnread()
        }
    }

    fun onSession(loggedIn: Boolean) {
        if (loggedIn != _state.value.isLoggedIn) {
            _state.update { it.copy(isLoggedIn = loggedIn) }
            loadLikes()
            reloadQuotes()
        } else if (quoteFeed.canBrowseAll != _state.value.quoteFeedPro) reloadQuotes() // 유형 전환하고 돌아옴
        refreshUnread()
    }

    /** 순서 편집 저장 — 기억한다(home.genreOrder). */
    fun saveGenreOrder(order: List<String>) {
        prefs.putString(K_ORDER, order.joinToString(","))
        _state.update { it.copy(genres = orderedGenres(prefs.getString(K_ORDER))) }
    }

    fun resetGenreOrder() {
        prefs.putString(K_ORDER, "")
        _state.update { it.copy(genres = com.muyeon.domain.model.teacher.LessonGenres.ALL) }
    }

    fun setMode(mode: HomeMode) {
        prefs.putString(K_MODE, mode.name)
        _state.update { it.copy(mode = mode) }
    }

    /** ★ 12-04 다른 탭에서 옮겨 왔다 — 돌림 표시 없이 지금 보는 목록을 다시 받는다(위치 유지). */
    fun onTabSelected() {
        if (_state.value.mode == HomeMode.TEACHERS) refreshArtists() else { loadLessonHome(); loadQuoteFeed() }
        refreshUnread()
    }

    fun pullRefresh() {
        _state.update { it.copy(isRefreshing = true) }
        if (_state.value.mode == HomeMode.TEACHERS) refreshArtists(pull = true)
        else loadLessonHome(pull = true)
        refreshUnread()
    }

    /** 회원 상태가 바뀌었다 — 모든 장의 '레슨을 찾는 회원들'을 비우고 지금 장만 다시(다른 장은 보일 때). */
    private fun reloadQuotes() {
        quoteJobs.values.forEach { it.cancel() }; quoteJobs.clear()
        _state.update { it.copy(quoteFeedBy = emptyMap()) }
        loadQuoteFeed()
    }

    private fun cancelAll() {
        listOf(artistsJobs, lessonsJobs, quoteJobs).forEach { m -> m.values.forEach { it.cancel() }; m.clear() }
    }

    private fun refreshUnread() {
        if (!tokens.isLoggedIn) { _state.update { it.copy(unread = 0) }; return }
        viewModelScope.launch { _state.update { it.copy(unread = badges.noti()) } }
    }

    // ── 강사 ─────────────────────────────────────────────────────────────
    /** ★ 2026-12-14 탭을 누르거나 좌우로 넘겨 고른다 — 이미 받은 장은 그대로(스크롤도), 처음 보는 장만 받는다. */
    fun selectTeacherGenre(g: String) {
        if (g == _state.value.teacherGenre) return
        _state.update { it.copy(teacherGenre = g) }
        ensureArtists(g)
    }

    /** 장이 화면에 들어왔다(넘기는 중 옆 장 포함) — 아직 안 받았으면 받는다. */
    fun ensureArtists(g: String) {
        val a = _state.value.artistsBy[g]
        if (a == null || (a.isInitialLoading && artistsJobs[g]?.isActive != true)) refreshArtists(g)
    }

    private fun updateArtists(g: String, f: (PagedList<TeacherCard>) -> PagedList<TeacherCard>) =
        _state.update { it.copy(artistsBy = it.artistsBy + (g to f(it.artistsOf(g)))) }

    private fun refreshArtists(genre: String = _state.value.teacherGenre, pull: Boolean = false) {
        artistsJobs[genre]?.cancel()
        if (genre !in _state.value.artistsBy) updateArtists(genre) { it }
        artistsJobs[genre] = viewModelScope.launch {
            val f = fetchCursorPages(null, emptySet<Long>(), { it.id }) { c -> artists.page(genre, regionFlow.value, c) }
            _state.update {
                val cur = it.artistsOf(genre)
                it.copy(
                    isRefreshing = if (pull) false else it.isRefreshing,
                    artistsBy = it.artistsBy + (genre to cur.copy(
                        items = if (f.pages > 0) f.items else cur.items, cursor = cur.cursor.applied(f),
                        isInitialLoading = false, errorMessage = if (f.pages == 0) f.error else null, moreError = null,
                    )),
                )
            }
        }
    }

    fun loadMoreArtists(genre: String = _state.value.teacherGenre) {
        val a = _state.value.artistsOf(genre)
        if (a.isLoadingMore || a.isInitialLoading || !a.cursor.hasMore) return
        updateArtists(genre) { it.copy(isLoadingMore = true, moreError = null, cursor = it.cursor.retrying()) }
        artistsJobs[genre] = viewModelScope.launch {
            val f = fetchCursorPages(a.cursor.nextCursor, a.items.mapTo(HashSet()) { it.id }, { it.id }) { c -> artists.page(genre, regionFlow.value, c) }
            updateArtists(genre) {
                it.copy(items = mergeCursorPage(it.items, f.items, false) { x -> x.id },
                    cursor = it.cursor.applied(f), isLoadingMore = false, moreError = f.error)
            }
        }
    }

    /** 강사 장 첫 페이지 실패 — 다시 시도. */
    fun retryArtists(genre: String) = refreshArtists(genre)

    // ── 레슨 ─────────────────────────────────────────────────────────────
    /** ★ 2026-12-14 탭 누르기·좌우 넘기기 — 장마다 따로 기억한다(예전엔 바꿀 때마다 비우고 다시 받았다). */
    fun selectLessonTab(tab: String) {
        if (tab == _state.value.lessonTab) return
        _state.update { it.copy(lessonTab = tab, isRefreshing = false) }
        ensureLessons(tab)
    }

    fun ensureLessons(tab: String) {
        val l = _state.value.lessonFeedBy[tab]
        if (l == null || (l.isInitialLoading && lessonsJobs[tab]?.isActive != true)) loadLessonHome(tab)
        else if (tab !in _state.value.quoteFeedBy && quoteJobs[tab]?.isActive != true) loadQuoteFeed(tab)
    }

    private fun updateLessons(tab: String, f: (PagedList<HomeLesson>) -> PagedList<HomeLesson>) =
        _state.update { it.copy(lessonFeedBy = it.lessonFeedBy + (tab to f(it.lessonsOf(tab)))) }

    /** 그 장(추천 = 전체 · 장르 탭 = 그 장르) — 레슨을 찾는 회원들 · 레슨 한 줄 목록 첫 페이지(★ 11-10). */
    private fun loadLessonHome(tab: String = _state.value.lessonTab, pull: Boolean = false) {
        lessonsJobs[tab]?.cancel()
        val genre = _state.value.genreOf(tab)
        if (!pull) updateLessons(tab) { it.copy(isInitialLoading = it.items.isEmpty(), errorMessage = null, moreError = null) }
        lessonsJobs[tab] = viewModelScope.launch {
            // 전체보기 레슨 목록(LessonListViewModel)과 같은 받기 — type 없음 · 장르는 홈 탭이 정한다(기억한 칩은 안 본다).
            val f = fetchCursorPages(null, emptySet<Long>(), { it.id }) { c -> lessons.listPage(null, genre, regionFlow.value, c) }
            _state.update {
                val cur = it.lessonsOf(tab)
                it.copy(
                    isRefreshing = if (pull) false else it.isRefreshing,
                    lessonFeedBy = it.lessonFeedBy + (tab to cur.copy(
                        items = mergeCursorPage(cur.items, f.items, replace = f.pages > 0) { l -> l.id },
                        cursor = cur.cursor.applied(f),
                        isInitialLoading = false, isLoadingMore = false, errorMessage = if (f.pages == 0) f.error else null, moreError = null,
                    )),
                )
            }
            loadLikes()
        }
        loadQuoteFeed(tab)
    }

    /** ★ 11-10 레슨 한 줄 목록 — 끝에 다다르면 다음 페이지(전체보기 레슨 목록과 같은 커서). */
    fun loadMoreLessons(tab: String = _state.value.lessonTab) {
        val l = _state.value.lessonsOf(tab)
        if (l.isLoadingMore || l.isInitialLoading || !l.cursor.hasMore) return
        updateLessons(tab) { it.copy(isLoadingMore = true, moreError = null, cursor = it.cursor.retrying()) }
        val genre = _state.value.genreOf(tab)
        lessonsJobs[tab] = viewModelScope.launch {
            val f = fetchCursorPages(l.cursor.nextCursor, l.items.mapTo(HashSet()) { it.id }, { it.id }) { c -> lessons.listPage(null, genre, regionFlow.value, c) }
            updateLessons(tab) {
                it.copy(items = mergeCursorPage(it.items, f.items, false) { x -> x.id },
                    cursor = it.cursor.applied(f), isLoadingMore = false, moreError = f.error)
            }
        }
    }

    /** 레슨 목록 첫 페이지 실패 — 다시 시도. */
    fun retryLessons(tab: String = _state.value.lessonTab) = loadLessonHome(tab)

    /** '레슨을 찾는 회원들' — 실패해도 조용히(섹션만 숨김). 장르 탭은 그 장르(견적 categoryId)만. */
    private fun loadQuoteFeed(tab: String = _state.value.lessonTab) {
        quoteJobs[tab]?.cancel()
        val category = _state.value.genreOf(tab)?.let { LessonGenres.QUOTE_CATEGORY[it] }
        quoteJobs[tab] = viewModelScope.launch {
            val list = when {
                tab == HomeUiState.LESSON_RECOMMEND -> quoteFeed.section(null).getOrNull().orEmpty()
                category == null -> emptyList()
                else -> quoteFeed.section(category).getOrNull().orEmpty().take(QUOTE_SECTION)
            }
            _state.update { it.copy(quoteFeedBy = it.quoteFeedBy + (tab to list), quoteFeedPro = quoteFeed.canBrowseAll) }
        }
    }

    // ── 찜 ───────────────────────────────────────────────────────────────
    private fun loadLikes() {
        // 비회원이면 빈 찜(로그아웃 뒤 하트가 남지 않게) · 늦게 온 앞 계정 응답은 버린다.
        val epoch = com.muyeon.app.auth.accountEpochNow()
        viewModelScope.launch {
            val ids = getLikedIds(ScrapTarget.LESSON)
            if (epoch == com.muyeon.app.auth.accountEpochNow()) _state.update { it.copy(likedLessons = ids) }
        }
    }

    private fun setLiked(id: Long, liked: Boolean) = _state.update {
        it.copy(likedLessons = if (liked) it.likedLessons + id else it.likedLessons - id)
    }

    fun toggleLessonLike(id: Long) {
        val was = id in _state.value.likedLessons
        if (tokens.isLoggedIn) setLiked(id, !was)
        viewModelScope.launch {
            when (val r = toggleScrap(ScrapTarget.LESSON, id, was)) {
                is ToggleScrapResult.Done -> _events.tryEmit(HomeEvent.ScrapToast(r.liked))
                is ToggleScrapResult.Failed -> { setLiked(id, was); _events.tryEmit(HomeEvent.Message(r.message)) }
                ToggleScrapResult.LoginRequired -> _events.tryEmit(HomeEvent.LoginRequired)
            }
        }
    }

    private companion object {
        const val K_MODE = "home.mode"
        const val K_ORDER = "home.genreOrder"
        /** 홈 '레슨을 찾는 회원들' 칸 — 웹 /quotes/home 과 같은 10건. */
        const val QUOTE_SECTION = 10

        /** 저장된 순서 + 새로 생긴 장르는 뒤에, 없어진 장르는 뺀다. */
        fun orderedGenres(saved: String?): List<String> {
            val all = com.muyeon.domain.model.teacher.LessonGenres.ALL
            val s = saved.orEmpty().split(",").map { it.trim() }.filter { it in all }.distinct()
            return s + all.filterNot { it in s }
        }
    }
}
