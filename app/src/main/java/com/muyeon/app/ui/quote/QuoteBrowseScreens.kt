package com.muyeon.app.ui.quote

import com.muyeon.app.ui.common.rememberMuyeonSheetState

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.muyeon.app.ui.lesson.LessonRefundPolicyRepo
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.components.EmptyView

/**
 * 견적 모아보기(강사) — iOS `QuoteBrowseView.swift` 1:1.
 *  일반 회원들이 올린 견적요청을 그리드로 탐색하고, 탭하면 덱 스와이프 카드로 넘겨보며 바로 견적을 보낸다.
 *   - 목록: GET /quotes/available (서버 카테고리 필터+페이징, 이미 응답한 요청 제외)
 *   - 필터: 장르(서버) + 지역 시도(클라이언트, 로딩된 목록 기준)
 *   - 카드: 문진 Q/A 데이터 중심 레이아웃(흰 카드 + 카테고리 헤더 + 답변 리스트 + 첨부 썸네일)
 */

/** 견적 모아보기 상태 — iOS QuoteBrowseVM 1:1. */
class QuoteBrowseState(private val api: QuoteApi) {
    var items by mutableStateOf<List<QuoteFull>>(emptyList())
    var isLoading by mutableStateOf(true)
    var hasMore by mutableStateOf(false)
    var categoryId by mutableStateOf("")     // "" = 전체(서버 필터)
    var regionSido by mutableStateOf("")     // "" = 전체(클라 필터)
    var needsGenre by mutableStateOf(false)
    var myCats by mutableStateOf<List<String>>(emptyList())
    var toast by mutableStateOf<String?>(null)
    var newIds by mutableStateOf(setOf<Int>())   // 서버 판정 신규(N) — 계정 기준(기기 무관)
    // 견적 수신 조건(레슨 설정) — 기본 적용, 배너에서 임시 해제 가능.
    var applyPrefs by mutableStateOf(true)
    var prefsApplied by mutableStateOf(false)
    var prefsSummary by mutableStateOf<List<String>>(emptyList())
    var prefsFilteredOut by mutableStateOf(0)
    var hasPrefs by mutableStateOf(false)
    private var page = 0
    private var loadingMore = false

    fun isNew(quote: QuoteFull) = newIds.contains(quote.id)

    /** 지역 시도 필터 적용 목록(그리드·덱 공용). */
    val filtered: List<QuoteFull>
        get() = if (regionSido.isEmpty()) items else items.filter { (it.region ?: "").contains(regionSido) }

    /** 로딩된 목록에서 시도 칩 후보 추출(등장 순서 유지). */
    val sidoOptions: List<String>
        get() {
            val seen = mutableListOf<String>()
            items.forEach { q ->
                (q.region ?: "").split(",").forEach { part ->
                    val sido = part.trim().split(" ").firstOrNull().orEmpty()
                    if (sido.isNotEmpty() && !seen.contains(sido)) seen.add(sido)
                }
            }
            return seen
        }

    suspend fun load(reset: Boolean = true) {
        if (reset) { isLoading = true; page = 0 }
        api.getAvailableQuotes(categoryId.ifEmpty { null }, page, applyPrefs).onSuccess { res ->
            items = if (page == 0) res.items else items + res.items
            hasMore = res.hasMore ?: false
            needsGenre = res.needsGenre ?: false
            res.myCategoryIds?.let { myCats = it }
            if (page == 0) attachmentRole = api.myAttachmentType()
            prefsApplied = res.prefsApplied ?: false
            prefsSummary = res.prefsSummary ?: emptyList()
            prefsFilteredOut = res.prefsFilteredOut ?: 0
            hasPrefs = res.hasPrefs ?: false
            val pageNew = (res.newIds ?: emptyList()).toSet()
            newIds = if (page == 0) pageNew else newIds + pageNew
        }.onFailure {
            // 서버 거절 사유(무용수 유형 403 등)는 그대로 노출 — 네트워크 오류는 기존대로 조용히.
            (it as? ApiMessageException)?.message?.let { m -> toast = m }
        }
        isLoading = false
    }

    suspend fun loadMore() {
        if (!hasMore || loadingMore) return
        loadingMore = true
        page += 1
        load(reset = false)
        loadingMore = false
    }

    /** 카드 열람 → N 즉시 제거(낙관) + 서버 기록(fire-and-forget, 계정 영속). */
    suspend fun markSeen(id: Int) {
        if (!newIds.contains(id)) return
        newIds = newIds - id
        api.markQuoteBrowseSeen(id)
    }

    suspend fun endVisit() { api.endQuoteBrowseVisit() }

    /** 첨부할 내 프로필 종류(TEACHER|ACADEMY) — 시트 문구·발송 payload 공통. */
    var attachmentRole by mutableStateOf("TEACHER")

    /** 발송 성공 통지 — 같은 화면의 다른 탭(상담)이 다시 읽게 한다(QuoteBrowseScreen 이 채운다). */
    var onResponded: () -> Unit = {}

