package com.muyeon.app.ui.chat

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.platform.testTag
import com.muyeon.app.webview.withActiveType
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.BuildConfig
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.quote.QuoteAvatar
import com.muyeon.app.ui.quote.QuoteUi
import com.muyeon.app.ui.quote.intOrNull
import com.muyeon.app.ui.quote.stringOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 채팅방 레슨 카드 2종 — iOS `LessonProgressCard.swift` / `LessonProposalCardBubble.swift` 이식.
 *  진행 카드는 서버 progress(메시지 무관) 기반이라 재입장(leftAt) 방에서도 동일하게 동작한다.
 */

// ============================================================
// 레슨 진행 카드 — 5단계 스테퍼(요청→견적→채택→확정→완료)
// ============================================================

/**
 * 진행 카드(접힌 한 줄) — iOS LessonProgressCard.
 *  카드 탭 → 타임라인 시트([onTimeline]), 우측 캡슐 버튼 → 단계·역할별 주 액션([onPrimary]).
 *  배경·모서리는 호출부가 정한다(상단 고정은 회색 띠, 목록 시트는 둥근 테두리 카드).
 */
@Composable
fun LessonProgressCard(
    progress: ChatLessonProgress,
    context: ChatQuoteContext?,
    category: String?,          // "발레 레슨"
    isExpired: Boolean,
    isProposal: Boolean = false,
    personName: String? = null,
    personImage: String? = null,
    personRole: String? = null, // "강사" | "수강생"
    // 방에 응답 대기 중인 약속 제안이 있으면 회원 '일정 잡기'를 숨기고 안내 문구(서버가 방당 대기 제안 1건만 받는다)
    waitingProposal: Boolean = false,
    // 대화 종료·요청 마감 방 — 서버가 채택을 거절하므로 채택 단계 버튼을 숨긴다.
    acceptBlocked: Boolean = false,
    modifier: Modifier = Modifier,
    onTimeline: () -> Unit,
    onPrimary: () -> Unit,
) {
    val isTeacher = context?.isTeacher ?: false
    // ★ 11-10 학원 채용(afterAccept=HIRE) — 3단계(요청 → 제안 → 채용 확정), 채택 뒤 버튼 없음.
    val hire = context?.isHire == true
    val memberWaiting = !hire && progress.step == "ACCEPTED" && !isTeacher && waitingProposal
    val acceptStep = progress.step != "DONE" && progress.step != "SCHEDULED" && progress.step != "ACCEPTED"
    val dotCount = if (hire) 3 else 5
    val stepIdx = if (hire) progress.stepIndex.coerceAtMost(2) else progress.stepIndex
    val ctaLabel = if (hire) {
        if (acceptStep && !isTeacher) "채택하기" else null
    } else primaryCta(progress.step, isTeacher)

    Column(
        modifier
            .fillMaxWidth()
            .background(MuyeonColors.groupedBg)
            .clickable(onClick = onTimeline)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 상대 프로필 헤더 — [아바타] 이름 [강사/수강생]. 역할칩이 레슨 방향을 잡아준다.
        if (personName != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                QuoteAvatar(personImage, personName, 22.dp)
                Text(
                    personName,
                    fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                    lineHeight = 16.sp, color = MuyeonColors.textHead,
                )
                personRole?.let { role ->
                    // 상대가 수강생 = 내가 강사(내 액션 가능성 ↑) → 브랜드색 강조.
                    val mine = role == "수강생"
                    Text(
                        role,
                        fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp,
                        lineHeight = 13.sp,
                        color = if (mine) MuyeonColors.primary else MuyeonColors.secondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background((if (mine) MuyeonColors.primary else MuyeonColors.secondary).copy(alpha = 0.14f))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (hire) hireCategory(category) else category ?: "레슨",
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                lineHeight = 17.sp, color = MuyeonColors.textHead,
            )
            context?.requesterBadge?.takeIf { it.isNotEmpty() }?.let { Chip(it, MuyeonColors.primary) }
            if (isProposal) Chip("약속", MuyeonColors.primary)
            if (isExpired) QuoteExpiredPill()
            Spacer(Modifier.weight(1f))
            // 5점 스테퍼 — 현재 단계까지 채움
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(dotCount) { i ->
                    Box(
                        Modifier.size(6.dp).clip(CircleShape)
                            .background(if (i <= stepIdx) MuyeonColors.primary else Color(0xFFD1D1D6)),
                    )
                }
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
                tint = MuyeonColors.secondary, modifier = Modifier.size(14.dp),
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                when {
                    hire -> hireStatusLine(progress, context)
                    memberWaiting -> WAITING_PROPOSAL_LINE
                    else -> progressStatusLine(progress, context, isTeacher)
                },
                fontFamily = customFontFamily, fontSize = 13.sp, lineHeight = 16.sp,
                color = MuyeonColors.secondary, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            ctaLabel?.takeIf { !memberWaiting && !(acceptBlocked && acceptStep) }?.let { label ->
                Text(
                    label,
                    fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                    lineHeight = 15.sp, color = Color.White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MuyeonColors.primary)
                        .clickable(onClick = onPrimary)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/** 대기 중 약속 제안이 있을 때 회원 진행 카드·배너 문구(iOS 와 같음). */
internal const val WAITING_PROPOSAL_LINE = "일정 제안을 주고받는 중이에요"

/** ★ 11-10 학원 채용 확정 뒤 한 줄(웹 HIRE_DONE_LINE 과 같다). */
internal const val HIRE_DONE_LINE = "채용 확정 · 근무 조건은 채팅으로 이야기해 주세요"

/** ★ 11-10 '발레 레슨' → '발레 강사 채용'(끝의 ' 레슨'을 떼고 붙인다. 비면 '강사 채용') — 웹 hireCategory. */
internal fun hireCategory(category: String?): String {
    val base = (category ?: "").replace(Regex("\\s*레슨$"), "").trim()
    return if (base.isEmpty() || base == "강사") "강사 채용" else "$base 강사 채용"
}

/** ★ 11-10 사이클 목록 이름 — 전부 학원 채용이면 '채용', 섞이면 '레슨·채용', 아니면 '레슨'(웹 cyclesNoun). */
internal fun cyclesNoun(cycles: List<ChatLessonCycle>): String {
    val hire = cycles.count { it.isHire }
    return when {
        hire == 0 -> "레슨"
        hire == cycles.size -> "채용"
        else -> "레슨·채용"
    }
}

/** ★ 11-10 학원 채용 진행 카드 한 줄 — 채택 전 '제안 N건 도착', 채택 뒤 채용 확정 안내. */
private fun hireStatusLine(progress: ChatLessonProgress, context: ChatQuoteContext?): String =
    if (progress.step.isNotEmpty() && progress.step != "RESPONDED") HIRE_DONE_LINE
    else "제안 ${progress.responseCount ?: 1}건 도착" + (context?.priceText?.let { " · $it" } ?: "")

/** iOS LessonProgressCard.statusLine — 단계·역할별 한 줄 상태. */
private fun progressStatusLine(progress: ChatLessonProgress, context: ChatQuoteContext?, isTeacher: Boolean): String =
    when (progress.step) {
        "DONE" -> "레슨 완료"
        "SCHEDULED" -> lessonProgressDateTime(progress.scheduleStartAt)?.let { "일정 확정 · $it" } ?: "일정 확정"
        "ACCEPTED" -> if (isTeacher) "채택했어요. 일정을 확정해 주세요" else "채택됐어요. 강사님의 일정 제안을 기다려 주세요"
        else -> {
            var line = "견적 ${progress.responseCount ?: 1}건 도착"
            context?.priceText?.let { line += " · $it" }
            line
        }
    }

/** iOS LessonProgressCard.primaryLabel — 단계·역할별 주 액션 라벨(null 이면 버튼 없음). */
private fun primaryCta(step: String, isTeacher: Boolean): String? = when (step) {
    "DONE" -> if (isTeacher) null else "후기 쓰기"   // 후기는 수강생만 — 강사 방향엔 버튼 미노출
    "SCHEDULED" -> "일정 보기"
    "ACCEPTED" -> if (isTeacher) "일정 확정하기" else null   // ★ 2026-12-15 일정은 강사가 정한다
    else -> if (isTeacher) null else "채택하기"
}

/** 견적요청 마감(30일 경과) 배지 — iOS ChatRoomView.quoteExpiredPill. */
@Composable
internal fun QuoteExpiredPill() {
    Text(
        "견적 마감",
        fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, lineHeight = 12.sp,
        color = MuyeonColors.secondary,
        modifier = Modifier
            .clip(RoundedCornerShape(50)).background(MuyeonColors.placeholder)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/** ISO → "7월 26일 (토) 오후 4:58" — iOS ChatLessonProgressFormat.dateTime. */
internal fun lessonProgressDateTime(iso: String?): String? {
    val t = QuoteUi.parseDate(iso) ?: return null
    return SimpleDateFormat("M월 d일 (E) a h:mm", Locale.KOREA)
        .apply { timeZone = java.util.TimeZone.getTimeZone("Asia/Seoul") }
        .format(Date(t))
}

@Composable
private fun Chip(text: String, color: Color) {
    Text(
        text,
        fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, lineHeight = 12.sp,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.14f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

// ============================================================
// 레슨 약속 제안 카드 — 상태별 렌더(대기/수락/거절/취소)
// ============================================================

/** 메시지 content(JSON 문자열)로 오는 제안 카드 — iOS LessonProposalCard. */
data class LessonProposalCard(
    val proposalId: Int,
    val startAt: String,
    val durationMin: Int?,
    val place: String?,
    val memo: String?,
    val status: String,       // PROPOSED | AWAITING_PAYMENT | ACCEPTED | DECLINED | CANCELED | EXPIRED
    val scheduleId: Int?,
    val proposerId: Int? = null,
    val memberId: Int? = null,      // 약속의 회원(수강생). 구 카드에는 없다.
    val totalPrice: Int? = null,
    val depositAmount: Int? = null,
    val lessonDone: Boolean = false,  // 연결 일정이 완료됐는지(2026-10-29 서버부터) — true 면 [약속 취소] 숨김
) {
    companion object {
        fun parse(content: String): LessonProposalCard? = runCatching {
            val o = JSONObject(content)
            LessonProposalCard(
                proposalId = o.optInt("proposalId"),
                startAt = o.optString("startAt"),
                durationMin = o.intOrNull("durationMin"),
                place = o.stringOrNull("place"),
                memo = o.stringOrNull("memo"),
                status = o.optString("status"),
                scheduleId = o.intOrNull("scheduleId"),
                proposerId = o.intOrNull("proposerId"),
                memberId = o.intOrNull("memberId"),
                totalPrice = o.intOrNull("totalPrice"),
                depositAmount = o.intOrNull("depositAmount"),
                lessonDone = o.optBoolean("lessonDone", false),
            )
        }.getOrNull()
    }
}

/** 제안 수락·거절·취소 결과. 수락이 내 일정과 겹치면 서버가 409 를 준다(iOS LessonProposalConflict). */
private sealed interface ProposalActionResult {
    object Ok : ProposalActionResult
    data class Conflict(val message: String) : ProposalActionResult
    data class Failed(val message: String) : ProposalActionResult
}

/** POST /lesson-proposals/:id/{accept|decline|cancel} — iOS LessonProposalService. */
private suspend fun proposalAction(token: String?, id: Int, action: String, force: Boolean = false): ProposalActionResult =
    withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject().apply { if (action == "accept") put("force", force) }
            val req = Request.Builder()
                .url(BuildConfig.API_BASE_URL + "/api/lesson-proposals/$id/$action")
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .addHeader("Content-Type", "application/json")
                .apply { if (!token.isNullOrEmpty()) addHeader("Authorization", "Bearer $token") }.withActiveType()
                .build()
            com.muyeon.app.ui.common.AppHttp.client.newCall(req).execute().use { res ->
                if (res.isSuccessful) return@use ProposalActionResult.Ok
                val msg = runCatching { JSONObject(res.body?.string().orEmpty()).stringOrNull("message") }.getOrNull()
                if (res.code == 409 && action == "accept") {
                    ProposalActionResult.Conflict(msg ?: "그 시간에 이미 내 일정이 있어요.")
                } else {
                    ProposalActionResult.Failed(msg ?: "처리하지 못했어요. 다시 시도해 주세요.")
                }
            }
        }.getOrElse { ProposalActionResult.Failed("처리하지 못했어요. 다시 시도해 주세요.") }
    }

/** 확정 약속 회원 취소 미리보기 — 서버가 약속에 찍힌 환불 규정으로 계산한다(앱은 계산하지 않음). */
private data class ProposalCancelPreview(val paidAmount: Int, val expectedRefundAmount: Int)

/** GET /lesson-proposals/:id/cancel-preview — 실패하면 서버 사유 문장을 Result 실패로 준다. */
private suspend fun proposalCancelPreview(token: String?, id: Int): Result<ProposalCancelPreview> =
    withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(BuildConfig.API_BASE_URL + "/api/lesson-proposals/$id/cancel-preview")
                .apply { if (!token.isNullOrEmpty()) addHeader("Authorization", "Bearer $token") }.withActiveType()
                .build()
            com.muyeon.app.ui.common.AppHttp.client.newCall(req).execute().use { res ->
                val o = runCatching { JSONObject(res.body?.string().orEmpty()) }.getOrNull() ?: JSONObject()
                if (!res.isSuccessful) error(o.stringOrNull("message") ?: "취소 정보를 불러오지 못했어요.")
                ProposalCancelPreview(o.optInt("paidAmount"), o.optInt("expectedRefundAmount"))
            }
        }
    }

/** POST /lesson-proposals/:id/member-cancel — 성공이면 null, 실패면 서버 사유 문장. */
private suspend fun proposalMemberCancel(token: String?, id: Int): String? =
    withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(BuildConfig.API_BASE_URL + "/api/lesson-proposals/$id/member-cancel")
                .post("{}".toRequestBody("application/json".toMediaType()))
                .apply { if (!token.isNullOrEmpty()) addHeader("Authorization", "Bearer $token") }.withActiveType()
                .build()
            com.muyeon.app.ui.common.AppHttp.client.newCall(req).execute().use { res ->
                if (res.isSuccessful) null
                else runCatching { JSONObject(res.body?.string().orEmpty()).stringOrNull("message") }.getOrNull()
                    ?: "취소하지 못했어요. 다시 시도해 주세요."
            }
        }.getOrElse { "취소하지 못했어요. 다시 시도해 주세요." }
    }

private fun won(v: Int) = String.format(Locale.KOREA, "%,d", v)

@Composable
fun LessonProposalBubble(
    contentJson: String,
    isProposer: Boolean,      // 열람자가 이 카드의 제안자인지(= 카드 메시지를 보낸 사람). 회원도 제안할 수 있다.
    currentUserId: Int,
    token: String?,
    onChanged: () -> Unit,
    onOpenPayment: (proposalId: Int) -> Unit,
) {
    val card = remember(contentJson) { LessonProposalCard.parse(contentJson) } ?: return
    // 이 약속의 회원(수강생)인가. 구 카드에 memberId 가 없으면 제안받은 쪽을 회원으로 본다(iOS isMemberOf).
    val isMember = card.memberId?.let { it == currentUserId } ?: !isProposer
    var busy by remember { mutableStateOf(false) }
    var confirmAccept by remember { mutableStateOf(false) }
    var confirmDecline by remember { mutableStateOf(false) }
    var acceptConflict by remember { mutableStateOf<String?>(null) }   // 내 일정 겹침(409) → "그래도 수락"
    var counterOpen by remember { mutableStateOf(false) }   // ★ 2026-11-27 [다른 시간 제안] 시트

    var cancelMessage by remember { mutableStateOf<String?>(null) }   // 회원 취소 확인(예상 환불액)
    var errorText by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    /** 예상 환불액을 먼저 받아 확인창에 보여 준다(iOS askMemberCancel 과 같은 문구). */
    fun askMemberCancel() {
        if (busy) return
        busy = true
        errorText = null
        scope.launch {
            proposalCancelPreview(token, card.proposalId)
                .onSuccess { p ->
                    val base = "취소 후에는 되돌릴 수 없어요."
                    cancelMessage = when {
                        p.paidAmount <= 0 -> "$base\n결제한 예약금이 없어 환불할 금액이 없어요."
                        p.expectedRefundAmount <= 0 -> "$base\n환불 규정에 따라 결제한 예약금은 환불되지 않아요."
                        p.expectedRefundAmount >= p.paidAmount -> "$base\n결제한 예약금 ${won(p.expectedRefundAmount)}원이 전액 환불돼요."
                        else -> "$base\n취소 수수료 ${won(p.paidAmount - p.expectedRefundAmount)}원을 제외한 " +
                            "${won(p.expectedRefundAmount)}원이 환불돼요."
                    }
                }
                .onFailure { errorText = it.message }
            busy = false
        }
    }

    fun act(action: String, force: Boolean = false) {
        if (busy) return
        busy = true
        errorText = null
        scope.launch {
            when (val r = proposalAction(token, card.proposalId, action, force)) {
                ProposalActionResult.Ok -> onChanged()   // 카드 상태는 서버 message-updated 로도 갱신된다.
                is ProposalActionResult.Conflict -> acceptConflict = r.message
                is ProposalActionResult.Failed -> errorText = r.message
            }
            busy = false
        }
    }

    // ★ 2026-12-14 크기 규칙(MuyeonSize) — 예약금 카드와 같은 너비(최대 320 고정)·여백·모서리 16. 웹·iOS 와 같다.
    Column(
        Modifier
            .widthIn(max = com.muyeon.app.ui.common.MuyeonSize.chatCardMaxWidth)
            .fillMaxWidth()
            .clip(RoundedCornerShape(com.muyeon.app.ui.common.MuyeonSize.chatCardRadius))
            .background(Color.White)
            .border(1.dp, com.muyeon.app.ui.common.MuyeonTone.OR200, RoundedCornerShape(com.muyeon.app.ui.common.MuyeonSize.chatCardRadius))
            .padding(com.muyeon.app.ui.common.MuyeonSize.chatCardPadding),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.EventAvailable, null, tint = com.muyeon.app.ui.common.MuyeonTone.OR500, modifier = Modifier.size(14.dp))
            Text(
                "레슨 약속 제안",
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                lineHeight = 16.sp, color = com.muyeon.app.ui.common.MuyeonTone.OR900, maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            ProposalStatusBadge(proposalStatusLabel(card.status), proposalStatusColors(card.status))
        }

        Text(
            proposalDateTime(card.startAt) + " · ${card.durationMin ?: 60}분",
            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp,
            lineHeight = 19.sp, color = MuyeonColors.textHead,
        )
        card.place?.takeIf { it.isNotEmpty() }?.let { place ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocationOn, null, tint = MuyeonColors.secondary, modifier = Modifier.size(11.dp))
                Text(place, fontFamily = customFontFamily, fontSize = 13.sp, lineHeight = 16.sp, color = MuyeonColors.textSub)
            }
        }
        card.memo?.takeIf { it.isNotEmpty() }?.let {
            Text(it, fontFamily = customFontFamily, fontSize = 13.sp, lineHeight = 16.sp, color = MuyeonColors.textSub)
        }

        // 대기중일 때만 액션 — 고객: 수락/거절 / 강사(제안자): 제안 취소.
        if (card.status == "PROPOSED") {
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isProposer) {
                    ProposalButton("제안 취소", filled = false, enabled = !busy, modifier = Modifier.weight(1f)) { act("cancel") }
                } else {
                    ProposalButton("거절", filled = false, enabled = !busy, modifier = Modifier.weight(1f)) { confirmDecline = true }
                    ProposalButton(
                        if (busy) "처리 중…" else "수락", filled = true, enabled = !busy, modifier = Modifier.weight(1f),
                    ) { confirmAccept = true }
                }
            }
            // ★ 2026-11-27 받은 쪽 — 날짜·시간만 바꿔 되묻기(길이·장소는 그대로).
            if (!isProposer) {
                ProposalButton(
                    androidx.compose.ui.res.stringResource(com.muyeon.app.R.string.proposal_counter_button),
                    filled = false, enabled = !busy && !counterOpen,
                    modifier = Modifier.fillMaxWidth().then(Modifier.testTag("proposal.counter")),
                ) { counterOpen = true }
            }
        }
        // 확정 후 회원 본인 취소 — 수업 시작 전에만. 환불은 약속에 찍힌 규정대로 서버가 계산한다.
        val startMs = QuoteUi.parseDate(card.startAt)
        if (card.status == "ACCEPTED") {
            Text(
                if (card.lessonDone) "레슨이 완료됐어요. 캘린더에서 확인할 수 있어요" else "레슨이 확정됐어요. 캘린더에서 확인할 수 있어요",
                fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = MuyeonColors.textSub,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        // 예약금 결제 대기 — 회원은 웹 결제 화면으로, 강사는 대기 안내(iOS AWAITING_PAYMENT).
        if (card.status == "AWAITING_PAYMENT") {
            Text(
                "총 레슨비 ${won(card.totalPrice ?: 0)}원 · 예약금 ${won(card.depositAmount ?: 0)}원",
                fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = MuyeonColors.textSub,
                modifier = Modifier.padding(top = 4.dp),
            )
            if (card.memberId == currentUserId) {
                ProposalButton(
                    "예약금 결제하기", filled = true, enabled = true, modifier = Modifier.fillMaxWidth(),
                ) { onOpenPayment(card.proposalId) }
            } else {
                Text(
                    "회원의 예약금 결제를 기다리고 있어요.",
                    fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = MuyeonColors.textSub,
                )
            }
        }
        // 완료된 레슨(lessonDone)은 시작 전이라도 취소 불가(서버도 409).
        if (card.status == "ACCEPTED" && !card.lessonDone && isMember && startMs != null && startMs > System.currentTimeMillis()) {
            ProposalButton(
                if (busy) "확인 중…" else "약속 취소", filled = false, enabled = !busy,
                modifier = Modifier.padding(top = 4.dp).fillMaxWidth(),
            ) { askMemberCancel() }
        }
        errorText?.let {
            Text(it, fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 16.sp, color = Color.Red)
        }
    }

    cancelMessage?.let { msg ->
        com.muyeon.app.ui.quote.QuoteDialog(
            title = "레슨 약속을 취소할까요?",
            message = msg,
            confirmText = "약속 취소",
            onConfirm = {
                cancelMessage = null
                busy = true
                scope.launch {
                    errorText = proposalMemberCancel(token, card.proposalId)
                    busy = false
                    onChanged()   // 카드 상태는 서버 message-updated 로도 갱신된다.
                }
            },
            onDismiss = { cancelMessage = null },
        )
    }
    if (counterOpen) {
        val api = remember(token) { LessonProposalApi(token) }
        val sentToast = androidx.compose.ui.res.stringResource(com.muyeon.app.R.string.proposal_counter_sent)
        val context = androidx.compose.ui.platform.LocalContext.current
        com.muyeon.app.ui.chat.proposal.ProposalCounterSheet(
            initialStartAt = QuoteUi.parseDate(card.startAt)?.takeIf { it > System.currentTimeMillis() }
                ?: com.muyeon.app.ui.chat.proposal.ProposalTime.defaultStart(),
            durationMin = card.durationMin,
            place = card.place,
            send = { startAt, memo -> api.counter(card.proposalId, startAt, memo) },
            onSent = {
                counterOpen = false
                android.widget.Toast.makeText(context, sentToast, android.widget.Toast.LENGTH_SHORT).show()
                onChanged()   // 새 제안 카드·거절된 원래 카드는 서버 message-updated 로도 갱신된다.
            },
            onDismiss = { counterOpen = false },
        )
    }
    if (confirmAccept) {
        com.muyeon.app.ui.quote.QuoteDialog(
            title = "레슨 약속을 수락할까요?",
            message = "${proposalDateTime(card.startAt)} 레슨이 확정되고 캘린더에 등록돼요.",
            confirmText = "수락",
            onConfirm = { confirmAccept = false; act("accept") },
            onDismiss = { confirmAccept = false },
        )
    }
    acceptConflict?.let { msg ->
        com.muyeon.app.ui.quote.QuoteDialog(
            title = "이미 일정이 있어요",
            message = "$msg\n그래도 이 약속을 수락할까요?",
            confirmText = "그래도 수락",
            onConfirm = { acceptConflict = null; act("accept", force = true) },
            onDismiss = { acceptConflict = null },
        )
    }
    if (confirmDecline) {
        com.muyeon.app.ui.quote.QuoteDialog(
            title = "이번 제안을 거절할까요?",
            message = "채팅으로 다른 시간을 다시 조율할 수 있어요.",
            confirmText = "거절",
            onConfirm = { confirmDecline = false; act("decline") },
            onDismiss = { confirmDecline = false },
        )
    }
}

