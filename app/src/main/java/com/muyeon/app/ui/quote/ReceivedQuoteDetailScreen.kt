package com.muyeon.app.ui.quote

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.quote.owner.QuoteResponseMark
import com.muyeon.app.ui.quote.owner.QuoteResponseStatusBadge
import com.muyeon.app.ui.quote.owner.WITHDRAWN
import com.muyeon.app.ui.quote.owner.WithdrawnResponseNotice
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.components.EmptyView

/**
 * 받은견적 상세 — iOS `ReceivedQuotesDetailView.swift` + `QuoteRecommendationSection.swift` 1:1.
 *  요청 요약 + 받은 견적 카드(강사 프로필·평점·메시지) + 액션(프로필/채팅/채택) + 철회.
 *  응답 0건이면 "이런 강사는 어때요?" 추천 섹션(원터치 지정 재요청).
 *
 * ⚠️ 카드 수치는 iOS 와 동일: 카드 라운드 14 / 패딩 16 / 좌우 16 / 섹션 간격 16 / 아바타 52.
 * ⚠️ 채팅·공개프로필은 네이티브 미이식 — 호출부(QuoteHubActivity)가 폴백 처리.
 */

/** 받은 견적 정렬 모드 — iOS QuoteSortMode. */
enum class QuoteSortMode { LATEST, CHEAPEST }

/**
 * 단위 정규화 최저가 비교 — 회당 환산(월 ÷4, 총액 ÷8 가정)으로 단위 혼재 오해 방지.
 *  iOS ReceivedQuotesViewModel.normalizedPrice 와 동일 가정(주1회 월4회 / 8회 커리큘럼).
 */
