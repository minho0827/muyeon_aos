package com.muyeon.app.ui.chat.community

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.chat.socket.ChatEvent
import com.muyeon.app.chat.socket.ChatEventBus
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-04 커뮤니티 칩 [내 방] — iOS `CommunityMineViewModel`.
 *  채팅 화면(ChatActivity) 수명에 붙는다 — 칩 배지(안 읽은 수)는 칩을 열기 전에도 보이고, 방을 다녀와도 목록·스크롤이 남는다.
 *  규칙: 화면 상태 하나(로딩·내용·빈 화면·오류), 당겨서 새로고침, 방에서 돌아오면 바뀐 줄만(나감 = 빼기, 읽음 = 0, 변화 없음 = 그대로).
 *  소켓 신호(community-room-updated · community-room-removed · 재연결)는 이 VM 이 직접 받는다.
 */
class CommunityMineViewModel(private val api: CommunityChatApi) : ViewModel() {

    var state by mutableStateOf<CommunityUiState>(CommunityUiState.Loading)
        private set
    var rooms by mutableStateOf<List<CommunityRoomCard>>(emptyList())
        private set
    var refreshing by mutableStateOf(false)
        private set

    /** 칩 배지 — 알림 끈 방은 세지 않는다. */
    val unreadTotal: Int get() = CommunityMineReducer.unreadTotal(rooms)

    /** 지금 보고 있는 방 — 그 방은 안 읽은 수를 늘리지 않는다(방 화면이 들어갈 때·나올 때 알린다). */
    var activeRoomId: Int? = null
        set(value) {
            field = value
            if (value != null) markRead(value)
        }

    private var started = false
    private var loading = false
    private var again = false

    init {
        viewModelScope.launch {
            ChatEventBus.events.collect { e ->
                when (e) {
                    is ChatEvent.CommunityRoomUpdated -> {
                        val r = CommunityMineReducer.apply(rooms, e.update, activeRoomId)
                        setRooms(r.rooms)
                        if (r.needsReload) load()
                    }
                    is ChatEvent.CommunityRoomRemoved -> remove(e.roomId)
                    // 끊긴 동안 온 신호는 유실된다 — 서버 기준으로 다시.
                    is ChatEvent.Reconnected -> if (started) load()
                    else -> Unit
                }
            }
        }
    }

    fun start() {
        if (started) return
        started = true
        load()
    }

    /** 다시 읽기 — 이미 읽는 중이면 끝난 뒤 한 번 더(같은 요청을 겹쳐 보내지 않는다). */
    fun load() {
        if (loading) { again = true; return }
        loading = true
        viewModelScope.launch {
            try {
                do {
                    again = false
                    if (rooms.isEmpty()) state = CommunityUiState.Loading
                    runCatching { api.mine() }
                        .onSuccess { mine ->
                            val active = activeRoomId
                            setRooms(mine.items.map { if (it.roomId == active) it.copy(unreadCount = 0) else it }, loaded = true)
                        }
                        // 이미 보이는 목록이 있으면 조용히 둔다.
                        .onFailure { if (rooms.isEmpty()) state = CommunityUiState.Error(it.asCommunityError()) }
                } while (again)
            } finally {
                loading = false
                refreshing = false
            }
        }
    }

    /** 당겨서 새로고침. */
    fun refresh() {
        refreshing = true
        load()
    }

    fun retry() {
        state = CommunityUiState.Loading
        load()
    }

    /** 방에 들어감·만듦 — 맨 위에(서버 재조회 없이). */
    fun upsert(s: CommunityRoomState) = setRooms(CommunityMineReducer.upsert(rooms, s))

    /** 방 정보가 바뀜 — 그 줄만. */
    fun update(s: CommunityRoomState) = setRooms(CommunityMineReducer.update(rooms, s))

    fun remove(roomId: Int) = setRooms(CommunityMineReducer.remove(rooms, roomId))

    fun markRead(roomId: Int) = setRooms(CommunityMineReducer.markRead(rooms, roomId))

    fun setMuted(roomId: Int, muted: Boolean) = setRooms(CommunityMineReducer.setMuted(rooms, roomId, muted))

    fun mutedOf(roomId: Int): Boolean = rooms.firstOrNull { it.roomId == roomId }?.muted ?: false

