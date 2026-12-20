package com.muyeon.app.ui.quote.compose

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.lesson.LessonRefundPolicyRepo
import com.muyeon.app.ui.points.PointCostTable
import com.muyeon.app.ui.points.PointCosts
import com.muyeon.app.ui.quote.ai.QuoteAi
import com.muyeon.app.ui.quote.ai.QuoteAiApi
import com.muyeon.app.ui.quote.ai.QuoteAiChip
import com.muyeon.app.ui.quote.ai.QuoteAiEffect
import com.muyeon.app.ui.quote.ai.QuoteAiSheet
import com.muyeon.app.ui.quote.ai.QuoteAiSheetActions
import com.muyeon.app.ui.quote.ai.QuoteAiState
import com.muyeon.app.ui.quote.ai.QuoteAiView
import com.muyeon.app.ui.quote.ai.QuotePointsLackPopup
import com.muyeon.app.ui.points.shortage.rememberPointShortage
import com.muyeon.app.ui.quote.GUEST_REQUEST_TAG
import com.muyeon.app.ui.quote.QuoteDepositField
import com.muyeon.app.ui.quote.QuoteFull
import com.muyeon.app.ui.quote.QuoteMessageField
import com.muyeon.app.ui.quote.QuotePill
import com.muyeon.app.ui.quote.QuoteUi
import com.muyeon.app.ui.quote.gate.QuoteProfileGateHost
import com.muyeon.app.ui.quote.gate.rememberQuoteProfileGate
import com.muyeon.app.ui.common.ApiMessageError
import com.muyeon.app.ui.quote.respond.QuoteLessonTermsInput
import com.muyeon.app.ui.quote.respond.QuoteRespondApi
import com.muyeon.app.ui.quote.respond.QuoteRespondRoles
import com.muyeon.app.ui.reqlist.ReqPalette
import com.muyeon.app.ui.reqlist.points
import com.muyeon.app.ui.reqlist.reqShine
import com.muyeon.app.ui.reqlist.reqStyle
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/** 작성 화면 4상태. [Closed] = 마감 · 취소 · 이미 보냄(보낼 수 없는 요청). */
sealed interface QuoteComposeUiState {
    data object Loading : QuoteComposeUiState
    /** [myLessonStyles] = 강사 본인 프로필의 내 레슨 스타일(★ 12-20, 서버 myLessonStyles · 없으면 빈 목록). */
    data class Content(val quote: QuoteFull, val myLessonStyles: List<String> = emptyList()) : QuoteComposeUiState
    data class Closed(val alreadySent: Boolean) : QuoteComposeUiState
    data class Error(val message: String?) : QuoteComposeUiState
}

/**
 * ★ 2026-12-18 견적 작성 전체 화면(시안 rl-fc) — 위 52dp [뒤로] + "{전공} 견적 보내기", 요청 요약(전공 색 6%), 입력 칸, 포인트 안내 줄,
 *   아래 고정 [견적 보내기 · 200P](전공 색 + 반짝임). 예전 시트의 '제안을 보내시겠습니까?' 확인은 없앴다(사용자 결정 12-18).
 *   금액을 비우면 묻는 [EmptyPriceConfirmSheet] 는 그대로.
 */
