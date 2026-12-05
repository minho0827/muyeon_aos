package com.muyeon.app.ui.chat.community

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.MuyeonList
import com.muyeon.app.ui.components.EmptyView
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-05 서랍에서 여는 전체 화면(사진·링크·참여자·투표 목록)의 공용 틀 — 위 줄(뒤로 + 제목 52) + 내용.
 *  4가지 상태(로딩·내용·빈 화면·오류+다시 시도)는 [CommunityListStateHost] 가 그린다.
 */
@Composable
fun CommunitySubScreen(title: String, onBack: () -> Unit, tag: String, content: @Composable () -> Unit) {
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().background(MuyeonColors.surface).testTag(tag)) {
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clickable(onClick = onBack).testTag("$tag.back"), Alignment.Center) { CommunityBackIcon() }
            Text(
                title, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = MuyeonColors.textHead,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(44.dp))
        }
        HorizontalDivider(color = MuyeonList.ink200)
        Box(Modifier.fillMaxSize()) { content() }
    }
}

/** 목록 4가지 상태 — 내용일 때만 [content]. */
@Composable
fun <T> CommunityListStateHost(
    state: CommunityListUiState<T>,
    emptyText: String,
    onRetry: () -> Unit,
    content: @Composable (List<T>) -> Unit,
) {
    when (state) {
        CommunityListUiState.Loading -> Box(Modifier.fillMaxSize().testTag("community.sub.loading"), Alignment.Center) {
            CircularProgressIndicator(Modifier.size(28.dp), color = MuyeonColors.primary, strokeWidth = 2.5.dp)
        }
        CommunityListUiState.Empty -> Box(Modifier.fillMaxSize().testTag("community.sub.empty")) { EmptyView(emptyText) }
        is CommunityListUiState.Error -> Box(Modifier.fillMaxSize().testTag("community.sub.error")) { CommunityErrorView(state.error, onRetry) }
        is CommunityListUiState.Content -> content(state.items)
    }
}

/**
 * 쪽 나눔 목록 공용 — 1쪽부터 다시(당겨서 새로고침)·다음 쪽(같은 커서는 한 번만)·4가지 상태.
 *  [fetch] 는 커서(null = 1쪽)를 받아 (항목, 다음 커서, 더 있나)를 돌려준다.
 */
abstract class CommunityPagedViewModel<T, C : Any> : ViewModel() {
    var state by mutableStateOf<CommunityListUiState<T>>(CommunityListUiState.Loading)
        private set
    var refreshing by mutableStateOf(false)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var pageFailed by mutableStateOf(false)
        private set

    protected var items: List<T> = emptyList()
        private set
    private var next: C? = null
    private var hasMore = false
    private var generation = 0
    private var started = false
    private val requested = HashSet<C>()

    protected abstract suspend fun fetch(cursor: C?): Triple<List<T>, C?, Boolean>

    /** 같은 항목 가리기(겹친 쪽). */
    protected abstract fun keyOf(item: T): Any

    /** 1쪽 받은 뒤 할 일(전체 수 등). */
    protected open fun onFirstPage() {}

    fun start() {
        if (started) return
        started = true
        refresh()
    }

    fun retry() {
        state = CommunityListUiState.Loading
        refresh()
    }

    fun refresh(pull: Boolean = false) {
        val gen = ++generation
        if (pull) refreshing = true
        if (items.isEmpty()) state = CommunityListUiState.Loading
        viewModelScope.launch {
            runCatching { fetch(null) }
                .onSuccess { (list, cursor, more) ->
                    if (gen != generation) return@onSuccess
                    items = list.distinctBy { keyOf(it) }
                    requested.clear()
                    next = cursor
                    hasMore = more && cursor != null
                    pageFailed = false
                    publish()
                    onFirstPage()
                }
                .onFailure { if (gen == generation && items.isEmpty()) state = CommunityListUiState.Error(it.asCommunityError()) }
            if (gen == generation) refreshing = false
        }
    }

    fun loadMore() {
        val c = next ?: return
        if (!hasMore || loadingMore || c in requested) return
        requested += c
        loadingMore = true
        pageFailed = false
        val gen = generation
        viewModelScope.launch {
            runCatching { fetch(c) }
                .onSuccess { (list, cursor, more) ->
                    if (gen != generation) return@onSuccess
                    val have = items.mapTo(HashSet()) { keyOf(it) }
                    items = items + list.filter { have.add(keyOf(it)) }
                    next = cursor
                    hasMore = more && cursor != null && cursor !in requested
                    publish()
                }
                .onFailure { if (gen == generation) { requested -= c; pageFailed = true } }
            if (gen == generation) loadingMore = false
        }
    }

    val canLoadMore: Boolean get() = hasMore

    private fun publish() {
        state = if (items.isEmpty()) CommunityListUiState.Empty else CommunityListUiState.Content(items)
    }
}