    /** 견적 발송 — 성공 시 목록에서 제거(available 은 응답한 요청을 제외하므로 정합). */
    suspend fun respond(
        quoteId: Int,
        price: com.muyeon.app.ui.quote.price.QuotePriceInput,
        depositAmount: Int?,
        message: String,
        attachmentType: String,
        terms: com.muyeon.app.ui.quote.respond.QuoteLessonTermsInput? = null,
        /** 화면이 직접 처리한 실패(프로필 안내창)면 true — 토스트를 띄우지 않는다. */
        handled: (Throwable) -> Boolean = { false },
    ): Boolean {
        var ok = false
        val guest = items.firstOrNull { it.id == quoteId }?.guestRequest == true
        api.sendQuoteResponse(quoteId, price, depositAmount, message, attachmentType, terms)
            .onSuccess {
                items = items.filterNot { it.id == quoteId }
                // 비회원 요청은 보낼 때 채팅방이 없다 — 카카오톡 알림 안내(웹과 같은 문구).
                toast = if (guest) GUEST_QUOTE_SENT_TOAST else "견적을 보냈어요. 고객이 확인하면 알림으로 알려드릴게요."
                ok = true
                onResponded()
            }
            .onFailure { if (!handled(it)) toast = it.message?.ifEmpty { null } ?: "견적을 보내지 못했어요. 잠시 후 다시 시도해 주세요." }
        return ok
    }
}

/** 비회원 요청 — 웹과 같은 문구. 태그·시트 안내·발송 후 안내. */
internal const val GUEST_REQUEST_TAG = "비회원 요청"
internal const val GUEST_QUOTE_SENT_TOAST = "고객에게 카카오톡으로 견적 도착을 알렸어요."

/** 안내가 긴 토스트(비회원 발송 안내)는 조금 더 오래 띄운다. */
internal fun quoteToastMillis(text: String): Long = if (text == GUEST_QUOTE_SENT_TOAST) 3500L else 1800L

/** 견적 카테고리 칩(웹 QUOTE_CATEGORIES 8종 — 취미무용은 위저드에서 제거됨). */
// iOS 그림자 — 덱 카드 .shadow(0.1, r12, y6). (그리드 셀은 2026-11-06 부터 테두리)
private val deckInk = Color.Black.copy(alpha = 0.10f)

/** 칩 줄의 [필터] 칩 id — 장르 id("", "ballet" …)와 겹치지 않는 값. */
private const val FILTER_CHIP_ID = "__filter"

private val BROWSE_CATEGORIES: List<Pair<String, String>> = listOf(
    "" to "전체", "ballet" to "발레", "barre" to "바레", "korean" to "한국무용",
    "modern" to "현대무용", "practical" to "실용무용", "balletfit" to "발레핏", "pilates" to "필라테스", "musical" to "뮤지컬",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuoteBrowseScreen(
    api: QuoteApi,
    onClose: () -> Unit,
    onGoGenreSettings: (() -> Unit)? = null,
    onGoLessonSettings: (() -> Unit)? = null,
    /** 「개인레슨 관리」 탭 안에서 쓰일 때 true — 자체 상단바를 걷어낸다.
     *  방문 종료(N 배지 기준시각)도 컨테이너가 화면을 닫을 때 한 번만 기록한다 —
     *  탭을 오갈 때마다 기록하면 보지도 않은 요청의 N 이 사라진다(iOS 에서 실제로 났던 문제). */
    embedded: Boolean = false,
    /** 값이 바뀌면 다시 읽는다 — 레슨 설정(견적 수신 조건)에서 돌아오면 부모가 올린다. */
    reloadSignal: Int = 0,
    /** 제안 발송 성공 — 개인레슨 관리의 상담 탭이 다시 읽도록 부모에게 알린다. */
    onResponded: () -> Unit = {},
) {
    val state = remember { QuoteBrowseState(api) }
    var deckIndex by remember { mutableStateOf<Int?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val respondedCallback by rememberUpdatedState(onResponded)
    SideEffect { state.onResponded = { respondedCallback() } }

    // 최초 + 부모 신호(수신 조건 변경)마다.
    LaunchedEffect(reloadSignal) { state.load() }

    // 토스트 1.8초 자동 소멸(iOS showToast)
    LaunchedEffect(state.toast) { state.toast?.let { delay(quoteToastMillis(it)); state.toast = null } }

    val gate = com.muyeon.app.ui.quote.gate.rememberQuoteProfileGate()
    BrowseRespondHost(state, gate, onLastSent = { deckIndex = null })

    val deck = deckIndex
    if (deck != null) {
        QuoteDeckScreen(
            state = state,
            gate = gate,
            initialIndex = deck,
            onClose = { gate.cancelCheck(); deckIndex = null },
        )
        return
    }

    Box(Modifier.fillMaxSize().background(com.muyeon.app.ui.common.MuyeonList.pageBg)) {
        Column(Modifier.fillMaxSize()) {
            // 뒤로 = 화면 이탈 → 서버에 방문 종료 기록(다음 방문의 N 기준 시각). iOS onDisappear 대응.
            if (!embedded) {
                QuoteNavBar(title = "수강생 찾기", onBack = { scope.launch { state.endVisit() }; onClose() })
            }
            PrefsBanner(state, onGoLessonSettings) { scope.launch { state.load() } }
            FilterChips(state) { scope.launch { state.load() } }

            when {
                state.isLoading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    CircularProgressIndicator(color = MuyeonColors.primary)
                }
                state.needsGenre -> NeedsGenre(onGoGenreSettings)
                state.filtered.isEmpty() -> EmptyView(stringResource(R.string.quote_browse_empty), content = stringResource(R.string.quote_browse_empty_desc))
                else -> PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = { scope.launch { refreshing = true; state.load(); refreshing = false } },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(state.filtered, key = { it.id }) { quote ->
                            GridCell(
                                quote = quote,
                                isNew = state.isNew(quote),
                                onClick = {
                                    scope.launch { state.markSeen(quote.id) }
                                    deckIndex = state.filtered.indexOfFirst { it.id == quote.id }.coerceAtLeast(0)
                                },
                            )
                            // 마지막 항목 노출 시 다음 페이지
                            if (quote.id == state.filtered.lastOrNull()?.id) {
                                LaunchedEffect(quote.id) { state.loadMore() }
                            }
                        }
                    }
                }
            }
        }
        state.toast?.let { BrowseToast(it, Modifier.align(Alignment.BottomCenter)) }
    }
}

