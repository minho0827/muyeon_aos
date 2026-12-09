package com.muyeon.app.ui.style

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.auth.onAccountChanged
import com.muyeon.app.navigation.collectAppResults
import com.muyeon.app.ui.style.feed.StyleChipPage
import com.muyeon.app.ui.style.feed.StyleFeedRules
import com.muyeon.app.ui.style.realtime.StyleRealtimeEvent
import com.muyeon.app.ui.style.realtime.StyleRealtimeSource
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.common.fetchCursorPages
import com.muyeon.domain.model.style.StyleCard
import com.muyeon.domain.model.style.StyleChip
import com.muyeon.domain.model.style.StyleChips
import com.muyeon.domain.model.style.StyleSort
import com.muyeon.domain.usecase.my.GetBadgeCountsUseCase
import com.muyeon.domain.usecase.style.GetStyleFeedUseCase
import com.muyeon.domain.usecase.style.StyleUserPageUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** ★ 12-05 3차 위 바 오른쪽 알약 — 안 읽은 알림 · 내 사진(비로그인은 기본 아바타). */
data class StyleFeedHeader(val loggedIn: Boolean = false, val unread: Int = 0, val myImage: String? = null)

/**
 * ★ 2026-12-05 3차 스타일 탭 — 칩마다 따로 된 페이지(HorizontalPager). 칩마다 [StyleChipPage](로딩·내용·빈·오류)를 들고,
 *   처음 보는 칩만 받는다(돌아오면 받은 그대로 · 스크롤 자리는 페이지가 기억).
 *   실시간(`/style` 소켓)은 탭이 보이는 동안만([onVisible]·[onHidden]) — 새 글은 칩 조건에 맞을 때 맨 위면 바로, 아니면 알약.
 *   상세에서 고침·지움·보관은 [StyleResults] 키로 그 칸만 바꾼다.
 */
