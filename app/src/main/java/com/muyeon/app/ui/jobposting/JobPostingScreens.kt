package com.muyeon.app.ui.jobposting

import com.muyeon.app.ui.common.setEdgeContent

import com.muyeon.app.ui.common.appliedPills
import com.muyeon.app.ui.common.muyeonCardBorder
import com.muyeon.app.result.launchScreen
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Text
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.quote.QuoteDialog
import com.muyeon.app.ui.quote.QuoteNavBar
import com.muyeon.app.ui.resume.ResumeActivity
import com.muyeon.app.ui.resume.ResumeOptions
import com.muyeon.app.utils.TokenManager
import kotlinx.coroutines.launch
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.jobposting.bump.PostingBumpLine
import com.muyeon.app.ui.jobposting.bump.PostingRejectLine
import com.muyeon.app.ui.jobposting.bump.bumpedBorder
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId

/**
 * 내 공고 관리 + 공고 등록 — iOS `JobPosting/MyJobPostingsView` · `JobPostingWizardView` 이식.
 */
private class PostingCursorState {
    var items by mutableStateOf<List<MyPosting>>(emptyList())
    var busy by mutableStateOf(false)
    var hasMore by mutableStateOf(true)
    var error by mutableStateOf<String?>(null)
    var counts by mutableStateOf<Map<String, Int>>(emptyMap())
    var archivedCount by mutableStateOf(0)
    private var cursor: String? = null
    private var generation = 0
    private val visited = mutableSetOf<String>()
    suspend fun load(reset: Boolean, fetch: suspend (String?) -> Result<JobPostingApi.PostingPage>) {
        if (!reset && (busy || !hasMore)) return
        if (reset) { generation++; cursor = null; visited.clear(); items = emptyList(); hasMore = true }
        val current = generation
        busy = true; error = null
        try {
            val page = fetch(cursor).getOrThrow()
            currentCoroutineContext().ensureActive()
            if (current != generation) return
            if (page.hasMore && (page.nextCursor.isNullOrBlank() || page.nextCursor in visited)) throw IllegalStateException("다음 페이지를 확인할 수 없어요.")
            items = (items + page.items).distinctBy { it.uid }
            cursor = page.nextCursor; hasMore = page.hasMore
            page.nextCursor?.let { visited.add(it) }
            counts = page.counts; archivedCount = page.archivedCount
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            if (current == generation) error = e.message ?: "공고를 불러오지 못했어요."
        } finally { if (current == generation) busy = false }
    }

    /** 보던 개수만큼 처음부터 다시 받아 한 번에 바꾼다(비우지 않음 — 스크롤 그대로). 실패하면 그대로 둔다. */
    suspend fun refreshQuietly(fetch: suspend (String?) -> Result<JobPostingApi.PostingPage>) {
        if (busy) return
        val want = items.size
        val current = ++generation
        try {
            val fresh = ArrayList<MyPosting>()
            var next: String? = null
            var more: Boolean
            var last: JobPostingApi.PostingPage
            var guard = 0
            do {
                last = fetch(next).getOrThrow()
                fresh += last.items.filter { n -> fresh.none { it.uid == n.uid } }
                next = last.nextCursor; more = last.hasMore && !next.isNullOrBlank()
            } while (more && fresh.size < want && ++guard < 10)
            currentCoroutineContext().ensureActive()
            if (current != generation) return
            items = fresh; cursor = next; hasMore = more; error = null
            counts = last.counts; archivedCount = last.archivedCount
            visited.clear(); next?.let { visited.add(it) }
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
        }
    }
}

/** ★ 2026-12-17 내 공고 화면 값 — 다른 화면에 다녀와도 그대로(목록 · 탭 · 필터 · 스크롤). */
private class MyPostingsKeep {
    val pages = PostingCursorState()
    val archivePages = PostingCursorState()
    var tab by mutableStateOf("ALL")
    var listFilter by mutableStateOf(com.muyeon.app.ui.common.ListFilter())
    val listState = androidx.compose.foundation.lazy.LazyListState()
    var loadedFor: Any? = null
}