/** 견적 수신 조건 배너 — 적용중/해제 상태 + [해제]·[내 조건 적용] 토글 + [조건 수정]. */
@Composable
private fun PrefsBanner(state: QuoteBrowseState, onGoLessonSettings: (() -> Unit)?, onReload: () -> Unit) {
    if (!(state.hasPrefs || state.prefsApplied || !state.applyPrefs)) return

    val detail = if (state.prefsApplied) {
        val cond = if (state.prefsSummary.isEmpty()) "설정한 조건" else state.prefsSummary.joinToString(" · ")
        if (state.prefsFilteredOut > 0) "$cond · 이번 목록에서 ${state.prefsFilteredOut}건 숨김" else cond
    } else "레슨 설정의 수신 조건을 잠시 끄고 모든 견적을 보고 있어요"

    Row(
        Modifier.fillMaxWidth().background(MuyeonColors.surface).padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.FilterList, null,
            tint = if (state.prefsApplied) MuyeonColors.primary else MuyeonColors.secondary,
            modifier = Modifier.size(15.dp),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                if (state.prefsApplied) "내 수신 조건 적용중" else "전체 견적 보는 중",
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                lineHeight = 16.sp, color = MuyeonColors.textHead,
            )
            Text(
                detail,
                fontFamily = customFontFamily, fontWeight = FontWeight.Normal, fontSize = 11.sp,
                lineHeight = 13.sp, color = MuyeonColors.textSub,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (onGoLessonSettings != null) {
            Text(
                "조건 수정",
                fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp,
                lineHeight = 14.sp, color = MuyeonColors.secondary,
                modifier = Modifier.clickable { onGoLessonSettings() },
            )
        }
        Text(
            if (state.prefsApplied) "해제" else "내 조건 적용",
            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp,
            lineHeight = 14.sp, color = Color.White,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(MuyeonColors.primary)
                .clickable { state.applyPrefs = !state.applyPrefs; onReload() }
                .padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

/** 필터 — 1줄: 장르(서버) / 2줄: 지역 시도(클라, 목록에서 추출). */
@Composable
private fun FilterChips(state: QuoteBrowseState, onReload: () -> Unit) {
    // ⚠️ 가로 스크롤을 쓰지 않는다.
    //  이 화면은 「개인레슨 관리」의 좌우 스와이프 페이저 안에서 열린다. 가로로 페이징되는
    //  컨테이너 안에 가로 스크롤 면을 두면 같은 축의 제스처가 겹친다 — 칩 줄에서 밀면 탭이
    //  넘어가거나 거꾸로 그 영역에서 탭 전환이 먹히지 않는다.
    //
    //  그래서 장르 9종·지역 전부를 늘어놓지 않는다. 강사가 실제로 오가는 건 자기 전공 한두 개라
    //  [전체] + 내 전공 2개 + [필터] 면 한 줄에 들어간다. 나머지 장르와 지역은 시트가 맡는다
    //  (지금 고른 값은 항상 칩으로 보인다 — 무엇으로 걸러진 목록인지 알 수 있어야 한다).
    var sheetOpen by remember { mutableStateOf(false) }

    val shown = remember(state.myCats, state.categoryId) {
        val all = BROWSE_CATEGORIES.firstOrNull { it.first.isEmpty() } ?: ("" to "전체")
        val mine = BROWSE_CATEGORIES
            .filter { it.first.isNotEmpty() && state.myCats.contains(it.first) }
            .take(2)
            .toMutableList()
        val current = BROWSE_CATEGORIES.firstOrNull { it.first == state.categoryId }
        if (state.categoryId.isNotEmpty() && current != null && mine.none { it.first == current.first }) {
            mine.add(current)
        }
        listOf(all) + mine
    }

    // ★ 2026-11-06 개인레슨 관리 두 번째 칩 줄도 공용 캡슐 탭(작은 크기·고름=검정)으로 — 가로로 밀지 않는 한 줄(scrollable=false).
    //  [필터] 칩은 장르와 따로 '지역을 골랐을 때' 켜진다(isSelected). 누르면 시트만 연다.
    val filterId = FILTER_CHIP_ID
    com.muyeon.app.ui.common.MuyeonPillTabs(
        tabs = shown.map { (id, label) -> com.muyeon.app.ui.common.MuyeonPillTab(id, label) } +
            com.muyeon.app.ui.common.MuyeonPillTab(filterId, if (state.regionSido.isEmpty()) "필터" else state.regionSido),
        selected = state.categoryId,
        onSelect = { id ->
            if (id == filterId) sheetOpen = true
            else { state.categoryId = id; onReload() }
        },
        tagPrefix = "browse.chip",
        compact = true,
        scrollable = false,
        isSelected = { id -> if (id == filterId) state.regionSido.isNotEmpty() else id == state.categoryId },
    )

    if (sheetOpen) {
        QuoteBrowseFilterSheet(
            categoryId = state.categoryId,
            regionSido = state.regionSido,
            sidoOptions = state.sidoOptions,
            onDismiss = { sheetOpen = false },
        ) { category, region ->
            val categoryChanged = state.categoryId != category
            state.categoryId = category
            state.regionSido = region
            sheetOpen = false
            // 장르는 서버 쿼리, 지역은 클라 필터 — 장르가 바뀔 때만 다시 받는다.
            if (categoryChanged) onReload()
        }
    }
}

/** 장르 전체 + 지역 고르기. 자주 쓰지 않는 조건이라 한 줄 칩 대신 시트에 둔다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuoteBrowseFilterSheet(
    categoryId: String,
    regionSido: String,
    sidoOptions: List<String>,
    onDismiss: () -> Unit,
    onApply: (String, String) -> Unit,
) {
    val sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true)
    var draftCategory by remember { mutableStateOf(categoryId) }
    var draftRegion by remember { mutableStateOf(regionSido) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = Color.White) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                "필터",
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold,
                fontSize = 18.sp, lineHeight = 22.sp, color = MuyeonColors.textHead,
            )

            FilterGroup("장르") {
                BROWSE_CATEGORIES.forEach { (id, label) ->
                    BrowseChip(label, draftCategory == id) { draftCategory = id }
                }
            }

            if (sidoOptions.isNotEmpty()) {
                FilterGroup("지역") {
                    BrowseChip("전체", draftRegion.isEmpty()) { draftRegion = "" }
                    sidoOptions.forEach { sido ->
                        BrowseChip(sido, draftRegion == sido) { draftRegion = sido }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "초기화",
                    fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp, color = MuyeonColors.textSub,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFF2F2F7))
                        .clickable { draftCategory = ""; draftRegion = "" }
                        .padding(vertical = 14.dp),
                    textAlign = TextAlign.Center,
                )
                Text(
                    "적용",
                    fontFamily = customFontFamily, fontWeight = FontWeight.Bold,
                    fontSize = 15.sp, color = Color.White,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                        .background(MuyeonColors.primary)
                        .clickable { onApply(draftCategory, draftRegion) }
                        .padding(vertical = 14.dp),
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun FilterGroup(title: String, content: @Composable FlowRowScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp, lineHeight = 16.sp, color = MuyeonColors.textSub,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            content = content,
        )
    }
}

@Composable
private fun BrowseChip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Text(
        text,
        fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp,
        lineHeight = 16.sp, color = if (selected) Color.White else MuyeonColors.textSub,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) MuyeonColors.primary else Color(0xFFF2F2F7))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
    )
}

@Composable
private fun NeedsGenre(onGo: (() -> Unit)?) {
    EmptyView(
        stringResource(R.string.quote_browse_needs_genre), content = stringResource(R.string.quote_browse_needs_genre_desc),
        buttonText = onGo?.let { stringResource(R.string.quote_browse_needs_genre_action) }, onButton = onGo,
    )
}

/** 그리드 셀 — 카테고리·시간 / 문진 첫 답 요약 / 지역 (+첨부 썸네일, N 배지). */
@Composable
private fun GridCell(quote: QuoteFull, isNew: Boolean, onClick: () -> Unit) {
    // ★ 2026-11-10 제목은 '첫 답' — 학원 요청의 학원명은 건너뛰고(아래 지역 줄 앞에 따로) 수업을 쓴다.
    val details = remember(quote) { QuoteQuestions.describe(quote, exclude = setOf(ACADEMY_NAME_QID)) }
    val photo = (quote.answers ?: emptyList()).flatMap { it.images ?: emptyList() }.firstOrNull()

    Box {
        Column(
            Modifier
                .fillMaxWidth()
                // ★ 2026-11-06 흰 바탕이 되어 그림자 대신 1dp #EAEAEA 테두리(목록 카드 공통).
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, MuyeonColors.border, RoundedCornerShape(14.dp))
                .background(MuyeonColors.surface)
                .clickable(onClick = onClick)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (photo != null) {
                AsyncImage(
                    QuoteUi.imageUrl(photo), null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(10.dp)),
                    placeholder = com.muyeon.app.ui.components.imageLoadingPainter(),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                QuotePill(QuoteUi.categoryLabel(quote.categoryId), MuyeonColors.primary, filled = true)
                if (quote.guestRequest) {
                    Spacer(Modifier.width(4.dp))
                    QuotePill(GUEST_REQUEST_TAG, MuyeonColors.textSub)
                }
                quote.requesterBadge?.let {
                    Spacer(Modifier.width(4.dp))
                    QuotePill(it, MuyeonColors.textSub)
                }
                Spacer(Modifier.weight(1f))
                Text(
                    QuoteUi.relativeTime(quote.createdAt),
                    fontFamily = customFontFamily, fontWeight = FontWeight.Normal, fontSize = 11.sp,
                    lineHeight = 13.sp, color = MuyeonColors.secondary,
                )
            }
            Text(
                details.firstOrNull()?.second ?: "레슨 견적요청",
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                lineHeight = 17.sp, color = MuyeonColors.textHead,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(quote.academyName, quote.region ?: "지역 미지정").joinToString(" · "),
                fontFamily = customFontFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp,
                lineHeight = 14.sp, color = MuyeonColors.textSub,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        // 신규(N) 배지 — 직전 방문 이후 올라온 미열람 견적.
        if (isNew) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp)
                    .clip(RoundedCornerShape(50)).background(Color.Red),
                contentAlignment = Alignment.Center,
            ) {
                Text("N", fontWeight = FontWeight.ExtraBold, fontSize = 10.sp, lineHeight = 12.sp, color = Color.White)
            }
        }
    }
}

@Composable
private fun BrowseToast(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp,
        lineHeight = 17.sp, color = Color.White, textAlign = TextAlign.Center,
        modifier = modifier
            .padding(bottom = 40.dp, start = 24.dp, end = 24.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.85f))
            .padding(horizontal = 20.dp, vertical = 13.dp),
    )
}

