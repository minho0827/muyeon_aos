package com.muyeon.app.ui.castingstage.screens

import com.muyeon.app.util.runCatchingCancellable

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.castingstage.model.*
import com.muyeon.app.ui.castingstage.data.*
import com.muyeon.app.ui.castingstage.components.*
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.components.EmptyView

/** 전체 목록 — 캐스팅 공고·소식 칸·지난 호(iOS StageCastingListView·StageNewsListView·StageIssuesView). */

@Composable
fun StageCastingListScreen(api: CastingStageApi, onBack: () -> Unit, onOpen: (Int) -> Unit, onCreate: (() -> Unit)? = null, reloadKey: Int = 0) {
    val genres = listOf("전체", "발레", "한국무용", "현대무용", "실용무용", "뮤지컬", "행사")
    // ★ 11-10 목록·스크롤은 화면 밖(ViewModel)에 둔다 — 상세에서 돌아오면 다시 받지 않아 보던 자리 그대로.
    val data = com.muyeon.app.ui.common.rememberRetained("stage.castingList") { StageCastingListData() }
    var genre by data::genre
    val items = data.items
    var cursor by data::cursor
    var loading by data::loading
    var done by data::done
    val state = data.listState

    suspend fun more() {
        if (loading || done) return
        loading = true
        runCatchingCancellable { api.castingsPage(genre.takeIf { it != "전체" }, cursor) }
            .onSuccess { p -> items.addAll(p.items.filter { n -> items.none { it.id == n.id } }); cursor = p.nextCursor; done = p.nextCursor == null }
            .onFailure { done = true }
        loading = false
    }
    LaunchedEffect(genre, reloadKey) {
        // 같은 조건으로 이미 받았으면(돌아옴) 그대로. 장르를 바꾸거나 새 공고를 올렸을 때만 처음부터.
        if (data.loadedFor == genre to reloadKey) return@LaunchedEffect
        val sameGenre = data.loadedFor?.first == genre && items.isNotEmpty()
        data.loadedFor = genre to reloadKey
        // 공고가 바뀌었다(수정·마감·삭제·등록) — 보던 만큼 조용히 다시 받아 자리를 지킨다.
        if (sameGenre) {
            runCatchingCancellable {
                val fresh = ArrayList<StageCasting>()
                var next: String? = null
                do {
                    val page = api.castingsPage(genre.takeIf { it != "전체" }, next)
                    fresh += page.items.filter { n -> fresh.none { it.id == n.id } }
                    next = page.nextCursor
                } while (next != null && fresh.size < items.size)
                items.clear(); items.addAll(fresh); cursor = next; done = next == null
            }
            return@LaunchedEffect
        }
        items.clear(); cursor = null; done = false; state.scrollToItem(0); more()
    }
    val nearEnd by remember { derivedStateOf { (state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= items.size - 3 } }
    LaunchedEffect(nearEnd) { if (nearEnd && items.isNotEmpty()) more() }

    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().navigationBarsPadding()) {
        StageListBar("캐스팅 공고", onBack, onCreate)
        // 10-27 공용 캡슐 탭(ui/common/MuyeonListKit) — 고름=검정, 아래 구분선.
        com.muyeon.app.ui.common.MuyeonPillTabs(genres.map { com.muyeon.app.ui.common.MuyeonPillTab(it, it) }, genre, { genre = it }, tagPrefix = "stage.genre")
        LazyColumn(state = state, modifier = Modifier.fillMaxSize()) {
            items(items, key = { it.id }) { c ->
                StageCastingRow(c) { onOpen(c.id) }
            }
            item {
                when {
                    loading -> Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) { CircularProgressIndicator(color = Brand) }
                    items.isEmpty() -> EmptyView(stringResource(R.string.stage_casting_list_empty))
                }
            }
        }
    }
}