@Composable
private fun PostingCursorFooter(state: PostingCursorState, retry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        state.error?.let { Text(it, fontFamily = customFontFamily, color = MuyeonColors.textSub) }
        if (state.busy) CircularProgressIndicator(color = MuyeonColors.primary)
        else if (state.hasMore || state.error != null) Text(
            if (state.error != null) "다시 시도" else "더 보기", fontFamily = customFontFamily,
            color = MuyeonColors.primary, modifier = Modifier.clickable(onClick = retry).padding(16.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun MyPostingsScreen(
    api: JobPostingApi,
    onClose: () -> Unit,
    onEdit: (String, Int) -> Unit,
    onCreate: () -> Unit,
    onApplicants: (String, Int) -> Unit,
    onView: (MyPosting) -> Unit,
    onChanged: () -> Unit = {},
) {
    // ★ 2026-12-17 목록 · 탭 · 스크롤은 화면 밖(이 화면 자리의 ViewModel)에 둔다 — 공고 보기에서 돌아와도 보던 자리 그대로.
    val keep = com.muyeon.app.ui.common.rememberRetained("myPostings") { MyPostingsKeep() }
    val pages = keep.pages
    val archivePages = keep.archivePages
    val postings = pages.items
    var tab by keep::tab
    // ★ 2026-11-06 목록 필터 — 기간만(탭이 상태). 화면을 떠나면 버린다.
    var listFilter by keep::listFilter
    var filterSheet by remember { mutableStateOf(false) }
    val loading = pages.busy && pages.items.isEmpty()
    var toast by remember { mutableStateOf<String?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // 보관함 — 삭제가 소프트(ARCHIVED)라 되살릴 경로가 반드시 있어야 한다.
    val archived = archivePages.items
    var showArchived by remember { mutableStateOf(false) }
    var purgeTarget by remember { mutableStateOf<MyPosting?>(null) }

    suspend fun load() {
        val selectedTab = tab
        val selectedFilter = listFilter
        pages.load(true) { cursor -> api.postingsPage(tab = selectedTab, cursor = cursor, filter = selectedFilter) }
        archivePages.load(true) { cursor -> api.postingsPage(archived = true, cursor = cursor) }
    }

    // 탭·필터가 바뀌면 커서를 버리고 처음부터.
    // 돌아옴(같은 탭 · 필터로 이미 받음) — 비우지 않고 보던 만큼 조용히 다시 받아 자리를 지킨다.
    LaunchedEffect(tab, listFilter) {
        val key = tab to listFilter
        if (keep.loadedFor == key && pages.items.isNotEmpty()) {
            val selectedTab = tab
            val selectedFilter = listFilter
            pages.refreshQuietly { cursor -> api.postingsPage(tab = selectedTab, cursor = cursor, filter = selectedFilter) }
            return@LaunchedEffect
        }
        keep.loadedFor = key
        keep.listState.scrollToItem(0)
        load()
    }

    // 상태 변경·마감·복사·삭제 — 상세와 같은 PostingActions(2026-10-04).
    val actions = rememberPostingActions(api) { _, _ -> onChanged(); scope.launch { load() } }

    // ★ 2026-12-17 포인트 3차 끌어올리기 300P — 시트 · 포인트 부족(모으기 먼저 → 이어 가기 = 같은 공고 시트 다시).
    val bumpVm: com.muyeon.app.ui.jobposting.bump.PostingBumpViewModel = org.koin.androidx.compose.koinViewModel()
    val bumpUi by bumpVm.state.collectAsState()
    val shortage = com.muyeon.app.ui.points.shortage.rememberPointShortage(onEnough = bumpVm::continueAfterCollect)
    var bumpToast by remember { mutableStateOf<com.muyeon.app.ui.components.MuyeonToastData?>(null) }
    val bumpDoneText = stringResource(R.string.bump_done)
    val bumpUsedText = stringResource(R.string.bump_today_used)
    val bumpFailText = stringResource(R.string.bump_failed)
    fun bumpToastOf(text: String) { bumpToast = com.muyeon.app.ui.components.MuyeonToastData(System.nanoTime(), text) }
    // 그 줄만 바꾼다 — 목록을 다시 받지 않아 보던 자리 그대로.
    fun updateBump(t: com.muyeon.app.ui.jobposting.bump.BumpTarget, change: (com.muyeon.app.ui.jobposting.bump.PostingBump) -> com.muyeon.app.ui.jobposting.bump.PostingBump) {
        pages.items = pages.items.map { p -> if (p.kind == t.kind && p.id == t.id && p.bump != null) p.copy(bump = change(p.bump)) else p }
    }
    LaunchedEffect(bumpVm) {
        bumpVm.events.collect { e ->
            when (e) {
                is com.muyeon.app.ui.jobposting.bump.BumpEvent.Done -> {
                    updateBump(e.target) { it.copy(bumpedAt = e.result.bumpedAt, highlightUntil = e.result.highlightUntil, canBump = false, nextBumpAt = e.result.nextBumpAt) }
                    bumpToastOf(bumpDoneText)
                }
                is com.muyeon.app.ui.jobposting.bump.BumpEvent.Used -> { updateBump(e.target) { it.copy(canBump = false, nextBumpAt = null) }; bumpToastOf(bumpUsedText) }
                is com.muyeon.app.ui.jobposting.bump.BumpEvent.Shortage -> shortage.show(e.shortage)
                is com.muyeon.app.ui.jobposting.bump.BumpEvent.Refused -> bumpToastOf(e.message.ifBlank { bumpFailText })
                com.muyeon.app.ui.jobposting.bump.BumpEvent.Failed -> bumpToastOf(bumpFailText)
            }
        }
    }

    // ★ 2026-12-18 파워 공고 — 파워 중 [스타일 바꾸기](무료) · 끝나면 [다시 올리기 300P]. 부족이면 모으기 · 충전 → 같은 시트 다시.
    val powerVm: com.muyeon.app.ui.jobposting.power.PostingPowerViewModel = org.koin.androidx.compose.koinViewModel()
    val powerUi by powerVm.state.collectAsState()
    val powerShortage = com.muyeon.app.ui.points.shortage.rememberPointShortage(onEnough = powerVm::continueAfterCollect)
    val powerSavedText = stringResource(R.string.power_style_saved)
    val powerRepostedText = stringResource(R.string.power_reposted, com.muyeon.app.ui.jobposting.power.powerHours())
    val powerActiveText = stringResource(R.string.power_active_already)
    val powerFailText = stringResource(R.string.power_failed)
    LaunchedEffect(powerVm) {
        powerVm.events.collect { e ->
            when (e) {
                is com.muyeon.app.ui.jobposting.power.PostingPowerEvent.Done -> {
                    // 그 줄만 바꾼다 — 목록을 다시 받지 않아 보던 자리 그대로.
                    pages.items = pages.items.map { p ->
                        if (p.kind == "JOB" && p.id == e.target.id && p.power != null) {
                            p.copy(power = p.power.copy(until = e.result.powerUntil ?: p.power.until, style = e.result.style, active = true, canPower = false))
                        } else p
                    }
                    bumpToastOf(if (e.target.repost) powerRepostedText else powerSavedText)
                }
                is com.muyeon.app.ui.jobposting.power.PostingPowerEvent.Shortage -> powerShortage.show(e.shortage)
                com.muyeon.app.ui.jobposting.power.PostingPowerEvent.Active -> { bumpToastOf(powerActiveText); scope.launch { load() } }
                is com.muyeon.app.ui.jobposting.power.PostingPowerEvent.Refused -> { bumpToastOf(e.message.ifBlank { powerFailText }); scope.launch { load() } }
                com.muyeon.app.ui.jobposting.power.PostingPowerEvent.Failed -> bumpToastOf(powerFailText)
            }
        }
    }

    val filtered = postings

    // 10-27 목록 화면 틀(ui/common/MuyeonListKit) — ‹ + 왼쪽 굵은 제목 + 캡슐 탭(개수), 회색 바탕 위 흰 카드(iOS 와 같다).
    Box(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
    Column(Modifier.fillMaxSize().background(com.muyeon.app.ui.common.MuyeonList.pageBg)) {
        com.muyeon.app.ui.common.MuyeonListHeader("내 공고 관리", onBack = onClose) {
            com.muyeon.app.ui.common.MuyeonHeaderIcon(Icons.Filled.Add, "공고 등록", onClick = onCreate)
        }
        com.muyeon.app.ui.common.MuyeonPillTabs(
            JobPostingOptions.tabs.map { (key, label) -> com.muyeon.app.ui.common.MuyeonPillTab(key, label, pages.counts[key] ?: 0) },
            tab, { tab = it }, tagPrefix = "postings.tab",
            leadingPills = listFilter.appliedPills(emptyList()) { listFilter = it },
        ) {
            com.muyeon.app.ui.common.ListFilterButton(listFilter.isActive, { filterSheet = true }, tag = "postings.filter")
        }

        when {
            loading -> Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                CircularProgressIndicator(color = MuyeonColors.primary)
            }
            else -> PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { scope.launch { refreshing = true; load(); refreshing = false } },
                modifier = Modifier.weight(1f),
            ) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    state = keep.listState,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (filtered.isEmpty() && pages.error == null && listFilter.isActive) item(key = "empty-postings") {
                        com.muyeon.app.ui.common.ListFilterEmpty({ listFilter = com.muyeon.app.ui.common.ListFilter() })
                    } else if (filtered.isEmpty() && pages.error == null) item(key = "empty-postings") {
                        EmptyView(
                            stringResource(if (tab == JobPostingOptions.tabs.first().first) R.string.posting_my_empty else R.string.posting_my_empty_tab),
                            content = stringResource(R.string.posting_my_empty_desc),
                            buttonText = stringResource(R.string.posting_my_empty_action), onButton = onCreate,
                        )
                    }
                    items(filtered, key = { it.uid }) { p ->
                        PostingCard(
                            p = p,
                            // ★ 2026-10-04 카드 탭 = 네이티브 상세(종전: 채용만 수정 위저드, 나머지는 무반응).
                            onClick = { onView(p) },
                            onApplicants = { onApplicants(p.kind, p.id) },
                            onView = { onView(p) },
                            onEdit = { onEdit(p.kind, p.id) },
                            onDuplicate = { actions.duplicate(p.ref) },
                            onDelete = { actions.requestDelete(p.ref) },
                            onStatus = { s ->
                                if (s == "CLOSED") actions.requestClose(p.ref) else actions.setStatus(p.ref, s)
                            },
                            onBump = {
                                p.bump?.let { b -> bumpVm.open(com.muyeon.app.ui.jobposting.bump.BumpTarget(p.kind, p.id, p.title ?: "", b.cost)) }
                            },
                            onPower = { repost ->
                                p.power?.let { w ->
                                    powerVm.open(com.muyeon.app.ui.jobposting.power.PowerTarget.of(p.id, p.title ?: "", p.genre, p.region, p.days, w.cost, repost, w.style))
                                }
                            },
                        )
                    }
                    item(key = "postings-footer") {
                        PostingCursorFooter(pages) { scope.launch { pages.load(pages.items.isEmpty()) { cursor -> api.postingsPage(tab = tab, cursor = cursor, filter = listFilter) } } }
                    }
                    if (archivePages.archivedCount > 0 || archivePages.error != null) {
                        item(key = "archived-toggle") {
                            Text(
                                if (showArchived) "보관함 닫기" else "보관함 (${archivePages.archivedCount})",
                                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                                lineHeight = 17.sp, color = MuyeonColors.textSub, textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .border(1.dp, MuyeonColors.border, RoundedCornerShape(20.dp))
                                    .clickable { showArchived = !showArchived }
                                    .padding(vertical = 10.dp),
                            )
                        }
                        if (showArchived) {
                            items(archived, key = { "arc-${it.uid}" }) { p ->
                                ArchivedPostingRow(
                                    posting = p,
                                    onRestore = {
                                        scope.launch {
                                            api.restore(p.kind, p.id).onSuccess { toast = "공고를 복원했어요." }
                                                .onFailure { toast = it.message }
                                            load()
                                        }
                                    },
                                    onPurge = { purgeTarget = p },
                                )
                            }
                            item(key = "archived-footer") {
                                PostingCursorFooter(archivePages) { scope.launch { archivePages.load(archivePages.items.isEmpty()) { cursor -> api.postingsPage(archived = true, cursor = cursor) } } }
                            }
                        }
                    }
                }
            }
        }

        Text(
            "공고 등록",
            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp,
            lineHeight = 19.sp, color = Color.White, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 12.dp)
                .fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MuyeonColors.primary)
                .clickable(onClick = onCreate).padding(vertical = 16.dp),
        )
    }
        com.muyeon.app.ui.components.MuyeonToastHost(bumpToast, Modifier.align(Alignment.BottomCenter), bottomPadding = 88.dp)
    }

    bumpUi.sheet?.let { sheet ->
        com.muyeon.app.ui.jobposting.bump.PostingBumpSheet(sheet, onConfirm = bumpVm::confirm, onDismiss = bumpVm::dismiss, onRetryBalance = bumpVm::retryBalance)
    }
    com.muyeon.app.ui.points.shortage.PointShortageHost(shortage, stringResource(R.string.points_feature_bump))
    powerUi.sheet?.let { sheet ->
        com.muyeon.app.ui.jobposting.power.PowerStyleSheet(sheet, onStyle = powerVm::setStyle, onConfirm = powerVm::confirm, onDismiss = powerVm::dismiss, onRetryBalance = powerVm::retryBalance)
    }
    com.muyeon.app.ui.points.shortage.PointShortageHost(powerShortage, stringResource(R.string.power_feature_label))

    if (filterSheet) {
        com.muyeon.app.ui.common.ListFilterSheet(
            listFilter, onApply = { listFilter = it; filterSheet = false }, onDismiss = { filterSheet = false },
        )
    }

    actions.Dialogs()
    purgeTarget?.let { target ->
        QuoteDialog(
            "삭제",
            "이 공고를 삭제할까요?\n삭제하면 다시 복원할 수 없어요.",
            "삭제",
            onConfirm = {
                purgeTarget = null
                scope.launch {
                    api.purge(target.kind, target.id)
                        .onSuccess { toast = "공고를 삭제했어요." }
                        .onFailure { toast = it.message ?: "삭제하지 못했어요." }
                    load()
                }
            },
            onDismiss = { purgeTarget = null },
        )
    }
    toast?.let { msg ->
        QuoteDialog("알림", msg, "확인", onConfirm = { toast = null }, onDismiss = { toast = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArchivedPostingRow(posting: MyPosting, onRestore: () -> Unit, onPurge: () -> Unit) {
    val swipeState = rememberSwipeToDismissBoxState(
        confirmValueChange = { it != SwipeToDismissBoxValue.StartToEnd },
    )
    SwipeToDismissBox(
        state = swipeState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).background(MuyeonColors.danger)
                    .clickable(onClick = onPurge).padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(
                    "삭제",
                    fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    color = Color.White,
                )
            }
        },
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp, MuyeonColors.border, RoundedCornerShape(12.dp))
                .background(MuyeonColors.surface).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    posting.title ?: "(제목 없음)",
                    fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                    lineHeight = 17.sp, color = MuyeonColors.textHead,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${JobPostingOptions.kindLabel[posting.kind] ?: posting.kind} · 삭제 전 상태로 되돌아갑니다",
                    fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 16.sp,
                    color = MuyeonColors.textSub,
                )
            }
            Text(
                "복원",
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                lineHeight = 16.sp, color = MuyeonColors.primary,
                modifier = Modifier.clickable(onClick = onRestore).padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun PostingCard(
    p: MyPosting,
    onClick: () -> Unit,
    onApplicants: () -> Unit,
    onView: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onStatus: (String) -> Unit,
    onBump: () -> Unit = {},
    /** ★ 12-18 파워 — true = 다시 올리기 300P, false = 스타일 바꾸기(무료). */
    onPower: (Boolean) -> Unit = {},
) {
    var menuOpen by remember { mutableStateOf(false) }
    // ★ 2026-12-17 끌어올린 공고(24시간) — 카드 테두리도 공개 목록과 같은 주황(OR300).
    val highlighted = p.reject == null && p.bump?.highlightLeftMs() != null
    Column(
        // 10-27 테두리 카드 → 회색 바탕 위 흰 카드.
        Modifier.fillMaxWidth().testTag("posting.${p.uid}").clip(com.muyeon.app.ui.common.MuyeonList.cardShape)
            .bumpedBorder(highlighted, com.muyeon.app.ui.common.MuyeonList.cardShape) { muyeonCardBorder() }
            .background(MuyeonColors.surface)
            .clickable(onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                JobPostingOptions.kindLabel[p.kind] ?: p.kind,
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, lineHeight = 12.sp,
                color = MuyeonColors.primary,
                modifier = Modifier.clip(RoundedCornerShape(50))
                    .background(MuyeonColors.primary.copy(alpha = 0.12f)).padding(horizontal = 6.dp, vertical = 2.dp),
            )
            Text(
                if (p.pendingVerification) JobPostingOptions.PENDING_LABEL else JobPostingOptions.statusLabel(p.status),
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, lineHeight = 12.sp,
                // ★ 12-17 채용중 = 주황 톤온톤(OR100 바탕 · OR800 글자) — 초록 금지.
                color = if (p.status == "OPEN" && !p.pendingVerification) com.muyeon.app.ui.common.MuyeonTone.OR800 else MuyeonColors.secondary,
                modifier = Modifier.testTag("posting.status.${p.kind}-${p.id}").clip(RoundedCornerShape(50))
                    .background(if (p.status == "OPEN" && !p.pendingVerification) com.muyeon.app.ui.common.MuyeonTone.OR100 else Color(0xFFF2F2F7))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
            p.dday?.let { d ->
                Text(
                    if (d < 0) "마감 지남" else if (d == 0) "오늘 마감" else "D-$d",
                    fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp,
                    lineHeight = 12.sp, color = MuyeonColors.orange,
                )
            }
            Spacer(Modifier.weight(1f))
            Box {
                Icon(
                    Icons.Filled.MoreVert, "더보기", tint = MuyeonColors.chevron,
                    modifier = Modifier.size(30.dp).clickable { menuOpen = true }.padding(7.dp),
                )
                // 순서 고정(iOS actionSheet 와 동일): 공고 보기 → 수정 → 보류/다시 열기 → 복사 → 삭제 → 마감하기.
                //  ★ 삭제가 여기 없어서 종전엔 '공고 보기'로 상세까지 들어가야 지울 수 있었다.
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    val menu = buildList<Pair<String, () -> Unit>> {
                        add("공고 보기" to onView)
                        // ★ 11-10 공연(CASTING)도 수정(등록 흐름 수정 모드 CastingEditFlow).
                        // 인증 대기 공고는 승인 전이라 수정·보류·복사·마감이 의미 없다 → 보기·삭제만.
                        val pending = p.pendingVerification
                        if (!pending) add("수정" to onEdit)
                        if (!pending) {
                            if (p.status == "OPEN") add("보류" to { onStatus("HOLD") })
                            else add("다시 열기" to { onStatus("OPEN") })
                            add("복사" to onDuplicate)
                        }
                        add("삭제" to onDelete)
                        if (p.status == "OPEN" && !pending) add("마감하기" to { onStatus("CLOSED") })
                    }
                    menu.forEach { (label, action) ->
                        DropdownMenuItem(
                            text = { Text(label, fontFamily = customFontFamily, fontSize = 14.sp) },
                            onClick = { menuOpen = false; action() },
                        )
                    }
                }
            }
        }
        Text(
            p.title ?: "(제목 없음)",
            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp,
            lineHeight = 18.sp, color = MuyeonColors.textHead,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(
            listOfNotNull(p.region, p.subLine.ifEmpty { null }).joinToString(" · "),
            fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 15.sp,
            color = MuyeonColors.textSub, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "지원자 ${p.applicants ?: 0}",
                fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp,
                lineHeight = 15.sp, color = MuyeonColors.primary,
                modifier = Modifier.clickable(onClick = onApplicants),
            )
            Text(
                "조회 ${p.views ?: 0}",
                fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 15.sp, color = MuyeonColors.secondary,
            )
        }
        // ★ 2026-12-17 반려됨(검수) 또는 끌어올리기 줄 — 스위치 꺼짐이면 둘 다 없다.
        val reject = p.reject
        val bump = p.bump
        if (reject != null) PostingRejectLine(reject, p.uid)
        else if (bump != null && p.status == "OPEN" && !p.pendingVerification) PostingBumpLine(bump, p.uid, onBump)
        // ★ 2026-12-18 파워 공고 줄(채용만 · 반려 · 인증 대기 아님).
        val power = p.power
        if (power != null && reject == null && !p.pendingVerification) {
            com.muyeon.app.ui.jobposting.power.PostingPowerLine(power, p.uid, onChangeStyle = { onPower(false) }, onRepost = { onPower(true) })
        }
    }
}