internal fun normalizedPrice(r: QuoteResponseItem): Int? {
    val amt = r.priceAmount ?: return null
    return when (r.priceUnit) {
        "PER_MONTH" -> amt / 4
        "TOTAL" -> amt / 8
        else -> amt
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ReceivedQuoteDetailScreen(
    api: QuoteApi,
    quoteId: Int,
    onBack: () -> Unit,
    onOpenProfile: (Int) -> Unit,
    onOpenChat: (Int) -> Unit,
    highlightResponseId: Int? = null,   // 알림 딥링크(?r=)로 방금 온 견적 강조
    /** 값이 바뀌면 다시 읽는다 — 채팅에서 돌아오면 부모가 결과로 올린다(화면은 composition 에 남아 있다). */
    reloadSignal: Int = 0,
) {
    val declinedProgress = stringResource(R.string.quote_declined_progress)  // ★ 2026-11-14 거절된 지정 요청 진행 글자
    var quote by remember { mutableStateOf<QuoteFull?>(null) }
    var responses by remember { mutableStateOf<List<QuoteResponseItem>>(emptyList()) }
    var recommendations by remember { mutableStateOf<List<RecommendedTeacher>>(emptyList()) }
    var requestedTeacherIds by remember { mutableStateOf(setOf<Int>()) }
    var isLoading by remember { mutableStateOf(false) }
    var notFound by remember { mutableStateOf(false) }
    var busyResponseId by remember { mutableStateOf<Int?>(null) }
    var reRequesting by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(QuoteSortMode.LATEST) }
    var expanded by remember { mutableStateOf(setOf<Int>()) }
    var toast by remember { mutableStateOf<String?>(null) }
    var confirmTarget by remember { mutableStateOf<QuoteResponseItem?>(null) }
    var confirmRec by remember { mutableStateOf<RecommendedTeacher?>(null) }
    var dialogFor by remember { mutableStateOf<RecommendedTeacher?>(null) }
    var showWithdrawConfirm by remember { mutableStateOf(false) }
    // ★ 11-10 채택 뒤 '채용 공고도 마감할까요?' — 다 물어본 뒤 채팅방(roomId)을 연다.
    var crossPosts by remember { mutableStateOf<Pair<List<QuoteCrossPost>, Int>?>(null) }
    val scope = rememberCoroutineScope()
    // ★ 2026-12-20 회원 견적 확인 기록 — 견적 하나를 열면(견적 보기 · 채팅 · 채택 · 알림으로 온 강조 견적) 서버에 한 번 알린다.
    //  받은 견적은 이 앱 화면(QuoteHubActivity)이라 웹이 따로 부르지 않는다. 실패는 무시(화면 막지 않음).
    val openRepo = org.koin.compose.koinInject<com.muyeon.app.ui.quote.confirm.RequesterConfirmRepository>()
    val openTracker = remember(openRepo) { com.muyeon.app.ui.quote.confirm.QuoteResponseOpenTracker(openRepo, scope) }
    // ★ 2026-12-17 포인트 3차 — 알림 받은/본 강사님 수 · [재알림 100P] · [조건 넓혀 다시 보내기 500P].
    var stats by remember { mutableStateOf<com.muyeon.app.ui.quote.boost.QuoteStats?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    val boostVm: com.muyeon.app.ui.quote.boost.QuoteBoostViewModel =
        org.koin.androidx.compose.koinViewModel(key = "quote-boost-$quoteId") { org.koin.core.parameter.parametersOf(quoteId) }
    val boostUi by boostVm.state.collectAsState()
    val boostShortage = com.muyeon.app.ui.points.shortage.rememberPointShortage(onEnough = boostVm::continueAfterCollect)
    // ★ 11-10 학원 등 일반이 아닌 신청자의 요청 — 채택 = 채용 확정(일정·예약금·후기 없음), '견적' 대신 '제안'.
    val isAcademyReq = quote?.isAcademyRequest == true

    // 채택 완료 판정 — 서버가 quote.status 를 MATCHED 로 안 내려도 방어적으로 감지(iOS hasAccepted).
    val matched = quote?.status == "MATCHED"
    val hasAccepted = matched || quote?.acceptedResponseId != null || responses.any { it.status == "ACCEPTED" }
    fun isAccepted(r: QuoteResponseItem) = r.status == "ACCEPTED" || quote?.acceptedResponseId == r.id

    // 채택 견적 최상단 고정 → 정렬 모드
    val sortedResponses = remember(responses, sortMode, quote) {
        responses.sortedWith(Comparator { a, b ->
            val aAcc = isAccepted(a); val bAcc = isAccepted(b)
            if (aAcc != bAcc) return@Comparator if (aAcc) -1 else 1
            // ★ 11-10 강사가 철회한 제안은 맨 아래.
            val aW = a.status == WITHDRAWN; val bW = b.status == WITHDRAWN
            if (aW != bW) return@Comparator if (aW) 1 else -1
            when (sortMode) {
                QuoteSortMode.CHEAPEST -> {
                    val pa = normalizedPrice(a); val pb = normalizedPrice(b)
                    if (pa != pb) {
                        // 금액 없는(협의) 것은 뒤로
                        if (pa == null) return@Comparator 1
                        if (pb == null) return@Comparator -1
                        return@Comparator pa.compareTo(pb)
                    }
                    (b.createdAt ?: "").compareTo(a.createdAt ?: "")
                }
                QuoteSortMode.LATEST -> (b.createdAt ?: "").compareTo(a.createdAt ?: "")
            }
        })
    }

    suspend fun load() {
        api.getQuote(quoteId)
            .onSuccess { res ->
                quote = res.quote
                responses = res.responses
                stats = res.stats
                notFound = false
                // 응답 0건일 때만 추천 조회 — 응답이 생기면 섹션 숨김(iOS loadRecommendations).
                recommendations = if (res.responses.isEmpty()) {
                    api.getQuoteRecommendations(quoteId).getOrDefault(emptyList())
                } else emptyList()
            }
            .onFailure { if (quote == null) notFound = true }
    }

    LaunchedEffect(quoteId, reloadSignal) { isLoading = quote == null; load(); isLoading = false }
    val consult = com.muyeon.app.ui.bitconsult.entry.rememberBitConsultEntry(quoteId, onReturned = { scope.launch { load() } })
    // 알림 링크(/myQuotes/:id?r=)로 강조한 견적 — 목록에 있으면 연 것으로 친다.
    LaunchedEffect(responses, highlightResponseId) {
        highlightResponseId?.takeIf { id -> responses.any { it.id == id } }?.let(openTracker::opened)
    }

    // 여러 강사님께 보낸 · 모집 중 · 채택 전 요청만 다시 알리기 칸(1:1 요청은 서버도 부르지 않는다).
    val boostable = quote?.let { it.status == "OPEN" && !it.isDirect && !hasAccepted } == true
    LaunchedEffect(boostable) { if (boostable) boostVm.start() }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(boostVm) {
        boostVm.events.collect { e ->
            when (e) {
                is com.muyeon.app.ui.quote.boost.BoostEvent.RemindSent -> toast = ctx.getString(R.string.boost_remind_sent, e.sent.toString())
                com.muyeon.app.ui.quote.boost.BoostEvent.RemindNone -> toast = ctx.getString(R.string.boost_remind_none)
                is com.muyeon.app.ui.quote.boost.BoostEvent.Sent -> {
                    toast = if (e.left > 0) ctx.getString(R.string.resend_sent_left, e.sent.toString(), e.left) else ctx.getString(R.string.resend_sent, e.sent.toString())
                    load()
                }
                is com.muyeon.app.ui.quote.boost.BoostEvent.NoneSent -> toast = e.message ?: ctx.getString(R.string.resend_none)
                is com.muyeon.app.ui.quote.boost.BoostEvent.Shortage -> boostShortage.show(e.shortage)
                is com.muyeon.app.ui.quote.boost.BoostEvent.Message -> toast = e.text.ifBlank { ctx.getString(R.string.boost_failed) }
                com.muyeon.app.ui.quote.boost.BoostEvent.Failed -> toast = ctx.getString(R.string.boost_failed)
            }
        }
    }

    // 토스트 2초 후 자동 소멸(iOS onAppear asyncAfter 2)
    LaunchedEffect(toast) { if (toast != null) { delay(2000); toast = null } }

    Box(Modifier.fillMaxSize().background(com.muyeon.app.ui.common.MuyeonList.pageBg)) {
        Column(Modifier.fillMaxSize()) {
            QuoteNavBar(title = "받은 제안", onBack = onBack)

            if (notFound) {
                EmptyView(stringResource(R.string.quote_received_not_found), content = stringResource(R.string.quote_received_not_found_desc))
                return@Column
            }

            // ★ 2026-12-17 당겨서 새로 고침 — 요청 · 받은 제안 · 다시 알리기 칸.
            androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { scope.launch { refreshing = true; load(); if (boostable) boostVm.load(); refreshing = false } },
                modifier = Modifier.weight(1f),
            ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item { RequestHeaderCard(quote, isAcademyReq) }

                // ★ 2026-12-25 비트 상담 — 선생님께 전한 내용 · 이어하기. 꺼져 있거나 못 읽으면 칸이 없다.
                val consultNote = quote?.consultNote
                if (consult.hasSection(consultNote)) item(key = "bitConsult") { consult.RequesterSection(consultNote, Modifier.padding(horizontal = 16.dp)) }

                if (boostable) {
                    item(key = "boost") {
                        com.muyeon.app.ui.quote.boost.QuoteBoostSection(
                            stats, responses.size, boostUi,
                            onRemind = boostVm::remind, onResend = { boostVm.openSheet() }, onRetry = boostVm::load,
                        )
                    }
                }

                // 지정(1:1) 요청 — 누구에게 요청했는지 + 진행상황(응답 유무와 무관하게 표시).
                val q = quote
                if (q != null && q.isDirect && q.targetTeacher != null) {
                    item {
                        val progress = when {
                            hasAccepted -> "매칭 완료"
                            responses.isNotEmpty() -> "견적 도착"
                            q.status == "EXPIRED" -> "응답 없음"
                            q.decline != null -> declinedProgress
                            else -> "응답 대기중"
                        }
                        DirectTeacherCard(q.targetTeacher, progress) { onOpenProfile(q.targetTeacher.id ?: 0) }
                    }
                }

                item {
                    Text(
                        "받은 제안 ${responses.size}",
                        fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                        lineHeight = 19.sp, color = MuyeonColors.textHead,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                // 정렬 토글 — 견적 2개 이상일 때만
                if (responses.size > 1) {
                    item { SortSegmented(sortMode) { sortMode = it } }
                }

                if (responses.isEmpty() && !isLoading) {
                    if (quote?.isDirect == true && quote?.decline == null) {
                        // 지정 요청: 그 강사의 응답만 기다림 — 브로드캐스트 추천 미노출.
                        item {
                            EmptyView(stringResource(R.string.quote_received_direct_waiting), content = stringResource(R.string.quote_received_direct_waiting_desc))
                        }
                    } else {
                        // ★ 2026-11-14 지정 강사가 정중히 거절 — 사유 안내 + 아래 비슷한 강사 추천(원터치 재요청).
                        val declined = quote?.decline
                        item {
                            if (declined != null) QuoteDeclinedNotice(declined)
                            else EmptyView(stringResource(R.string.quote_received_responses_empty), content = stringResource(R.string.quote_received_responses_empty_desc))
                        }
                        // 무한 대기 방지 — 요청 조건과 비슷한 강사 추천(원터치 재요청)
                        if (recommendations.isNotEmpty()) {
                            item { RecommendationHeader() }
                            items(recommendations, key = { it.id }) { teacher ->
                                RecommendCard(
                                    teacher = teacher,
                                    requested = (teacher.alreadyRequested == true) || requestedTeacherIds.contains(teacher.id),
                                    disabled = reRequesting,
                                    onProfile = { onOpenProfile(teacher.id) },
                                    onRequest = {
                                        // 기존 채팅/진행 요청이 있으면 분기 다이얼로그
                                        if (teacher.existingRoomId != null || teacher.activeQuoteId != null) dialogFor = teacher
                                        else confirmRec = teacher
                                    },
                                )
                            }
                        }
                    }
                } else {
                    items(sortedResponses, key = { it.id }) { r ->
                        ResponseCard(
                            r = r,
                            accepted = isAccepted(r),
                            isClosed = hasAccepted && !isAccepted(r),
                            hasAccepted = hasAccepted,
                            isNew = highlightResponseId == r.id,
                            busy = busyResponseId == r.id,
                            anyBusy = busyResponseId != null,
                            expanded = expanded.contains(r.id),
                            onToggleExpand = {
                                if (!expanded.contains(r.id)) openTracker.opened(r.id)
                                expanded = if (expanded.contains(r.id)) expanded - r.id else expanded + r.id
                            },
                            onProfile = { r.responder?.id?.let(onOpenProfile) },
                            onChat = {
                                openTracker.opened(r.id)
                                scope.launch {
                                    if (busyResponseId != null) return@launch
                                    busyResponseId = r.id
                                    api.startQuoteChat(quoteId, r.id)
                                        .onSuccess { if (it > 0) onOpenChat(it) else toast = "채팅방을 열지 못했어요. 잠시 후 다시 시도해 주세요." }
                                        .onFailure { toast = "채팅을 열지 못했어요. 잠시 후 다시 시도해 주세요." }
                                    busyResponseId = null
                                }
                            },
                            onAccept = { openTracker.opened(r.id); confirmTarget = r },
                            isAcademyReq = isAcademyReq,
                        )
                    }
                }
            }

            }

            // 진행중(OPEN·미채택) 요청만 하단에 '견적 철회하기'
            if (quote?.status == "OPEN" && !hasAccepted) {
                WithdrawButton { showWithdrawConfirm = true }
            }
        }

        toast?.let { ToastBubble(it, Modifier.align(Alignment.BottomCenter)) }
    }

    // MARK: - 다이얼로그

    boostUi.sheet?.let { sheet ->
        com.muyeon.app.ui.quote.boost.QuoteResendSheet(
            sheet, quote?.region, onChange = boostVm::change, onSend = boostVm::send, onRetry = boostVm::retryPreview,
            onRequestClose = boostVm::requestClose, onKeepAndClose = boostVm::keepAndClose, onDiscardAndClose = boostVm::discardAndClose, onCancelExit = boostVm::cancelExit,
        )
    }
    com.muyeon.app.ui.points.shortage.PointShortageHost(boostShortage, stringResource(R.string.points_feature_job_alert))

    confirmTarget?.let { target ->
        QuoteDialog(
            title = "${target.responder?.displayName ?: "이 강사"}님을 채택할까요?",
            message = if (isAcademyReq) "채택하면 이 요청은 마감되고 다른 제안은 받을 수 없어요. 근무 조건은 채팅으로 이야기해 주세요."
                else "채택하면 이 요청은 마감되고 다른 견적은 받을 수 없어요.",
            confirmText = "채택하기",
            onConfirm = {
                confirmTarget = null
                scope.launch {
                    if (busyResponseId != null) return@launch
                    busyResponseId = target.id
                    api.acceptQuote(quoteId, target.id)
                        .onSuccess { res ->
                            load()
                            val rid = res.roomId
                            // ★ 11-10 같이 올린 공고가 열려 있으면 그 질문 창이 채택 완료도 함께 알린다(토스트 생략).
                            if (res.openCrossPosts.isNotEmpty()) {
                                crossPosts = res.openCrossPosts to rid
                            } else {
                                toast = if (res.isHire) "채용을 확정했어요! 근무 조건은 채팅으로 이야기해 주세요."
                                    else "채택 완료! 채팅방에서 레슨 일정을 정해 주세요."
                                if (rid > 0) onOpenChat(rid)
                            }
                        }
                        .onFailure { toast = "채택하지 못했어요. 잠시 후 다시 시도해 주세요." }
                    busyResponseId = null
                }
            },
            onDismiss = { confirmTarget = null },
        )
    }

    crossPosts?.let { (posts, rid) ->
        CrossPostCloseDialog(
            api = api, quoteId = quoteId, posts = posts,
            onMessage = { toast = it },
            onDone = { crossPosts = null; if (rid > 0) onOpenChat(rid) },
        )
    }

    confirmRec?.let { teacher ->
        QuoteDialog(
            title = "견적을 요청할까요?",
            message = "${teacher.displayName}님에게 지금 요청 내용(과목·지역·문진) 그대로 전달돼요.",
            confirmText = "요청 보내기",
            onConfirm = {
                confirmRec = null
                scope.launch {
                    if (reRequesting) return@launch
                    reRequesting = true
                    api.reRequestQuote(quoteId, teacher.id)
                        .onSuccess {
                            requestedTeacherIds = requestedTeacherIds + teacher.id
                            toast = "${teacher.displayName}님에게 요청을 보냈어요. 견적이 도착하면 알려드릴게요."
                        }
                        .onFailure { toast = "요청을 보내지 못했어요. 잠시 후 다시 시도해 주세요." }
                    reRequesting = false
                }
            },
            onDismiss = { confirmRec = null },
        )
    }

    // 기존 채팅/진행 중 요청이 있는 강사 — 이동/새 요청 분기(MATCHED 는 이동만: 채택 보호)
    dialogFor?.let { teacher ->
        com.muyeon.app.ui.common.MuyeonDialog(
            title = "레슨 요청",
            message = if (teacher.activeQuoteStatus == "MATCHED") {
                if (isAcademyReq) "이미 채택한 강사님이에요. 채팅에서 이야기를 이어가 주세요."
                else "${teacher.displayName}님과 진행 중인 레슨이 있어요."
            }
                else "${teacher.displayName}님과 진행 중인 요청/채팅이 있어요. 어떻게 할까요?",
            onDismiss = { dialogFor = null },
            actions = buildList {
                teacher.existingRoomId?.let { rid -> add(com.muyeon.app.ui.common.MuyeonDialogAction("기존 채팅방으로 이동", com.muyeon.app.ui.common.MuyeonDialogKind.PRIMARY) { onOpenChat(rid) }) }
                if (teacher.activeQuoteStatus != "MATCHED") {
                    add(com.muyeon.app.ui.common.MuyeonDialogAction("그래도 새로 견적 요청", if (teacher.existingRoomId == null) com.muyeon.app.ui.common.MuyeonDialogKind.PRIMARY else com.muyeon.app.ui.common.MuyeonDialogKind.CANCEL) {
                            scope.launch {
                                reRequesting = true
                                api.reRequestQuote(quoteId, teacher.id, force = true)
                                    .onSuccess {
                                        requestedTeacherIds = requestedTeacherIds + teacher.id
                                        toast = "${teacher.displayName}님에게 요청을 보냈어요. 견적이 도착하면 알려드릴게요."
                                    }
                                    .onFailure { toast = "요청을 보내지 못했어요. 잠시 후 다시 시도해 주세요." }
                                reRequesting = false
                            }
                    })
                }
                add(com.muyeon.app.ui.common.MuyeonDialogAction("취소", com.muyeon.app.ui.common.MuyeonDialogKind.CANCEL))
            },
        )
    }

    if (showWithdrawConfirm) {
        QuoteDialog(
            title = "견적 요청을 철회할까요?",
            message = "철회하면 강사에게 보낸 요청이 사라지고, 견적을 보낸 강사님과의 채팅도 종료돼요. 되돌릴 수 없어요.",
            confirmText = "철회하기",
            onConfirm = {
                showWithdrawConfirm = false
                scope.launch {
                    api.cancelQuote(quoteId)
                        .onSuccess { onBack() }
                        .onFailure {
                            toast = it.message?.ifEmpty { null } ?: "철회에 실패했어요. 잠시 후 다시 시도해 주세요."
                            load()   // 이미 채택(MATCHED) 등 상태 변화 반영
                        }
                }
            },
            onDismiss = { showWithdrawConfirm = false },
        )
    }
}

// MARK: - 요청 요약 헤더

@Composable
private fun RequestHeaderCard(quote: QuoteFull?, isAcademyReq: Boolean = false) {
    // 내가 작성한 견적 내용(문진 답변 전체 — 선택형 라벨 포함)
    val details = remember(quote) { QuoteQuestions.describe(quote) }
    val photos = remember(quote) { (quote?.answers ?: emptyList()).flatMap { it.images ?: emptyList() } }
    val expiryLabel = if (quote?.status == "OPEN") QuoteUi.expiryLabel(quote.createdAt, quote.expiresAt) else null

    QuoteCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                // ★ 11-10 학원 요청은 '<장르> 강사 채용'(웹 MyQuoteDetail 과 같다)
                if (isAcademyReq) "${QuoteUi.categoryLabel(quote?.categoryId).let { if (it == "레슨") "" else "$it " }}강사 채용"
                else QuoteUi.categoryTitle(quote?.categoryId),
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp,
                lineHeight = 21.sp, color = MuyeonColors.textHead,
            )
            quote?.requesterBadge?.let { QuotePill(it, MuyeonColors.primary) }
            val shown = if (quote?.decline != null) "DECLINED" else quote?.status
            QuotePill(QuoteUi.statusLabel(shown), QuoteUi.statusColor(shown), filled = true)
            // 견적 만료 D-day — 진행중(OPEN)일 때만. (서버 만료 시각, 요청 생성 +30일 · KST 달력 일수)
            if (expiryLabel != null) {
                Spacer(Modifier.weight(1f))
                Text(
                    expiryLabel,
                    fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    lineHeight = 16.sp, color = MuyeonColors.primary,
                )
            }
        }
        if (details.isNotEmpty()) {
            Column(
                Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                details.forEach { (label, value) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            label,
                            fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp,
                            lineHeight = 16.sp, color = MuyeonColors.textSub, modifier = Modifier.width(84.dp),
                        )
                        Text(
                            value,
                            fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                            lineHeight = 16.sp, color = MuyeonColors.textHead, modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        if (photos.isNotEmpty()) {
            Row(
                Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                photos.forEach { src -> QuoteThumb(QuoteUi.imageUrl(src)) }
            }
        }
    }
}

/** 가로 스크롤 썸네일(첨부 사진) — iOS KFImageThumb(80 정사각, r8). */
@Composable
fun QuoteThumb(url: String?) {
    Box(Modifier.size(80.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFF0F0F0))) {
        if (url != null) {
            AsyncImage(url, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(), placeholder = com.muyeon.app.ui.components.imageLoadingPainter())
        }
    }
}

// MARK: - 받은 견적 카드

@Composable
private fun ResponseCard(
    r: QuoteResponseItem,
    accepted: Boolean,
    isClosed: Boolean,
    hasAccepted: Boolean,
    isNew: Boolean,
    busy: Boolean,
    anyBusy: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onProfile: () -> Unit,
    onChat: () -> Unit,
    onAccept: () -> Unit,
    isAcademyReq: Boolean = false,
) {
    val pro = r.responder
    val genres = (pro?.genres ?: emptyList()).take(3)
    val msg = (r.message ?: "").trim()
    val cornerText = if (accepted) "✓ 채택한 강사" else if (isClosed) "마감" else if (isAcademyReq) "제안" else "서비스 견적"
    val mark = QuoteResponseMark.of(r.status, r.editedAt, r.withdrawnAt, r.withdrawReason)

    QuoteCard(borderColor = if (isNew) MuyeonColors.primary else null) {
        // 카드 상단 — 상태 라벨 + NEW + 시간
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                cornerText,
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                lineHeight = 16.sp, color = if (accepted) MuyeonColors.primary else MuyeonColors.textSub,
            )
            if (isNew) {
                Spacer(Modifier.width(6.dp))
                QuotePill("NEW", MuyeonColors.primary, filled = true)
            }
            // ★ 11-10 수정됨 · 철회됨
            QuoteResponseStatusBadge(mark, Modifier.padding(start = 6.dp))
            Spacer(Modifier.weight(1f))
            Text(
                QuoteUi.relativeTime(r.createdAt),
                fontFamily = customFontFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp,
                lineHeight = 14.sp, color = MuyeonColors.secondary,
            )
        }

        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // 사진 탭 = '강사프로필' 버튼과 같은 곳.
            QuoteAvatar(
                pro?.image, pro?.displayName ?: "강사", 52.dp,
                modifier = if (pro?.id != null) Modifier.clip(CircleShape).clickable(onClick = onProfile) else Modifier,
            )
            ProInfo(pro, genres, Modifier.weight(1f))
        }

        // ★ 2026-12-09 예상 금액(단위 작게 + 금액 크게) · 홀비 알약 · 조건 줄(수업 · 장소 · 메모).
        com.muyeon.app.ui.quote.price.components.QuotePriceBlock(
            r.priceAmount, r.priceUnit, r.priceMemo, r.hallFee, Modifier.padding(top = 14.dp),
        )
        com.muyeon.app.ui.quote.price.components.QuoteResponseTermRows(
            r.terms.durationMin, r.terms.place, r.priceAmount, r.priceMemo,
            paymentMode = r.paymentMode, depositAmount = r.depositAmount, modifier = Modifier.padding(top = 8.dp),
        )
        // ★ 2026-12-20 강사 내 레슨 스타일 — 이름·금액 아래. 고르지 않은 강사는 줄을 넣지 않는다.
        com.muyeon.app.ui.lessonstyle.TeacherLessonInfo(
            emptyList(), com.muyeon.app.ui.lessonstyle.rememberLessonStyleLabels(r.teacherLessonStyles, r.teacherLessonStyleLabels), Modifier.padding(top = 10.dp),
        )

        // 견적 메시지 — 3줄 미리보기 + 더보기
        if (msg.isNotEmpty()) {
            Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    msg,
                    fontFamily = customFontFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp,
                    lineHeight = 17.sp, color = MuyeonColors.body,
                    // ★ 2026-12-19 받은 견적 카드 A안 — 접힌 카드는 한마디 두 줄 미리 보기, [견적 보기]로 펼침.
                    maxLines = if (expanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.animateContentSize(androidx.compose.animation.core.tween(200)),
                )
            }
        }

        // 카드 액션 — 강사 프로필 / 채팅 / 채택. 철회한 제안은 채택·채팅 대신 안내(서버도 막는다).
        // ★ 12-19 컴포넌트 분리 — 철회 안내 · 버튼 칸은 따로 만든 컴포넌트를 고르기만.
        if (mark is QuoteResponseMark.Withdrawn) WithdrawnResponseNotice(mark, Modifier.padding(top = 12.dp))
        else ResponseCardActions(
            expanded = expanded, busy = busy, anyBusy = anyBusy, isClosed = isClosed, hasAccepted = hasAccepted,
            hasProfile = pro?.id != null, onToggleExpand = onToggleExpand, onChat = onChat, onProfile = onProfile, onAccept = onAccept,
        )
    }
}

