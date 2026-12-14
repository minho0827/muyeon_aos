package com.muyeon.app.ui.notification

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.muyeon.app.ui.common.ListFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** ★ 2026-12-14 알림 칩 한 장의 목록(칩마다 따로 — 좌우로 넘겨도 앞 장 목록·스크롤이 그대로). */
data class NotiPage(
    val items: List<AppNotification> = emptyList(),
    /** 첫 장을 받는 중(목록이 비어 있을 때만 로딩 화면). */
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val reachedEnd: Boolean = false,
    val refreshing: Boolean = false,
    /** 첫 장 받기에 실패했다(빈 목록일 때만 다시 시도 화면). */
    val failed: Boolean = false,
)

/**
 * 실행취소 재료 — 이번에 바뀐 id · 목록에서 뺀 행(칩 → [원래 자리, 행]).
 *  읽음: '안 읽음만' 필터라 뺀 행만. 삭제: 지운 행 모두(읽음 여부 그대로 되살린다).
 */
data class NotiReadUndo(
    val changedIds: List<Int>,
    val removed: Map<String, List<Pair<Int, AppNotification>>>,
    val deleted: Boolean = false,
)

/**
 * ★ 2026-12-14 알림을 보던 자리 — 탭 위 상세(공고·대타 등)를 열며 알림 화면이 닫혔다가 뒤로 나와 다시 열릴 때 그대로 되살린다.
 *  메모리에만 둔다(앱이 죽으면 처음부터 받는다).
 */
data class NotiListSnapshot(
    val pages: Map<String, NotiPage>,
    val chips: List<NotiCategory>,
    val filter: ListFilter,
    val current: String,
    /** 장마다 (첫 보이는 행, 그 안 위치). */
    val scroll: Map<String, Pair<Int, Int>>,
) {
    companion object {
        /** 마지막으로 행을 눌러 떠난 자리. reopen 일 때만 쓴다. */
        var last: NotiListSnapshot? = null
    }
}

/**
 * ★ 2026-12-14 알림 목록 화면 상태 — 칩(종류)마다 장 하나씩.
 *   - 장은 처음 보일 때만 받는다([ensure]). 필터가 바뀌면 모든 장을 버린다(조건이 바뀌었다).
 *   - 읽음·안 읽음은 같은 알림이 여러 장(전체 + 그 종류)에 있으니 **모든 장에** 반영한다.
 *   - 실시간 새 알림은 지금 장에 끼우고, 다른 장은 버려 두었다가 보일 때 다시 받는다.
 */
class NotiListState(private val api: NotificationApi, private val scope: CoroutineScope, restore: NotiListSnapshot? = null) {
    var pages by mutableStateOf<Map<String, NotiPage>>(emptyMap())
        private set
    var chips by mutableStateOf<List<NotiCategory>>(emptyList())
        private set
    var filter by mutableStateOf(ListFilter())
        private set
    /** 지금 보이는 장(멈춘 장 기준). */
    var current by mutableStateOf(NotiCategory.ALL)
        private set
    var selectedIds by mutableStateOf<Set<Int>>(emptySet())
    var acting by mutableStateOf(false)
        private set
    var undo by mutableStateOf<NotiReadUndo?>(null)
    var freshIds by mutableStateOf<Set<Int>>(emptySet())

    private val jobs = HashMap<String, Job>()

    init {
        restore?.let { r -> pages = r.pages.mapValues { it.value.copy(loadingMore = false, refreshing = false) }; chips = r.chips; filter = r.filter; current = r.current }
    }

    fun snapshot(scroll: Map<String, Pair<Int, Int>>) = NotiListSnapshot(pages, chips, filter, current, scroll)

    val tabs: List<String> get() = listOf(NotiCategory.ALL) + chips.map { it.key }
    val selecting: Boolean get() = selectedIds.isNotEmpty()
    fun page(cat: String): NotiPage = pages[cat] ?: NotiPage()
    private fun put(cat: String, f: (NotiPage) -> NotiPage) { pages = pages + (cat to f(page(cat))) }

    // ── 장 ─────────────────────────────────────────────────────────────