@Composable
internal fun JobField(
    label: String,
    value: String,
    placeholder: String = "",
    required: Boolean = false,
    // 모집 인원처럼 숫자만 받는 칸 — 기본은 일반 키보드.
    keyboard: KeyboardType = KeyboardType.Text,
    onChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = MuyeonColors.textHead)
            if (required) Text("*", fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MuyeonColors.primary)
        }
        OutlinedTextField(
            value = value,
            onValueChange = { if (keyboard == KeyboardType.Number) onChange(it.filter { c -> c.isDigit() }) else onChange(it) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            placeholder = { if (placeholder.isNotEmpty()) Text(placeholder, fontFamily = customFontFamily, fontSize = 14.sp) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun JobChips(
    label: String,
    options: List<Pair<String, String>>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = MuyeonColors.textHead)
        options.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { (v, l) ->
                    val on = selected.contains(v)
                    Text(
                        l,
                        fontFamily = customFontFamily,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp, lineHeight = 15.sp, maxLines = 1, textAlign = TextAlign.Center,
                        color = if (on) Color.White else MuyeonColors.textSub,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(50))
                            .background(if (on) MuyeonColors.primary else Color(0xFFF2F2F7))
                            .clickable { onToggle(v) }.padding(vertical = 8.dp, horizontal = 2.dp),
                    )
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** 예/아니오 2칩 — 웹 YESNO BaseSelector 와 같은 의미. 미선택(null) = 조건 없음. */
@Composable
internal fun JobYesNo(label: String, value: Boolean?, onPick: (Boolean?) -> Unit) {
    JobChips(
        label = label,
        options = listOf("Y" to "예", "N" to "아니오"),
        selected = when (value) { true -> setOf("Y"); false -> setOf("N"); null -> emptySet() },
    ) { v ->
        val want = v == "Y"
        onPick(if (value == want) null else want)   // 같은 걸 다시 누르면 해제
    }
}

/**
 * 시작~종료 시간 — 시·분을 따로 고른다(분 5분 단위). value = "HH:MM ~ HH:MM".
 *  ⚠️ 레슨 개설에는 쓰지 않는다. 레슨은 30분 격자로 예약 회차를 만들어 5분 단위와 맞지 않는다.
 */
@Composable
internal fun JobTimeRange(label: String, value: String, onChange: (String) -> Unit) {
    val hours = remember { (0..23).map { "%02d".format(it) } }
    val minutes = remember { (0..55 step 5).map { "%02d".format(it) } }
    val parts = value.split("~").map { it.trim() }
    fun at(i: Int): String {
        val t = parts.getOrNull(i).orEmpty()
        return if (Regex("^\\d{2}:\\d{2}$").matches(t)) t else ""
    }
    val start = at(0)
    val end = at(1)
    // 시만 고르고 분을 안 고른 상태에서도 값이 남도록 분 기본값은 "00".
    fun join(h: String, m: String) = if (h.isEmpty()) "" else "$h:${m.ifEmpty { "00" }}"
    fun emit(s: String, e: String) = onChange(if (s.isEmpty() && e.isEmpty()) "" else "$s ~ $e".trim())

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = MuyeonColors.textHead)
        listOf("시작" to start, "종료" to end).forEach { (cap, t) ->
            val h = t.take(2)
            val m = if (t.length >= 5) t.takeLast(2) else ""
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(cap, fontFamily = customFontFamily, fontSize = 13.sp, color = MuyeonColors.textSub,
                    modifier = Modifier.width(30.dp))
                JobTimeMenu(h.ifEmpty { "시" }, hours) { v ->
                    if (cap == "시작") emit(join(v, m), end) else emit(start, join(v, m))
                }
                Text(":", fontFamily = customFontFamily, fontSize = 13.sp, color = MuyeonColors.textSub)
                JobTimeMenu(m.ifEmpty { "분" }, minutes) { v ->
                    val hh = h.ifEmpty { "00" }
                    if (cap == "시작") emit(join(hh, v), end) else emit(start, join(hh, v))
                }
            }
        }
    }
}