/**
 * ★ 2026-12-19 A안 — 늘 [견적 보기 / 접기] [채팅] 두 칸(같은 크기). 펼치면 아래 [강사프로필] [채택하기].
 *   사용자가 눌러 여는 펼침이라 아래 줄은 0.2초 높이 · 투명도로 부드럽게.
 */
@Composable
private fun ResponseCardActions(
    expanded: Boolean, busy: Boolean, anyBusy: Boolean, isClosed: Boolean, hasAccepted: Boolean, hasProfile: Boolean,
    onToggleExpand: () -> Unit, onChat: () -> Unit, onProfile: () -> Unit, onAccept: () -> Unit,
) {
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CardButton(if (expanded) "접기" else "견적 보기", filled = false, modifier = Modifier.weight(1f).testTag("quote.response.expand"), onClick = onToggleExpand)
            CardButton(
                if (busy) "연결 중…" else "채팅",
                filled = !isClosed, enabled = !anyBusy && !isClosed, modifier = Modifier.weight(1f), onClick = onChat,
            )
        }
        androidx.compose.animation.AnimatedVisibility(
            expanded,
            enter = androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(200)) + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200)),
            exit = androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(200)) + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(200)),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CardButton("강사프로필", filled = false, enabled = hasProfile, modifier = Modifier.weight(1f), onClick = onProfile)
                CardButton("채택하기", filled = false, enabled = !anyBusy && !hasAccepted, modifier = Modifier.weight(1f), onClick = onAccept)
            }
        }
    }
}

