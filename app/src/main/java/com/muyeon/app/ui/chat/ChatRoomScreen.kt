package com.muyeon.app.ui.chat

import com.muyeon.app.ui.chat.dealbar.DealAction
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.survey.SurveyPickerSheet
import com.muyeon.app.ui.quote.QuoteUi
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.border

/**
 * 채팅방 — iOS `ChatRoomView.swift` + `ChatRoomView+Rendering.swift` 이식(코어).
 *  말풍선(좌/우) · 낙관 전송 · 읽음표시 · 입력중 · 답장/수정 · 위로 스크롤 페이징.
 *
 * ⚠️ iOS 수치: 버블 라운드 18 / 내 버블 primary·흰글씨 / 상대 버블 F2F2F7 / 본문 15 /
 *   시간 11 secondary / 아바타 34(상대 묶음 첫 말풍선만) / 입력바 상단 구분선 + 전송 버튼 원형 34.
 */
@Composable
fun ChatRoomScreen(
    vm: ChatRoomViewModel,
    onBack: () -> Unit,
    initialSurveyDispatchId: Int? = null,   // 설문 응답 푸시 진입 — 이 설문 카드로 스크롤·강조
    initialProposalId: Int? = null,         // 약속 제안 푸시·웹 진입 — 이 제안 카드로 스크롤·강조
    /** ★ 2026-11-16 대타 카드 [공고 보기] — 채팅 창 안에서 공고 화면을 연다(부모가 고른다). */
    onOpenSubPosting: (Int) -> Unit = {},
    /** ★ 2026-11-26 ⋯ 메뉴에서 나가기가 **성공한 뒤** 불린다 — 부모가 목록에서 방을 빼고 방을 닫는다. */
    onLeft: () -> Unit = onBack,
    /** ★ 2026-12-05 상품 링크 카드 — 앱 안 브라우저(나가기 주소 · 글 번호 · 태그 번호). null 이면 보통 링크처럼 연다. */
    onOpenStyleLink: ((url: String, postId: Long?, tagId: Long?) -> Unit)? = null,
    /** ★ 2026-12-05 맨 위 상대 묶음 [글 보기] — 스타일 글. */
    onOpenStylePost: (Long) -> Unit = {},
) {
    // 채팅방에선 AI 버튼을 숨긴다 — 보내기 버튼과 겹친다(10-23 요청, iOS ChatRoomView 와 같음).
    androidx.compose.runtime.DisposableEffect(Unit) {
        com.muyeon.app.ui.assistant.AssistantOverlay.chatRooms++
        onDispose { com.muyeon.app.ui.assistant.AssistantOverlay.chatRooms = maxOf(0, com.muyeon.app.ui.assistant.AssistantOverlay.chatRooms - 1) }
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // ★ 2026-11-08 묶음 0 — 레슨 제안 예약금 결제는 결제 전용 창(iOS LessonPaymentWebView 와 같다). 채팅은 닫지 않는다.
    val proposalPay = androidx.activity.compose.rememberLauncherForActivityResult(com.muyeon.app.ui.lesson.LessonPaymentActivity.PathContract()) { paid ->
        if (paid) vm.reloadContext()
    }
    val openProposalPayment: (Int) -> Unit = { pid ->
        proposalPay.launch(
            com.muyeon.app.ui.lesson.LessonPaymentActivity.PaymentPage(
                "/lesson-proposals/$pid/payment", context.getString(com.muyeon.app.R.string.b0_lesson_payment_title),
            ),
        )
    }
    var showAttach by remember { mutableStateOf(false) }
    var showProposal by remember { mutableStateOf(false) }
    // ★ 11-10 학원 채용 채택 뒤 '채용 공고도 마감할까요?' — (quoteId, 아직 모집 중인 같이 올린 공고)
    var crossPosts by remember { mutableStateOf<Pair<Int, List<com.muyeon.app.ui.quote.QuoteCrossPost>>?>(null) }
    var showSurveyPicker by remember { mutableStateOf(false) }
    // 강사: 견적 상담 첫 채팅에 + 버튼 위 설문 안내(앱 설치 후 1회, iOS 와 같은 규칙).
    //  견적 정보(강사 측 여부)는 방을 연 뒤 늦게 도착하므로 그 값이 바뀔 때 본다.
    var showSurveyHint by remember { mutableStateOf(false) }
    // ★ 12-05 스타일 글에서 시작된 방(origin)은 띄우지 않는다: 상품 카드·문장을 가리고 레슨 상담 흐름이 아니다.
    //  출처와 견적 정보는 같은 방 상세 응답(loadDetail)에서 함께 채워지므로 여기서 둘 다 볼 수 있다.
    LaunchedEffect(vm.quoteContext?.isTeacher, vm.origin) {
        if (vm.origin?.isStyle == true) { showSurveyHint = false; return@LaunchedEffect }
        if (vm.quoteContext?.isTeacher == true && !showSurveyHint && ChatSurveyHint.consume(context)) showSurveyHint = true
    }
    var showReport by remember { mutableStateOf(false) }
    var reportMessage by remember { mutableStateOf<ChatMessage?>(null) }   // 상대 메시지 길게 누르기 → 메시지 신고
    var confirmBlock by remember { mutableStateOf(false) }
    // ★ 2026-11-26 우상단 ⋯ 시트 · 나가기 확인 팝업
    var showMenu by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    // 메시지 삭제 확인 — iOS ChatMessageActionPresentations 와 같은 문구.
    var deleteTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var reactionTarget by remember { mutableStateOf<ChatMessage?>(null) }
    // ★ 2026-12-05 길게 누르기 새 모양(ChatMessageFocusOverlay) · 전달 · 반응 더 보기 · 안전 안내.
    val focus = remember { ChatFocusState() }
    vm.styleDmLimitText = stringResource(com.muyeon.app.R.string.shopdm_send_err_limit)
    val bubbleBounds = remember { HashMap<Int, androidx.compose.ui.geometry.Rect>() }
    var forwardTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var moreReactionsTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var safetyClosed by remember(vm.roomId) { mutableStateOf(ChatSafetyNoticePref.isClosed(context, vm.roomId)) }
    // 화면 읽기(TalkBack)가 켜져 있으면 예전 아래 시트(동작 목록)를 그대로 쓴다 — 떠오르는 판은 손가락 위치 기준이라 읽기 어렵다.
    val a11y = remember { context.getSystemService(android.content.Context.ACCESSIBILITY_SERVICE) as? android.view.accessibility.AccessibilityManager }
    val openActions: (ChatMessage) -> Unit = { m ->
        // ★ 2026-12-15 안내 줄 · 카드는 [복사]만 — 복사할 글이 없으면(모양이 틀린 카드) 메뉴를 띄우지 않는다.
        val ok = ChatMessageRules.hasActionSheet(m) &&
            (!ChatMessageRules.isCopyOnly(m) || ChatCardCopyText.of(m, vm.quoteContext) != null)
        if (ok) {
            if (a11y?.isTouchExplorationEnabled == true) reactionTarget = m
            else focus.open(m, bubbleBounds[m.id] ?: androidx.compose.ui.geometry.Rect.Zero)
        }
    }
    // ★ 2026-12-15 복사 — 글은 본문, 안내 줄 · 카드는 보이는 글(ChatCardCopyText). 안드로이드 버전과 상관없이 "복사했어요"(iOS 와 같다).
    val copiedText = stringResource(com.muyeon.app.R.string.shopdm_copied)
    val copyMessage: (ChatMessage) -> Unit = { m ->
        val text = ChatCardCopyText.of(m, vm.quoteContext) ?: m.content
        if (text.isNotBlank()) {
            copyToClipboard(context, text)
            vm.toast = copiedText
        }
    }
    // ── 상단 레슨 컨텍스트(iOS lessonContextArea) 시트·확인창 상태 ──
    var showCyclesSheet by remember { mutableStateOf(false) }
    var showLegacyTimeline by remember { mutableStateOf(false) }               // 레거시 대표 진행 타임라인
    var timelineCycle by remember { mutableStateOf<ChatLessonCycle?>(null) }   // 사이클별 타임라인
    var showQuoteSummary by remember { mutableStateOf(false) }
    var showAcceptConfirm by remember { mutableStateOf(false) }
    var teacherReviewInfo by remember { mutableStateOf(false) }
    var showLessonComplete by remember { mutableStateOf(false) }   // ★ 11-14 강사 [레슨 완료] 확인창

    LaunchedEffect(vm.roomId) { vm.start() }

    // ── 카드 찾아가기(iOS attemptSurveyJump·attemptProposalJump·highlightSurveyCard) ──
    //  대상이 아직 로드되지 않았으면 이전 메시지를 더 불러오며 찾고, 찾으면 스크롤 후 잠깐 흔들어 강조한다.
    var jumpTarget by remember {
        mutableStateOf(
            initialSurveyDispatchId?.let { CardJumpTarget.Survey(it) }
                ?: initialProposalId?.let { CardJumpTarget.Proposal(it) },
        )
    }
    var jumpLoadCount by remember { mutableIntStateOf(0) }   // 실패 반복 시 무한 재조회 방지
    var highlightId by remember { mutableStateOf<Int?>(null) }
    // ★ 2026-11-04 PACERA: 남의 사이트 링크 → "공유된 웹사이트" 확인 시트.
    var externalLink by remember { mutableStateOf<String?>(null) }

    // 화면 복귀(다른 화면·백그라운드에서 돌아옴) — 그 사이 놓친 메시지를 순번 기준으로 채운다.
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            // ★ 2026-12-15 다른 창(결제 창 · 다른 화면 · 백그라운드)이 덮으면 길게 누르기 판을 닫는다 — 돌아왔을 때 판이 남아 화면을 막지 않게.
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) focus.clear()
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                vm.onResume()
                // ★ 2026-11-16 대타 방 — 지원서·공고 화면에서 확정·취소하고 돌아오면 카드 상태가 바뀐다.
                if (vm.subContexts.isNotEmpty()) vm.reloadContext()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            focus.clear()
        }
    }

    // 방에서 연 네이티브 화면에서 돌아오면 바뀐 것만 다시 읽는다(결과 키 — 타이머 없음).
    //  · 레슨 상세(LESSONS·LESSON_SCHEDULE): 일정 카드·방 상단 맥락이 바뀔 수 있다 → reloadContext
    //  · 설문(CHAT_ROOM): 설문 카드 응답 상태가 바뀐다 → 메시지 첫 페이지 + 맥락 재조회
    val lessonLauncher = com.muyeon.app.result.rememberResultLauncher { keys ->
        if (com.muyeon.app.result.ResultKeys.LESSONS in keys ||
            com.muyeon.app.result.ResultKeys.LESSON_SCHEDULE in keys
        ) vm.reloadContext()
    }
    val surveyLauncher = com.muyeon.app.result.rememberResultLauncher { keys ->
        if (com.muyeon.app.result.ResultKeys.CHAT_ROOM in keys) vm.reloadMessagesAndContext()
    }
    // 받은 견적 상세(채택·재요청 등)에서 돌아오면 방 맥락(진행 카드·배너)을 다시 읽는다.
    val quoteLauncher = com.muyeon.app.result.rememberResultLauncher { vm.reloadContext() }
    // 잠긴 방 '다시 레슨 요청하기' — 문진에서 돌아오면(보냈든 닫았든) 방 상세·최신 메시지를 다시 읽는다.
    //  요청을 보내 방이 다시 열리면 서버 room-refresh 도 오지만, 복귀 직후 상태를 바로 맞추려고 한 번 더 읽는다.
    val reRequestLauncher = com.muyeon.app.result.rememberResultLauncher { vm.reloadMessagesAndContext() }

    /**
     * 상대 공개 프로필 — iOS PublicProfileView(userId: recipientId, src: "chat", hideCta: true).
     *  강사가 아니면 서버가 404 를 돌려주고 프로필 화면이 "불러오지 못했어요" 를 표시한다(iOS 와 같다).
     */
    fun openOpponentProfile() {
        val uid = vm.opponentId
        if (uid <= 0) return
        com.muyeon.app.ui.resume.ResumeActivity.startProfile(context, uid, "chat")
    }

    // ── 상단 레슨 컨텍스트 동작 — iOS ChatRoomView+Rendering 의 handleProgressPrimary 등과 같은 분기 ──

    /** 레슨 일정 상세(확정·완료·취소는 상세 화면이 담당). */
    fun openLesson(lessonId: Int) {
        lessonLauncher.launch(com.muyeon.app.ui.lesson.LessonActivity.detailIntent(context, lessonId))
    }

    /**
     * 강사 [일정 확정하기/일정 정하기] — iOS 는 일정 확정 폼(LessonEditView)을 띄운다.
     *  AOS 는 같은 확정 기능(PENDING → SCHEDULED)이 레슨 일정 상세에 있으므로 상세로 연다.
     */
    fun openProgressSchedule(prog: ChatLessonProgress) {
        prog.lessonId?.let { openLesson(it) }
    }

    /**
     * 고객 [후기 보내기] — ★ 2026-11-14 채팅방을 닫지 않고 빠른 후기(얼굴 → 사유 → 글 → 완료)를 띄운다.
     *  돌아오면 상단 바를 다시 읽는다. 긴 후기 폼은 빠른 후기의 '자세히 쓰기'.
     */
    fun openReviewPage() {
        val teacherId = vm.opponentId
        if (teacherId == 0) return
        quoteLauncher.launch(
            com.muyeon.app.ui.review.quick.QuickReviewActivity.intent(
                context, teacherId, vm.title.ifBlank { "강사" }, vm.dealLessonLine,
            ),
        )
    }

    /** 후기 진입 — ★ 2026-11-16 지금 유형과 상관없이 바로 연다(후기 자격은 서버가 "그 요청을 한 사람"으로 판단). */
    fun startReviewFlow() = openReviewPage()

    fun handleProgressPrimary(prog: ChatLessonProgress, isTeacher: Boolean) {
        when (prog.step) {
            "DONE" -> if (isTeacher) teacherReviewInfo = true else startReviewFlow()
            "SCHEDULED" -> prog.lessonId?.let { openLesson(it) }
            // ★ 11-10 학원 채용(HIRE)은 채택 = 채용 확정 — 일정 단계가 없다(서버도 약속 제안을 400 으로 막는다).
            // ★ 2026-12-15 약속잡기는 강사만 — 회원은 강사가 보낸 약속을 기다린다(버튼 없음).
            "ACCEPTED" -> if (!vm.acceptIsHire && isTeacher) openProgressSchedule(prog)
            // 채팅방을 나가지 않고 바로 채택 — 대화 종료·요청 마감이면 서버가 거절하므로 열지 않는다.
            else -> if (!isTeacher && !vm.acceptBlockedFor(vm.acceptTarget)) showAcceptConfirm = true
        }
    }

    /** 메시지 id 로 목록 위치를 찾아 스크롤한다(상단 '이전 메시지 로딩' 줄이 있으면 한 칸 밀린다). */
    suspend fun scrollToMessage(id: Int): Boolean {
        val i = vm.messages.indexOfFirst { it.id == id }
        if (i < 0) return false
        val offset = if (vm.isLoadingMore) 1 else 0
        listState.animateScrollToItem(i + offset)
        return true
    }

    /** 인용 상자 → 원문으로 스크롤하고 잠깐 강조(PACERA scrollToSeq). 화면에 받아 둔 메시지에 없으면 조용히 알린다. */
    fun jumpToReply(id: Int) {
        scope.launch {
            if (!scrollToMessage(id)) { vm.toast = "원문이 화면에 없어요"; return@launch }
            highlightId = id
            kotlinx.coroutines.delay(1200)
            if (highlightId == id) highlightId = null
        }
    }

    /** 말풍선 링크 — 무용연 링크는 앱 안 링크 처리, 남의 사이트는 확인 시트, 그 밖(전화 등)은 시스템으로. */
    fun openChatLink(url: String) {
        when {
            isMuyeonLink(url) -> openMuyeonLinkInApp(context, url)
            isExternalWebLink(url) -> externalLink = url
            else -> openExternal(context, url)
        }
    }

    /** ★ 2026-12-05 상품 링크 카드 — 앱 안 브라우저(글쓴이 줄과 함께). 부모가 없으면 보통 링크처럼. */
    fun openLinkCard(card: com.muyeon.app.ui.shopdm.ChatLinkCardContent) {
        val open = onOpenStyleLink
        if (open != null) open(card.openUrl, card.postId, card.tagId) else openChatLink(card.openUrl)
    }

    LaunchedEffect(jumpTarget, vm.messages.size, vm.isLoadingMore, vm.initialLoaded) {
        val target = jumpTarget ?: return@LaunchedEffect
        if (!vm.initialLoaded || vm.isLoadingMore) return@LaunchedEffect
        val id = vm.messages.firstOrNull { target.matches(it) }?.id
        when {
            id != null -> {
                jumpTarget = null
                jumpLoadCount = 0
                // 키 변경으로 이 효과가 취소돼도 스크롤·강조는 끝까지 진행되도록 화면 범위에서 실행한다.
                scope.launch {
                    kotlinx.coroutines.delay(450)   // 첫 로드 직후 하단 스크롤과 겹치지 않게(iOS 0.45초)
                    if (!scrollToMessage(id)) return@launch
                    kotlinx.coroutines.delay(350)
                    highlightId = id
                    kotlinx.coroutines.delay(700)
                    if (highlightId == id) highlightId = null
                }
            }
            vm.hasMore && jumpLoadCount < MAX_JUMP_LOADS -> {
                jumpLoadCount++
                vm.loadMore()
            }
            else -> { jumpTarget = null; jumpLoadCount = 0 }   // 못 찾으면 포기(방은 이미 열려 있다)
        }
    }

    /** 견적 헤더 탭 — 견적 카드로 스크롤. 재입장으로 카드가 숨겨진 방은 서버 컨텍스트 요약 시트. */
    fun onQuoteHeader() {
        if (vm.quoteCardHiddenByRejoin) {
            showQuoteSummary = true
            return
        }
        val id = vm.firstQuoteCardId ?: return
        scope.launch { scrollToMessage(id) }
    }

    // ── 하단 자동 스크롤 ──
    //  · 마지막 메시지 id 기준 — 이전 메시지를 위에 붙일 때(id 변화 없음)는 내려가지 않는다.
    //  · 내 전송·전송 대기 말풍선 → 항상 하단으로.
    //  · 상대 새 메시지 → 이미 하단 근처를 보고 있을 때만 따라 내려간다(위 기록을 읽는 중이면 위치 유지).
    //  · 첫 로드 → 하단으로 즉시 이동.
    var prevLastId by remember { mutableStateOf<Int?>(null) }
    var prevPendingCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(vm.messages.lastOrNull()?.id, vm.pending.size) {
        val lastMsg = vm.messages.lastOrNull()
        val total = vm.messages.size + vm.pending.size
        val before = prevLastId
        val pendingGrew = vm.pending.size > prevPendingCount
        prevLastId = lastMsg?.id
        prevPendingCount = vm.pending.size
        if (total == 0) return@LaunchedEffect
        val offset = if (vm.isLoadingMore) 1 else 0
        val lastIndex = total - 1 + offset
        if (before == null) {
            listState.scrollToItem(lastIndex)
            return@LaunchedEffect
        }
        val mine = pendingGrew || (lastMsg != null && lastMsg.id != before && lastMsg.senderId == vm.currentUserId)
        // 직전 마지막 메시지가 화면 하단 근처(2칸 이내)에 보였으면 '하단을 보고 있던 중' 으로 본다.
        val prevIndex = vm.messages.indexOfFirst { it.id == before }.takeIf { it >= 0 }?.plus(offset)
        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
        val nearBottom = prevIndex == null || lastVisible >= prevIndex - 2
        if (mine || nearBottom) listState.animateScrollToItem(lastIndex)
    }

    // 키보드가 열리면(adjustResize 로 목록 높이가 줄어듦) 하단으로 — iOS 와 같다.
    //  답장 배너·칩 정도의 작은 변화는 무시하도록 일정 높이 이상 줄었을 때만 반응한다.
    // ★ 2026-12-04 그보다 작은 변화(위 거래 바·카드가 늦게 붙거나 빠짐, 답장 배너)는 아래 기준을 지킨다 —
    //  목록 칸이 줄거나 는 만큼 스크롤해서 화면 아래쪽 말풍선이 제자리에 있게(위에서 붙은 바가 메시지를 밀어 내리지 않게).
    // ★ 12-14 입력창 위 판 높이 — 목록 아래 여백으로 쓰고, 맨 아래를 보고 있었으면 높이가 바뀐 뒤 맨 아래로 다시 맞춘다.
    val overlayInset = rememberChatOverlayInset(listState)

    val keyboardThresholdPx = with(androidx.compose.ui.platform.LocalDensity.current) { 120.dp.roundToPx() }
    LaunchedEffect(listState) {
        var prevHeight = 0
        snapshotFlow { listState.layoutInfo.viewportSize.height }
            .collect { h ->
                val delta = if (prevHeight > 0) prevHeight - h else 0
                val shrunk = delta >= keyboardThresholdPx
                prevHeight = h
                val total = listState.layoutInfo.totalItemsCount
                if (shrunk && total > 0) listState.animateScrollToItem(total - 1)
                else if (delta != 0 && total > 0) listState.scrollBy(delta.toFloat())
            }
    }

    // 위로 끝까지 → 이전 페이지
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .collect { if (it <= 1) vm.loadMore() }
    }

    // 강사 쪽 견적 채팅방은 레슨 제공 유형(강사·학원, 명부의 무용수)에서만 연다(알림·채팅 목록 어디서 들어오든 — 웹·iOS 와 같은 규칙).
    //  ★ 2026-11-14 예전엔 전환 버튼이 웹 /chat/:id 로 넘겼는데, 그 주소가 다시 이 네이티브 방을 열어
    //   유형은 그대로인 채 같은 안내만 반복됐다. 이제 이 자리에서 서버에 강사 유형을 저장하고 바로 방을 보여 준다.
    //  ★ 2026-11-16 지금 유형은 유형 알림(ActiveRole.type)을 구독한다 — 전환하면 바로 다시 그려진다(예전 roleEpoch 우회 제거).
    val activeType = com.muyeon.app.ui.common.rememberActiveType()
    var switching by remember { mutableStateOf(false) }
    if (vm.quoteContext?.isTeacher == true &&
        !com.muyeon.domain.model.member.LessonProviders.canProvide(activeType)
    ) {
        ProviderSwitchGate(
            onBack = onBack,
            onSwitch = {
                if (switching) return@ProviderSwitchGate
                switching = true
                scope.launch {
                    // ★ 2026-11-16 가진 레슨 제공 유형 중 첫째(강사 → 학원 → 명부 순)로, 셸 단일 전환 함수를 지나 바꾼다
                    //  (탭바·MY가 같이 바뀌고 전환 토스트도 셸이 띄운다). 예전엔 순서대로 서버 저장을 시도해 셸이 몰랐다.
                    val held = com.muyeon.app.ui.common.TypeGate.firstHeld(context, com.muyeon.domain.model.member.TypeFeature.LESSON_PROVIDE)
                    val type = held?.takeIf { com.muyeon.app.ui.common.ShellTypeSwitch.switchTo(context, it) }
                    switching = false
                    if (type != null) {
                        vm.reloadMessagesAndContext()
                    } else {
                        android.widget.Toast.makeText(context, "강사 유형으로 바꾸지 못했어요. MY에서 강사 유형을 먼저 추가해 주세요.", android.widget.Toast.LENGTH_LONG).show()
                    }
                }
            },
        )
        return
    }

    // ★ 2026-12-14 채팅 예약금 — 설정 시트·확인 창·결제 창(결과를 받은 뒤 방 새로 고침). deposit null 이면 아무것도 안 그린다.
    val deposit = com.muyeon.app.ui.chat.deposit.rememberChatDepositHost(vm)
    val depositBusy by deposit.vm.busy.collectAsState()

    // ★ 2026-12-15 시트 · 확인 창이 뜨면 길게 누르기 판을 닫는다 — 판이 그 위를 덮어 막지 않게.
    val depositSheet by deposit.vm.sheet.collectAsState()
    val depositConfirm by deposit.vm.confirm.collectAsState()

    // ★ 2026-12-19 AI 추천 칩(기획안 5 · 6절) — 서버가 미리 만든 칩을 방 정보 · 소켓으로 받기만 한다(칩 ViewModel 이 따로 가진다).
    val chipsVm: com.muyeon.app.ui.chat.chips.ChatChipsViewModel =
        org.koin.androidx.compose.koinViewModel(key = "chips-${vm.roomId}") { org.koin.core.parameter.parametersOf(vm.roomId) }
    LaunchedEffect(vm.roomHints) { vm.roomHints?.let { (supported, hints) -> chipsVm.onRoomHints(supported, hints) } }
    val lastConversation = vm.messages.lastOrNull { it.type != "SYSTEM" }
    // 보내는 중인 글이 있으면 내가 마지막(시안 E — 칩 없음).
    val lastIsMine: Boolean? = if (vm.pending.isNotEmpty()) true else lastConversation?.let { it.senderId == vm.currentUserId }
    LaunchedEffect(lastConversation?.id, lastIsMine) {
        chipsVm.onLastOtherMessage(lastConversation?.takeIf { lastIsMine == false }?.id)
    }
    // 기능 칩은 그 기능을 지금 쓸 수 있을 때만 — 약속 제안은 첨부 시트와 같은 조건, 이력서는 상대 프로필을 열 수 있을 때.
    val canProposeLesson = !vm.isHire && (vm.quoteContext?.isTeacher == true ||
        (vm.quoteContext == null && com.muyeon.domain.model.member.LessonProviders.canProvide(activeType)))
    val allowedChipActions = buildSet {
        if (canProposeLesson) add(com.muyeon.app.ui.chat.chips.ChatChipAction.LESSON_PROPOSAL)
        if (vm.canOpenOpponentProfile) add(com.muyeon.app.ui.chat.chips.ChatChipAction.RESUME)
    }
    val chipsState = chipsVm.state
    val aiLine = (chipsState as? com.muyeon.app.ui.chat.chips.ChatChipsUiState.Content)
        ?.let { com.muyeon.app.ui.chat.chips.ChatChipRules.line(it.chips, allowedChipActions) }.orEmpty()
    val quickVisible = vm.quickReplies.isNotEmpty() && !vm.hasMyMessage && vm.input.isEmpty() &&
        vm.editingMessage == null && vm.replyingTo == null
    val aiVisible = aiLine.isNotEmpty() && com.muyeon.app.ui.chat.chips.ChatChipRules.visible(
        chipsState, inputEmpty = vm.input.isEmpty(), editing = vm.editingMessage != null, lastIsMine = lastIsMine,
    )
    // 옛 서버만 보낸 글을 알린다(새 서버는 다음 글을 보고 그대로 보냄 · 고쳐 보냄 · 안 씀을 스스로 기록).
    SideEffect { vm.onTextSent = { text -> chipsVm.onSent(text) } }
    // 칩 줄 자리 — 칩이 생길 수 있는 방(방 정보 hints 있음)과 빠른 답변이 있는 방만. 그 밖의 방(스타일 · 공간 · 커뮤니티 등)은 자리를 만들지 않는다.
    val chipSlotReserved = com.muyeon.app.ui.chat.chips.ChatChipRules.slotReserved(
        chipsVm.hintsSupported, chipsVm.roomHints, vm.myRole, hasQuickReplies = vm.quickReplies.isNotEmpty(),
    )
    LaunchedEffect(vm.input.isEmpty()) { if (vm.input.isEmpty()) chipsVm.onInputCleared() }
    val proposalLabel = stringResource(com.muyeon.app.R.string.chat_chips_action_lesson_proposal)
    val resumeLabel = stringResource(com.muyeon.app.R.string.chat_chips_action_resume)
    fun chipActionLabel(a: com.muyeon.app.ui.chat.chips.ChatChipAction): String = when (a) {
        // 서버 이름(text)이 있으면 그것 — 화면 쪽에서 c.text 가 비었을 때만 이 이름을 쓴다.
        com.muyeon.app.ui.chat.chips.ChatChipAction.LESSON_PROPOSAL -> proposalLabel
        com.muyeon.app.ui.chat.chips.ChatChipAction.RESUME -> resumeLabel
    }
    /** 칩 누름 — 글 칩은 입력창에 채우기만(자동 전송 없음), 기능 칩은 그 기능을 기존 경로로 연다. */
    fun onAiChip(c: com.muyeon.app.ui.chat.chips.ChatChip) {
        val fill = chipsVm.pick(c)
        if (fill != null) { vm.onInputChange(fill); return }
        when (c.action) {
            com.muyeon.app.ui.chat.chips.ChatChipAction.LESSON_PROPOSAL -> showProposal = true
            // 지원자 이력서 — 공고 번호 · 지원 번호가 있으면 앱의 지원자 이력서 화면, 없으면 상대 프로필.
            com.muyeon.app.ui.chat.chips.ChatChipAction.RESUME -> {
                val pr = c.params
                if (pr?.postingId != null && pr.applicationId != null) {
                    com.muyeon.app.ui.resume.ResumeActivity.startApplicant(context, pr.postingId, pr.applicationId, "JOB")
                } else openOpponentProfile()
            }
            null -> Unit
        }
    }
    val modalOpen = showMenu || confirmLeave || showAttach || showProposal || showSurveyPicker || showReport || confirmBlock ||
        showCyclesSheet || showLegacyTimeline || timelineCycle != null || showQuoteSummary || showAcceptConfirm ||
        teacherReviewInfo || showLessonComplete || externalLink != null || crossPosts != null || vm.chatLimit != null ||
        depositSheet != null || depositConfirm != null
    LaunchedEffect(modalOpen) { if (modalOpen) focus.clear() }

    /** ★ 2026-11-14 상단 고정 바 버튼 — 기존 동작(채택 확인·약속 작성·레슨 상세·후기)을 그대로 쓴다. */
    fun onDealAction(a: com.muyeon.app.ui.chat.dealbar.DealAction) {
        if (deposit.onDealAction(a)) return
        when (a) {
            DealAction.VIEW_QUOTES, DealAction.VIEW_MY_QUOTE -> onQuoteHeader()
            DealAction.ACCEPT, DealAction.HIRE -> {
                vm.acceptTarget = vm.dealCycle?.takeIf { !it.isProposal && !it.isTeacher && !it.matched }
                if (!vm.acceptBlockedFor(vm.acceptTarget)) showAcceptConfirm = true
            }
            DealAction.SCHEDULE -> showProposal = true
            DealAction.CHECK_PROPOSAL -> vm.pendingProposalMessageId?.let { id -> jumpToReply(id) }
            DealAction.VIEW_LESSON -> vm.dealLessonId?.let { openLesson(it) }
            DealAction.COMPLETE_LESSON -> if (vm.dealLessonId != null) showLessonComplete = true
            DealAction.REVIEW -> startReviewFlow()
            DealAction.CALL -> vm.contact.phone?.let { com.muyeon.app.ui.chat.dealbar.dialPhone(context, it) }
            DealAction.ACADEMY_INFO -> openOpponentProfile()
            DealAction.DEPOSIT_PAY, DealAction.DEPOSIT_ASK, DealAction.DEPOSIT_SET, DealAction.DEPOSIT_CHANGE -> Unit
        }
    }

    // ★ 2026-11-16 대타 카드 버튼(확정·지원 취소·확정 취소·보기) — 확인창도 여기서 뜬다.
    val onSubAction = com.muyeon.app.ui.chat.dealbar.rememberSubActionHost(vm, onOpenSubPosting)

    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier.fillMaxSize().background(MuyeonColors.surface)
            // ★ 12-05 길게 누르기 — 뒤를 흐린다(Android 12+ RenderEffect, 그 아래는 판이 어둡게만).
            .then(if (focus.backdrop > 0f) Modifier.blur((14f * focus.backdrop).dp) else Modifier),
    ) {
        RoomNavBar(
            vm, onBack,
            onOpenProfile = { openOpponentProfile() },
            // 이미 열려 있거나 나가는 중이면 무시(연타로 시트가 두 번 열리지 않게).
            onOpenMenu = { if (!showMenu && !vm.leaving) showMenu = true },
        )

        // ★ 2026-11-14 상단 고정 바(당근 거래 바) — 역할별 할 일 버튼. 판정은 ChatDealBarResolver, 동작은 onDealAction.
        com.muyeon.app.ui.chat.dealbar.ChatDealBarArea(
            vm = vm,
            onAction = { onDealAction(it) },
            onOpenCycles = { showCyclesSheet = true },
            onProposalChanged = { vm.reloadContext() },
            onOpenProposalPayment = openProposalPayment,
            onSubAction = onSubAction,
            depositBusy = depositBusy,
        )

        // 메시지 목록 빈 곳을 누르면 키보드를 내린다(iOS 와 같다, PACERA c5611acf).
        //  스크롤(움직임)·말풍선 탭·꾹 누르기(자식이 소비)는 건드리지 않는다 — Final 단계에서 소비되지 않은 탭만 본다.
        val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
        val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFFF7F7F8))
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val final = PointerEventPass.Final
                        val down = awaitFirstDown(requireUnconsumed = false, pass = final)
                        while (true) {
                            val change = awaitPointerEvent(final).changes.firstOrNull { it.id == down.id } ?: break
                            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                            if (!change.pressed) {
                                if (!change.isConsumed) {
                                    focusManager.clearFocus()
                                    keyboard?.hide()
                                }
                                break
                            }
                        }
                    }
                },
        ) {
            // ★ 2026-12-04 첫 로드 전에는 가운데 스피너만 — 방 정보(위 거래 바)가 먼저 자리 잡은 뒤 메시지를 그린다.
            //  첫 로드가 실패하면 예전처럼 빈 목록(스피너가 남지 않게).
            var firstLoadStarted by remember { mutableStateOf(false) }
            if (vm.isLoading) firstLoadStarted = true
            val waitingFirst = !vm.initialLoaded && !firstLoadStarted
            if ((vm.isLoading || waitingFirst) && vm.messages.isEmpty() && vm.pending.isEmpty()) {
                CircularProgressIndicator(
                    color = MuyeonColors.primary,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    // ★ 12-14 아래 여백 = 입력창 위 판(AI 추천 칩 · 빠른 답변 · 설문 안내) 높이만큼 더 — 판이 마지막 말풍선을 가리지 않게.
                    contentPadding = PaddingValues(
                        start = 12.dp, end = 12.dp, top = 12.dp,
                        bottom = 12.dp + with(androidx.compose.ui.platform.LocalDensity.current) { overlayInset.heightPx.toDp() },
                    ),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (vm.isLoadingMore) {
                        item(key = "loading-more") {
                            Box(Modifier.fillMaxWidth().padding(8.dp), Alignment.Center) {
                                CircularProgressIndicator(Modifier.size(20.dp), color = MuyeonColors.primary, strokeWidth = 2.dp)
                            }
                        }
                    }
                    // ★ 2026-12-05 맨 위 상대 묶음 — 출처가 있는 방(스타일 글 등)에서 위로 끝까지 올리면.
                    if (vm.origin != null && vm.initialLoaded && !vm.hasMore) {
                        item(key = "intro-header") {
                            ChatRoomIntroHeader(
                                name = vm.title,
                                image = vm.partyImage,
                                origin = vm.origin,
                                isBrand = vm.counterpartBrand != null,
                                // ★ 12-06 브랜드 간판 방은 [프로필 보기]를 숨긴다(간판 뒤 개인 프로필 비노출).
                                onOpenProfile = if (vm.canOpenOpponentProfile) { { openOpponentProfile() } } else null,
                                onOpenPost = onOpenStylePost,
                            )
                        }
                    }
                    // key = 메시지 id — 위에 이전 메시지가 붙어도 보고 있던 위치가 유지된다.
                    items(vm.messages.size, key = { vm.messages[it].id }) { i ->
                        val m = vm.messages[i]
                        // ★ PACERA 묶음 — 날짜가 바뀌면 구분선, 같은 사람·같은 분이면 아바타·이름은 첫 말풍선에만, 시간은 마지막에만.
                        val divider = ChatGrouping.dayDivider(vm.messages, i)
                        val prev = vm.messages.getOrNull(i - 1)
                        val next = vm.messages.getOrNull(i + 1)
                        val startsGroup = divider != null || !ChatGrouping.continuesGroup(prev, m)
                        val endsGroup = ChatGrouping.dayDivider(vm.messages, i + 1) != null || !ChatGrouping.continuesGroup(m, next)
                        Column {
                        divider?.let { ChatDateDivider(it) }
                        // ★ 12-05 말풍선 줄의 자리 — 길게 누르면 여기서 떠오른다.
                        Box(Modifier.onGloballyPositioned { bubbleBounds[m.id] = it.boundsInRoot() }) {
                        MessageBubble(
                            message = m,
                            isMine = m.senderId == vm.currentUserId,
                            opponentImage = vm.partyImage,
                            opponentIsBrand = vm.counterpartBrand != null,
                            onOpenProfile = { if (vm.canOpenOpponentProfile) openOpponentProfile() },
                            showAvatar = startsGroup && m.senderId != vm.currentUserId,
                            // PACERA iOS showsTimeLabel — 묶음 마지막 줄이거나 고친 글(수정됨)이면 시간.
                            showTime = endsGroup || (m.isEdited && !m.isDeleted),
                            replyQuote = replyQuoteModel(m, vm.messages),
                            onReplyQuoteClick = { id -> jumpToReply(id) },
                            read = isReadByOpponent(m, vm.opponentLastReadAt),
                            currentUserId = vm.currentUserId,
                            // 예약금 결제는 웹 결제 화면(iOS LessonPaymentWebView 와 같은 경로)으로 넘긴다.
                            onOpenProposalPayment = openProposalPayment,
                            deposit = deposit,
                            depositBusy = depositBusy,
                            token = vm.tokenForCards,
                            onLongPress = { openActions(m) },
                            // 잠긴 방은 반응 칩을 눌러도 토글하지 않는다(서버 ROOM_LOCKED — 보기만).
                            onToggleReaction = if (vm.locked) null else { emoji -> vm.toggleReaction(m, emoji) },
                            onOpenLink = { url -> openChatLink(url) },
                            onProposalChanged = { vm.reloadContext() },
                            quoteContext = vm.quoteContext,
                            onOpenProvider = { id, isAcademy ->
                                if (isAcademy) {
                                    com.muyeon.app.ui.academy.AcademyProfileActivity.start(context, id)
                                } else {
                                    // 채팅 맥락 — 열람기록 제외·CTA 숨김(iOS src:"chat", hideCta:true).
                                    com.muyeon.app.ui.resume.ResumeActivity.startProfile(context, id, "chat")
                                }
                            },
                            // 네이티브 설문 화면. 내가 보낸 카드(강사)면 열람만, 받은 쪽이면 응답 가능
                            //  — iOS SurveyOpen(canRespond: !isMine) 과 같은 규칙.
                            onOpenSurvey = { did ->
                                surveyLauncher.launch(
                                    com.muyeon.app.ui.survey.SurveyActivity.intent(
                                        context, did, canRespond = m.senderId != vm.currentUserId,
                                    ),
                                )
                            },
                            onOpenLesson = { lid ->
                                lessonLauncher.launch(com.muyeon.app.ui.lesson.LessonActivity.detailIntent(context, lid))
                            },
                            // 설문 응답·수정 알림 탭 → 같은 설문 카드로 스크롤·강조(iOS SurveyUpdateBubble).
                            onSurveyUpdate = { did -> jumpTarget = CardJumpTarget.Survey(did) },
                            highlighted = highlightId == m.id,
                            onOpenCard = { card -> openLinkCard(card) },
                        )
                        }
                        }
                    }
                    items(vm.pending.size, key = { "pending-" + vm.pending[it].localId }) { i ->
                        PendingBubble(vm.pending[i]) { vm.retry(vm.pending[i]) }
                    }
                    // ★ 2026-11-14 대화 시작 전 안내 — 두 사람이 아직 글을 주고받지 않았을 때만.
                    if (vm.initialLoaded && !vm.locked && vm.pending.isEmpty() &&
                        com.muyeon.app.ui.chat.dealbar.chatHasNoConversation(vm.messages.map { it.type })
                    ) {
                        item(key = "empty-notice") { com.muyeon.app.ui.chat.dealbar.ChatEmptyNotice(vm.pair, vm.myRole) }
                    }
                }
            }

            // ★ 2026-12-04 입력바 위에 붙는 것(사진 보내는 중 · AI 추천 칩 · 빠른 답변 칩 · 설문 안내)은 목록 위에 뜨는 판 —
            //  서버 응답으로 늦게 붙거나 빠져도 목록 높이·스크롤이 바뀌지 않는다(예전엔 목록과 입력바 사이에 끼어 메시지를 밀었다).
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .onSizeChanged { overlayInset.onOverlaySize(it.height) },
            ) {
                if (vm.isUploadingMedia) {
                    Text(
                        "사진 보내는 중…",
                        fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 14.sp,
                        color = MuyeonColors.textSub,
                        modifier = Modifier.align(Alignment.End).padding(end = 16.dp, bottom = 4.dp),
                    )
                }
                if (showSurveyHint && !vm.locked && vm.editingMessage == null) {
                    ChatSurveyHintBubble(
                        onOpen = { showSurveyHint = false; showSurveyPicker = true },
                        onClose = { showSurveyHint = false },
                    )
                }
                // ★ 2026-12-19 입력창 바로 위 칩 자리(빠른 답변 · AI 추천) — 칩이 생길 수 있는 방이면 늘 같은 높이로 자리를 차지하고
                //  보였다 숨기기는 투명도(0.2초)만. 칩 없는 방 · 잠긴 방 · 요청 받은 방은 자리를 두지 않는다(방 성격이라 대화 중엔 안 바뀜).
                if (chipSlotReserved && !vm.locked && !vm.isRequestPending) {
                    com.muyeon.app.ui.chat.chips.ChatChipSlot(
                        quickReplies = vm.quickReplies,
                        quickVisible = quickVisible,
                        onQuick = { vm.sendQuick(it) },
                        aiChips = aiLine,
                        aiVisible = aiVisible,
                        actionLabel = { a -> chipActionLabel(a) },
                        onAiChip = { c -> onAiChip(c) },
                    )
                }
            }

            // 안내 문구(복사·신고·전송 거절 사유 등) — 견적 화면과 같은 하단 캡슐 토스트.
            vm.toast?.let { com.muyeon.app.ui.quote.ToastBubble(it, Modifier.align(Alignment.BottomCenter)) }
        }

        // 수정 중이면 입력바 대신 수정 카드(iOS MessageEditCard), 아니면 답장 배너 + 입력바.
        val editing = vm.editingMessage
        if (vm.locked) {
            // 대화 종료 방(요청 취소·다른 강사 채택·만료) — 입력창 대신 안내 띠. 서버도 전송을 막는다.
            val re = vm.reRequest
            ChatLockedBar(
                vm.lockNotice,
                // 같은 강사·종류로 지정(1:1) 견적 문진 — 강사 프로필 '레슨 요청'과 같은 진입(ResumeActivity onRequestQuote).
                onReRequest = re?.let { r ->
                    {
                        reRequestLauncher.launch(
                            com.muyeon.app.ui.quote.QuoteWizardActivity.intent(context, r.categoryId, r.teacherId.toString()),
                        )
                    }
                },
            )
        } else if (vm.isRequestPending) {
            // ★ 2026-12-05 요청 받은 방 — 입력칸 대신 [수락]·[삭제]·[차단].
            val failText = stringResource(com.muyeon.app.R.string.shopdm_request_failed)
            ChatRequestActionBar(
                name = vm.title,
                busy = vm.requestBusy,
                onAccept = { vm.acceptRequest(failText) },
                onDelete = { vm.declineRequest(failText) { onLeft() } },
                onBlock = { confirmBlock = true },
            )
        } else if (editing != null) {
            MessageEditCard(
                original = editing.content,
                text = vm.input,
                onTextChange = vm::onInputChange,
                onCancel = { vm.cancelCompose() },
                onSave = { vm.send() },
            )
        } else {
            // ★ 2026-12-05 입력칸 위 안전 안내 — 출처가 있는 방(스타일 글 등), 닫으면 방마다 기억.
            if (vm.origin != null && !safetyClosed) {
                ChatSafetyNotice(onClose = { safetyClosed = true; ChatSafetyNoticePref.close(context, vm.roomId) })
            }
            ReplyBanner(vm)
            ChatInputBar(vm, onAttach = { showSurveyHint = false; showAttach = true })
        }
    }
    // ★ 2026-12-05 길게 누르기 새 모양 — 화면 위 판(뒤 흐림·말풍선 떠오름·반응 줄·메뉴).
    focus.target?.let { m ->
        val mine = m.senderId == vm.currentUserId
        val hideFail = stringResource(com.muyeon.app.R.string.shopdm_hide_failed)
        ChatMessageFocusOverlay(
            state = focus,
            message = m,
            isMine = mine,
            actions = ChatMessageRules.actions(m, mine, canBlock = vm.opponentId > 0, locked = vm.locked),
            timeLabel = focusTimeLabel(m.createdAt),
            bubble = {
                MessageBubble(
                    message = m, isMine = mine, opponentImage = vm.partyImage, opponentIsBrand = vm.counterpartBrand != null, onOpenProfile = {},
                    showAvatar = !mine, read = isReadByOpponent(m, vm.opponentLastReadAt), currentUserId = vm.currentUserId,
                    onOpenProposalPayment = {}, token = vm.tokenForCards, onLongPress = {}, onToggleReaction = null,
                    onOpenLink = {}, onProposalChanged = {}, onOpenProvider = { _, _ -> }, onOpenSurvey = {}, onOpenLesson = {},
                    onSurveyUpdate = {}, highlighted = false, showTime = true, replyQuote = replyQuoteModel(m, vm.messages),
                    onOpenCard = {}, quoteContext = vm.quoteContext,
                )
            },
            onReact = { emoji -> vm.toggleReaction(m, emoji) },
            onMoreReactions = { moreReactionsTarget = m },
            onReply = { vm.startReply(m) },
            onEdit = { vm.startEdit(m) },
            onCopy = { copyMessage(m) },
            onForward = { forwardTarget = m },
            onHide = { vm.hideMessage(m, hideFail) },
            onUnsend = { deleteTarget = m },
            onReport = { reportMessage = m },
            onBlock = { confirmBlock = true },
        )
    }
    }

    if (showAttach) {
        ChatAttachSheet(
            showSurvey = vm.quoteContext?.isTeacher == true,
            // 견적 방은 강사만, 그 밖의 방은 레슨 제공 유형만 약속 제안 가능(iOS 와 같은 조건).
            //  ★ 2026-12-15 회원은 견적 방에서 약속을 보내지 않는다(강사가 일정에 맞춰 정한다). 최종 검증은 서버가 한다.
            //  ★ 11-10 학원 채용 방(HIRE)은 레슨 약속을 잡지 않는다(서버도 400).
            showProposal = !vm.isHire && (vm.quoteContext?.isTeacher == true ||
                (vm.quoteContext == null && com.muyeon.domain.model.member.LessonProviders.canProvide(activeType))),
            onPickImages = { uris -> vm.sendImages(context, uris) },
            onPickVideo = { uri -> vm.sendVideo(context, uri) },
            onSurvey = { showSurveyPicker = true },
            onProposal = { showProposal = true },
            onDismiss = { showAttach = false },
            onCameraDenied = { vm.toast = "카메라 권한을 허용해 주세요." },
        )
    }
    if (showSurveyPicker) {
        SurveyPickerSheet(
            api = remember { com.muyeon.app.ui.survey.SurveyApi(vm.tokenForCards) },
            roomId = vm.roomId,
            recipientId = vm.opponentId,
            onSent = { showSurveyPicker = false; vm.toast = "설문지를 보냈어요." },
            onDismiss = { showSurveyPicker = false },
        )
    }
    // ★ 2026-12-15 견적 방의 회원은 약속을 보내지 않는다(딜 바·첨부 시트·진행 카드도 막았다). 일반 방은 레슨 제공 유형.
    if (showProposal && vm.quoteContext?.isTeacher != false) {
        LessonProposalComposer(
            api = remember { LessonProposalApi(vm.tokenForCards) },
            calendarApi = remember { com.muyeon.app.ui.lesson.UserCalendarApi(vm.tokenForCards) },
            roomId = vm.roomId,
            terms = vm.quoteContext?.lessonTerms,
            // ★ 12-14 채팅 예약금이 켜진 방 — 예약금은 채팅의 예약금 카드로 결제한다(약속 제안 쪽 금액 안내를 바꾼다).
            chatDeposit = vm.deposit?.let { it.state != com.muyeon.domain.model.deposit.RoomDepositState.UNAVAILABLE } == true,
            onSent = { showProposal = false; vm.toast = "약속을 제안했어요."; vm.reloadContext() },
            onDismiss = { showProposal = false; vm.reloadContext() },
        )
    }
    if (showCyclesSheet) {
        LessonCyclesSheet(
            cycles = vm.lessonCycles,
            opponentImage = vm.opponentImage,
            waitingProposal = vm.proposalWaiting,
            acceptBlocked = vm.locked,
            onTimeline = { c -> showCyclesSheet = false; timelineCycle = c },
            onPrimary = { c -> showCyclesSheet = false; vm.acceptTarget = c; handleProgressPrimary(c.progress, c.isTeacher) },
            onDismiss = { showCyclesSheet = false },
        )
    }
    // 레거시 대표 진행 타임라인 — 역할은 방 단위 quoteContext 기준.
    val legacyProgress = vm.progress
    if (showLegacyTimeline && legacyProgress != null) {
        val qc = vm.quoteContext
        LessonTimelineSheet(
            progress = legacyProgress,
            context = qc,
            category = vm.contextCategory,
            onQuoteDetail = if (qc?.isTeacher == false && !vm.acceptBlocked) { { showLegacyTimeline = false; vm.acceptTarget = null; showAcceptConfirm = true } } else null,
            onSetSchedule = if (qc?.isTeacher == true) {
                { showLegacyTimeline = false; openProgressSchedule(legacyProgress) }
            } else null,
            onOpenCalendar = legacyProgress.lessonId?.let { lid -> { showLegacyTimeline = false; openLesson(lid) } },
            onReview = if (qc?.isTeacher == false) {
                { showLegacyTimeline = false; startReviewFlow() }
            } else {
                { showLegacyTimeline = false; teacherReviewInfo = true }
            },
            reviewDisabledStyle = qc?.isTeacher == true,
            onDismiss = { showLegacyTimeline = false },
        )
    }
    // 사이클별 타임라인 — 역할(강사/회원)은 사이클 기준으로 판정.
    timelineCycle?.let { cycle ->
        LessonTimelineSheet(
            progress = cycle.progress,
            context = cycle.asContext,
            category = cycle.title,
            isProposal = cycle.isProposal,
            onQuoteDetail = if (!cycle.isTeacher && !cycle.isProposal && !vm.locked) {
                { timelineCycle = null; vm.acceptTarget = cycle; showAcceptConfirm = true }
            } else null,
            onSetSchedule = if (cycle.isTeacher && !cycle.isProposal) {
                { timelineCycle = null; openProgressSchedule(cycle.progress) }
            } else null,
            onOpenCalendar = cycle.progress.lessonId?.let { lid -> { timelineCycle = null; openLesson(lid) } },
            onReview = if (!cycle.isTeacher) {
                { timelineCycle = null; startReviewFlow() }
            } else {
                { timelineCycle = null; teacherReviewInfo = true }
            },
            reviewDisabledStyle = cycle.isTeacher,
            onDismiss = { timelineCycle = null },
        )
    }
    // 재입장 방 견적 요약 — 고객이면 받은 견적 상세(네이티브 견적 허브)로 이어진다.
    if (showQuoteSummary) {
        val qc = vm.quoteContext
        QuoteContextSummarySheet(
            context = qc,
            category = vm.contextCategory,
            onOpenDetail = if (qc != null && !qc.isTeacher) {
                {
                    showQuoteSummary = false
                    quoteLauncher.launch(
                        com.muyeon.app.ui.quote.QuoteHubActivity.intent(context, isPro = false, quoteId = qc.quoteId),
                    )
                }
            } else null,
            onDismiss = { showQuoteSummary = false },
        )
    }
    // 강사 채택(고객)
    // ★ 2026-11-14 강사 [레슨 완료] 확인 → PATCH /lessons/schedules/:id/complete → 회원에게 후기 요청이 간다.
    if (showLessonComplete) {
        val lessonId = vm.dealLessonId
        com.muyeon.app.ui.chat.dealbar.LessonCompleteConfirmDialog(
            opponentName = vm.title.ifBlank { "회원" },
            lessonLine = vm.dealLessonLine,
            beforeStart = (vm.dealStartMillis ?: 0L) > System.currentTimeMillis(),
            onConfirm = {
                showLessonComplete = false
                if (lessonId != null) scope.launch {
                    com.muyeon.app.ui.lesson.LessonApi(vm.tokenForCards).complete(lessonId).fold(
                        onSuccess = { vm.toast = "레슨 완료로 바꿨어요"; vm.reloadMessagesAndContext() },
                        onFailure = { vm.toast = it.message ?: "레슨 완료로 바꾸지 못했어요" },
                    )
                }
            },
            onDismiss = { showLessonComplete = false },
        )
    }

    if (showAcceptConfirm) {
        // ★ 11-10 학원 채용(HIRE)은 채용 확정 문구 — 사이클에서 누른 채택은 그 사이클 기준.
        val hire = vm.acceptIsHire
        com.muyeon.app.ui.quote.QuoteDialog(
            title = if (hire) "이 강사님과 함께할까요?" else "이 강사로 진행할까요?",
            message = if (hire) "채택하면 이 요청은 마감되고 다른 제안은 받을 수 없어요. 근무 조건은 채팅으로 이야기해 주세요."
                else "채택하면 이 요청은 마감되고 다른 견적은 받을 수 없어요.",
            confirmText = "채택하기",
            onConfirm = {
                showAcceptConfirm = false
                scope.launch {
                    val done = vm.acceptQuote()
                    val res = done?.second
                    when {
                        res == null -> vm.toast = "채택에 실패했어요. 잠시 후 다시 시도해 주세요."
                        // 같이 올린 공고가 열려 있으면 그 질문 창이 채택 완료도 함께 알린다(토스트와 겹치지 않게).
                        res.openCrossPosts.isNotEmpty() -> crossPosts = done.first to res.openCrossPosts
                        res.isHire -> vm.toast = "채용을 확정했어요! 근무 조건은 채팅으로 이야기해 주세요."
                        else -> vm.toast = "강사를 채택했어요. 채팅에서 일정을 확정해 주세요."
                    }
                }
            },
            onDismiss = { showAcceptConfirm = false },
        )
    }
    crossPosts?.let { (quoteId, posts) ->
        com.muyeon.app.ui.quote.CrossPostCloseDialog(
            api = remember { com.muyeon.app.ui.quote.QuoteApi(vm.tokenForCards) },
            quoteId = quoteId, posts = posts,
            onMessage = { vm.toast = it },
            onDone = { crossPosts = null },
        )
    }
    // 강사 방향 레슨 — 후기 대상 아님 안내(확인 버튼 하나).
    if (teacherReviewInfo) {
        com.muyeon.app.ui.common.MuyeonDialog(
            title = "이 레슨에서는 후기를 쓸 수 없어요",
            message = "이 레슨에서 회원님은 강사예요. 후기는 수강한 회원이 남길 수 있어요.",
            actions = listOf(com.muyeon.app.ui.common.MuyeonDialogAction("확인")),
            onDismiss = { teacherReviewInfo = false },
        )
    }
    if (confirmBlock) {
        val scope2 = rememberCoroutineScope()
        com.muyeon.app.ui.quote.QuoteDialog(
            "${vm.title}님을 차단할까요?",
            "서로의 채팅 목록에서 사라지고 더 이상 대화할 수 없어요.\n채팅 목록 우측 상단에서 차단을 풀 수 있어요.",
            "차단하기",
            onConfirm = {
                confirmBlock = false
                scope2.launch {
                    vm.api.blockUser(vm.opponentId)
                        // 차단하면 이 방은 목록에서 사라진다 — 방에 남아 있을 이유가 없다.
                        .onSuccess { onBack() }
                        .onFailure { vm.toast = it.message ?: "차단하지 못했어요." }
                }
            },
            onDismiss = { confirmBlock = false },
        )
    }

    if (showMenu) {
        val muteFailed = androidx.compose.ui.res.stringResource(com.muyeon.app.R.string.chat_menu_mute_failed)
        ChatRoomMenuSheet(
            canBlock = vm.opponentId > 0,
            muted = vm.muted,
            muteBusy = vm.muteBusy,
            onBlock = { showMenu = false; confirmBlock = true },
            onReport = { showMenu = false; showReport = true },
            onToggleMute = {
                showMenu = false
                vm.toggleMute(!vm.muted) { vm.toast = muteFailed }
            },
            onLeave = { showMenu = false; confirmLeave = true },
            onDismiss = { showMenu = false },
        )
    }
    if (confirmLeave) {
        val leaveFailed = androidx.compose.ui.res.stringResource(com.muyeon.app.R.string.chat_leave_failed)
        com.muyeon.app.ui.common.MuyeonDialog(
            title = androidx.compose.ui.res.stringResource(com.muyeon.app.R.string.chat_leave_confirm_title),
            message = androidx.compose.ui.res.stringResource(com.muyeon.app.R.string.chat_leave_confirm_body),
            actions = listOf(
                com.muyeon.app.ui.common.MuyeonDialogAction(
                    androidx.compose.ui.res.stringResource(com.muyeon.app.R.string.chat_leave_confirm_ok),
                    com.muyeon.app.ui.common.MuyeonDialogKind.DESTRUCTIVE,
                ) {
                    // 서버가 나가기를 받아들인 뒤에만 방을 닫는다. 실패하면 방에 남고 안내.
                    vm.leaveRoom { ok -> if (ok) onLeft() else vm.toast = leaveFailed }
                },
                com.muyeon.app.ui.common.MuyeonDialogAction(
                    androidx.compose.ui.res.stringResource(com.muyeon.app.R.string.chat_leave_confirm_cancel),
                    com.muyeon.app.ui.common.MuyeonDialogKind.CANCEL,
                ),
            ),
            onDismiss = { confirmLeave = false },
        )
    }

    if (showReport) {
        ChatReportSheet(
            roomId = vm.roomId,
            opponentName = vm.title,
            token = vm.tokenForCards,
            onDone = { showReport = false; vm.toast = "신고가 접수됐어요." },
            onDismiss = { showReport = false },
        )
    }
    // 메시지 단위 신고(CHAT_MESSAGE, targetId=메시지 id) — 같은 시트 재사용
    reportMessage?.let { m ->
        ChatReportSheet(
            roomId = vm.roomId,
            opponentName = vm.title,
            token = vm.tokenForCards,
            message = m,
            onDone = { reportMessage = null; vm.toast = "신고가 접수됐어요." },
            onDismiss = { reportMessage = null },
        )
    }
    externalLink?.let { url ->
        ChatExternalLinkSheet(
            url = url,
            onOpen = { externalLink = null; openExternal(context, url) },
            onDismiss = { externalLink = null },
        )
    }
    // 길게 누르기 — PACERA 시트(반응 줄 + 답장·복사·편집·삭제·신고·차단). 동작은 무용연 기존 구현 그대로.
    reactionTarget?.let { m ->
        val mine = m.senderId == vm.currentUserId
        ChatMessageActionSheet(
            actions = ChatMessageRules.actions(m, mine, canBlock = vm.opponentId > 0, locked = vm.locked),
            onDismiss = { reactionTarget = null },
            onReact = { emoji -> vm.toggleReaction(m, emoji); reactionTarget = null },
            onReply = { vm.startReply(m); reactionTarget = null },
            onCopy = { copyMessage(m); reactionTarget = null },
            onEdit = { vm.startEdit(m); reactionTarget = null },
            onDelete = { deleteTarget = m; reactionTarget = null },
            onReport = { reportMessage = m; reactionTarget = null },
            // 차단은 우상단 메뉴와 같은 확인 다이얼로그를 띄운다.
            onBlock = { confirmBlock = true; reactionTarget = null },
        )
    }
    deleteTarget?.let { m ->
        com.muyeon.app.ui.common.MuyeonDialog(
            title = stringResource(com.muyeon.app.R.string.shopdm_unsend_confirm),
            message = stringResource(com.muyeon.app.R.string.shopdm_unsend_confirm_desc),
            actions = listOf(
                com.muyeon.app.ui.common.MuyeonDialogAction(stringResource(com.muyeon.app.R.string.shopdm_menu_unsend), com.muyeon.app.ui.common.MuyeonDialogKind.DESTRUCTIVE) { vm.deleteMessage(m) },
                com.muyeon.app.ui.common.MuyeonDialogAction(stringResource(com.muyeon.app.R.string.shopdm_unsend_confirm_cancel), com.muyeon.app.ui.common.MuyeonDialogKind.CANCEL),
            ),
            onDismiss = { deleteTarget = null },
        )
    }
    // ★ 2026-12-05 전달 — 최근 방 · 검색 · 최대 5곳.
    forwardTarget?.let { m ->
        val doneText = stringResource(com.muyeon.app.R.string.shopdm_forward_done)
        val failText = stringResource(com.muyeon.app.R.string.shopdm_forward_failed)
        ChatForwardSheet(
            api = vm.api, messageId = m.id, currentRoomId = vm.roomId,
            onDone = { _ -> forwardTarget = null; vm.toast = doneText },
            onFailed = { vm.toast = failText },
            onDismiss = { forwardTarget = null },
        )
    }
    // ★ 2026-12-05 반응 [+] — 더 많은 이모지.
    moreReactionsTarget?.let { m ->
        ChatMoreReactionsSheet(
            onPick = { glyph -> moreReactionsTarget = null; vm.toggleReaction(m, glyph) },
            onDismiss = { moreReactionsTarget = null },
        )
    }
    // 이번 달 새 강사·무용수 채팅 한도(전송 거절 RECRUIT_CHAT_LIMIT) — 이력서 화면과 같은 팝업·멤버십 화면
    vm.chatLimit?.let { limit ->
        com.muyeon.app.ui.resume.RecruitChatLimitDialog(
            e = limit,
            onDismiss = { vm.chatLimit = null },
        )
    }
    vm.toast?.let { msg ->
        LaunchedEffect(msg) { kotlinx.coroutines.delay(2000); vm.toast = null }
    }
}