@Composable
fun QuoteComposeScreen(request: QuoteComposeRequest, onClose: () -> Unit, onDone: (QuoteComposeOutcome) -> Unit) {
    val context = LocalContext.current
    val api = remember { QuoteRespondApi(context) }
    var ui by remember { mutableStateOf<QuoteComposeUiState>(QuoteComposeUiState.Loading) }
    var reload by remember { mutableIntStateOf(0) }
    var autoMessage by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(reload) {
        ui = QuoteComposeUiState.Loading
        if (request.prefillAutoMessage && autoMessage == null) autoMessage = api.myAutoMessage().orEmpty()
        ui = api.getQuote(request.quoteId).fold(
            onSuccess = { d ->
                when {
                    d == null -> QuoteComposeUiState.Closed(false)
                    d.myResponse != null && d.myResponse.withdrawnAt == null -> QuoteComposeUiState.Closed(true)
                    d.expired || d.quote.status != null && d.quote.status != "OPEN" -> QuoteComposeUiState.Closed(false)
                    else -> QuoteComposeUiState.Content(d.quote, d.myLessonStyles)
                }
            },
            onFailure = { QuoteComposeUiState.Error((it as? ApiMessageError)?.message) },
        )
    }
    val pal = ReqPalette.of(request.categoryId ?: (ui as? QuoteComposeUiState.Content)?.quote?.categoryId)
    val cat = QuoteUi.categoryLabel(request.categoryId ?: (ui as? QuoteComposeUiState.Content)?.quote?.categoryId)

    Column(Modifier.fillMaxSize().background(Color.White).navigationBarsPadding().imePadding()) {
        // ★ 12-18 저녁 iOS QuoteRespondSheet 머리와 같게 — 흰 바탕 · 높이 52 · 뒤로(‹) · 가운데 제목 굵은 15 · 아래 선.
        ComposeHeader(
            if (cat.isNotBlank()) stringResource(R.string.quote_compose_title, cat) else stringResource(R.string.quote_compose_title_plain),
            onClose,
        )
        when (val s = ui) {
            QuoteComposeUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = pal.acc, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
            }
            is QuoteComposeUiState.Error -> EmptyView(
                title = s.message ?: stringResource(R.string.common_list_failed),
                modifier = Modifier.fillMaxSize(),
                buttonText = stringResource(R.string.common_retry),
                onButton = { reload++ },
            )
            is QuoteComposeUiState.Closed -> EmptyView(
                title = stringResource(if (s.alreadySent) R.string.quote_compose_closed_sent else R.string.quote_compose_closed),
                modifier = Modifier.fillMaxSize(),
                content = stringResource(R.string.quote_compose_closed_sub),
            )
            is QuoteComposeUiState.Content -> ComposeForm(s.quote, s.myLessonStyles, request, pal, cat, autoMessage.orEmpty(), api, onDone)
        }
    }
}