/** 강사 정보 — 이름·평점(후기수)·장르·메타. iOS proInfo. */
@Composable
private fun ProInfo(pro: QuotePro?, genres: List<String>, modifier: Modifier = Modifier) {
    val meta = listOfNotNull(pro?.service?.let { "$it 레슨" }, pro?.region).joinToString(" · ")
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                pro?.displayName ?: "강사",
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                lineHeight = 18.sp, color = MuyeonColors.textHead,
            )
            val rc = pro?.reviewCount ?: 0
            if (rc > 0) {
                Text(
                    String.format(Locale.KOREA, "★ %.1f (%d)", pro?.rating ?: 0.0, rc),
                    fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp,
                    lineHeight = 14.sp, color = MuyeonColors.primary,
                )
            }
        }
        if (genres.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { genres.forEach { QuotePill(it) } }
        }
        if (meta.isNotEmpty()) {
            Text(
                meta,
                fontFamily = customFontFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp,
                lineHeight = 16.sp, color = MuyeonColors.textSub,
            )
        }
    }
}

// MARK: - 추천 강사

@Composable
private fun RecommendationHeader() {
    Column(
        Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            "이런 강사는 어때요?",
            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp,
            lineHeight = 19.sp, color = MuyeonColors.textHead,
        )
        Text(
            "요청 조건과 어울리는 강사님이에요. 지금 요청 내용 그대로 바로 견적을 요청할 수 있어요.",
            fontFamily = customFontFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp,
            lineHeight = 16.sp, color = MuyeonColors.textSub,
        )
    }
}