/** 메시지 복사 — iOS vm.copyToClipboard 대응. */
private fun copyToClipboard(context: android.content.Context, text: String) {
    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
        as? android.content.ClipboardManager ?: return
    cm.setPrimaryClip(android.content.ClipData.newPlainText("muyeon", text))
}

@Composable
private fun RoomNavBar(
    vm: ChatRoomViewModel,
    onBack: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenMenu: () -> Unit,
) {
    // 활동 상태 문구는 시간이 지나면 바뀐다(접속 중 → N분 전) — 1분마다 기준 시각을 갱신한다.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000)
            now = System.currentTimeMillis()
        }
    }
    val presence = vm.presenceText(maxOf(now, System.currentTimeMillis()))

    Box(
        Modifier.fillMaxWidth().height(48.dp).background(MuyeonColors.surface),
        contentAlignment = Alignment.Center,
    ) {
        // 이름 + 부제(입력 중 / 접속·활동 상태 · 평소 응답 시간). 탭 → 상대 공개 프로필(iOS 상단바와 같다).
        Column(
            Modifier
                .padding(horizontal = 96.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = vm.canOpenOpponentProfile, onClick = onOpenProfile)
                .padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    vm.title.ifBlank { "채팅" },
                    fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                    lineHeight = 19.sp, color = MuyeonColors.textHead, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                // 음소거 중 표시(예전 종 버튼이 하던 상태 표시) — 이름 옆 작은 알림꺼짐 아이콘.
                if (vm.muted) {
                    Spacer(Modifier.width(3.dp))
                    Icon(
                        androidx.compose.ui.res.painterResource(com.muyeon.app.R.drawable.ic_chat_bell_off),
                        androidx.compose.ui.res.stringResource(com.muyeon.app.R.string.chat_menu_muted_indicator),
                        tint = MuyeonColors.secondary,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            ChatRoomHeaderSubtitle(
                typing = vm.isOtherTyping,
                presence = presence,
                responseLabel = vm.opponentResponse?.label,
            )
        }
        Box(
            Modifier.align(Alignment.CenterStart).padding(start = 4.dp).size(44.dp).clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로", tint = MuyeonColors.textHead, modifier = Modifier.size(18.dp))
        }
        Row(Modifier.align(Alignment.CenterEnd).padding(end = 4.dp)) {
            // ★ 2026-11-14 연락처가 공개된 방(채택·일정 확정)만 전화 버튼
            //  ★ 2026-12-04 자리는 늘 차지한다(방 정보가 늦게 와도 ⋯ 옆이 바뀌지 않게) — 번호가 없으면 빈 칸(누름 없음).
            Box(Modifier.size(44.dp)) {
                vm.contact.phone?.let { com.muyeon.app.ui.chat.dealbar.ChatHeaderCallButton(it) }
            }
            // ★ 2026-11-26 ⋯ 하나 → 시트(차단·신고·알림끄기·나가기). 예전 종 토글·드롭다운 대체.
            //  App Store Guideline 1.2 는 UGC·채팅 앱에 신고와 차단을 **둘 다** 요구한다 — 시트에 둘 다 있다.
            Box(
                Modifier.size(44.dp).clickable(onClick = onOpenMenu).testTag("chatRoom_more"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    androidx.compose.ui.res.painterResource(com.muyeon.app.R.drawable.ic_chat_more),
                    androidx.compose.ui.res.stringResource(com.muyeon.app.R.string.chat_menu_more),
                    tint = MuyeonColors.textHead,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** 답장 대상 배너 — 입력바 위에 붙는다. 수정은 [MessageEditCard] 가 담당한다. */
@Composable
private fun ReplyBanner(vm: ChatRoomViewModel) {
    val reply = vm.replyingTo ?: return
    Row(
        Modifier.fillMaxWidth().background(Color(0xFFF2F2F7)).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "답장",
                fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp,
                lineHeight = 14.sp, color = MuyeonColors.primary,
            )
            Text(
                reply.content,
                fontFamily = customFontFamily, fontSize = 13.sp, lineHeight = 16.sp,
                color = MuyeonColors.textSub, maxLines = 1,
            )
        }
        Icon(
            Icons.Filled.Close, "취소", tint = MuyeonColors.secondary,
            modifier = Modifier.size(16.dp).clickable { vm.cancelCompose() },
        )
    }
}

/**
 * 메시지 수정 카드 — iOS MessageEditCard. 입력바 자리에 원문 + 수정 입력 + 원형 ✕/✓.
 *  ✓ 는 내용이 바뀌었고 비어 있지 않을 때만 누를 수 있다. 열리면 입력칸에 바로 포커스.
 */
@Composable
private fun MessageEditCard(
    original: String,
    text: String,
    onTextChange: (String) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    val trimmed = text.trim()
    val changed = trimmed.isNotEmpty() && trimmed != original
    val focusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    // 커서를 문장 끝에 두기 위해 TextFieldValue 로 다룬다(원문으로 채운 직후 커서가 맨 앞에 오지 않게).
    var field by remember {
        mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(text, androidx.compose.ui.text.TextRange(text.length)))
    }
    if (field.text != text) {
        field = androidx.compose.ui.text.input.TextFieldValue(text, androidx.compose.ui.text.TextRange(text.length))
    }

    Column(
        Modifier
            .fillMaxWidth()
            .background(MuyeonColors.surface)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFFF2F2F7))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "메시지 수정",
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                lineHeight = 18.sp, color = MuyeonColors.textHead, modifier = Modifier.weight(1f),
            )
            Box(
                Modifier.size(28.dp).clip(RoundedCornerShape(50)).background(Color(0xFFE5E5EA))
                    .clickable(onClick = onCancel),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Close, "수정 취소", tint = MuyeonColors.textSub, modifier = Modifier.size(14.dp))
            }
        }
        Text(
            original,
            fontFamily = customFontFamily, fontSize = 14.sp, lineHeight = 18.sp,
            color = MuyeonColors.textSub, maxLines = 2,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BasicTextField(
                value = field,
                onValueChange = { field = it; if (it.text != text) onTextChange(it.text) },
                textStyle = TextStyle(
                    fontFamily = customFontFamily, fontSize = 16.sp, lineHeight = 21.sp,
                    color = MuyeonColors.textHead,
                ),
                cursorBrush = SolidColor(MuyeonColors.primary),
                maxLines = 5,
                modifier = Modifier.weight(1f).padding(vertical = 6.dp)
                    .focusRequester(focusRequester),
            )
            Box(
                Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (changed) Color.Black else Color(0xFFD1D1D6))
                    .clickable(enabled = changed, onClick = onSave),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Check, "수정 완료", tint = Color.White, modifier = Modifier.size(17.dp))
            }
        }
    }
}