@Composable
private fun JobTimeMenu(title: String, options: List<String>, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Text(
            title,
            fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp,
            color = MuyeonColors.textHead,
            modifier = Modifier.clip(RoundedCornerShape(10.dp))
                .background(Color(0xFFF2F2F7)).clickable { open = true }
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { o ->
                DropdownMenuItem(
                    text = { Text(o, fontFamily = customFontFamily, fontSize = 14.sp) },
                    onClick = { open = false; onPick(o) },
                )
            }
        }
    }
}

@Composable
internal fun JobButton(
    text: String, filled: Boolean, enabled: Boolean, modifier: Modifier = Modifier,
    /** ★ 12-17 위저드 [이전] — 레슨 쓰기 · iOS 와 같은 따뜻한 회색. */
    back: Boolean = false,
    onClick: () -> Unit,
) {
    Text(
        text,
        fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 19.sp,
        color = when { filled -> Color.White; back -> MuyeonColors.textHead; else -> MuyeonColors.primary }, textAlign = TextAlign.Center,
        modifier = modifier.clip(RoundedCornerShape(12.dp))
            .background(when { filled -> MuyeonColors.primary; back -> WIZARD_BACK_GREY; else -> MuyeonColors.primary.copy(alpha = 0.08f) })
            .clickable(enabled = enabled, onClick = onClick).padding(vertical = 16.dp),
    )
}