@Composable
private fun ProposalButton(
    text: String,
    filled: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    // ★ 2026-12-14 크기 규칙 — 카드 안 버튼 높이 44 · 모서리 10 · 15 SemiBold(채움·보조 같은 높이).
    val size = com.muyeon.app.ui.common.MuyeonSize
    Box(
        modifier
            .height(size.cardButtonHeight)
            .clip(RoundedCornerShape(size.cardButtonRadius))
            // 색 규칙: 주 = OR500 채움 + 흰 / 보조 = 흰 바탕 + OR200 테두리 + OR800 글자.
            .background(if (filled) com.muyeon.app.ui.common.MuyeonTone.OR500 else Color.White)
            .then(if (filled) Modifier else Modifier.border(1.dp, com.muyeon.app.ui.common.MuyeonTone.OR200, RoundedCornerShape(size.cardButtonRadius)))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = size.cardButtonText, lineHeight = 18.sp,
            color = if (filled) Color.White else com.muyeon.app.ui.common.MuyeonTone.OR800, textAlign = TextAlign.Center,
        )
    }
}

/** ★ 2026-12-14 약속 카드 상태 배지 — 크기 규칙(높이 24 · 좌우 8 · 12 SemiBold · 모서리 12), 예약금 카드 배지와 같다. */
@Composable
private fun ProposalStatusBadge(text: String, colors: Pair<Color, Color>) {
    val (bg, color) = colors
    val size = com.muyeon.app.ui.common.MuyeonSize
    Box(
        Modifier.height(size.badgeHeight).clip(RoundedCornerShape(size.badgeRadius)).background(bg)
            .padding(horizontal = size.badgePadH),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, maxLines = 1, fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = size.badgeText, lineHeight = 14.sp, color = color)
    }
}