/** 추천 카드 — iOS QuoteRecommendationSection.card 1:1(responseCard 와 동일 카드 어휘). */
@Composable
private fun RecommendCard(
    teacher: RecommendedTeacher,
    requested: Boolean,
    disabled: Boolean,
    onProfile: () -> Unit,
    onRequest: () -> Unit,
) {
    val genres = (teacher.genres ?: emptyList()).take(3)
    val meta = listOfNotNull(teacher.service?.let { "$it 레슨" }, teacher.region).joinToString(" · ")

    QuoteCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "추천 강사",
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                lineHeight = 16.sp, color = MuyeonColors.textSub,
            )
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (teacher.reasons ?: emptyList()).forEach { QuotePill(it, MuyeonColors.primary) }
            }
        }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuoteAvatar(
                teacher.image, teacher.displayName, 52.dp,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onProfile),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        teacher.displayName,
                        fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                        lineHeight = 18.sp, color = MuyeonColors.textHead,
                    )
                    val rc = teacher.reviewCount ?: 0
                    if (rc > 0) {
                        Text(
                            String.format(Locale.KOREA, "★ %.1f (%d)", teacher.rating ?: 0.0, rc),
                            fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp,
                            lineHeight = 14.sp, color = MuyeonColors.primary,
                        )
                    }
                }
                if (genres.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { genres.forEach { QuotePill(it) } }
                }
                if (meta.isNotEmpty()) {
                    Text(
                        meta,
                        fontFamily = customFontFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp,
                        lineHeight = 16.sp, color = MuyeonColors.textSub,
                    )
                }
            }
        }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RecommendButton("강사프로필", filled = false, modifier = Modifier.weight(1f), onClick = onProfile)
            RecommendButton(
                if (requested) "요청 완료" else "이 강사에게 요청하기",
                filled = true, check = requested, enabled = !requested && !disabled,
                modifier = Modifier.weight(1f), onClick = onRequest,
            )
        }
    }
}