    /**
     * 같은 목록이면 다시 그리지 않는다.
     *  loaded=true(서버 응답) — 비면 빈 화면, 있으면 내용.
     *  그 밖(방에서 돌아옴·소켓) — 줄이 생기면 내용, 내용이던 목록이 비면 빈 화면, 로딩·오류 중 빈 목록은 그대로.
     */
    private fun setRooms(list: List<CommunityRoomCard>, loaded: Boolean = false) {
        if (list != rooms) rooms = list
        state = when {
            loaded -> if (list.isEmpty()) CommunityUiState.Empty else CommunityUiState.Content
            list.isNotEmpty() -> CommunityUiState.Content
            state == CommunityUiState.Content -> CommunityUiState.Empty
            else -> state
        }
    }
}

/**
 * ★ 2026-12-04 커뮤니티 칩 [둘러보기] — iOS `CommunityBrowseViewModel`.
 *  커서 페이징([CommunityCursorPager]): 같은 커서 한 번만 · 마지막 쪽에서 멈춤 · 실패하면 다시 시도 · 새로고침 = 1쪽부터.
 *  고른 주제는 SavedStateHandle(프로세스가 죽어도 남는다).
 */
class CommunityBrowseViewModel(private val api: CommunityChatApi, private val saved: SavedStateHandle) : ViewModel() {

    var state by mutableStateOf<CommunityUiState>(CommunityUiState.Loading)
        private set
    var rooms by mutableStateOf<List<CommunityRoomCard>>(emptyList())
        private set
    var topic by mutableStateOf(saved.get<String>(KEY_TOPIC)?.let { CommunityTopic.from(it) })
        private set
    var refreshing by mutableStateOf(false)
        private set
    var hasMore by mutableStateOf(false)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var pageFailed by mutableStateOf(false)
        private set

    private val pager = CommunityCursorPager()
    private var started = false

    /** 늦게 온 응답 버리기(주제를 바꾼 뒤 이전 주제 응답). */
    private var generation = 0

    fun start() {
        if (started) return
        started = true
        refresh(pull = false)
    }

    fun select(topic: CommunityTopic?) {
        if (topic == this.topic) return
        this.topic = topic
        saved[KEY_TOPIC] = topic?.name
        rooms = emptyList()
        refresh(pull = false)
    }

    fun retry() {
        state = CommunityUiState.Loading
        refresh(pull = false)
    }

    /** 1쪽부터 다시. */
    fun refresh(pull: Boolean = true) {
        val gen = ++generation
        if (pull) refreshing = true
        if (rooms.isEmpty()) state = CommunityUiState.Loading
        viewModelScope.launch {
            runCatching { api.browse(topic, null, null) }
                .onSuccess { page ->
                    if (gen != generation) return@onSuccess
                    rooms = page.items.distinctBy { it.roomId }
                    pager.reset(page.nextCursor, page.hasMore)
                    syncPager()
                    state = if (rooms.isEmpty()) CommunityUiState.Empty else CommunityUiState.Content
                }
                .onFailure {
                    if (gen != generation) return@onFailure
                    if (rooms.isEmpty()) state = CommunityUiState.Error(it.asCommunityError())
                }
            if (gen == generation) refreshing = false
        }
    }

    /** 다음 쪽 — 같은 커서는 한 번만, 읽는 중이면 무시. */
    fun loadMore() {
        val c = pager.begin() ?: return
        val gen = generation
        syncPager()
        viewModelScope.launch {
            runCatching { api.browse(topic, null, c) }
                .onSuccess { page ->
                    if (gen != generation) return@onSuccess
                    rooms = CommunityBrowseReducer.append(rooms, page.items)
                    pager.succeed(page.nextCursor, page.hasMore)
                }
                .onFailure { if (gen == generation) pager.fail(c) }
            if (gen == generation) syncPager()
        }
    }

    /** 방에 들어감 — 그 줄만 '참여 중'으로. */
    fun markJoined(s: CommunityRoomState) { rooms = CommunityBrowseReducer.markJoined(rooms, s) }

    fun markLeft(roomId: Int) { rooms = CommunityBrowseReducer.markLeft(rooms, roomId) }

    fun update(s: CommunityRoomState) { rooms = CommunityBrowseReducer.update(rooms, s) }

    fun remove(roomId: Int) {
        rooms = rooms.filterNot { it.roomId == roomId }
        if (rooms.isEmpty() && state == CommunityUiState.Content) state = CommunityUiState.Empty
    }

    private fun syncPager() {
        hasMore = pager.hasMore
        loadingMore = pager.loading
        pageFailed = pager.failed
    }

    private companion object {
        const val KEY_TOPIC = "community.browse.topic"
    }
}
