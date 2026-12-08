package com.muyeon.app.ui.style.feed

import com.muyeon.domain.common.CursorFetch
import com.muyeon.domain.common.CursorState
import com.muyeon.domain.common.mergeCursorPage
import com.muyeon.domain.model.style.StyleCard
import com.muyeon.domain.model.style.StyleChip
import com.muyeon.domain.model.style.StyleQuery

/**
 * ★ 2026-12-05 3차 칩 한 장(페이지)의 화면 상태 — 4가지 중 하나만(로딩 뼈대 · 내용 · 빈 화면 · 오류).
 *   화면은 상태마다 따로 된 부품을 그린다(StyleChipPageParts.kt).
 */
sealed interface StyleChipUiState {
    /** 처음 보는 칩 — 뼈대 카드. */
    data object Loading : StyleChipUiState

    data class Content(
        val items: List<StyleCard>,
        val cursor: CursorState,
        val loadingMore: Boolean = false,
        val moreError: String? = null,
    ) : StyleChipUiState

    data object Empty : StyleChipUiState

    /** 첫 쪽을 못 받음 — [다시 시도]. */
    data class Error(val message: String?) : StyleChipUiState
}

/**
 * 칩 한 장의 상태 묶음.
 * @param refreshing 당겨서 새로 고치는 중(어느 상태에서나 위에 동그라미만).
 * @param pending 아래로 내려가 있는 동안 온 새 글 id(최근 것이 앞) — "새 스타일 N개" 알약.
 * @param generation 첫 쪽을 다시 받을 때마다 +1 — 늦게 온 이전 응답(이어 받기 포함)을 버리는 표.
 * @param sort ★ 12-08 이 목록을 받은 sort 값(정렬 줄). 받아 둔 칩 목록의 열쇠 — 지금 정렬과 다르면 다시 받는다. null = 아직 안 받음.
 * @param firstPostReward ★ 12-08 첫 쪽이 알려 준 첫 스타일 올리기 금액(이벤트 진행 중일 때만, 아니면 null) — 500P 카드·빈 화면 문구.
 */
data class StyleChipPage(
    val ui: StyleChipUiState = StyleChipUiState.Loading,
    val refreshing: Boolean = false,
    val pending: List<Long> = emptyList(),
    val generation: Int = 0,
    val sort: String? = null,
    val firstPostReward: Long? = null,
) {
    val items: List<StyleCard> get() = (ui as? StyleChipUiState.Content)?.items.orEmpty()
    fun has(id: Long): Boolean = items.any { it.id == id }
}

/**
 * 칩 상태 바꾸기 규칙 — 모두 순수 함수(단위 시험: StyleFeedRulesTest).
 *   ViewModel 은 요청만 하고, 받은 결과를 여기로 넘겨 다음 상태를 만든다.
 */
object StyleFeedRules {
    /**
     * 첫 쪽 요청 시작. 이미 내용이 있으면 그대로 두고(당겨서·조용히) 없으면 뼈대.
     *   ★ 12-08 [sort] 가 받아 둔 목록의 정렬과 다르면(정렬 줄을 바꿈) 목록·알약을 비우고 뼈대부터 — 옛 정렬 쪽과 섞이지 않는다.
     */
    fun startFirst(p: StyleChipPage, pull: Boolean, sort: String = p.sort ?: StyleQuery.SORT_LATEST): StyleChipPage {
        if (p.sort != null && p.sort != sort) {
            return p.copy(ui = StyleChipUiState.Loading, refreshing = false, pending = emptyList(), generation = p.generation + 1, sort = sort)
        }
        return p.copy(
            ui = if (p.ui is StyleChipUiState.Content || p.ui is StyleChipUiState.Empty) p.ui else StyleChipUiState.Loading,
            refreshing = pull,
            generation = p.generation + 1,
            sort = sort,
        )
    }

    /** ★ 12-08 받아야 하나 — 아직 안 본 칩이거나, 받아 둔 목록의 정렬이 지금 정렬과 다르다. */
    fun needsLoad(p: StyleChipPage?, sort: String): Boolean = p == null || p.sort != sort

    /** ★ 12-08 정렬 줄을 보이나 — [인기] 칩·검색 모드에서는 숨긴다. */
    fun showsSortRow(chip: StyleChip, searchMode: Boolean): Boolean = !searchMode && chip.usesSortRow

    /** ★ 12-08 새 글을 맨 위에 넣는(알약 포함) 목록인가 — 최신순일 때만. 추천순·인기순은 순서가 서버 점수라 넣지 않는다. */
    fun takesNew(p: StyleChipPage): Boolean = p.sort == StyleQuery.SORT_LATEST

    /**
     * 첫 쪽 결과 — [gen] 이 지금 표가 아니면 버린다(그새 다시 받기 시작함).
     *   성공: 받은 목록으로 통째로 바꾼다(페이징 중이던 것과 섞이지 않게). 알약 수는 받은 목록에 들어간 것만큼 줄인다.
     *   실패: 내용이 있으면 그대로(당겨서 실패) · 없으면 오류.
     */
    fun firstLoaded(p: StyleChipPage, gen: Int, fetch: CursorFetch<StyleCard>, firstPostReward: Long? = p.firstPostReward): StyleChipPage {
        if (gen != p.generation) return p
        if (fetch.pages == 0) {
            val ui = if (p.ui is StyleChipUiState.Content || p.ui is StyleChipUiState.Empty) p.ui else StyleChipUiState.Error(fetch.error)
            return p.copy(ui = ui, refreshing = false)
        }
        val items = mergeCursorPage(emptyList(), fetch.items, replace = true) { it.id }
        val ui = if (items.isEmpty() && fetch.nextCursor == null) StyleChipUiState.Empty
        else StyleChipUiState.Content(items, CursorState.Initial.applied(fetch))
        val ids = items.mapTo(HashSet()) { it.id }
        return p.copy(ui = ui, refreshing = false, pending = p.pending.filterNot { it in ids }, firstPostReward = firstPostReward)
    }

