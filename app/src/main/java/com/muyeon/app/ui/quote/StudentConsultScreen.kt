package com.muyeon.app.ui.quote

import com.muyeon.app.ui.common.appliedPills
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.components.EmptyView

/**
 * 「개인레슨 관리 > 수강생 상담」 — iOS `StudentConsultView.swift` 이식.
 *
 * 수강생 문의와 내가 보낸 제안을 **한 목록**에서 본다.
 *  전에는 '받은 제안'과 '보낸 제안'이 서로 다른 화면이었는데, 강사에게 둘은 같은 하나의
 *  대화다 — 물어봤고(문의), 조건을 보냈고(제안), 지금 일정을 맞추는 중(상담).
 *  나눠 두면 "답을 했던가?" 를 두 화면 오가며 확인해야 했다.
 *
 * 어디서 오는가 (새 API 없음)
 *  - 수강생 문의 : GET /quotes/available 중 지정(1:1) 요청.
 *    서버가 `targetTeacherId = 나 OR 브로드캐스트` 로 걸러 주고 내가 응답한 건 빼 준다.
 *  - 제안 보냄/상담 중 : GET /quotes/sent. 채팅방이 열렸으면 상담 중으로 본다.
 */
enum class ConsultKind(val chipTitle: String) {
    ALL("전체"), INQUIRY("수강생 문의"), PROPOSAL("제안 보냄"), CHATTING("상담 중")
}

/** 통합 목록 1줄. 원본을 들고 있다가 탭했을 때 어디로 보낼지 정한다. */
data class ConsultItem(
    val key: String,
    val kind: ConsultKind,
    val badgeText: String,
    val badgeColor: Color,
    val title: String,
    val subtitle: String,
    val timeText: String,
    val sortAt: String?,
    val quote: QuoteFull? = null,
    val sent: SentQuoteItem? = null,
)

private fun inquiryItem(q: QuoteFull) = ConsultItem(
    key = "Q${q.id}",
    kind = ConsultKind.INQUIRY,
    badgeText = "새 문의",
    badgeColor = MuyeonColors.primary,
    title = QuoteUi.categoryTitle(q.categoryId) + " 문의",
    subtitle = "수강생이 레슨을 요청했어요.",
    timeText = QuoteUi.relativeTime(q.createdAt),
    sortAt = q.createdAt,
    quote = q,
)

private fun proposalItem(item: SentQuoteItem): ConsultItem {
    val closed = item.quoteStatus == "EXPIRED" || item.quoteStatus == "CANCELED"
    val talking = item.chatRoomId != null || item.status == "ACCEPTED"
    val badge = when {
        item.status == "ACCEPTED" -> "채택됨" to MuyeonColors.green
        item.status == "WITHDRAWN" -> "철회됨" to MuyeonColors.textSub   // ★ 11-10 내가 철회
        closed -> "마감" to MuyeonColors.textSub
        item.chatRoomId != null -> "상담 중" to MuyeonColors.green
        else -> "제안 보냄" to MuyeonColors.primary
    }
    return ConsultItem(
        key = "S${item.id}",
        kind = if (talking && !closed) ConsultKind.CHATTING else ConsultKind.PROPOSAL,
        badgeText = badge.first,
        badgeColor = badge.second,
        title = QuoteUi.categoryTitle(item.categoryId) + " 제안",
        subtitle = if (item.chatRoomId != null) "일정 조율 중이에요." else "내가 조건을 제안했어요.",
        timeText = QuoteUi.relativeTime(item.createdAt),
        sortAt = item.createdAt,
        sent = item,
    )
}