/**
 * 입력바 — PACERA Android `ChatInputBar` 와 같은 모양: [+](무용연 첨부 시트 그대로) · 둥근 입력칸(최소 36, 4줄까지 늘고
 *  그 뒤는 안에서 스크롤, 글자 14) · 36dp 동그란 전송(보낼 수 있으면 주황, 아니면 회색).
 */
/**
 * 대화 종료 안내 띠 — 입력바와 같은 바탕·여백, 문구는 보조색(입력 불가).
 *  [onReRequest] 가 있으면(서버 reRequest — 요청자에게만) 아래에 '다시 레슨 요청하기' 버튼과 보조 안내를 붙인다.
 */
@Composable
private fun ChatLockedBar(text: String, onReRequest: (() -> Unit)? = null) {
    Column(
        Modifier.fillMaxWidth().background(MuyeonColors.surface).padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text,
            fontFamily = customFontFamily, fontSize = 14.sp, lineHeight = 20.sp, color = MuyeonColors.secondary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(MuyeonColors.groupedBg).padding(horizontal = 14.dp, vertical = 8.dp)
                .testTag("chat.lockedBar"),
        )
        if (onReRequest != null) {
            Spacer(Modifier.height(8.dp))
            com.muyeon.app.ui.quote.QuotePrimaryButton(
                "이 강사님께 다시 레슨 요청하기",
                Modifier.fillMaxWidth().testTag("chat.lockedBar.reRequest"),
                onClick = onReRequest,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "요청을 보내면 이 채팅방에서 다시 대화할 수 있어요.",
                fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = MuyeonColors.secondary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ChatInputBar(vm: ChatRoomViewModel, onAttach: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(MuyeonColors.surface).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        // 첨부(+) — 무용연 첨부 시트(사진·동영상·설문·약속 제안)를 연다.
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(MuyeonColors.groupedBg).clickable(onClick = onAttach),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.Add, "첨부", tint = MuyeonColors.textSub, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.weight(1f).heightIn(min = 36.dp, max = 120.dp).clip(RoundedCornerShape(18.dp))
                .background(MuyeonColors.groupedBg).padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (vm.input.isEmpty()) {
                Text("메시지를 입력하세요", fontFamily = customFontFamily, fontSize = 14.sp, color = MuyeonColors.hint)
            }
            // AI 추천 칩·드래프트처럼 바깥에서 글이 바뀌면 커서를 글 끝으로(String 판은 맨 앞에 남는다 — 10-23).
            var tfv by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(vm.input, androidx.compose.ui.text.TextRange(vm.input.length))) }
            if (tfv.text != vm.input) tfv = androidx.compose.ui.text.input.TextFieldValue(vm.input, androidx.compose.ui.text.TextRange(vm.input.length))
            BasicTextField(
                value = tfv,
                onValueChange = { tfv = it; if (it.text != vm.input) vm.onInputChange(it.text) },
                textStyle = TextStyle(fontFamily = customFontFamily, fontSize = 14.sp, lineHeight = 20.sp, color = MuyeonColors.textHead),
                cursorBrush = SolidColor(MuyeonColors.primary),
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.width(8.dp))
        val canSend = vm.input.isNotBlank()
        Box(
            Modifier.size(36.dp).clip(CircleShape)
                .background(if (canSend) MuyeonColors.primary else MuyeonColors.groupedBg)
                .clickable(enabled = canSend) { vm.send() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Filled.Send, "전송", tint = if (canSend) Color.White else MuyeonColors.hint, modifier = Modifier.size(18.dp))
        }
    }
}

