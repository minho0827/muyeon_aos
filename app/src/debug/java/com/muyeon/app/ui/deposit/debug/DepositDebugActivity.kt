package com.muyeon.app.ui.deposit.debug

import android.os.Bundle
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.muyeon.app.result.ResultActivity
import com.muyeon.app.ui.chat.dealbar.ChatDealBar
import com.muyeon.app.ui.chat.dealbar.ChatDealBarResolver
import com.muyeon.app.ui.chat.dealbar.DealBarInput
import com.muyeon.app.ui.chat.deposit.ChatDepositViewModel
import com.muyeon.app.ui.chat.deposit.DepositHintLine
import com.muyeon.app.ui.chat.deposit.DepositRequestCard
import com.muyeon.app.ui.chat.deposit.DepositSettingSheet
import com.muyeon.app.ui.common.setEdgeContent
import com.muyeon.app.ui.deposit.payout.PayoutAccountScreen
import com.muyeon.app.ui.deposit.payout.PayoutAccountViewModel
import com.muyeon.app.ui.deposit.payout.PrefsPayoutDraftStore
import com.muyeon.app.ui.deposit.settlement.DepositSettlementsScreen
import com.muyeon.app.ui.deposit.settlement.DepositSettlementsViewModel
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.deposit.DepositCard
import com.muyeon.domain.model.deposit.DepositCardStatus
import com.muyeon.domain.model.deposit.DepositRole
import com.muyeon.domain.model.deposit.RoomDeposit
import com.muyeon.domain.model.deposit.RoomDepositState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect

/**
 * ★ 2026-12-14 디버그 빌드 전용 — 로그인·서버 없이 채팅 예약금 화면을 진짜 컴포넌트로 그린다(출시 빌드에는 없다).
 *
 *   adb shell am start -S -n com.muyeon.app/.ui.deposit.debug.DepositDebugActivity --es screen bars
 *     screen = bars(딜 바 상태 전부) | cards(카드 상태 전부) | proposal(레슨 약속 카드 — 누르지 말 것, 진짜 서버로 간다) | sheet(설정 시트) | settle(정산 목록) | payout(정산 계좌)
 *     --es role teacher|student (bars, cards)
 *     --es sheet content|empty|error · --es settle content|empty|error|clawback · --es payout empty|registered|noid|error|keymissing
 *
 *   요청 기록: adb logcat -s DepositStub
 */