/** 한 호의 소식 목록 — code 가 있으면 그 칸만, null 이면 모든 칸(지난 호 보기). */
@Composable
fun StageNewsListScreen(api: CastingStageApi, issueNo: Int, code: String?, onBack: () -> Unit, onOpen: (StageNewsItem, StageCategory) -> Unit) {
    // 받은 호는 화면 밖에 둔다(돌아와도 다시 받지 않아 스크롤 그대로).
    val data = com.muyeon.app.ui.common.rememberRetained("stage.newsList.$issueNo") { StageNewsListData() }
    var issue by data::issue
    var failed by data::failed
    LaunchedEffect(issueNo) {
        if (issue != null) return@LaunchedEffect
        runCatchingCancellable { api.issue(issueNo) }.onSuccess { issue = it }.onFailure { failed = true }
    }
    // 보이는 소식 칸(서버 순서). 링크의 칸이 없거나 숨겨졌으면 호 전체를 보인다.
    val news = com.muyeon.app.ui.castingstage.CastingStageSession.categories.filter { it.kind == StageCategory.KIND_NEWS }
    val one = news.firstOrNull { it.code == code }
    val cats = if (one != null) listOf(one) else news
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().navigationBarsPadding()) {
        StageListBar(one?.label ?: "무대 소식 #${issueNo.toString().padStart(3, '0')}", onBack)
        LazyColumn(Modifier.fillMaxSize(), state = data.listState, contentPadding = PaddingValues(bottom = 40.dp)) {
            val i = issue
            if (i == null) {
                item { Box(Modifier.fillMaxWidth().padding(40.dp), Alignment.Center) {
                    if (failed) Text("소식을 불러오지 못했어요.", style = Regular, fontSize = 14.sp, color = MuyeonColors.textSub) else CircularProgressIndicator(color = Brand)
                } }
            } else {
                if (one == null) item {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Text(i.headline, style = Bold, fontSize = 20.sp, color = MuyeonColors.textHead)
                        Text(StageDate.week(i.weekStart)?.range ?: "", style = Regular, fontSize = 12.sp, color = MuyeonColors.textSub)
                    }
                }
                cats.forEach { c ->
                    val list = i.sections[c.code].orEmpty()
                    if (list.isNotEmpty()) {
                        if (one == null) item { Text(c.label, style = Bold, fontSize = 18.sp, color = StageTint, modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 4.dp)) }
                        items(list, key = { "${c.code}.${it.id}" }) { n ->
                            StageListRow(n.imageUrl, StageNewsIcon, StageTint, StageTintBg, StageDate.short(n.eventDate)?.let { "일정 $it" }, n.title, n.sourceName) { onOpen(n, c) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StageIssuesScreen(api: CastingStageApi, onBack: () -> Unit, onOpen: (Int) -> Unit) {
    val data = com.muyeon.app.ui.common.rememberRetained("stage.issues") { StageIssuesData() }
    var rows by data::rows
    LaunchedEffect(Unit) { if (rows == null) rows = api.issues() }
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().navigationBarsPadding()) {
        StageListBar("지난 무대 소식", onBack)
        LazyColumn(Modifier.fillMaxSize(), state = data.listState, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val list = rows
            if (list == null) item { Box(Modifier.fillMaxWidth().padding(40.dp), Alignment.Center) { CircularProgressIndicator(color = Brand) } }
            else if (list.isEmpty()) item { EmptyView(stringResource(R.string.stage_issues_empty)) }
            else items(list, key = { it.issueNo }) { r ->
                val w = StageDate.week(r.weekStart)
                Row(Modifier.fillMaxWidth().height(118.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, Color(0xFFFFE4D2), RoundedCornerShape(16.dp)).clickable { onOpen(r.issueNo) }) {
                    Column(Modifier.width(92.dp).fillMaxHeight().background(Color(0xFFF58232)), Arrangement.Center, Alignment.CenterHorizontally) {
                        Text("${w?.year ?: ""} ${w?.monthEn ?: ""}", style = Semi, fontSize = 10.sp, color = Color.White.copy(alpha = 0.85f))
                        Text("W${w?.week ?: 1}", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 30.sp, color = Color.White)
                        Text(w?.label ?: "", style = Semi, fontSize = 11.sp, color = Color.White)
                    }
                    Column(Modifier.weight(1f).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("무대 소식 #${r.issueNo.toString().padStart(3, '0')}", style = Bold, fontSize = 11.sp, color = Brand)
                        Text(r.headline, style = Bold, fontSize = 16.sp, color = MuyeonColors.textHead, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(w?.range ?: "", style = Regular, fontSize = 12.sp, color = MuyeonColors.textSub)
                    }
                }
            }
        }
    }
}

/** 캐스팅 전체 목록이 쥔 것 — 화면 밖(rememberRetained)에 둔다. */
class StageCastingListData {
    var genre by mutableStateOf("전체")
    val items = mutableStateListOf<StageCasting>()
    var cursor by mutableStateOf<String?>(null)
    var loading by mutableStateOf(false)
    var done by mutableStateOf(false)
    val listState = androidx.compose.foundation.lazy.LazyListState()
    /** 마지막으로 받은 (장르, reloadKey). */
    var loadedFor: Pair<String, Int>? = null
}

class StageNewsListData {
    var issue by mutableStateOf<StageNewsIssue?>(null)
    var failed by mutableStateOf(false)
    val listState = androidx.compose.foundation.lazy.LazyListState()
}

class StageIssuesData {
    var rows by mutableStateOf<List<StageIssueSummary>?>(null)
    val listState = androidx.compose.foundation.lazy.LazyListState()
}