@Composable
fun StudentConsultScreen(
    api: QuoteApi,
    onOpenSent: (SentQuoteItem) -> Unit,
    /** 값이 바뀌면 다시 읽는다 — 수강생 찾기 발송·채팅·자동응답에서 돌아오면 부모가 올린다. */
    reloadSignal: Int = 0,
) {
    var items by remember { mutableStateOf<List<ConsultItem>>(emptyList()) }
    var filter by remember { mutableStateOf(ConsultKind.ALL) }
    // ★ 2026-11-06 목록 필터 — 기간만(상태는 칩이 이미 상태). 서버 파라미터 없이 요청 createdAt 으로 앱에서 거른다.
    var listFilter by remember { mutableStateOf(com.muyeon.app.ui.common.ListFilter()) }
    var filterSheet by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    val gate = com.muyeon.app.ui.quote.gate.rememberQuoteProfileGate()
    var attachmentRole by remember { mutableStateOf("TEACHER") }
    var toast by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun load() {
        // 수신 조건(applyPrefs)은 끈다 — 나를 지정한 문의는 조건과 무관하게 다 보여야 한다.
        // ★ 실패한 쪽은 '빈 목록'이 아니라 '모르는 상태'다. 실패를 빈 배열로 덮어쓰면
        //   새로고침 한 번 실패에 보고 있던 상담이 통째로 사라진다(iOS 에서 실제로 났던 문제).
        val available = api.getAvailableQuotes(page = 0, applyPrefs = false).getOrNull()
        val sent = api.getSentQuotes().getOrNull()
        if (available == null && sent == null) {
            if (items.isNotEmpty()) toast = "목록을 새로 불러오지 못했어요."
            loading = false
            return
        }
        val inquiries = available?.items?.filter { it.isDirect }?.map(::inquiryItem)
            ?: items.filter { it.kind == ConsultKind.INQUIRY }
        val proposals = sent?.map(::proposalItem)
            ?: items.filter { it.kind != ConsultKind.INQUIRY }
        items = (inquiries + proposals).sortedByDescending { it.sortAt.orEmpty() }
        loading = false
    }

    LaunchedEffect(Unit) { attachmentRole = api.myAttachmentType() }
    // 최초 + 부모 신호마다. 실패 시 기존 목록을 지키는 load() 규칙은 그대로다.
    LaunchedEffect(reloadSignal) { load() }
    LaunchedEffect(toast) { toast?.let { kotlinx.coroutines.delay(quoteToastMillis(it)); toast = null } }

    // 기간 필터는 칩과 AND. 칩 숫자도 기간 안의 것만 센다(칩 숫자와 목록이 어긋나지 않게).
    val inPeriod = items.filter { listFilter.withinPeriod(it.sortAt) }
    val shown = if (filter == ConsultKind.ALL) inPeriod else inPeriod.filter { it.kind == filter }

    Box(Modifier.fillMaxSize().background(com.muyeon.app.ui.common.MuyeonList.pageBg)) {
        Column(Modifier.fillMaxSize()) {
            // 10-27 공용 캡슐 탭(작은 크기, 고름=검정·개수) — 넷이 한 줄에 안 들어가면 밀어서 본다(iOS 와 같다).
            //  ★ 2026-11-06 scrollable=false 는 쓰지 않는다 — '수강생 문의 3'·'제안 보냄 2' 등 넷(개수 포함)이 360dp 폭에
            //   못 들어가 나눠 가지면 글자가 … 로 잘린다. 페이저 제스처 겹침은 남는다(칩 줄을 시트로 바꿀 때 함께 정리).
            //  ★ 2026-11-06 오른쪽 끝 필터 아이콘(기간 시트) + 적용한 기간은 칩 줄 맨 앞 검은 칩 ×.
            com.muyeon.app.ui.common.MuyeonPillTabs(
                ConsultKind.entries.map { kind ->
                    val count = if (kind == ConsultKind.ALL) inPeriod.size else inPeriod.count { it.kind == kind }
                    com.muyeon.app.ui.common.MuyeonPillTab(kind, kind.chipTitle, count.takeIf { it > 0 })
                },
                filter, { filter = it }, tagPrefix = "consult.tab", compact = true,
                leadingPills = listFilter.appliedPills(emptyList()) { listFilter = it },
            ) {
                com.muyeon.app.ui.common.ListFilterButton(listFilter.isActive, { filterSheet = true }, tag = "consult.filter")
            }

            when {
                loading -> Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                    CircularProgressIndicator(color = MuyeonColors.primary)
                }
                shown.isEmpty() && listFilter.isActive -> Box(Modifier.weight(1f).fillMaxWidth()) {
                    com.muyeon.app.ui.common.ListFilterEmpty({ listFilter = com.muyeon.app.ui.common.ListFilter() })
                }
                shown.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth()) {
                    EmptyView(
                        stringResource(if (items.isEmpty()) R.string.quote_consult_empty else R.string.quote_consult_empty_tab),
                        content = stringResource(if (items.isEmpty()) R.string.quote_consult_empty_desc else R.string.quote_consult_empty_tab_desc),
                    )
                }
                else -> LazyColumn(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(shown, key = { it.key }) { item ->
                        ConsultRow(item) {
                            if (item.sent != null) onOpenSent(item.sent) else item.quote?.let { q -> scope.launch { gate.request(q) } }
                        }
                    }
                }
            }
        }

        toast?.let {
            Text(
                it,
                fontFamily = customFontFamily, fontSize = 14.sp, color = Color.White,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp)
                    .clip(RoundedCornerShape(12.dp)).background(Color(0xD9000000))
                    .padding(horizontal = 20.dp, vertical = 13.dp),
            )
        }
    }

    if (filterSheet) {
        com.muyeon.app.ui.common.ListFilterSheet(
            listFilter, onApply = { listFilter = it; filterSheet = false }, onDismiss = { filterSheet = false },
        )
    }

    val declinedToast = androidx.compose.ui.res.stringResource(com.muyeon.app.R.string.quote_decline_done)
    // ★ 2026-11-14 다이렉트 요청 정중히 거절 → 시트 닫고 다시 읽기.
    val onDeclined: () -> Unit = {
        gate.close()
        toast = declinedToast
        scope.launch { load() }
    }
    // ★ 2026-12-16 포인트 부족(402) — 시트는 그대로 두고 "모으기 먼저".
    val shortage = com.muyeon.app.ui.points.shortage.rememberPointShortage()
    com.muyeon.app.ui.points.shortage.PointShortageHost(shortage, androidx.compose.ui.res.stringResource(com.muyeon.app.R.string.points_feature_quote))
    com.muyeon.app.ui.quote.gate.QuoteProfileGateHost(gate, onDeclined) { quote ->
        QuoteRespondSheet(
            quote = quote,
            attachmentRole = attachmentRole,
            onDismiss = gate::close,
            onDeclined = onDeclined,
        ) { price, deposit, message, attachmentType, terms ->
            val ok = api.sendQuoteResponse(quote.id, price, deposit, message, attachmentType, terms).onFailure { if (!shortage.handle(it)) gate.blockOnSend(it) }.isSuccess
            if (ok) {
                gate.close()
                toast = if (quote.guestRequest) GUEST_QUOTE_SENT_TOAST else "제안을 보냈어요. 수강생이 확인하면 알림으로 알려드릴게요."
                scope.launch { load() }
            }
            ok
        }
    }
}

@Composable
private fun ConsultRow(item: ConsultItem, onClick: () -> Unit) {
    Column(
        // ★ 2026-11-06 흰 바탕 위 카드 — 1dp #EAEAEA 테두리.
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, MuyeonColors.border, RoundedCornerShape(14.dp))
            .background(MuyeonColors.surface).clickable(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                item.badgeText,
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold,
                fontSize = 11.sp, lineHeight = 14.sp, color = item.badgeColor,
                modifier = Modifier.clip(RoundedCornerShape(50))
                    .background(item.badgeColor.copy(alpha = 0.12f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
            Spacer(Modifier.weight(1f))
            Text(
                item.timeText,
                fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 16.sp,
                color = MuyeonColors.textSub,
            )
        }
        Text(
            item.title,
            fontFamily = customFontFamily, fontWeight = FontWeight.Bold,
            fontSize = 15.sp, lineHeight = 20.sp, color = MuyeonColors.textHead,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(
            item.subtitle,
            fontFamily = customFontFamily, fontSize = 13.sp, lineHeight = 17.sp,
            color = MuyeonColors.textSub, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}