/** 내 메시지를 상대가 읽었는지 — 상대 lastReadAt 이 메시지 시각 이후면 읽음. */
private fun isReadByOpponent(m: ChatMessage, opponentLastReadAt: Long?): Boolean {
    val read = opponentLastReadAt ?: return false
    val sent = QuoteUi.parseDate(m.createdAt) ?: return false
    return read >= sent
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    opponentImage: String?,
    onOpenProfile: () -> Unit,
    showAvatar: Boolean,
    /** ★ 12-06 상대가 브랜드 간판이면 로고 칸으로. 메시지의 senderBrand 가 있으면 그걸 먼저 쓴다. */
    opponentIsBrand: Boolean = false,
    read: Boolean,
    currentUserId: Int,
    onOpenProposalPayment: (Int) -> Unit,
    token: String?,
    onLongPress: () -> Unit,
    onToggleReaction: ((String) -> Unit)?,
    onOpenLink: (String) -> Unit,
    onProposalChanged: () -> Unit,
    onOpenProvider: (Int, Boolean) -> Unit,
    onOpenSurvey: (Int) -> Unit,
    /** ★ 2026-12-09 견적 카드의 예전 JSON 보충(홀비·수업 길이·장소). */
    quoteContext: ChatQuoteContext? = null,
    onOpenLesson: (Int) -> Unit,
    onSurveyUpdate: (Int) -> Unit,
    highlighted: Boolean,
    /** PACERA 묶음 — 마지막 말풍선에만 시간. */
    showTime: Boolean = true,
    /** PACERA 답장 인용 — 글 말풍선은 안쪽 위, 사진·카드는 말풍선 위. 누르면 원문으로. */
    replyQuote: ReplyQuoteModel? = null,
    onReplyQuoteClick: (Int) -> Unit = {},
    /** ★ 2026-12-05 상품 링크 카드 누름. */
    onOpenCard: (com.muyeon.app.ui.shopdm.ChatLinkCardContent) -> Unit = {},
    /** ★ 2026-12-14 예약금 카드(DEPOSIT_REQUEST) 버튼. null(길게 누르기 미리보기)이면 버튼 없이 그린다. */
    deposit: com.muyeon.app.ui.chat.deposit.ChatDepositController? = null,
    depositBusy: Boolean = false,
) {
    // ★ 12-06 상대 사진 — 메시지에 브랜드 간판이 실렸으면 그 로고, 아니면 방 기준(브랜드 방이면 로고, 아니면 상대 사진).
    val avatarIsBrand = message.senderBrand != null || opponentIsBrand
    val avatarImage = message.senderBrand.let { b -> if (b != null) b.logo else opponentImage }
    // ── 말풍선이 아니라 전용 카드/안내로 그리는 타입들 ──
    //  ⚠️ 여기서 안 받으면 `else -> Text(content)` 로 떨어져 JSON 원문이 그대로 노출된다.
    if (!message.isDeleted) {
        when (message.type) {
            // ★ 2026-12-15 안내 줄 · 카드도 길게 누르면 [복사](cardLongPress — 안쪽 버튼 탭은 그대로).
            "SYSTEM", "QUOTE_REQUEST" -> {
                SystemNoticeBubble(message.type, message.content, Modifier.cardLongPress(onLongPress))
                return
            }
            "SURVEY_UPDATE" -> {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Box(Modifier.cardLongPress(onLongPress)) { SurveyUpdateBubble(message.content, onSurveyUpdate) }
                }
                return
            }
            "LESSON_CARD" -> {
                // 양쪽 공통(가운데) — 누가 등록했는지는 카드 안 문구로 구분한다.
                Box(Modifier.cardLongPress(onLongPress)) { LessonCardBubble(message.content, onOpenLesson) }
                return
            }
            "QUOTE_CARD" -> {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                    verticalAlignment = Alignment.Top,
                ) {
                    // 받은 견적 카드도 글 말풍선처럼 왼쪽에 강사 사진(34dp) — 묶음 첫 줄에만, 뒤이은 인사말은 들여쓰기만.
                    if (!isMine) {
                        if (showAvatar) {
                            ChatPartyAvatar(
                                avatarImage, message.senderLabel ?: "상대", 34.dp, avatarIsBrand,
                                modifier = Modifier.clip(RoundedCornerShape(if (avatarIsBrand) 8.dp else 50.dp)).clickable(onClick = onOpenProfile),
                            )
                        } else {
                            Spacer(Modifier.width(34.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                    }
                    Column(horizontalAlignment = if (isMine) Alignment.End else Alignment.Start) {
                        if (!isMine && showAvatar) {
                            message.senderLabel?.takeIf { it.isNotBlank() }?.let { name ->
                                Text(name, fontFamily = customFontFamily, fontSize = 11.sp, color = MuyeonColors.textSub, modifier = Modifier.padding(bottom = 2.dp, start = 4.dp))
                            }
                        }
                        // 제공자 본인이 보낸 카드엔 자기 프로필 버튼을 노출하지 않는다.
                        Box(Modifier.cardLongPress(onLongPress)) {
                            QuoteCardBubble(message.content, showProviderProfile = !isMine, onOpenProvider = onOpenProvider, fallback = quoteContext)
                        }
                    }
                }
                return
            }
            "SURVEY_CARD" -> {
                Row(
                    Modifier.fillMaxWidth().shake(highlighted),
                    horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                ) {
                    Box(Modifier.cardLongPress(onLongPress)) {
                        SurveyCardBubble(
                            json = message.content,
                            done = message.surveyDone == true,
                            seq = message.surveySeq ?: 0,
                            sentAt = message.surveySentAt,
                            revision = message.surveyRevision ?: 0,
                            onOpen = onOpenSurvey,
                        )
                    }
                }
                return
            }
            // ★ 2026-12-14 채팅 예약금 카드(LESSON_PROPOSAL 카드와 같은 자리). 버튼은 카드 status 만 믿는다.
            com.muyeon.domain.model.deposit.DepositRules.CARD_TYPE -> {
                val card = com.muyeon.app.ui.chat.deposit.DepositJson.card(message.content)
                if (card != null) {
                    Row(
                        Modifier.fillMaxWidth().shake(highlighted),
                        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                    ) {
                        Box(Modifier.cardLongPress(onLongPress)) {
                            com.muyeon.app.ui.chat.deposit.DepositRequestCard(
                                card = card,
                                viewerIsTeacher = isMine,
                                studentCanCancel = deposit?.studentCanCancel(card) == true,
                                busy = depositBusy || deposit == null,
                                onPay = { deposit?.pay(card) },
                                onCancelRequest = { deposit?.cancelRequest(card) },
                                onStudentCancel = { deposit?.studentCancel(card) },
                            )
                        }
                    }
                    return
                }
                // 모양이 틀린 카드 — JSON 원문을 보이지 않게 한 줄 안내로.
                SystemNoticeBubble("SYSTEM", stringResource(com.muyeon.app.R.string.deposit_card_title), Modifier.cardLongPress(onLongPress))
                return
            }
            // 레슨 약속 제안은 전용 카드로 렌더(iOS LessonProposalCardBubble).
            "LESSON_PROPOSAL" -> {
                Row(
                    Modifier.fillMaxWidth().shake(highlighted),
                    horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                ) {
                    Box(Modifier.cardLongPress(onLongPress)) {
                        LessonProposalBubble(
                            contentJson = message.content,
                            isProposer = isMine,
                            currentUserId = currentUserId,
                            token = token,
                            onChanged = onProposalChanged,
                            onOpenPayment = onOpenProposalPayment,
                        )
                    }
                }
                return
            }
        }
    }
    // 말풍선 배치는 PACERA ChatBubble 과 같다 — 꼬리 없는 둥근 사각형, 시간·읽음은 말풍선 옆 아래.
    //  내 메시지는 [시간][말풍선], 상대 메시지는 [아바타][말풍선][시간].
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!isMine) {
            // 연속된 상대 메시지는 첫 말풍선에만 아바타(34dp), 나머지는 같은 너비만큼 비워 왼쪽 선을 맞춘다.
            if (showAvatar) {
                // 아바타 탭 → 상대 공개 프로필(iOS 상단바·말풍선 아바타와 같은 목적지).
                ChatPartyAvatar(
                    avatarImage, message.senderLabel ?: "상대", 34.dp, avatarIsBrand,
                    modifier = Modifier.clip(RoundedCornerShape(if (avatarIsBrand) 8.dp else 50.dp)).clickable(onClick = onOpenProfile),
                )
            } else {
                Spacer(Modifier.width(34.dp))
            }
            Spacer(Modifier.width(6.dp))
        }

        Column(horizontalAlignment = if (isMine) Alignment.End else Alignment.Start, modifier = Modifier.replyHighlight(highlighted)) {
            // PACERA — 묶음 첫 말풍선이면 상대 이름(11sp).
            if (!isMine && showAvatar) {
                message.senderLabel?.takeIf { it.isNotBlank() }?.let { name ->
                    Text(name, fontFamily = customFontFamily, fontSize = 11.sp, color = MuyeonColors.textSub, modifier = Modifier.padding(bottom = 2.dp, start = 4.dp))
                }
            }
            // 답장 인용 — 글 말풍선은 안쪽 위에, 사진·동영상 등은 말풍선 위에 따로(PACERA outerQuote).
            val quote = replyQuote?.takeIf { !message.isDeleted }
            if (quote != null && message.type != "TEXT") {
                ReplyQuote(quote, onMine = false, onClick = onReplyQuoteClick, standalone = true)
                Spacer(Modifier.height(4.dp))
            }
            // ★ 12-05 전달된 메시지 — 말풍선 위 작은 표시.
            if (message.forwardedFromId != null && !message.isDeleted) {
                Text(
                    stringResource(com.muyeon.app.R.string.shopdm_forwarded_label), fontFamily = customFontFamily, fontSize = 11.sp,
                    color = MuyeonColors.secondary, modifier = Modifier.padding(bottom = 2.dp, start = 4.dp, end = 4.dp),
                )
            }
            // ★ 12-05 상품 링크 카드 — 파싱에 실패하면 글 말풍선으로(서버가 넣은 "링크: 주소").
            val linkCard = if (message.type == com.muyeon.app.ui.shopdm.ChatLinkCardContent.TYPE && !message.isDeleted)
                remember(message.cardJson, message.content) { com.muyeon.app.ui.shopdm.ChatLinkCardContent.parse(message.cardJson ?: message.content) } else null
            // 이미지 말풍선은 배경 없이 사진만 보여준다(iOS ChatImageBubble — 말풍선 밖).
            val bare = (message.type == "IMAGE" || linkCard != null) && !message.isDeleted
            Row(verticalAlignment = Alignment.Bottom) {
                if (isMine) {
                    BubbleMeta(message, read = read, alignEnd = true, showTime = showTime)
                    Spacer(Modifier.width(4.dp))
                }
                Box(
                    Modifier
                        // 시간 칸은 제 너비(한 줄)를 먼저 갖고, 말풍선은 남은 너비 안에서 최대 260(PACERA 와 같은 배치).
                        .weight(1f, fill = false)
                        .widthIn(max = 260.dp)
                        .then(
                            if (bare) Modifier.clip(RoundedCornerShape(12.dp))
                            else Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (isMine) MuyeonColors.primary else Color(0xFFF2F2F7))
                                // 탭은 동작 없음, 길게 누르면 반응·복사·답장·수정·삭제 메뉴(iOS 컨텍스트 메뉴와 같다).
                                .combinedClickable(
                                    onClick = {},
                                    onLongClick = onLongPress,
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ),
                ) {
                    when {
                        message.isDeleted -> Text(
                            stringResource(com.muyeon.app.R.string.shopdm_unsent_placeholder),
                            fontFamily = customFontFamily, fontSize = 15.sp, lineHeight = 20.sp,
                            color = if (isMine) Color.White.copy(alpha = 0.7f) else MuyeonColors.secondary,
                        )
                        message.type == "IMAGE" -> ChatImageBubble(
                            urls = message.imageUrls,
                            // 저장은 내가 보낸 사진만(iOS viewerAllowsSaving = vm.isMine)
                            allowsSaving = isMine,
                            onLongPress = onLongPress,
                        )
                        message.type == "VIDEO" -> ChatVideoBubble(message.imageUrl.orEmpty())
                        linkCard != null -> ChatLinkCard(linkCard, onOpen = onOpenCard, onLongPress = onLongPress)
                        else -> Column {
                            quote?.let {
                                ReplyQuote(it, onMine = isMine, onClick = onReplyQuoteClick)
                                Spacer(Modifier.height(6.dp))
                            }
                            // PACERA — 링크는 눌러서 연다(밑줄). 내 말풍선은 글자색 그대로 밑줄만.
                            ChatLinkBodyText(
                                text = if (message.type == com.muyeon.app.ui.shopdm.ChatLinkCardContent.TYPE) com.muyeon.app.ui.shopdm.ChatLinkCardContent.fallbackText(message.content) else message.content,
                                color = if (isMine) Color.White else MuyeonColors.textHead,
                                style = TextStyle(fontFamily = customFontFamily, fontSize = 15.sp, lineHeight = 20.sp),
                                linkColor = if (isMine) Color.White else MuyeonColors.primary,
                                onOpenLink = onOpenLink,
                                onLongPress = onLongPress,
                            )
                        }
                    }
                }
                if (!isMine) {
                    Spacer(Modifier.width(4.dp))
                    BubbleMeta(message, read = false, alignEnd = false, showTime = showTime)
                }
            }
            // 텍스트 안 URL 미리보기(카톡식)
            if (!message.isDeleted && message.type == "TEXT") {
                ChatLinkDetector.firstUrl(message.content)?.let { url ->
                    Spacer(Modifier.height(4.dp))
                    LinkPreviewCard(url, onOpenLink)
                }
            }
            // 반응 칩(PACERA ReactionChips) — 지운 메시지엔 없음.
            if (!message.isDeleted) ReactionChips(ChatReactionRules.sorted(message.reactions.orEmpty()), onToggleReaction)
        }
    }
}