    /** 장이 바뀌었다(탭 누르기·넘기기) — 고르기·실행취소는 그 장 것이라 끝낸다. */
    fun select(cat: String) {
        if (cat == current) return
        current = cat
        selectedIds = emptySet(); undo = null
        ensure(cat)
    }

    /** 장이 보이게 됐다(옆 장 미리 받기 포함) — 아직 안 받았으면 받는다. */
    fun ensure(cat: String) {
        if (cat !in pages && jobs[cat]?.isActive != true) reload(cat)
    }

    /** 첫 장부터 다시(당겨서 새로고침 = pull). 실패하면 이미 있던 목록은 그대로 둔다. */
    fun reload(cat: String, pull: Boolean = false) {
        jobs[cat]?.cancel()
        put(cat) { it.copy(loading = it.items.isEmpty(), refreshing = pull, failed = false) }
        val asked = filter
        jobs[cat] = scope.launch {
            val r = api.list(null, PAGE, cat, asked)
            if (asked != filter) return@launch
            r.onSuccess { list -> put(cat) { NotiPage(items = list, loading = false, reachedEnd = list.size < PAGE) } }
                .onFailure { put(cat) { it.copy(loading = false, refreshing = false, failed = it.items.isEmpty()) } }
        }
    }

    /** 마지막 행에 닿음 → 다음 쪽(커서 = 마지막 id). */
    fun loadMore(cat: String) {
        val p = page(cat)
        val last = p.items.lastOrNull() ?: return
        if (p.loadingMore || p.reachedEnd || p.loading) return
        put(cat) { it.copy(loadingMore = true) }
        val asked = filter
        jobs[cat] = scope.launch {
            val r = api.list(last.id, PAGE, cat, asked)
            if (asked != filter) return@launch
            r.onSuccess { more ->
                put(cat) { cur ->
                    val known = cur.items.mapTo(HashSet()) { it.id }
                    cur.copy(items = cur.items + more.filterNot { it.id in known }, reachedEnd = more.size < PAGE, loadingMore = false)
                }
            }.onFailure { put(cat) { it.copy(loadingMore = false) } }
        }
    }

    /** 필터가 바뀜 — 모든 장을 버리고 지금 장만 바로 받는다(다른 장은 보일 때). */
    fun applyFilter(next: ListFilter) {
        if (next == filter) return
        filter = next
        jobs.values.forEach { it.cancel() }; jobs.clear()
        selectedIds = emptySet(); undo = null
        pages = emptyMap()
        reload(current)
    }

    /** 칩 재조회. 실패하면 기존 칩을 유지한다 — 칩이 통째로 사라지는 쪽이 더 나쁘다. */
    suspend fun loadChips() {
        val fresh = api.categories()
        if (fresh.isEmpty()) return
        chips = fresh
        // 보던 칩이 사라졌으면(유형 전환 등) '전체'로 되돌린다 — 빈 목록에 갇히지 않게.
        if (current != NotiCategory.ALL && fresh.none { it.key == current }) select(NotiCategory.ALL)
    }

    // ── 읽음 ───────────────────────────────────────────────────────────

    /** 같은 알림은 여러 장에 있다 — 모든 장에서 읽음 상태를 맞춘다. */
    private fun setRead(ids: Set<Int>, read: Boolean) {
        pages = pages.mapValues { (_, p) -> p.copy(items = p.items.map { if (it.id in ids) it.copy(isRead = read) else it }) }
    }

    /**
     * 한 건 열기 전 읽음 — 서버 반영까지 기다린다(열면서 이 화면이 닫히는 이동도 있다: 그때 요청이 끊기면 안 읽음으로 남는다).
     */
    suspend fun markOneRead(id: Int) {
        setRead(setOf(id), true)
        api.markRead(id)
        // 어느 칩의 숫자가 줄어야 하는지는 서버만 안다(type→카테고리 매핑이 서버에 있다).
        scope.launch { loadChips() }
    }

