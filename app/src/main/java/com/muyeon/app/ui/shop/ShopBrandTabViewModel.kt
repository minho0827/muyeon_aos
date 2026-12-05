package com.muyeon.app.ui.shop

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.shop.ShopBrandLang
import com.muyeon.domain.model.shop.ShopBrandRow
import com.muyeon.domain.model.shop.ShopBrandTabKind
import com.muyeon.domain.model.shop.ShopIndexLetter
import com.muyeon.domain.repository.ShopRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ShopBrandTabUi(
    val tab: ShopBrandTabKind = ShopBrandTabKind.ALL,
    val lang: ShopBrandLang = ShopBrandLang.EN,
    val input: String = "",
    /** 목록 상태 — 내용이면 전체 줄 수(total). 줄은 [rows] 에 받은 것만 있고, 없는 줄은 회색 자리표시. */
    val list: ShopUiState<Int> = ShopUiState.Loading,
    val rows: Map<Int, ShopBrandRow> = emptyMap(),
    val letters: List<ShopIndexLetter> = emptyList(),
    val selectedLetter: String? = null,
    val jump: Jump? = null,
    val refreshing: Boolean = false,
    val toast: ShopToast? = null,
    /** 관심 브랜드 칩인데 로그인 전. */
    val loginNeeded: Boolean = false,
) {
    /** 색인 글자를 눌렀다 — 목록을 [index] 줄로 옮긴다([seq] 가 바뀔 때만). */
    data class Jump(val seq: Long, val index: Int)
}

/**
 * ★ 2026-12-06 브랜드 탭 — 원형 칩(전체·관심·입점) · 검색 · 색인(A~Z / ㄱ~ㅎ) · 브랜드 줄.
 *   목록은 숫자 커서(offset) 라 전체 줄 수만큼 자리를 만들고, 보이는 자리 중 빈 곳부터 받는다.
 *   그래서 색인 글자를 누르면 그 글자의 첫 줄(서버 /shop/brands/index offset)로 바로 뛰고, 회색 자리표시 뒤 내용이 찬다.
 */