// MARK: - 덱 화면 (견적 카드 스와이프 + 견적 보내기)

@Composable
private fun QuoteDeckScreen(state: QuoteBrowseState, gate: com.muyeon.app.ui.quote.gate.QuoteProfileGate, initialIndex: Int, onClose: () -> Unit) {
    val list = state.filtered
    if (list.isEmpty()) { onClose(); return }

    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, list.lastIndex),
        pageCount = { list.size },
    )
    var confirmOutside by remember { mutableStateOf<QuoteFull?>(null) }
    val scope = rememberCoroutineScope()
    val current = list.getOrNull(pagerState.currentPage)

    LaunchedEffect(pagerState.currentPage) { current?.let { state.markSeen(it.id) } }
    LaunchedEffect(state.toast) { state.toast?.let { delay(quoteToastMillis(it)); state.toast = null } }

    Box(Modifier.fillMaxSize().background(com.muyeon.app.ui.common.MuyeonList.pageBg)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.Center) {
                Text(
                    "${minOf(pagerState.currentPage + 1, list.size)} / ${list.size}",
                    fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp,
                    lineHeight = 17.sp, color = MuyeonColors.textSub,
                )
                Box(
                    Modifier.align(Alignment.CenterStart).padding(start = 4.dp).size(44.dp).clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로", tint = MuyeonColors.textHead, modifier = Modifier.size(18.dp))
                }
            }

            DeckPager(items = list, state = pagerState, modifier = Modifier.weight(1f).padding(top = 12.dp)) { quote, _ ->
                QuoteRequestCard(quote)
            }

            Text(
                "제안 보내기",
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                lineHeight = 19.sp, color = Color.White, textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(if (gate.checking) Color.Gray.copy(alpha = 0.4f) else MuyeonColors.primary)
                    .clickable(enabled = current != null && !gate.checking) {
                        val q = current ?: return@clickable
                        // 전공 외 카테고리 요청이면 한 번 더 확인(전공/카테고리 없으면 판별 불가 → 바로 진행)
                        val cat = q.categoryId ?: ""
                        if (state.myCats.isNotEmpty() && cat.isNotEmpty() && !state.myCats.contains(cat)) {
                            confirmOutside = q
                        } else {
                            scope.launch { gate.request(q) }
                        }
                    }
                    .padding(vertical = 15.dp),
            )
        }
        state.toast?.let { BrowseToast(it, Modifier.align(Alignment.BottomCenter)) }
    }

    confirmOutside?.let { quote ->
        QuoteDialog(
            title = "전공 외 요청이에요",
            message = "${QuoteUi.categoryLabel(quote.categoryId)} 요청이에요. 등록된 전공과 달라요.\n그래도 견적을 보낼까요?",
            confirmText = "제안 보내기",
            onConfirm = { confirmOutside = null; scope.launch { gate.request(quote) } },
            onDismiss = { confirmOutside = null },
        )
    }
}