@Composable
private fun ComposeForm(
    quote: QuoteFull,
    initialLessonStyles: List<String>,
    request: QuoteComposeRequest,
    pal: ReqPalette,
    cat: String,
    initialMessage: String,
    api: QuoteRespondApi,
    onDone: (QuoteComposeOutcome) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gate = rememberQuoteProfileGate()
    val shortage = rememberPointShortage()
    // ★ 2026-12-19 잔액은 앱 한 벌 저장소(PointBalanceStore)를 구독 — 열 때 한 번 다시 받는다.
    val balances: com.muyeon.app.ui.points.PointBalanceStore = koinInject()
    val costs by PointCosts.state.collectAsState()
    val cost = costs.cost(PointCostTable.QUOTE_SEND)
    val balance by balances.balance.collectAsState()
    LaunchedEffect(Unit) { balances.refresh() }

    val price = rememberSaveable(saver = com.muyeon.app.ui.quote.price.components.QuotePriceFormState.Saver) {
        com.muyeon.app.ui.quote.price.components.QuotePriceFormState(com.muyeon.app.ui.quote.price.QuotePriceInput(null))
    }
    val priceHint by com.muyeon.app.ui.quote.price.components.rememberQuotePriceHint(quote.id)
    val amountFocus = remember { FocusRequester() }
    var askEmptyPrice by remember { mutableStateOf(false) }
    var focusAmount by remember { mutableIntStateOf(0) }
    LaunchedEffect(focusAmount) { if (focusAmount > 0) runCatching { amountFocus.requestFocus() } }
    var durationMin by rememberSaveable { mutableStateOf<Int?>(null) }
    var place by rememberSaveable { mutableStateOf("") }
    val asksPlace = QuoteLessonTermsInput.asksPlace(quote.placeOwner)
    val durationRequired = QuoteLessonTermsInput.durationRequired(quote.isAcademyRequest)
    var message by rememberSaveable(initialMessage) { mutableStateOf(initialMessage) }
    var takesDeposit by rememberSaveable { mutableStateOf(false) }
    var depositAmount by rememberSaveable { mutableIntStateOf(10_000) }
    var refundPolicy by remember { mutableStateOf(LessonRefundPolicyRepo.current()) }
    LaunchedEffect(Unit) { refundPolicy = LessonRefundPolicyRepo.get() }
    var includeProfile by rememberSaveable { mutableStateOf(true) }
    // ★ 2026-12-20 내 레슨 스타일 — [등록하기]로 프로필에 다녀오면 이 값만 다시 읽는다(쓰던 내용은 그대로).
    //  스타일 정본은 프로필이라 GET /auth/me/profile 에서 읽는다(이력서·견적 응답이 아니라).
    var lessonStyles by remember { mutableStateOf(initialLessonStyles) }
    val registerLessonStyles = rememberLessonStyleRegister {
        scope.launch {
            com.muyeon.app.ui.resume.ResumeApi(com.muyeon.app.utils.TokenManager.getAccessToken(context))
                .getProfileLessonStyles().getOrNull()?.let { lessonStyles = it }
        }
    }
    var sending by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<MuyeonToastData?>(null) }
    // ★ 2026-12-20 견적 메시지 AI로 쓰기 — [메시지에 넣기] 한 AI 글이면 보낼 때 aiRunId.
    val ai = remember(quote.id) { QuoteAiState(quote.id, QuoteAiApi(context), scope) }
    LaunchedEffect(quote.id) { ai.load() }
    val aiUi by ai.state.collectAsState()
    var aiRunId by rememberSaveable { mutableStateOf<Int?>(null) }
    var sheetToast by remember { mutableStateOf<MuyeonToastData?>(null) }
    val aiFailedFirst = stringResource(R.string.quote_ai_failed_first)
    val aiFailedAgain = stringResource(R.string.quote_ai_failed_again)
    val aiPutToast = stringResource(R.string.quote_ai_put_toast)
    fun showToast(text: String) {
        val t = MuyeonToastData(System.nanoTime(), text)
        // 시트가 떠 있으면 시트 위에(시트는 다른 창이라 화면 알림이 가려진다).
        if (ai.state.value.view != QuoteAiView.CLOSED) sheetToast = t else toast = t
    }
    LaunchedEffect(ai) {
        ai.effects.collect { e ->
            when (e) {
                is QuoteAiEffect.Failed -> showToast(e.message ?: if (e.again) aiFailedAgain else aiFailedFirst)
                is QuoteAiEffect.Toast -> showToast(e.message)
                is QuoteAiEffect.Fill -> {
                    message = e.text
                    aiRunId = e.runId
                    toast = MuyeonToastData(System.nanoTime(), aiPutToast)
                }
                is QuoteAiEffect.Shortage -> shortage.show(e.shortage)
                is QuoteAiEffect.Profile -> gate.blockOnSend(e.error)
                is QuoteAiEffect.Balance -> balances.put(e.balance)
            }
        }
    }
    val attachmentRole = QuoteRespondRoles.attachmentRole(com.muyeon.app.webview.ActiveRole.current(context))
    val isAcademy = attachmentRole == "ACADEMY"
    val depositProblem = if (takesDeposit) price.amount?.let { refundPolicy.depositError(depositAmount, it) } else null
    // ★ 2026-12-20 B안 — 버튼은 늘 켜 둔다(보내는 중만 막음). 누르면 빠진 칸으로 올라가 주황 테두리 + 알림 한 줄.
    val missingNow = QuoteComposeCheck.missing(message, durationRequired, durationMin, depositProblem)
    var pointed by remember { mutableStateOf<QuoteComposeMissing?>(null) }
    val highlight = pointed?.takeIf { it in missingNow }
    val durationView = remember { BringIntoViewRequester() }
    val depositView = remember { BringIntoViewRequester() }
    val messageView = remember { BringIntoViewRequester() }
    // 칸 높이 — 데려갈 때 아래 알림 자리만큼 더 올린다(알림이 그 칸을 가리지 않게).
    val fieldHeights = remember { mutableStateMapOf<QuoteComposeMissing, Int>() }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val failed = stringResource(R.string.quote_compose_failed)

    fun send() {
        if (sending) return
        sending = true
        scope.launch {
            val attachmentType = if (!includeProfile) "NONE" else attachmentRole
            api.sendResponse(
                quote.id, price.input(), if (takesDeposit) depositAmount else null, message.trim(), attachmentType,
                QuoteLessonTermsInput(durationMin, place.takeIf { asksPlace }),
                aiRunId = QuoteAi.aiRunIdFor(aiRunId, message),
            ).onSuccess { roomId ->
                PointCosts.refresh()
                onDone(QuoteComposeOutcome(quote.id, roomId, quote.guestRequest, declined = false))
            }.onFailure { e ->
                sending = false
                // ★ 12-20 포인트 부족은 가운데 팝업 — 서버 본문이 없으면 화면이 아는 금액 · 잔액으로.
                val short = com.muyeon.app.ui.points.shortage.PointShortageState.shortageOf(e)
                    ?: if ((e as? ApiMessageError)?.status == 402) com.muyeon.domain.model.points.PointShortage(
                        "QUOTE_SEND", cost, balance ?: 0, (cost - (balance ?: 0)).coerceAtLeast(0), emptyList(),
                    ) else null
                if (short != null) shortage.show(if (short.feature.isNullOrBlank()) short.copy(feature = "QUOTE_SEND") else short)
                else if (!gate.blockOnSend(e)) {
                    toast = MuyeonToastData(System.nanoTime(), (e as? ApiMessageError)?.message?.ifBlank { null } ?: failed)
                }
            }
        }
    }

    fun onSendTap() {
        if (sending) return
        val first = missingNow.firstOrNull()
        if (first == null) {
            pointed = null
            if (price.amount == null) askEmptyPrice = true else send()
            return
        }
        pointed = first
        toast = MuyeonToastData(System.nanoTime(), QuoteComposeCheck.toast(first, depositProblem))
        scope.launch {
            val req = when (first) {
                QuoteComposeMissing.DURATION -> durationView
                QuoteComposeMissing.DEPOSIT -> depositView
                QuoteComposeMissing.MESSAGE -> messageView
            }
            // ★ 12-20 실기기 — 칸이 화면 맨 아래에 붙으면 알림 한 줄이 그 칸을 덮었다. 위 16dp · 아래 알림 자리만큼 여유를 두고 올린다.
            val h = fieldHeights[first]
            if (h == null) req.bringIntoView() else with(density) {
                req.bringIntoView(androidx.compose.ui.geometry.Rect(0f, -16.dp.toPx(), 1f, h + TOAST_CLEARANCE.toPx()))
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // 요청 요약 — 전공 색 6% 바탕.
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(pal.soft).padding(14.dp).testTag("quoteCompose.summary")) {
                    Text(cat, style = reqStyle(11f, 700, pal.acc, 1f), modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(pal.chipBg).padding(horizontal = 9.dp, vertical = 5.dp))
                    Text(
                        request.title ?: stringResource(R.string.reqlist_d_lesson, cat),
                        style = reqStyle(17f, 700, ReqPalette.Ink), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp),
                    )
                    val sub = request.sub ?: quote.region
                    if (!sub.isNullOrBlank()) Text(sub, style = reqStyle(12f, 600, ReqPalette.Sub), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                    if (quote.guestRequest || quote.requesterBadge != null) {
                        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            quote.requesterBadge?.let { QuotePill(it, ReqPalette.Sub) }
                            if (quote.guestRequest) QuotePill(GUEST_REQUEST_TAG, ReqPalette.Sub)
                        }
                    }
                }
                com.muyeon.app.ui.quote.price.components.QuotePriceSection(price, priceHint, amountFocus)
                Box(Modifier.fillMaxWidth().bringIntoViewRequester(durationView).onSizeChanged { fieldHeights[QuoteComposeMissing.DURATION] = it.height }.missingOutline(highlight == QuoteComposeMissing.DURATION).testTag("quoteCompose.duration")) {
                    com.muyeon.app.ui.chat.proposal.ProposalDurationChips(
                        durationMin, label = stringResource(R.string.quote_respond_duration_label), required = durationRequired,
                    ) { durationMin = it }
                }
                if (asksPlace) {
                    com.muyeon.app.ui.chat.proposal.ProposalPlaceField(place, label = stringResource(R.string.quote_respond_place_label)) { place = it }
                }
                Box(Modifier.fillMaxWidth().bringIntoViewRequester(depositView).onSizeChanged { fieldHeights[QuoteComposeMissing.DEPOSIT] = it.height }.missingOutline(highlight == QuoteComposeMissing.DEPOSIT).testTag("quoteCompose.deposit")) {
                    QuoteDepositField(takesDeposit, { takesDeposit = it }, depositAmount, { depositAmount = it }, refundPolicy, depositProblem)
                }
                QuoteMessageField(
                    message, highlight = highlight == QuoteComposeMissing.MESSAGE,
                    modifier = Modifier.bringIntoViewRequester(messageView).onSizeChanged { fieldHeights[QuoteComposeMissing.MESSAGE] = it.height },
                    trailing = { QuoteAiChip(aiUi) { ai.open(balance) } },
                ) { message = it }
                ProfileRow(includeProfile, isAcademy, pal) { includeProfile = !includeProfile }
                // ★ 2026-12-20 견적서에 함께 보이는 내 레슨 스타일(강사 이력서로 보낼 때만 · 학원 정보엔 없음).
                if (!isAcademy) QuoteComposeLessonStyleRow(lessonStyles, registerLessonStyles)
                if (request.allowDecline && quote.isDirect) {
                    com.muyeon.app.ui.quote.respond.decline.QuoteDeclineAction(
                        quote, onDeclined = { onDone(QuoteComposeOutcome(quote.id, null, quote.guestRequest, declined = true)) },
                    )
                }
                // 포인트 안내 줄 — 잔액을 모르면 금액만(★ 12-18 포인트 상시: 늘 보인다).
                val bal = balance
                Text(
                    if (bal != null) stringResource(R.string.quote_compose_cost_line, points(cost), points(bal), points((bal - cost).coerceAtLeast(0))) else stringResource(R.string.reqlist_d_cost, points(cost)),
                    style = reqStyle(12f, 600, ReqPalette.Muted),
                    modifier = Modifier.testTag("quoteCompose.cost"),
                )
            }
            // 아래 고정 [견적 보내기 · 200P] — 52dp · 둥글기 14 · 전공 색 + 반짝임.
            Box(Modifier.fillMaxWidth().background(Color.White)) {
                HorizontalDivider(color = Color(0xFFF0ECE8), thickness = 1.dp)
                Box(
                    Modifier
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)
                        .fillMaxWidth().height(52.dp)
                        .shadow(if (!sending) 7.dp else 0.dp, RoundedCornerShape(14.dp), ambientColor = pal.acc.copy(alpha = .3f), spotColor = pal.acc.copy(alpha = .3f))
                        // ★ 12-20 B안 — 늘 전공 색(빠진 칸이 있어도). 보내는 중만 흐리게.
                        .fadeAlpha(if (sending) .6f else 1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(pal.buttonBrush)
                        .reqShine(enabled = !sending)
                        .clickable(enabled = !sending, onClick = ::onSendTap)
                        .testTag("quoteCompose.send"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (sending) stringResource(R.string.quote_compose_sending)
                        else stringResource(R.string.quote_compose_send_cost, points(cost)),
                        style = reqStyle(15f, 700, Color.White, 1f),
                    )
                }
            }
        }
        MuyeonToastHost(toast, Modifier.align(Alignment.BottomCenter), bottomPadding = 96.dp)
    }

    if (askEmptyPrice) {
        com.muyeon.app.ui.quote.price.components.EmptyPriceConfirmSheet(
            hint = priceHint,
            onFillAmount = { askEmptyPrice = false; focusAmount++ },
            onSendAnyway = { askEmptyPrice = false; send() },
            onDismiss = { askEmptyPrice = false },
        )
    }
    // 보낼 때 프로필이 비었다(서버가 막음) — 안내창 · 프로필 작성(쓰던 글은 그대로).
    QuoteProfileGateHost(gate) { }
    QuoteAiSheet(
        aiUi, balance, sheetToast,
        QuoteAiSheetActions(
            onClose = ai::close, onTone = ai::setTone, onToggle = ai::toggleProfile,
            onMake = ai::make, onRemake = ai::remake, onPut = { ai.put(message) },
            onConfirmReplace = ai::fill, onCancelReplace = ai::cancelReplace,
        ),
    )
    // ★ 2026-12-20 포인트 부족(AI 만들기 · 견적 보내기) — 가운데 팝업 → [포인트 모으기] = 혜택 화면(돌아오면 쓰던 견적 그대로).
    shortage.shortage?.let { s ->
        val label = if (s.feature == QuoteAi.FEATURE) stringResource(R.string.quote_ai_result_title) else stringResource(R.string.points_feature_quote)
        QuotePointsLackPopup(s, onCancel = { shortage.dismiss(); scope.launch { balances.refresh() } }, onCollect = { shortage.collect(label) })
    }
}