class DepositDebugActivity : ResultActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val screen = intent.getStringExtra("screen") ?: "bars"
        val repo = FakeLessonDepositRepository(
            settle = intent.getStringExtra("settle") ?: "content",
            payout = intent.getStringExtra("payout") ?: "empty",
            sheet = intent.getStringExtra("sheet") ?: "content",
        )
        val teacher = intent.getStringExtra("role") == "teacher"
        setEdgeContent {
            when (screen) {
                "cards" -> Cards(teacher)
                "proposal" -> Proposals(teacher)
                "sheet" -> Sheet(repo)
                "settle" -> DepositSettlementsScreen(
                    onBack = { finish() }, onOpenAccount = { toast("계좌 화면") },
                    viewModel = viewModel { DepositSettlementsViewModel(repo) },
                )
                "payout" -> {
                    val ctx = LocalContext.current
                    PayoutAccountScreen(
                        onBack = { finish() }, onSaved = { toast("저장됨 — 앞 화면으로"); finish() },
                        onIdentity = { toast("본인인증 화면으로(실제 앱은 개인정보 수정)") },
                        viewModel = viewModel { PayoutAccountViewModel(createSavedStateHandle(), repo, FakeTokens, PrefsPayoutDraftStore(ctx)) },
                    )
                }
                else -> Bars(teacher)
            }
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private object FakeTokens : TokenStore {
        override fun accessToken() = "debug"
        override fun myUserId() = 1L
    }

    private fun dep(
        state: RoomDepositState, role: DepositRole, amount: Int? = null, canSet: Boolean = false, canPay: Boolean = false,
        canRequest: Boolean = false, highlight: Boolean = false, hint: String? = null,
    ) = RoomDeposit(
        state, if (amount != null) 9 else null, amount, 50000, amount?.let { 50000 - it }, role, canSet, canPay, canRequest,
        canCancel = state == RoomDepositState.PAID, refundPreview = null, paidAt = null, scheduleId = null, highlight = highlight, hint = hint, choices = emptyList(),
    )

    private fun input(teacher: Boolean, d: RoomDeposit?, step: String = "RESPONDED", revealed: Boolean = false) = DealBarInput(
        pair = "MEMBER_TEACHER", myRole = if (teacher) "pro" else "customer", locked = false, step = step, title = "발레 1:1 레슨",
        priceText = "회당 50,000원", scheduleText = null, lessonId = 7, canAccept = true, proposalWaiting = false, proposalAwaitingMe = false,
        contactRevealed = revealed, cyclesCount = 1, hasQuote = true, deposit = d,
    )

    @Composable
    private fun Bars(teacher: Boolean) {
        val role = if (teacher) DepositRole.TEACHER else DepositRole.STUDENT
        val cases: List<Pair<String, DealBarInput>> = if (teacher) listOf(
            "deposit = null (예전 그대로)" to input(true, null),
            "강사 · 없음 · canSet" to input(true, dep(RoomDepositState.NONE, role, canSet = true)),
            "강사 · 없음 · 강조 + 안내" to input(true, dep(RoomDepositState.NONE, role, canSet = true, highlight = true, hint = "예약금을 받으면 노쇼 걱정 없이 레슨을 확정할 수 있어요.")),
            "강사 · 결제 대기" to input(true, dep(RoomDepositState.REQUESTED, role, 20000, canSet = true)),
            "강사 · 결제 완료" to input(true, dep(RoomDepositState.PAID, role, 20000), step = "ACCEPTED", revealed = true),
            "강사 · 환불됨 · canSet" to input(true, dep(RoomDepositState.REFUNDED, role, canSet = true)),
        ) else listOf(
            "deposit = null (예전 그대로)" to input(false, null),
            "학생 · 없음 · 요청 가능" to input(false, dep(RoomDepositState.NONE, role, canRequest = true)),
            "학생 · 없음 · 강조 + 안내" to input(false, dep(RoomDepositState.NONE, role, canRequest = true, highlight = true, hint = "강사님께 예약금 설정을 요청할 수 있어요.")),
            "학생 · 결제 대기 · 강조" to input(false, dep(RoomDepositState.REQUESTED, role, 20000, canPay = true, highlight = true, hint = "예약금을 결제하면 레슨이 확정되고 휴대폰 번호가 공개돼요.")),
            "학생 · 3개 넘음(받은 제안 보기 빠짐)" to input(false, dep(RoomDepositState.NONE, role, canRequest = true), step = "ACCEPTED", revealed = true),
            "학생 · 결제 완료" to input(false, dep(RoomDepositState.PAID, role, 20000), step = "ACCEPTED", revealed = true),
        )
        var busy by rememberSaveable { mutableStateOf(false) }
        Column(Modifier.fillMaxSize().background(Color(0xFFEEEEEE)).statusBarsPadding().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            cases.forEach { (label, i) ->
                Text(label, fontSize = 12.sp, color = Color.DarkGray, modifier = Modifier.padding(start = 12.dp, top = 4.dp))
                val m = ChatDealBarResolver.resolve(i)
                if (m == null) Text("(바 없음)", modifier = Modifier.padding(12.dp)) else {
                    ChatDealBar(m, onAction = { a -> if (a.isDeposit) busy = !busy; toast(a.name) }, onOpenCycles = {}, depositBusy = busy)
                    m.hint?.let { DepositHintLine(it, onClose = { toast("안내 닫기") }) }
                }
            }
        }
    }

    @Composable
    private fun Cards(teacher: Boolean) {
        Column(
            Modifier.fillMaxSize().background(Color(0xFFF6F6F6)).statusBarsPadding().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(if (teacher) "강사가 보는 카드" else "학생이 보는 카드", fontSize = 12.sp, color = Color.DarkGray)
            DepositCardStatus.entries.filter { it != DepositCardStatus.UNKNOWN }.forEach { st ->
                Text(st.name, fontSize = 12.sp, color = Color.DarkGray)
                DepositRequestCard(
                    DepositCard(9, 20000, if (st == DepositCardStatus.REQUESTED) 50000 else null, if (st == DepositCardStatus.REQUESTED) 30000 else null, st),
                    viewerIsTeacher = teacher, studentCanCancel = st == DepositCardStatus.PAID, busy = false,
                    onPay = { toast("결제") }, onCancelRequest = { toast("요청 취소") }, onStudentCancel = { toast("결제 취소") },
                )
            }
        }
    }

    /** 레슨 약속 카드(진짜 컴포넌트)를 예약금 카드와 나란히 — 너비·버튼·배지 크기 비교용. 버튼은 누르지 않는다. */
    @Composable
    private fun Proposals(teacher: Boolean) {
        Column(
            Modifier.fillMaxSize().background(Color(0xFFF6F6F6)).statusBarsPadding().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            listOf("PROPOSED", "AWAITING_PAYMENT", "ACCEPTED").forEach { st ->
                Text(st, fontSize = 12.sp, color = Color.DarkGray)
                com.muyeon.app.ui.chat.LessonProposalBubble(
                    contentJson = """{"proposalId":1,"startAt":"2026-12-20T10:00:00.000Z","durationMin":60,"place":"강남 연습실","status":"$st","memberId":2,"totalPrice":50000,"depositAmount":20000}""",
                    isProposer = teacher, currentUserId = if (teacher) 1 else 2, token = null, onChanged = {}, onOpenPayment = { toast("결제") },
                )
            }
            Text("예약금 카드(비교)", fontSize = 12.sp, color = Color.DarkGray)
            DepositRequestCard(
                DepositCard(9, 20000, 50000, 30000, DepositCardStatus.REQUESTED), viewerIsTeacher = teacher, studentCanCancel = false, busy = false,
                onPay = { toast("결제") }, onCancelRequest = { toast("요청 취소") }, onStudentCancel = {},
            )
        }
    }

    @Composable
    private fun Sheet(repo: FakeLessonDepositRepository) {
        val vm = viewModel { ChatDepositViewModel(5, createSavedStateHandle(), repo) }
        val s by vm.sheet.collectAsState()
        LaunchedEffect(Unit) { if (vm.sheet.value == null) vm.openSheet() }
        Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding()) {
            Text("시트를 닫으면 다시 열려면 화면을 다시 여세요", modifier = Modifier.fillMaxWidth().padding(12.dp))
        }
        s?.let {
            DepositSettingSheet(
                state = it, lessonFee = 50000, onPick = vm::pick, onConsent = vm::toggleConsent, onViewTerms = { toast("약관") },
                onSend = vm::send, onRetry = vm::retryOptions, onDismiss = vm::closeSheet,
            )
        }
    }
}