/** 모아보기의 작성 시트 — [gate] 를 지나야 열린다. [onLastSent] = 보낸 뒤 목록이 비었다(덱을 닫는다). */
@Composable
private fun BrowseRespondHost(state: QuoteBrowseState, gate: com.muyeon.app.ui.quote.gate.QuoteProfileGate, onLastSent: () -> Unit) {
    val scope = rememberCoroutineScope()
    val declinedToast = stringResource(R.string.quote_decline_done)
    // ★ 2026-11-14 다이렉트 요청 정중히 거절 → 시트 닫고 다시 읽기(덱 카드도 빠진다).
    val onDeclined: () -> Unit = {
        gate.close()
        state.toast = declinedToast
        scope.launch { state.load() }
    }
    // ★ 2026-12-16 포인트 부족(402) — 시트는 그대로 두고 "모으기 먼저".
    val shortage = com.muyeon.app.ui.points.shortage.rememberPointShortage()
    com.muyeon.app.ui.points.shortage.PointShortageHost(shortage, stringResource(R.string.points_feature_quote))
    com.muyeon.app.ui.quote.gate.QuoteProfileGateHost(gate, onDeclined) { quote ->
        QuoteRespondSheet(
            quote = quote,
            attachmentRole = state.attachmentRole,
            onDismiss = gate::close,
            onDeclined = onDeclined,
            onSend = { price, deposit, message, attachmentType, terms ->
                val sent = state.respond(quote.id, price, deposit, message, attachmentType, terms, { shortage.handle(it) || gate.blockOnSend(it) })
                if (sent) {
                    gate.close()
                    if (state.filtered.isEmpty()) onLastSent()
                }
                sent
            },
        )
    }
}