@OptIn(FlowPreview::class)
class ShopBrandTabViewModel(
    private val savedState: SavedStateHandle,
    private val repo: ShopRepository,
    private val tokens: TokenStore,
) : ViewModel() {
    private val _state = MutableStateFlow(
        ShopBrandTabUi(
            tab = savedState.get<String>(KEY_TAB)?.let { c -> ShopBrandTabKind.entries.firstOrNull { it.code == c } } ?: ShopBrandTabKind.ALL,
            lang = savedState.get<String>(KEY_LANG)?.let { c -> ShopBrandLang.entries.firstOrNull { it.code == c } } ?: ShopBrandLang.EN,
            input = savedState[KEY_Q] ?: "",
        ),
    )
    val state: StateFlow<ShopBrandTabUi> = _state.asStateFlow()
    private val query = MutableStateFlow(_state.value.input)
    private val loading = ArrayList<IntRange>()
    private var generation = 0L
    private var seq = 0L
    private val scrapBusy = HashSet<Long>()
    private var started = false

    val loggedIn: Boolean get() = ShopDataSwitch.loggedIn(tokens)

    init {
        viewModelScope.launch {
            // 검색은 0.3초 멈추면 다시 받는다(글자마다 부르지 않게).
            query.drop(1).debounce(SEARCH_DEBOUNCE_MS).distinctUntilChanged().collect { reload() }
        }
    }

    /** 브랜드 탭을 처음 볼 때 받는다(카테고리 탭만 보고 나가면 부르지 않는다). */
    fun start() {
        if (started) return
        started = true
        reload()
    }

    fun selectTab(tab: ShopBrandTabKind) {
        if (tab == _state.value.tab && started) return
        savedState[KEY_TAB] = tab.code
        _state.update { it.copy(tab = tab) }
        started = true
        reload()
    }

    fun swapLang() {
        val next = if (_state.value.lang == ShopBrandLang.EN) ShopBrandLang.KO else ShopBrandLang.EN
        savedState[KEY_LANG] = next.code
        _state.update { it.copy(lang = next) }
        reload()
    }

    fun onInput(text: String) {
        savedState[KEY_Q] = text
        _state.update { it.copy(input = text) }
        query.value = text.trim()
    }

    fun reload(pull: Boolean = false) {
        generation++
        loading.clear()
        val s = _state.value
        if (s.tab == ShopBrandTabKind.SAVED && !loggedIn) {
            _state.update { it.copy(list = ShopUiState.Empty, rows = emptyMap(), letters = emptyList(), selectedLetter = null, loginNeeded = true, refreshing = false) }
            return
        }
        _state.update {
            it.copy(
                list = if (pull && it.list is ShopUiState.Content) it.list else ShopUiState.Loading,
                rows = if (pull) it.rows else emptyMap(),
                letters = if (pull) it.letters else emptyList(),
                selectedLetter = null,
                refreshing = pull,
                loginNeeded = false,
            )
        }
        val gen = generation
        viewModelScope.launch {
            val r = repo.brandIndex(s.tab, s.lang, query.value.takeIf { it.isNotEmpty() })
            if (gen != generation) return@launch
            if (r is ApiResult.Success) _state.update { it.copy(letters = r.data) }
        }
        fetch(0, gen, first = true)
    }

    /** 화면에 보이는 줄 범위 — 빈 자리가 있으면 그 자리부터 한 장 받는다. */
    fun onVisible(first: Int, last: Int) {
        val s = _state.value
        val total = (s.list as? ShopUiState.Content)?.data ?: return
        val start = ShopRules.missingStart(first, last, total, { it in s.rows }, loading) ?: return
        fetch(start, generation, first = false)
    }

    fun jumpTo(letter: String) {
        val l = _state.value.letters.firstOrNull { it.letter == letter } ?: return
        _state.update { it.copy(selectedLetter = letter, jump = ShopBrandTabUi.Jump(++seq, l.offset)) }
        onVisible(l.offset, l.offset + PAGE - 1)
    }

    /** 스크롤로 맨 위 줄이 바뀌면 그 글자를 굵게. */
    fun onTopRow(index: Int) {
        val letter = ShopRules.letterAt(index, _state.value.letters)
        if (letter != _state.value.selectedLetter) _state.update { it.copy(selectedLetter = letter) }
    }

    private fun fetch(start: Int, gen: Long, first: Boolean) {
        val range = start until start + PAGE
        loading += range
        val s = _state.value
        viewModelScope.launch {
            val r = repo.brands(s.tab, s.lang, query.value.takeIf { it.isNotEmpty() }, if (start == 0) null else start.toString(), PAGE)
            if (gen != generation) return@launch
            loading.remove(range)
            when (r) {
                is ApiResult.Success -> _state.update {
                    val total = r.data.total.coerceAtLeast(0)
                    val rows = if (first && it.refreshing) HashMap() else HashMap(it.rows)
                    r.data.items.forEachIndexed { i, row -> if (start + i < total || total == 0) rows[start + i] = row }
                    it.copy(
                        list = if (total == 0 && rows.isEmpty()) ShopUiState.Empty else ShopUiState.Content(maxOf(total, rows.size)),
                        rows = rows,
                        refreshing = false,
                    )
                }
                is ApiResult.Error -> _state.update {
                    if (first && it.list !is ShopUiState.Content) it.copy(list = ShopUiState.Error(r.message), refreshing = false) else it.copy(refreshing = false)
                }
            }
        }
    }

    /** 관심 — 바로 채우고, 실패하면 되돌린다. 로그인 전이면 false. */
    fun toggleScrap(row: ShopBrandRow): Boolean {
        if (!loggedIn) return false
        if (!scrapBusy.add(row.id)) return true
        val on = !row.scrapped
        applyScrap(row.id, on, optimisticCount(row.scrapCount, on))
        viewModelScope.launch {
            when (val r = repo.scrapBrand(row.id, on)) {
                is ApiResult.Success -> {
                    applyScrap(row.id, r.data.scrapped, r.data.scrapCount)
                    toast(if (r.data.scrapped) ShopToast.Kind.BRAND_SAVED else ShopToast.Kind.UNSAVED, row.logoUrl, round = true)
                }
                is ApiResult.Error -> {
                    applyScrap(row.id, row.scrapped, row.scrapCount)
                    toast(ShopToast.Kind.FAILED)
                }
            }
            scrapBusy.remove(row.id)
        }
        return true
    }

    /** 그 브랜드 줄만 바꾼다(관심 탭에서 꺼도 새로 고칠 때까지 줄은 남긴다 — 실수로 끈 것을 다시 켤 수 있게). */
    fun applyScrap(id: Long, scrapped: Boolean, count: Int) {
        _state.update { s ->
            val e = s.rows.entries.firstOrNull { it.value.id == id } ?: return@update s
            val old = e.value
            if (old.scrapped == scrapped && old.scrapCount == count) return@update s
            s.copy(rows = s.rows + (e.key to old.copy(scrapped = scrapped, scrapCount = count.coerceAtLeast(0))))
        }
    }

    fun applyChange(change: ShopScrapChange) {
        if (change.kind == ShopScrapChange.Kind.BRAND) applyScrap(change.id, change.scrapped, change.count)
    }

    private fun toast(kind: ShopToast.Kind, image: String? = null, round: Boolean = false) =
        _state.update { it.copy(toast = ShopToast(++seq, kind, image, round)) }

    companion object {
        const val PAGE = 30
        const val SEARCH_DEBOUNCE_MS = 300L
        private const val KEY_TAB = "shop.brand.tab"
        private const val KEY_LANG = "shop.brand.lang"
        private const val KEY_Q = "shop.brand.q"
    }
}