    /** 이어 받기를 시작해도 되나 — 내용 상태 · 다음 쪽 있음 · 이미 받는 중 아님(중복 요청 막기). */
    fun canLoadMore(p: StyleChipPage): Boolean {
        val c = p.ui as? StyleChipUiState.Content ?: return false
        return !c.loadingMore && !p.refreshing && c.cursor.hasMore
    }

    fun startMore(p: StyleChipPage): StyleChipPage {
        val c = p.ui as? StyleChipUiState.Content ?: return p
        return p.copy(ui = c.copy(loadingMore = true, moreError = null, cursor = c.cursor.retrying()))
    }

    /** 이어 받기 결과 — 그새 첫 쪽을 다시 받았으면([gen] 다름) 버린다(새 목록에 옛 다음 쪽이 섞이지 않게). */
    fun moreLoaded(p: StyleChipPage, gen: Int, fetch: CursorFetch<StyleCard>): StyleChipPage {
        if (gen != p.generation) return p
        val c = p.ui as? StyleChipUiState.Content ?: return p
        return p.copy(
            ui = c.copy(
                items = mergeCursorPage(c.items, fetch.items, replace = false) { it.id },
                cursor = c.cursor.applied(fetch),
                loadingMore = false,
                moreError = fetch.error,
            ),
        )
    }

    /**
     * 실시간 새 글 — 이미 목록·알약에 있으면 그대로(내가 올린 글 중복 막기).
     *   [atTop] 이고 [card] 가 있으면 맨 앞에 넣는다. 아니면 알약 수에 더한다. 아직 첫 쪽을 못 받은 칩은 건드리지 않는다.
     */
    fun onNew(p: StyleChipPage, id: Long, card: StyleCard?, atTop: Boolean): StyleChipPage {
        if (!takesNew(p) || p.has(id) || id in p.pending) return p
        return when (val ui = p.ui) {
            is StyleChipUiState.Content ->
                if (atTop && card != null) p.copy(ui = ui.copy(items = listOf(card) + ui.items)) else p.copy(pending = listOf(id) + p.pending)
            StyleChipUiState.Empty ->
                if (atTop && card != null) p.copy(ui = StyleChipUiState.Content(listOf(card), CursorState(loaded = true))) else p.copy(pending = listOf(id) + p.pending)
            else -> p
        }
    }

    /** 알약 누름 — 받아 온 새 글을 맨 앞에(이미 있는 것 빼고) 넣고 알약을 비운다. */
    fun applyPending(p: StyleChipPage, cards: List<StyleCard>): StyleChipPage {
        val fresh = cards.filterNot { p.has(it.id) }.distinctBy { it.id }
        val ui = when (val u = p.ui) {
            is StyleChipUiState.Content -> u.copy(items = fresh + u.items)
            StyleChipUiState.Empty -> if (fresh.isEmpty()) u else StyleChipUiState.Content(fresh, CursorState(loaded = true))
            else -> u
        }
        return p.copy(ui = ui, pending = emptyList())
    }

    /** 지움·숨김·보관 — 그 칸만 뺀다. 다 빠지면 빈 화면. */
    fun remove(p: StyleChipPage, id: Long): StyleChipPage {
        val pending = p.pending - id
        val c = p.ui as? StyleChipUiState.Content ?: return p.copy(pending = pending)
        if (c.items.none { it.id == id }) return p.copy(pending = pending)
        val left = c.items.filterNot { it.id == id }
        val ui = if (left.isEmpty() && !c.cursor.hasMore) StyleChipUiState.Empty else c.copy(items = left)
        return p.copy(ui = ui, pending = pending)
    }

    /** 고침 — 그 칸만 바꾼다(자리 그대로). 없으면 그대로. */
    fun replace(p: StyleChipPage, card: StyleCard): StyleChipPage {
        val c = p.ui as? StyleChipUiState.Content ?: return p
        if (c.items.none { it.id == card.id }) return p
        return p.copy(ui = c.copy(items = c.items.map { if (it.id == card.id) card else it }))
    }

    /**
     * 돌아왔을 때(백그라운드·상세) 조용히 받은 첫 쪽 — 지금 목록 맨 앞 글보다 앞에 있는 새 글만 고른다.
     *   맨 위면 그 글들을 넣고, 아니면 알약 수에 더한다(스크롤 자리는 그대로). 목록이 비었으면 첫 쪽 결과로 바꾼다.
     *   ★ 12-08 최신순 목록만([takesNew]) — 추천순·인기순은 그대로 둔다.
     */
    fun catchUp(p: StyleChipPage, first: List<StyleCard>, atTop: Boolean): StyleChipPage {
        if (!takesNew(p)) return p
        val c = p.ui as? StyleChipUiState.Content ?: return p
        val firstKnown = c.items.firstOrNull()?.id ?: return p
        val ids = c.items.mapTo(HashSet()) { it.id }
        val newer = first.takeWhile { it.id != firstKnown }.filterNot { it.id in ids }
        if (newer.isEmpty()) return p
        var out = p
        // 앞의 것이 맨 앞에 오도록 뒤에서부터 넣는다.
        newer.asReversed().forEach { out = onNew(out, it.id, it, atTop) }
        return out
    }
}