// MARK: - 공용 조각

/** 카드 컨테이너 — iOS: r14 + systemBackground + shadow(0.06, r8, y2) + 좌우 16. */
@Composable
private fun QuoteCard(borderColor: Color? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .shadowCard()
            .then(if (borderColor != null) Modifier.border(2.dp, borderColor, RoundedCornerShape(14.dp)) else Modifier)
            .padding(16.dp),
        content = content,
    )
}

/**
 * iOS `.shadow(color: .black.opacity(0.06), radius: 8, x: 0, y: 2)` 대응.
 *  Compose elevation 은 blur radius 의 약 1/2 이 iOS 와 비슷한 번짐을 낸다(8 → 4dp).
 *  그림자 색은 ambient/spot 양쪽에 같은 알파를 줘야 iOS 처럼 옅게 깔린다.
 */
private fun Modifier.shadowCard(radius: Dp = 14.dp, elevation: Dp = 4.dp, alpha: Float = 0.06f) = this
    .shadow(
        elevation = elevation,
        shape = RoundedCornerShape(radius),
        ambientColor = Color.Black.copy(alpha = alpha),
        spotColor = Color.Black.copy(alpha = alpha),
    )
    .clip(RoundedCornerShape(radius))
    .background(MuyeonColors.surface)

/** 카드 액션 버튼 — iOS cardButtonLabel(13 semibold, r10, v10). */
@Composable
private fun CardButton(
    text: String,
    filled: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (filled) MuyeonColors.primary else Color.Transparent)
            .then(if (filled) Modifier else Modifier.border(1.dp, MuyeonColors.border, RoundedCornerShape(10.dp)))
            .fadeAlpha(if (enabled) 1f else .4f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
            lineHeight = 16.sp, color = if (filled) Color.White else MuyeonColors.textHead,
        )
    }
}