    /** 고른 것 읽음 — 먼저 화면에 반영('안 읽음만' 보는 중이면 행이 접히며 빠진다), 실패하면 되돌린다. */
    fun readSelected(onChanged: () -> Unit, onFailed: () -> Unit) {
        if (acting || selectedIds.isEmpty()) return
        val ids = selectedIds
        val before = pages
        val unreadOnly = filter.status == NOTI_STATUS_UNREAD
        acting = true
        selectedIds = emptySet()
        val removed = if (!unreadOnly) emptyMap() else pages.mapValues { (_, p) ->
            p.items.withIndex().filter { it.value.id in ids && !it.value.isRead }.map { it.index to it.value }
        }.filterValues { it.isNotEmpty() }
        pages = pages.mapValues { (_, p) ->
            p.copy(items = p.items.mapNotNull { n ->
                when {
                    n.id !in ids -> n
                    unreadOnly && !n.isRead -> null
                    else -> n.copy(isRead = true)
                }
            })
        }
        scope.launch {
            api.markReadMany(ids).onSuccess { changed ->
                onChanged()
                loadChips()
                if (changed.isNotEmpty()) undo = NotiReadUndo(changed, removed)
            }.onFailure {
                pages = before
                onFailed()
            }
            acting = false
        }
    }

    /**
     * ★ 2026-12-14 고른 것 지우기 — 먼저 모든 장에서 행을 뺀다(접히며 빠진다), 실패하면 되돌린다.
     *  서버는 행을 남기고 지운 때만 찍는다 — 실행취소로 되살린다.
     */
    fun deleteSelected(onChanged: () -> Unit, onFailed: () -> Unit) {
        if (acting || selectedIds.isEmpty()) return
        val ids = selectedIds
        val before = pages
        acting = true
        selectedIds = emptySet()
        val removed = pages.mapValues { (_, p) ->
            p.items.withIndex().filter { it.value.id in ids }.map { it.index to it.value }
        }.filterValues { it.isNotEmpty() }
        pages = pages.mapValues { (_, p) -> p.copy(items = p.items.filterNot { it.id in ids }) }
        scope.launch {
            api.deleteMany(ids).onSuccess { changed ->
                onChanged()
                loadChips()
                if (changed.isNotEmpty()) undo = NotiReadUndo(changed, removed, deleted = true)
            }.onFailure {
                pages = before
                onFailed()
            }
            acting = false
        }
    }

    /**
     * 실행취소 — 읽음: 읽음이 된 것만 안 읽음으로 · 삭제: 지운 행을 그대로 되살린다.
     *  뺐던 행은 원래 자리로(앞에서부터 끼워야 뒤 자리가 맞는다).
     */
    fun undoRead(onChanged: () -> Unit, onFailed: () -> Unit) {
        val u = undo ?: return
        undo = null
        val changed = u.changedIds.toSet()
        if (!u.deleted) setRead(changed, false)
        u.removed.forEach { (cat, rows) ->
            put(cat) { p ->
                val list = p.items.toMutableList()
                rows.sortedBy { it.first }.forEach { (i, n) ->
                    if (n.id in changed && list.none { it.id == n.id }) list.add(i.coerceAtMost(list.size), if (u.deleted) n else n.copy(isRead = false))
                }
                p.copy(items = list)
            }
        }
        scope.launch {
            val r = if (u.deleted) api.restoreMany(u.changedIds) else api.markUnreadMany(u.changedIds)
            r.onSuccess { onChanged(); loadChips() }.onFailure { onFailed() }
        }
    }

    // ── 실시간 ─────────────────────────────────────────────────────────

    /**
     * 서버 알림이 왔다 — 지금 장의 첫 쪽만 다시 받아 새 것만 맨 위에 끼운다(읽은 쪽·스크롤 자리를 지킨다).
     *  다른 장은 버린다(보일 때 다시 받는다). 끼운 게 있으면 true.
     */
    suspend fun onServerNotification(): Boolean {
        val cat = current
        val fresh = api.list(null, PAGE, cat, filter).getOrNull() ?: return false
        pages = pages.filterKeys { it == cat }
        val known = page(cat).items.mapTo(HashSet()) { it.id }
        val newOnes = fresh.filterNot { it.id in known }
        loadChips()
        if (newOnes.isEmpty()) return false
        put(cat) { it.copy(items = newOnes + it.items, loading = false) }
        freshIds = freshIds + newOnes.map { it.id }
        return true
    }

    private companion object { const val PAGE = 20 }
}