/** 말풍선 옆 메타 — 읽음(내 메시지만)·수정됨·시간. alignEnd 는 내 메시지(말풍선 왼쪽에 놓임)일 때 true. */
@Composable
private fun BubbleMeta(message: ChatMessage, read: Boolean, alignEnd: Boolean, showTime: Boolean = true) {
    Column(
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
        modifier = Modifier.padding(bottom = 2.dp),
    ) {
        if (read) {
            Text(
                "읽음",
                fontFamily = customFontFamily, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false,
                color = MuyeonColors.primary,
            )
        }
        if (message.isEdited && !message.isDeleted) {
            Text(
                "수정됨",
                fontFamily = customFontFamily, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false,
                color = MuyeonColors.secondary,
            )
        }
        // PACERA — 시간은 묶음의 마지막 말풍선에만, "오후 3:12"(날짜는 구분선이 보여 준다).
        if (showTime) {
            Text(
                ChatTimeFormat.forBubble(message.createdAt),
                fontFamily = customFontFamily, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false,
                color = MuyeonColors.secondary,
            )
        }
    }
}

@Composable
private fun PendingBubble(p: ChatRoomViewModel.Pending, onRetry: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.Bottom) {
        if (p.failed) {
            Icon(
                Icons.Filled.Refresh, "재전송", tint = MuyeonColors.danger,
                modifier = Modifier.size(16.dp).clickable(onClick = onRetry).padding(end = 2.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        Box(
            Modifier
                .widthIn(max = 260.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(MuyeonColors.primary.copy(alpha = if (p.failed) 0.45f else 0.7f))
                .padding(horizontal = 14.dp, vertical = 9.dp),
        ) {
            Text(
                p.content.ifEmpty {
                    when (p.type) {
                        "IMAGE" -> "사진"
                        "VIDEO" -> "동영상"
                        else -> ""
                    }
                },
                fontFamily = customFontFamily, fontSize = 15.sp, lineHeight = 20.sp,
                color = Color.White, textAlign = TextAlign.Start,
            )
        }
    }
}


/** 링크 프리뷰/도메인 칩 탭 → 외부 브라우저. */
private fun openExternal(context: android.content.Context, url: String) {
    runCatching {
        context.startActivity(
            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

/** 강사 유형 전환 안내 — 웹 LessonProviderSwitchView·iOS ChatRoomView 게이트와 같은 문구. */
@Composable
private fun ProviderSwitchGate(onBack: () -> Unit, onSwitch: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MuyeonColors.surface).padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("이 대화는 강사 유형에서 확인할 수 있어요.", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text(
            "강사 유형으로 전환한 후 이용해 주세요.",
            Modifier.padding(top = 8.dp), fontSize = 14.sp, color = MuyeonColors.textSub,
        )
        Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onBack) { Text("돌아가기") }
            Button(
                onClick = onSwitch,
                colors = ButtonDefaults.buttonColors(containerColor = MuyeonColors.primary),
            ) { Text("강사 유형으로 전환") }
        }
    }
}

/** 딥링크·설문 알림으로 찾아갈 카드 — 설문(dispatchId) 또는 약속 제안(proposalId). */
private sealed interface CardJumpTarget {
    fun matches(m: ChatMessage): Boolean

    data class Survey(val dispatchId: Int) : CardJumpTarget {
        override fun matches(m: ChatMessage): Boolean =
            m.type == "SURVEY_CARD" && runCatching {
                org.json.JSONObject(m.content).optInt("dispatchId")
            }.getOrDefault(0) == dispatchId
    }

    data class Proposal(val proposalId: Int) : CardJumpTarget {
        override fun matches(m: ChatMessage): Boolean =
            m.type == "LESSON_PROPOSAL" && LessonProposalCard.parse(m.content)?.proposalId == proposalId
    }
}

/** 대상 카드를 찾을 때 이전 메시지를 더 불러오는 최대 횟수(50건 × 20 = 1,000건). */
private const val MAX_JUMP_LOADS = 20

/**
 * 인용 상자로 찾아온 원문 — PACERA iOS 와 같은 값: 주황 12% 둥근(12) 바탕이 0.2초에 켜지고,
 *  1.2초 뒤 꺼질 때 0.3초에 사라진다(켜고 끄는 시점은 [jumpToReply]).
 */
@Composable
private fun Modifier.replyHighlight(active: Boolean): Modifier {
    val a = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(active) {
        a.animateTo(if (active) 0.12f else 0f, androidx.compose.animation.core.tween(durationMillis = if (active) 200 else 300))
    }
    return this.then(Modifier.background(MuyeonColors.primary.copy(alpha = a.value), RoundedCornerShape(12.dp)))
}

/** 카드 강조 — 좌우로 짧게 흔든다(iOS ShakeEffect). [active] 가 true 로 바뀔 때 한 번 재생한다. */
@Composable
private fun Modifier.shake(active: Boolean): Modifier {
    val offset = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        for (x in listOf(-10f, 10f, -8f, 8f, -4f, 4f, 0f)) {
            offset.animateTo(x, androidx.compose.animation.core.tween(durationMillis = 70))
        }
    }
    return this.then(Modifier.graphicsLayer { translationX = offset.value * density })
}

/**
 * ★ 2026-12-15 안내 줄 · 카드 길게 누르기 → 메뉴([복사]). 안쪽 버튼(결제 · 수락 · 일정 보기 …) 탭은 그대로 둔다:
 *  첫 단계(Initial)에서 지켜보기만 하다가, 움직이지 않고 시스템 길게 누르기 시간을 넘겼을 때만 [onLongPress] 를 부르고
 *  그 뒤 이벤트(손 뗌 포함)를 소비해 안쪽 버튼이 눌리지 않게 한다. 탭 · 스크롤은 안쪽 · 목록이 그대로 처리한다.
 */
@Composable
private fun Modifier.cardLongPress(onLongPress: () -> Unit): Modifier {
    val current by rememberUpdatedState(onLongPress)
    return this.pointerInput(Unit) {
        awaitEachGesture {
            val pass = PointerEventPass.Initial
            val down = awaitFirstDown(requireUnconsumed = false, pass = pass)
            val endedEarly = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val change = awaitPointerEvent(pass).changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed || change.isConsumed) break
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                }
                true
            }
            if (endedEarly != null) return@awaitEachGesture
            current()
            while (true) {
                val event = awaitPointerEvent(pass)
                event.changes.forEach { it.consume() }
                if (event.changes.none { it.pressed }) break
            }
        }
    }
}