/** 추천 카드 버튼 — iOS buttonLabel(13 bold, r10, v10, 미채움은 primary 8% 배경). */
@Composable
private fun RecommendButton(
    text: String,
    filled: Boolean,
    modifier: Modifier = Modifier,
    check: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (filled) MuyeonColors.primary else MuyeonColors.primary.copy(alpha = 0.08f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (check) {
            Icon(
                Icons.Filled.CheckCircle, null,
                tint = if (filled) Color.White else MuyeonColors.primary, modifier = Modifier.size(13.dp),
            )
        }
        Text(
            text,
            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp,
            lineHeight = 16.sp, color = if (filled) Color.White else MuyeonColors.primary,
        )
    }
}

/** 지정(1:1) 요청 대상 강사 카드 — iOS DirectTeacherCard. */
@Composable
private fun DirectTeacherCard(target: QuotePro, progress: String, onOpen: () -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "지정 요청한 강사",
            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp,
            lineHeight = 19.sp, color = MuyeonColors.textHead,
        )
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp)).border(1.dp, MuyeonColors.border, RoundedCornerShape(12.dp))
                .background(MuyeonColors.surface)
                .clickable(onClick = onOpen)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QuoteAvatarStack(listOf(target.image), target.displayName, 48.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    target.displayName,
                    fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                    lineHeight = 18.sp, color = MuyeonColors.textHead,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Star, null, tint = MuyeonColors.yellow, modifier = Modifier.size(12.dp))
                    Text(
                        String.format(Locale.KOREA, "%.1f", target.rating ?: 0.0),
                        fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                        lineHeight = 16.sp, color = MuyeonColors.textHead,
                    )
                    Text(
                        "(${target.reviewCount ?: 0})",
                        fontFamily = customFontFamily, fontSize = 13.sp,
                        lineHeight = 16.sp, color = MuyeonColors.secondary,
                    )
                }
            }
            QuotePill(progress, MuyeonColors.primary)
            Icon(Icons.Filled.KeyboardArrowRight, null, tint = MuyeonColors.chevron, modifier = Modifier.size(16.dp))
        }
    }
}