/** 빠진 칸으로 데려갈 때 칸 아래로 비워 둘 높이 — 알림(아래 96dp 위) 한 줄 자리. 아래 고정 버튼은 스크롤 영역 밖이라 빼고 계산. */
private val TOAST_CLEARANCE = 96.dp

/** 빠진 칸 주황 테두리 — 칸 바깥 6dp 에 그려 자리(배치)는 그대로(나타나도 밀림 없음). */
private fun Modifier.missingOutline(on: Boolean): Modifier = drawWithContent {
    drawContent()
    if (on) {
        val out = 6.dp.toPx()
        drawRoundRect(
            color = com.muyeon.app.ui.common.MuyeonTone.OR500,
            topLeft = Offset(-out, -out),
            size = androidx.compose.ui.geometry.Size(size.width + out * 2, size.height + out * 2),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx()),
            style = Stroke(width = 1.5.dp.toPx()),
        )
    }
}

/** 내 이력서(학원 정보) 넣기 — 동그라미 체크는 그림으로 그린다(시스템 아이콘 대신). */
@Composable
private fun ProfileRow(on: Boolean, academy: Boolean, pal: ReqPalette, onToggle: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .border(1.dp, if (on) pal.acc.copy(alpha = .5f) else Color(0xFFE5DCD5), RoundedCornerShape(12.dp))
                .background(if (on) pal.soft else Color.White)
                .clickable(onClick = onToggle).padding(14.dp).testTag("quoteCompose.profile"),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Canvas(Modifier.size(20.dp)) {
                if (on) {
                    drawCircle(pal.acc)
                    val p = Path().apply {
                        moveTo(size.width * .28f, size.height * .52f)
                        lineTo(size.width * .44f, size.height * .68f)
                        lineTo(size.width * .74f, size.height * .36f)
                    }
                    drawPath(p, Color.White, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
                } else {
                    drawCircle(Color(0xFFCFC4BB), style = Stroke(width = 1.6.dp.toPx()))
                    drawLine(Color(0xFFCFC4BB), Offset(size.width / 2, size.height * .3f), Offset(size.width / 2, size.height * .7f), 1.6.dp.toPx(), StrokeCap.Round)
                    drawLine(Color(0xFFCFC4BB), Offset(size.width * .3f, size.height / 2), Offset(size.width * .7f, size.height / 2), 1.6.dp.toPx(), StrokeCap.Round)
                }
            }
            Text(
                if (academy) "내 학원 정보 넣기" else "내 이력서 넣기",
                style = reqStyle(14f, 700, if (on) pal.acc else ReqPalette.Ink),
            )
        }
        Text("선택하면 견적 카드에서 내 공개 정보 함께 확인 가능", style = reqStyle(12f, 500, ReqPalette.Muted))
    }
}