/** 위저드 [이전] 바탕 — 따뜻한 회색(레슨 쓰기와 같음). */
internal val WIZARD_BACK_GREY = Color(0xFFF3ECE6)

/** 웹 `openMyJobPostings` 브릿지 진입점. 결과: JOB_POSTINGS. */
class JobPostingActivity : com.muyeon.app.result.ResultActivity() {

    override val defaultResultKeys = setOf(com.muyeon.app.result.ResultKeys.JOB_POSTINGS)

    companion object {
        private const val EXTRA_ROUTE = "route"
        private const val EXTRA_ID = "id"

        fun listIntent(context: Context) = intent(context, "list")
        // ★ 2026-11-10 레슨 요청에서 온 미리 채우기 번호(?prefill=) — 새 공고일 때만.
        private const val EXTRA_PREFILL = "prefill"
        fun formIntent(context: Context, jobId: Int?, prefillId: String? = null) =
            intent(context, "form").putExtra(EXTRA_ID, jobId ?: 0).putExtra(EXTRA_PREFILL, prefillId.orEmpty())

        fun startList(context: Context) = context.launchScreen(listIntent(context))
        fun startForm(context: Context, jobId: Int?, prefillId: String? = null) =
            context.launchScreen(formIntent(context, jobId, prefillId))

        private fun intent(context: Context, route: String) =
            Intent(context, JobPostingActivity::class.java).putExtra(EXTRA_ROUTE, route)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val route = intent.getStringExtra(EXTRA_ROUTE) ?: "list"
        val id = intent.getIntExtra(EXTRA_ID, 0)
        val prefillId = intent.getStringExtra(EXTRA_PREFILL)?.ifBlank { null }?.takeIf { id == 0 }

        setEdgeContent {
            val nav = rememberNavController()
            com.muyeon.app.analytics.TrackNavigation("JobPosting", nav)
            val api = remember { JobPostingApi(TokenManager.getAccessToken(this)) }

            fun back() { if (!nav.popBackStack()) finish() }

            // 공고 한도(멤버) → 내 공고 관리. 목록에서 들어왔으면 그 목록으로 돌아가고,
            //  웹에서 폼으로 바로 들어왔으면(startForm) 폼을 걷어내고 목록을 띄운다(같은 Activity 의 list 라우트).
            fun openMyPostings() {
                if (!nav.popBackStack("list", inclusive = false)) {
                    nav.navigate("list") { popUpTo(nav.graph.id) { inclusive = true } }
                }
            }
            fun openMembership() = com.muyeon.app.ui.membership.MembershipActivity.start(this@JobPostingActivity)

            // 목록 → 상세로 넘길 카드(preview·지원/조회 수). 상세는 이걸로 먼저 그리고 서버로 갱신한다.
            val postingCache = remember { HashMap<String, MyPosting>() }

            // 공고가 바뀌면 웹(공고 목록)도 다시 읽게 — 기본 키와 같지만 '바뀌었다'를 명시해 둔다.
            fun changed() = addResultKeys(com.muyeon.app.result.ResultKeys.JOB_POSTINGS)

            // 수정 — 채용은 네이티브 위저드, 대타는 대타 입력 폼(수정 모드), 공연은 등록 흐름 수정 모드(CastingEditFlow).
            fun openEdit(kind: String, pid: Int) {
                when (kind) {
                    "JOB" -> nav.navigate("form/$pid")
                    // ★ 2026-11-08 묶음 3 — 대타는 대타 입력 폼 수정 모드(웹 /subs/:id/edit 대신 — 저장하면 이 목록·상세로 돌아온다).
                    "SUB" -> nav.navigate("subEdit/$pid")
                    "CASTING" -> nav.navigate("castingEdit/$pid")
                }
            }

            // 받은 지원자 — 목록은 웹(이력서 열람은 네이티브). 공고 하나로 걸러 연다(웹 SubDetail 과 같은 쿼리).
            fun openApplicants(kind: String, pid: Int) =
                com.muyeon.app.webview.NativeWebRoute.openWebAndFinish(
                    this@JobPostingActivity, "/receivedApplications?kind=$kind&postingId=$pid",
                )

            // 공연팀은 채용 공고와 공연(캐스팅) 공고를 둘 다 올린다(웹 job.create·casting.create) → 고르게 한다.
            var teamChoice by remember { mutableStateOf(false) }
            fun openCreate() {
                // ★ 2026-11-16 필요 유형표 — 채용 공고와 공연 공고를 둘 다 쓸 수 있는 유형이면 고르게 한다.
                val t = com.muyeon.app.webview.ActiveRole.current(this@JobPostingActivity)
                if (com.muyeon.domain.model.member.FeatureRoles.allows(com.muyeon.domain.model.member.TypeFeature.JOB_CREATE, t) &&
                    com.muyeon.domain.model.member.FeatureRoles.allows(com.muyeon.domain.model.member.TypeFeature.CASTING_CREATE, t)) teamChoice = true
                else nav.navigate("form/0")
            }
            if (teamChoice) {
                com.muyeon.app.ui.common.MuyeonDialog(
                    title = "등록할 공고를 선택해 주세요",
                    actions = listOf(
                        com.muyeon.app.ui.common.MuyeonDialogAction("공연 공고 등록", com.muyeon.app.ui.common.MuyeonDialogKind.PRIMARY) { teamChoice = false; nav.navigate("castingForm") },
                        com.muyeon.app.ui.common.MuyeonDialogAction("채용 공고 등록", com.muyeon.app.ui.common.MuyeonDialogKind.CANCEL) { teamChoice = false; nav.navigate("form/0") },
                        com.muyeon.app.ui.common.MuyeonDialogAction("취소", com.muyeon.app.ui.common.MuyeonDialogKind.CANCEL) { teamChoice = false },
                    ),
                    onDismiss = { teamChoice = false },
                )
            }

            NavHost(nav, startDestination = route, popEnterTransition = com.muyeon.app.ui.common.nav.MuyeonNav.popEnter, popExitTransition = com.muyeon.app.ui.common.nav.MuyeonNav.popExit) {
                composable("list") {
                    MyPostingsScreen(
                        api = api,
                        onClose = { finish() },
                        onEdit = { kind, pid -> openEdit(kind, pid) },
                        onCreate = { openCreate() },
                        onApplicants = { kind, pid -> openApplicants(kind, pid) },
                        // ★ 2026-10-04 공고 보기 = 네이티브 상세(종전엔 웹 상세로 나가며 이 화면을 닫았다).
                        onView = { p ->
                            postingCache[p.uid] = p
                            nav.navigate("detail/${p.kind}/${p.id}")
                        },
                        onChanged = { changed() },
                    )
                }
                composable("detail/{kind}/{id}") { e ->
                    val kind = e.arguments?.getString("kind") ?: "JOB"
                    val pid = e.arguments?.getString("id")?.toIntOrNull() ?: 0
                    PostingDetailScreen(
                        api = api, kind = kind, id = pid,
                        initial = postingCache["$kind-$pid"],
                        onBack = { back() },
                        onEdit = { k, i -> openEdit(k, i) },
                        onApplicants = { k, i -> openApplicants(k, i) },
                        onOpenMembership = { openMembership() },
                        onChanged = { changed() },
                    )
                }
                // 공연 공고 등록(네이티브) — 캐스팅·무대와 같은 화면(ui/castingstage/create).
                // ★ 2026-11-08 묶음 3 — 대타공고 수정(셸의 대타 입력 폼과 같은 화면).
                composable("subEdit/{id}") { e ->
                    val sid = e.arguments?.getString("id")?.toLongOrNull() ?: 0L
                    com.muyeon.app.ui.subwizard.SubWizardScreen(editId = sid, onClose = { back() }, onCreated = { changed(); back() })
                }
                composable("castingEdit/{id}") { e ->
                    val cid = e.arguments?.getString("id")?.toIntOrNull() ?: 0
                    val castingApi = remember { com.muyeon.app.ui.castingstage.data.CastingStageApi(api.token) }
                    com.muyeon.app.ui.castingstage.create.CastingEditFlow(
                        api = castingApi, castingId = cid,
                        onClose = { back() },
                        onSaved = { com.muyeon.app.ui.castingstage.CastingStageSession.reloadKey++; changed(); back() },
                    )
                }
                composable("castingForm") {
                    val castingApi = remember { com.muyeon.app.ui.castingstage.data.CastingStageApi(api.token) }
                    com.muyeon.app.ui.castingstage.create.CastingCreateScreen(
                        api = castingApi,
                        onClose = { back() },
                        onCreated = { changed(); back() },
                        onOpenMembership = { openMembership() },
                        onOpenMyPostings = { back() },
                    )
                }
                composable("form") {
                    JobPostingWizardScreen(
                        api, id.takeIf { it > 0 }, onClose = { back() }, onSaved = { back() },
                        prefillId = prefillId,
                        onOpenMembership = { openMembership() },
                        onOpenMyPostings = { openMyPostings() },
                    )
                }
                composable("form/{id}") { e ->
                    val jid = e.arguments?.getString("id")?.toIntOrNull()?.takeIf { it > 0 }
                    JobPostingWizardScreen(
                        api, jid, onClose = { back() }, onSaved = { back() },
                        onOpenMembership = { openMembership() },
                        onOpenMyPostings = { openMyPostings() },
                    )
                }
            }
        }
    }
}