/** 견적요청 카드(데이터 중심) — iOS QuoteRequestCard 1:1. 항목 >6 이면 밀도 압축(compact). */
@Composable
fun QuoteRequestCard(quote: QuoteFull) {
    val details = remember(quote) { QuoteQuestions.describe(quote) }
    val photos = (quote.answers ?: emptyList()).flatMap { it.images ?: emptyList() }
    val compact = details.size > 6

    Column(
        Modifier
            .fillMaxSize()
            .shadow(6.dp, RoundedCornerShape(20.dp), ambientColor = deckInk, spotColor = deckInk)
            .clip(RoundedCornerShape(20.dp))
            .background(MuyeonColors.surface)
            .border(0.5.dp, Color(0xFFE5E5EA), RoundedCornerShape(20.dp)),
    ) {
        // 헤더 — 카테고리 pill + 등록시간 / 큰 제목 / 지역
        Column(
            Modifier.padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                QuotePill(QuoteUi.categoryLabel(quote.categoryId), MuyeonColors.primary, filled = true)
                if (quote.guestRequest) {
                    Spacer(Modifier.width(6.dp))
                    QuotePill(GUEST_REQUEST_TAG, MuyeonColors.textSub)
                }
                // ★ 2026-11-10 신청자 유형 배지('학원 요청') + 학원명.
                quote.requesterBadge?.let {
                    Spacer(Modifier.width(6.dp))
                    QuotePill(it, MuyeonColors.textSub)
                    quote.academyName?.let { name ->
                        Spacer(Modifier.width(6.dp))
                        Text(
                            name, fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp,
                            lineHeight = 14.sp, color = MuyeonColors.textSub, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    QuoteUi.relativeTime(quote.createdAt),
                    fontFamily = customFontFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp,
                    lineHeight = 14.sp, color = MuyeonColors.textSub,
                )
            }
            Text(
                QuoteUi.categoryTitle(quote.categoryId),
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 21.sp,
                lineHeight = 25.sp, color = MuyeonColors.textHead,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocationOn, null, tint = MuyeonColors.textSub, modifier = Modifier.size(11.dp))
                Text(
                    quote.region ?: "지역 미지정",
                    fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp,
                    lineHeight = 16.sp, color = MuyeonColors.textSub,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }

        HorizontalDivider(Modifier.padding(horizontal = 20.dp), thickness = 0.5.dp, color = Color(0xFFE5E5EA))

        // 문진 Q/A — 스크롤 없이 전부 노출(밀도 적응). 예산 답변은 브랜드색 강조.
        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 9.dp else 13.dp),
        ) {
            details.forEach { (label, value) ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        label,
                        fontFamily = customFontFamily, fontWeight = FontWeight.Normal, fontSize = 11.sp,
                        lineHeight = 13.sp, color = MuyeonColors.textSub,
                    )
                    Text(
                        value,
                        fontFamily = customFontFamily, fontWeight = FontWeight.Bold,
                        fontSize = if (compact) 14.sp else 15.sp,
                        lineHeight = if (compact) 17.sp else 18.sp,
                        color = if (label.contains("예산")) MuyeonColors.primary else MuyeonColors.textHead,
                        maxLines = if (compact) 1 else 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            // 첨부 사진 — 정적 3장 + "+N"(가로 스크롤 없음: 덱 스와이프와 충돌 방지)
            if (photos.isNotEmpty()) {
                Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    photos.take(3).forEachIndexed { i, url ->
                        Box(Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFF2F2F7))) {
                            AsyncImage(
                                QuoteUi.imageUrl(url), null,
                                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                                placeholder = com.muyeon.app.ui.components.imageLoadingPainter(),
                            )
                            if (i == 2 && photos.size > 3) {
                                Box(
                                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        "+${photos.size - 3}",
                                        fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                                        lineHeight = 17.sp, color = Color.White,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 견적 보내기 시트 — iOS `QuoteRespondSheet` 1:1.
 *  금액(단위 칩 · 홀비 · 메모 · 같은 장르 안내) + 예약금(선택) + 메시지 + 내 프로필 첨부 + 발송 재확인.
 *  ★ 2026-12-09 금액을 비우고 보내면 먼저 [EmptyPriceConfirmSheet] 로 한 번 묻는다.
 */
@Composable
internal fun QuoteRespondSheet(
    quote: QuoteFull,
    attachmentRole: String,                       // TEACHER | ACADEMY
    onDismiss: () -> Unit,
    /** 메시지 칸 처음 값 — 견적 응답 화면은 자동 인사 템플릿으로 미리 채운다(웹 QuoteRespond 프리필). 모아보기는 빈칸. */
    initialMessage: String = "",
    /** ★ 2026-11-14 다이렉트 요청이면 아래에 "죄송해요, 다음에 뵐게요"(사유 골라 정중히 거절). null 이면 안 보인다. */
    onDeclined: (() -> Unit)? = null,
    // (금액 칸, 예약금, 메시지, attachmentType, 수업 조건) → 발송 성공 여부. 실패면 시트를 열어둔 채 버튼을 되살린다.
    onSend: suspend (com.muyeon.app.ui.quote.price.QuotePriceInput, Int?, String, String, com.muyeon.app.ui.quote.respond.QuoteLessonTermsInput) -> Boolean,
) {
    val scope = rememberCoroutineScope()
    // ★ 2026-12-09 금액 · 단위 · 홀비 · 메모 + 같은 장르 금액 안내(없으면 숨김).
    //  ★ 2026-12-10 쓰던 값은 rememberSaveable — 프로필을 작성하러 다녀오는 사이 화면이 다시 만들어져도 남는다.
    val price = rememberSaveable(saver = com.muyeon.app.ui.quote.price.components.QuotePriceFormState.Saver) {
        com.muyeon.app.ui.quote.price.components.QuotePriceFormState(com.muyeon.app.ui.quote.price.QuotePriceInput(null))
    }
    val priceHint by com.muyeon.app.ui.quote.price.components.rememberQuotePriceHint(quote.id)
    val amountFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    var askEmptyPrice by remember { mutableStateOf(false) }
    var focusAmount by remember { mutableIntStateOf(0) }
    LaunchedEffect(focusAmount) { if (focusAmount > 0) runCatching { amountFocus.requestFocus() } }
    // ★ 2026-11-27 회당 수업 길이(필수) · 장소(장소 주인이 강사일 때만) — 회원 약속잡기가 이 값으로 고정된다.
    var durationMin by rememberSaveable { mutableStateOf<Int?>(null) }
    var place by rememberSaveable { mutableStateOf("") }
    val asksPlace = com.muyeon.app.ui.quote.respond.QuoteLessonTermsInput.asksPlace(quote.placeOwner)
    val durationRequired = com.muyeon.app.ui.quote.respond.QuoteLessonTermsInput.durationRequired(quote.isAcademyRequest)
    var message by rememberSaveable { mutableStateOf(initialMessage) }
    var takesDeposit by rememberSaveable { mutableStateOf(false) }
    var depositAmount by rememberSaveable { mutableIntStateOf(10_000) }
    // 예약금 한도(관리자 '환불 규정') — 선택지·안내·검사가 이 값을 따른다.
    var refundPolicy by remember { mutableStateOf(LessonRefundPolicyRepo.current()) }
    LaunchedEffect(Unit) { refundPolicy = LessonRefundPolicyRepo.get() }
    var includeProfile by rememberSaveable { mutableStateOf(true) }
    var confirmSend by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    val isAcademy = attachmentRole == "ACADEMY"
    val attachmentType = if (!includeProfile) "NONE" else attachmentRole
    // 금액을 비우면(협의) 비율 검사는 서버에 맡긴다.
    val depositProblem = if (takesDeposit) price.amount?.let { refundPolicy.depositError(depositAmount, it) } else null
    val canSend = message.trim().isNotEmpty() && !sending && depositProblem == null && (!durationRequired || durationMin != null)

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        // ★ 2026-11-09 입력부만 스크롤하고 [제안 보내기]는 그 아래 고정 — 예전엔 버튼이 스크롤 맨 끝이라
        //   메시지 입력 중 키보드가 올라오면 내려서 찾아야 했다(iOS 같은 화면과 함께 고침).
        Column(
            Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(MuyeonColors.surface),
        ) {
        Column(
            Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "${QuoteUi.categoryLabel(quote.categoryId)} 제안 보내기",
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                lineHeight = 20.sp, color = MuyeonColors.textHead,
            )
            // 비회원 요청 — 보낼 때 채팅방이 없다는 안내(웹 시트 헤더와 같은 문구).
            quote.requesterBadge?.let { badge ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    QuotePill(badge, MuyeonColors.textSub)
                    quote.academyName?.let { name ->
                        Text(name, fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = MuyeonColors.textSub)
                    }
                }
            }
            if (quote.guestRequest) {
                // ★ 2026-11-25 안내 문장은 빼고 배지만 둔다(운영 요청).
                QuotePill(GUEST_REQUEST_TAG, MuyeonColors.textSub)
            }
            com.muyeon.app.ui.quote.price.components.QuotePriceSection(price, priceHint, amountFocus)
            com.muyeon.app.ui.chat.proposal.ProposalDurationChips(
                durationMin, label = stringResource(com.muyeon.app.R.string.quote_respond_duration_label), required = durationRequired,
            ) { durationMin = it }
            if (asksPlace) {
                com.muyeon.app.ui.chat.proposal.ProposalPlaceField(
                    place, label = stringResource(com.muyeon.app.R.string.quote_respond_place_label),
                ) { place = it }
            }
            // 예약금 — 한도는 관리자 '환불 규정'(서버 quotes.service 도 같은 값으로 검사)
            QuoteDepositField(takesDeposit, { takesDeposit = it }, depositAmount, { depositAmount = it }, refundPolicy, depositProblem)
            QuoteMessageField(message) { message = it }

            // 내 프로필 첨부 — 켜면 견적 카드에 기본 이력서(강사) / 학원 기본정보(학원)가 붙는다.
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFF2F2F7))
                    .clickable { includeProfile = !includeProfile }
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (includeProfile) Icons.Filled.CheckCircle else Icons.Filled.AddCircleOutline,
                    null,
                    tint = if (includeProfile) MuyeonColors.primary else MuyeonColors.textHead,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    if (isAcademy) "내 학원 정보 넣기" else "내 이력서 넣기",
                    fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 15.sp,
                    lineHeight = 18.sp,
                    color = if (includeProfile) MuyeonColors.primary else MuyeonColors.textHead,
                )
            }
            Text(
                "선택하면 견적 카드에서 내 공개 정보를 함께 확인할 수 있어요.",
                fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 16.sp,
                color = MuyeonColors.textSub,
            )
            if (quote.isDirect && onDeclined != null) {
                com.muyeon.app.ui.quote.respond.decline.QuoteDeclineAction(quote, onDeclined = { onDismiss(); onDeclined() })
            }
        }

            Text(
                if (sending) "보내는 중…" else "제안 보내기",
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                lineHeight = 19.sp, color = Color.White, textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(if (canSend) MuyeonColors.primary else Color.Gray.copy(alpha = 0.4f))
                    .clickable(enabled = canSend) { if (price.amount == null) askEmptyPrice = true else confirmSend = true }
                    .padding(vertical = 15.dp),
            )
        }
    }

    if (askEmptyPrice) {
        com.muyeon.app.ui.quote.price.components.EmptyPriceConfirmSheet(
            hint = priceHint,
            onFillAmount = { askEmptyPrice = false; focusAmount++ },
            onSendAnyway = { askEmptyPrice = false; if (!sending) confirmSend = true },
            onDismiss = { askEmptyPrice = false },
        )
    }

    if (confirmSend) {
        QuoteDialog(
            title = "제안을 보내시겠습니까?",
            message = if (includeProfile) {
                if (isAcademy) "학원 기본정보가 견적 카드에 함께 전달돼요." else "기본 이력서가 견적 카드에 함께 전달돼요."
            } else {
                "프로필 없이 금액과 메시지만 전달돼요."
            },
            confirmText = "제안 보내기",
            onConfirm = {
                confirmSend = false
                sending = true
                scope.launch {
                    val sent = onSend(
                        price.input(),
                        if (takesDeposit) depositAmount else null,
                        message.trim(),
                        attachmentType,
                        com.muyeon.app.ui.quote.respond.QuoteLessonTermsInput(durationMin, place.takeIf { asksPlace }),
                    )
                    if (!sent) sending = false   // iOS `if !sent { sending = false }`
                }
            },
            onDismiss = { confirmSend = false },
        )
    }
}