/** 작성 화면 머리 — iOS QuoteRespondSheet.header: 흰 바탕 · 52 · 왼쪽 뒤로 40칸 · 가운데 제목(굵은 15 · #101116) · 아래 1 선(#F0ECE8). */
@Composable
private fun ComposeHeader(title: String, onBack: () -> Unit) {
    val view = androidx.compose.ui.platform.LocalView.current
    if (!view.isInEditMode) {
        androidx.compose.runtime.DisposableEffect(Unit) {
            (view.context as? android.app.Activity)?.window?.let { w ->
                androidx.core.view.WindowCompat.getInsetsController(w, view).isAppearanceLightStatusBars = true
            }
            onDispose { }
        }
    }
    Column(Modifier.fillMaxWidth().background(Color.White).statusBarsPadding().testTag("quoteCompose.topbar")) {
        Box(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp)) {
            Box(
                Modifier.align(Alignment.CenterStart).size(40.dp).clickable(onClick = onBack).testTag("quoteCompose.back"),
                contentAlignment = Alignment.Center,
            ) { Icon(painterResource(R.drawable.ic_req_back), stringResource(R.string.reqlist_back), tint = Color.Unspecified, modifier = Modifier.size(18.dp)) }
            Text(
                title, style = reqStyle(15f, 700, Color(0xFF101116)), maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 48.dp),
            )
        }
        HorizontalDivider(color = Color(0xFFF0ECE8), thickness = 1.dp)
    }
}