internal fun proposalStatusLabel(s: String) = when (s) {
    "PROPOSED" -> "대기 중"
    "AWAITING_PAYMENT" -> "결제 대기"
    "ACCEPTED" -> "수락됨"
    "DECLINED" -> "거절됨"
    "CANCELED" -> "취소됨"
    "EXPIRED" -> "만료됨"
    else -> s
}

/** ★ 2026-12-14 색 규칙(톤온톤) — (바탕, 글자). 수락됨 = OR700+흰 / 대기·결제 대기 = OR100+OR800 / 끝남 = WARM100+WARM700. */
private fun proposalStatusColors(s: String): Pair<Color, Color> = when (s) {
    "ACCEPTED" -> com.muyeon.app.ui.common.MuyeonTone.OR700 to Color.White
    "PROPOSED", "AWAITING_PAYMENT" -> com.muyeon.app.ui.common.MuyeonTone.OR100 to com.muyeon.app.ui.common.MuyeonTone.OR800
    else -> com.muyeon.app.ui.common.MuyeonTone.WARM100 to com.muyeon.app.ui.common.MuyeonTone.WARM700
}

/** iOS LessonProposalFormat.dateTime — "8월 12일(화) 오후 3:00". */
internal fun proposalDateTime(iso: String): String {
    val t = QuoteUi.parseDate(iso) ?: return ""
    return SimpleDateFormat("M월 d일(E) a h:mm", Locale.KOREA).format(Date(t))
}