class StyleFeedViewModel(
    private val feed: GetStyleFeedUseCase,
    private val badges: GetBadgeCountsUseCase,
    private val userPage: StyleUserPageUseCase,
    private val tokens: TokenStore,
    private val realtime: StyleRealtimeSource,
    /** ★ 12-06 하단 [스타일] 칸 새 글 점 — 탭이 보이는 동안은 점을 끄고 본 시각을 맞춘다. */
    private val newDot: com.muyeon.app.ui.style.realtime.StyleNewDot,
    /** ★ 2026-12-08 위 바 포인트 칩 — GET /benefits 마지막 값(앱에 하나). */
    private val benefits: com.muyeon.app.ui.benefits.BenefitsAccess,
    /** ★ 2026-12-08 정렬 줄 마지막 선택(기기 저장). */
    private val sortStore: com.muyeon.app.ui.style.feed.StyleSortStore,
    /** ★ 2026-12-08 스타일탭 오픈 이벤트 — 상태·팝업은 앱에 하나(탭이 보일 때 다시 받는다). */
    private val gift: com.muyeon.app.ui.gift.GiftGoalObserver,
    /** ★ 2026-12-09 칸 빨간 점 — 칸마다 마지막으로 본 시각(기기 저장). */
    private val chipSeen: com.muyeon.app.ui.style.feed.StyleChipSeenStore,
) : ViewModel() {
    private val _chips = MutableStateFlow(StyleChips.FALLBACK)
    val chips: StateFlow<StyleChips> = _chips.asStateFlow()

    /** 지금 고른 칩 key — 페이지 위치와 늘 같다(화면이 페이지가 바뀔 때 [select] 로 알린다). */
    private val _selected = MutableStateFlow(StyleChips.FALLBACK.defaultKey)
    val selected: StateFlow<String> = _selected.asStateFlow()

    /** ★ 2026-12-09 빨간 점을 띄울 칸 key — 칩 목록 · 고른 칸이 바뀔 때마다 다시 계산(StyleChipDots). */
    private val _chipDots = MutableStateFlow<Set<String>>(emptySet())
    val chipDots: StateFlow<Set<String>> = _chipDots.asStateFlow()
    private var seenCache: Map<String, String>? = null

    private fun recomputeDots() {
        val seen = seenCache ?: chipSeen.load()
        val r = com.muyeon.app.ui.style.feed.StyleChipDots.compute(_chips.value, _selected.value, seen)
        seenCache = r.seen
        if (r.changed) chipSeen.save(r.seen)
        _chipDots.value = r.dots
    }

    /** 칩 key → 그 칩 페이지 상태. 없으면 아직 안 본 칩. */
    private val _pages = MutableStateFlow<Map<String, StyleChipPage>>(emptyMap())
    val pages: StateFlow<Map<String, StyleChipPage>> = _pages.asStateFlow()

    /** ★ 2026-12-08 정렬 줄(추천순·인기순·최신순) — 모든 칩이 하나를 같이 쓴다(인기 칩은 늘 popular). 처음은 기기에 저장한 값, 없으면 추천순. */
    private val _sort = MutableStateFlow(sortStore.load())
    val sort: StateFlow<StyleSort> = _sort.asStateFlow()

    private val _header = MutableStateFlow(StyleFeedHeader())
    val header: StateFlow<StyleFeedHeader> = _header.asStateFlow()

    /** ★ 2026-12-08 위 바 포인트 칩 — 켜짐 · 적립 · 스타일 글 보기 이벤트가 있을 때만(아니면 null = 숨김). */
    val pointChip: StateFlow<com.muyeon.app.ui.benefits.BenefitsChip?> = benefits.benefits
        .map { com.muyeon.app.ui.benefits.BenefitsRules.styleChip(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** ★ 2026-12-08 [전체] 칩 2번째 칸 이벤트 카드 — null 이면 숨김(꺼짐·기간 밖·보냄·대상 아님). */
    val giftCard: StateFlow<com.muyeon.app.ui.gift.GiftCardUiState?> = gift.status
        .map { com.muyeon.app.ui.gift.GiftRules.card(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** ★ 2026-12-08 혜택 값(첫 스타일 올리기 줄) — 이미 받기·받음·대상 아님이면 500P 카드를 숨긴다. */
    val benefitsInfo: StateFlow<com.muyeon.domain.model.points.BenefitsInfo?> = benefits.benefits

    /** 칩을 바꾸게 하는 명령(칩 목록이 늦게 와 기본 칩이 바뀜·탭 다시 누르기). 화면이 페이저를 그 자리로 민다. */
    private val _selectCommand = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val selectCommand: SharedFlow<String> = _selectCommand.asSharedFlow()

    /** 맨 위로 올릴 칩(탭 다시 누르기) — 그 페이지가 아직 안 그려졌어도 그려질 때 받도록 상태로 둔다. 올린 뒤 [scrollTopHandled]. */
    private val _scrollTop = MutableStateFlow<String?>(null)
    val scrollTop: StateFlow<String?> = _scrollTop.asStateFlow()

    fun scrollTopHandled(key: String) { if (_scrollTop.value == key) _scrollTop.value = null }

    /** 칩마다 목록이 맨 위인가 — 화면이 알려 준다(실시간 넣기 규칙). */
    private val atTop = HashMap<String, Boolean>()
    private val firstJobs = HashMap<String, Job>()
    private var userPicked = false
    private var visible = false
    private var everHidden = false

    init {
        loadChips()
        viewModelScope.launch { realtime.events.collect(::onRealtime) }
        viewModelScope.collectAppResults(StyleGridViewModel.RESULT_STYLE) { keys -> onResults(StyleResults.parse(keys)) }
        onAccountChanged { resetAll(); refreshHeader() }
    }

    // ── 칩 줄 ──

    private fun loadChips() {
        viewModelScope.launch {
            val c = feed.chips()
            _chips.value = c
            // 없어진 칩 상태는 버린다
            val keys = c.items.mapTo(HashSet()) { it.key }
            _pages.update { m -> m.filterKeys { it in keys } }
            val cur = _selected.value
            val target = when {
                c.items.none { it.key == cur } -> c.defaultKey
                !userPicked && cur != c.defaultKey -> c.defaultKey
                else -> null
            }
            if (target != null) {
                _selected.value = target
                _selectCommand.tryEmit(target)
            }
            recomputeDots()
        }
    }

    /** 글 목록이 있는 칩 — ★ 12-09 [이벤트] 칩은 빼서(카드는 StyleEventsViewModel) 목록 요청 · 새 글 맞추기를 하지 않는다. */
    private fun chipOf(key: String): StyleChip? = _chips.value.items.firstOrNull { it.key == key && !it.isEvent }

    /** ★ 12-09 처리한 기본 칩 요청 번호 — 같은 번호로 다시 그려져도(탭 재진입) 한 번만. */
    private var handledDefaultTick = 0

    /** ★ 12-09 주소로 스타일 탭을 열었음([tick] 이 새 값) → 기본 칩([전체])으로 넘긴다. */
    /** ★ 12-09 올리기 시트 요청 — 처음 보는 번호면 true(탭을 오가며 화면을 다시 그려도 한 번만). */
    private var handledUploadTick = 0
    fun takeUploadTick(tick: Int): Boolean {
        if (tick <= handledUploadTick) return false
        handledUploadTick = tick
        return true
    }

    fun goDefaultChip(tick: Int) {
        if (tick <= handledDefaultTick) return
        handledDefaultTick = tick
        val key = _chips.value.defaultKey
        userPicked = false
        _selected.value = key
        _selectCommand.tryEmit(key)
        recomputeDots()
    }

    /** 페이지가 바뀜(칩 누르기·좌우 밀기). */
    fun select(key: String, byUser: Boolean = true) {
        if (byUser) userPicked = true
        _selected.value = key
        recomputeDots()
    }

    /** 칩 + 지금 정렬 → 보낼 sort 값. */
    private fun sortFor(chip: StyleChip): String = chip.sortWith(_sort.value)

    /**
     * 페이지가 보일 때 — 안 본 칩이거나 받아 둔 목록의 정렬이 지금 정렬과 다르면 첫 쪽(뼈대). 이미 받았으면 그대로.
     *   ★ 12-08 받아 둔 칩 목록의 열쇠에 정렬이 들어 있다(정렬을 바꾸면 다른 칩은 다시 보일 때 받는다).
     */
    fun ensureLoaded(key: String) {
        val chip = chipOf(key) ?: return
        if (StyleFeedRules.needsLoad(_pages.value[key], sortFor(chip))) refresh(key)
    }

    /**
     * ★ 2026-12-08 정렬 줄 누름 — 같은 것이면 아무 일도 없다. 다르면 기기에 저장하고 지금 칩을 첫 쪽부터 다시 받는다
     *   (받던 요청 취소 · 목록 비우고 뼈대 · 늦게 온 옛 정렬 응답은 표(generation)로 버린다). 맨 위로는 화면이 정렬이 바뀐 걸 보고 올린다.
     */
    fun selectSort(sort: StyleSort) {
        if (sort == _sort.value) return
        _sort.value = sort
        sortStore.save(sort)
        ensureLoaded(_selected.value)
    }

    private fun page(key: String) = _pages.value[key] ?: StyleChipPage()
    private fun setPage(key: String, f: (StyleChipPage) -> StyleChipPage) = _pages.update { m -> m + (key to f(m[key] ?: StyleChipPage())) }

    /** 첫 쪽부터 다시 — [pull] 당겨서(동그라미) · 아니면 오류 화면 [다시 시도]·처음. 이전 요청은 취소하고 표(generation)로 늦은 응답도 버린다. */
    fun refresh(key: String, pull: Boolean = false) {
        val chip = chipOf(key) ?: return
        firstJobs[key]?.cancel()
        val sort = sortFor(chip)
        setPage(key) { StyleFeedRules.startFirst(it, pull, sort) }
        val gen = page(key).generation
        firstJobs[key] = viewModelScope.launch {
            // ★ 12-08 [전체] 칩은 첫 쪽의 첫 스타일 올리기 금액(firstPostReward)도 읽는다(500P 카드 · 빈 화면 문구).
            val withReward = chip.kind == com.muyeon.domain.model.style.StyleChipKind.LATEST
            var reward: Long? = null
            val fetch = fetchCursorPages(null, emptySet<Long>(), { it.id }) { cur ->
                if (!withReward) feed.feed(chip, cur, sort)
                else feed.feedPage(chip, cur, sort).map { p -> if (cur == null) reward = p.firstPostReward; p.page }
            }
            setPage(key) { StyleFeedRules.firstLoaded(it, gen, fetch, firstPostReward = if (fetch.pages > 0) reward else it.firstPostReward) }
            // ★ 12-06 보고 있는 중 새로 받았다 — 본 시각을 맞춘다(하단 [스타일] 칸 점).
            if (visible) newDot.markSeen()
        }
    }

    fun loadMore(key: String) {
        val p = page(key)
        if (!StyleFeedRules.canLoadMore(p)) return
        val chip = chipOf(key) ?: return
        val c = p.ui as com.muyeon.app.ui.style.feed.StyleChipUiState.Content
        val sort = p.sort ?: sortFor(chip)
        setPage(key) { StyleFeedRules.startMore(it) }
        val gen = p.generation
        viewModelScope.launch {
            val fetch = fetchCursorPages(c.cursor.nextCursor, c.items.mapTo(HashSet()) { it.id }, { it.id }) { cur -> feed.feed(chip, cur, sort) }
            setPage(key) { StyleFeedRules.moreLoaded(it, gen, fetch) }
        }
    }

    fun onAtTop(key: String, top: Boolean) { atTop[key] = top }

    /** "새 스타일 N개" 누름 — 화면이 맨 위로 올린 뒤 부른다. 몇 개 안 되면 하나씩 받아 넣고, 많으면 첫 쪽을 다시 받는다. */
    fun showPending(key: String) {
        val p = page(key)
        if (p.pending.isEmpty()) return
        if (p.pending.size > PENDING_FETCH_MAX) { setPage(key) { it.copy(pending = emptyList()) }; refresh(key); return }
        val ids = p.pending
        setPage(key) { it.copy(pending = emptyList()) } // 연타 막기 — 먼저 비운다
        viewModelScope.launch {
            val cards = ids.map { id -> async { feed.one(id)?.toCard() } }.awaitAll().filterNotNull()
            setPage(key) { StyleFeedRules.applyPending(it, cards) }
        }
    }

    // ── 보임·숨김(소켓 생명주기) ──

    /** 탭이 보임(앞으로 나옴·상세에서 돌아옴) — 소켓 연결, 숨었다 돌아온 거면 지금 칩 첫 쪽을 조용히 받아 놓친 새 글을 맞춘다. */
    fun onVisible() {
        if (visible) return
        visible = true
        realtime.start(REALTIME_OWNER)
        newDot.onStyleVisible(true)
        refreshHeader()
        if (everHidden) catchUp(_selected.value)
    }

    fun onHidden() {
        if (!visible) return
        visible = false
        everHidden = true
        realtime.stop(REALTIME_OWNER)
        newDot.onStyleVisible(false)
    }

    private fun catchUp(key: String) {
        val chip = chipOf(key) ?: return
        val p = _pages.value[key] ?: return
        if (p.ui !is com.muyeon.app.ui.style.feed.StyleChipUiState.Content) { refresh(key); return }
        // ★ 12-08 새 글 맞추기는 최신순 목록만 — 추천순·인기순은 받아 둔 그대로.
        if (!StyleFeedRules.takesNew(p)) return
        val gen = p.generation
        val sort = p.sort ?: sortFor(chip)
        viewModelScope.launch {
            val first = (feed.feed(chip, null, sort) as? ApiResult.Success)?.data?.items ?: return@launch
            setPage(key) { if (it.generation != gen) it else StyleFeedRules.catchUp(it, first, atTop[key] != false) }
        }
    }

    private fun refreshHeader() {
        // ★ 2026-12-08 탭이 보일 때마다 혜택을 다시 받는다(로그아웃이면 들고 있던 값을 버려 칩이 숨는다).
        viewModelScope.launch { benefits.refreshBenefits() }
        // ★ 2026-12-08 스타일탭 오픈 이벤트 — 카드 상태를 맞추고, 달성했는데 팝업을 안 봤으면 앱 루트가 한 번 띄운다.
        gift.refresh()
        val logged = tokens.isLoggedIn
        if (!logged) { _header.value = StyleFeedHeader(); return }
        _header.update { it.copy(loggedIn = true) }
        viewModelScope.launch { val n = badges.noti(); _header.update { it.copy(unread = n) } }
        val me = tokens.myUserId() ?: return
        viewModelScope.launch {
            (userPage.page(me) as? ApiResult.Success)?.data?.user?.image?.let { img -> _header.update { it.copy(myImage = img) } }
        }
    }

    // ── 실시간 · 결과 ──

    private fun onRealtime(e: StyleRealtimeEvent) {
        // ★ 12-06 소켓이 앱 전체에서 이어져 있다 — 탭이 안 보일 때 온 것은 넘긴다(돌아오면 catchUp 이 맞춘다. 예전과 같은 동작).
        if (!visible) return
        when (e) {
            is StyleRealtimeEvent.New -> insertNew(e.postId, e.categories, e.brands, card = null)
            is StyleRealtimeEvent.Removed -> removeEverywhere(e.postId)
            // ★ 12-08 기프티콘 이벤트 신호는 앱 전체 GiftGoalObserver 가 받는다.
            is StyleRealtimeEvent.GiftProgress, is StyleRealtimeEvent.GiftReached -> Unit
        }
    }

    /**
     * 새 글을 칩 조건에 맞는(받아 둔) 칩마다 넣는다. 맨 위인 칩이 하나라도 있으면 글 하나를 받아(한 번만) 카드로 넣는다.
     *   이미 있거나 알약에 있으면 넣지 않는다(내가 올린 글 + 실시간 중복).
     */
    private fun insertNew(id: Long, categories: Collection<String>, brands: Collection<String>, card: StyleCard?) {
        val targets = _chips.value.items.filter { c ->
            val p = _pages.value[c.key] ?: return@filter false
            // ★ 12-08 최신순 목록에만 넣는다(추천순·인기순은 맨 위에 넣지 않음).
            StyleFeedRules.takesNew(p) && c.accepts(categories, brands) && !p.has(id) && id !in p.pending
        }
        if (targets.isEmpty()) return
        val needCard = targets.any { atTop[it.key] != false }
        if (!needCard || card != null) {
            targets.forEach { c -> setPage(c.key) { StyleFeedRules.onNew(it, id, card, atTop[c.key] != false) } }
            return
        }
        viewModelScope.launch {
            val got = feed.one(id)?.toCard()
            targets.forEach { c -> setPage(c.key) { StyleFeedRules.onNew(it, id, got, atTop[c.key] != false) } }
        }
    }

    private fun removeEverywhere(id: Long) = _pages.update { m -> m.mapValues { (_, p) -> StyleFeedRules.remove(p, id) } }

    private fun onResults(changes: List<StyleResults.Change>) {
        if (changes.isEmpty()) { reloadLoaded(); return }
        changes.forEach { ch ->
            when (ch) {
                is StyleResults.Change.Removed -> removeEverywhere(ch.id)
                is StyleResults.Change.Edited -> viewModelScope.launch {
                    val post = feed.one(ch.id) ?: return@launch
                    val card = post.toCard()
                    _pages.update { m -> m.mapValues { (_, p) -> StyleFeedRules.replace(p, card) } }
                }
                is StyleResults.Change.Created -> viewModelScope.launch {
                    val post = feed.one(ch.id) ?: return@launch
                    insertNew(post.id, post.categories, post.brands, post.toCard())
                }
            }
        }
    }

    /** 자세한 키 없는 결과(차단 등) — 받아 둔 칩을 모두 조용히 다시 받는다. */
    private fun reloadLoaded() = _pages.value.keys.toList().forEach { refresh(it) }

    private fun resetAll() {
        firstJobs.values.forEach { it.cancel() }
        firstJobs.clear()
        _pages.value = emptyMap()
        ensureLoaded(_selected.value)
    }

    /** 탭 다시 누르기 — 다음 칩 + 맨 위로(다른 탭과 같은 규칙). */
    fun onTabReselect() {
        val keys = _chips.value.items.map { it.key }
        if (keys.isEmpty()) return
        val next = keys[(keys.indexOf(_selected.value) + 1) % keys.size]
        _scrollTop.value = next
        _selectCommand.tryEmit(next)
    }

    override fun onCleared() {
        realtime.stop(REALTIME_OWNER)
        if (visible) newDot.onStyleVisible(false)
        super.onCleared()
    }

    private companion object {
        /** 알약 누를 때 하나씩 받는 최대 수 — 넘으면 첫 쪽을 다시 받는다. */
        const val PENDING_FETCH_MAX = 10
        /** ★ 12-06 소켓을 잡는 이름 — 앱 전체 [스타일] 칸 점(StyleNewDot)도 같은 소켓을 잡는다. */
        const val REALTIME_OWNER = "styleFeed"
    }
}