/** 하단 '견적 철회하기' 버튼(파괴적 톤) — iOS WithdrawButton(높이 52, r12, 상단 구분선). */
@Composable
private fun WithdrawButton(onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(MuyeonColors.surface)) {
        HorizontalDivider(color = MuyeonColors.border)
        Box(
            Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, MuyeonColors.danger.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "견적 철회하기",
                fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                lineHeight = 19.sp, color = MuyeonColors.danger,
            )
        }
    }
}

/** 토스트 — iOS overlay(캡슐 검정 0.8, 하단 32). */
@Composable
fun ToastBubble(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp,
        lineHeight = 16.sp, color = Color.White, textAlign = TextAlign.Center,
        modifier = modifier
            .padding(bottom = 32.dp, start = 24.dp, end = 24.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.8f))
            .padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

@Composable
internal fun QuoteDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    // 10-23 앱 공통 팝업 모양으로(PACERA 팝업 이식 MuyeonDialog). 버튼 동작은 예전 그대로 —
    //  확인은 onConfirm 만, 취소·바깥 탭은 onDismiss 만 부른다(호출부 66곳의 순서 가정을 깨지 않게).
    com.muyeon.app.ui.common.MuyeonDialog(
        title = title,
        message = message,
        // 안내용('확인')이면 버튼 하나 — 알릴 뿐인 창에 '취소'가 붙으면 무엇을 취소하는지 헷갈린다.
        actions = listOfNotNull(
            com.muyeon.app.ui.common.MuyeonDialogAction(confirmText, com.muyeon.app.ui.common.MuyeonDialogKind.PRIMARY, onConfirm),
            if (confirmText == "확인") null else com.muyeon.app.ui.common.MuyeonDialogAction("취소", com.muyeon.app.ui.common.MuyeonDialogKind.CANCEL, onDismiss),
        ),
        dismissOnAction = false,
        onDismiss = onDismiss,
    )
}

@Composable
internal fun DialogTitle(text: String) = Text(
    text, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp,
    lineHeight = 19.sp, color = MuyeonColors.textHead,
)

@Composable
internal fun DialogMessage(text: String) = Text(
    text, fontFamily = customFontFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp,
    lineHeight = 17.sp, color = MuyeonColors.textSub,
)

@Composable
internal fun DialogAction(text: String) = Text(
    text, fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
    lineHeight = 17.sp, color = MuyeonColors.primary,
)

/** 정렬 토글 — iOS Picker(.segmented) 대응(최신순 / 최저가순). */
@Composable
private fun SortSegmented(mode: QuoteSortMode, onSelect: (QuoteSortMode) -> Unit) {
    Row(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFFEFEFF0))
            .padding(2.dp),
    ) {
        listOf(QuoteSortMode.LATEST to "최신순", QuoteSortMode.CHEAPEST to "최저가순").forEach { (m, label) ->
            val on = mode == m
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (on) MuyeonColors.surface else Color.Transparent)
                    .clickable { onSelect(m) }
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    fontFamily = customFontFamily,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 13.sp, lineHeight = 16.sp, color = MuyeonColors.textHead,
                )
            }
        }
    }
}
