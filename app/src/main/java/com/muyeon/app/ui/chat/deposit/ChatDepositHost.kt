package com.muyeon.app.ui.chat.deposit

import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.chat.ChatRoomViewModel
import com.muyeon.app.ui.chat.dealbar.DealAction
import com.muyeon.app.ui.common.MuyeonDialog
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind
import com.muyeon.app.ui.home.HomeLabels
import com.muyeon.app.ui.lesson.LessonPaymentActivity
import com.muyeon.domain.model.deposit.DepositCard
import com.muyeon.domain.model.deposit.DepositCardStatus
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * ★ 2026-12-14 채팅방 예약금 연결 — 딜 바 버튼·카드 버튼을 받아 시트·확인 창·결제 창을 띄운다.
 *  결제는 기존 결제 창(LessonPaymentActivity)으로 웹 /lesson-deposits/:id/payment 를 열고,
 *  창이 닫히며 돌려준 결과(Activity Result)를 받은 뒤 방을 다시 읽는다(결제·실패·닫음 모두 — 지연·이벤트버스 없음).
 */
class ChatDepositController internal constructor(
    val vm: ChatDepositViewModel,
    private val room: ChatRoomViewModel,
    private val openPayment: (Int) -> Unit,
) {
    private val gate = TapGate()

    /** 딜 바 예약금 버튼. 예약금 버튼이 아니면 false(기존 동작이 처리). */
    fun onDealAction(a: DealAction): Boolean {
        if (!a.isDeposit) return false
        if (!gate.pass()) return true
        val d = room.deposit ?: return true
        when (a) {
            DealAction.DEPOSIT_PAY -> d.depositId?.takeIf { d.canPay }?.let(openPayment)
            DealAction.DEPOSIT_ASK -> if (d.canRequest) vm.ask()
            DealAction.DEPOSIT_SET, DealAction.DEPOSIT_CHANGE -> if (d.canSet) vm.openSheet()
            else -> Unit
        }
        return true
    }

    fun pay(card: DepositCard) { if (gate.pass() && card.status == DepositCardStatus.REQUESTED) openPayment(card.depositId) }
    fun cancelRequest(card: DepositCard) { if (gate.pass()) vm.askCancelRequest(card.depositId) }
    fun studentCancel(card: DepositCard) {
        if (!gate.pass()) return
        val d = room.deposit
        vm.askStudentCancel(card.depositId, d?.takeIf { it.depositId == card.depositId }?.refundPreview)
    }

    /** 학생 · 결제 완료 카드에서 [예약금 취소]를 보일지 — 방 deposit 이 바로 이 카드일 때만. */
    fun studentCanCancel(card: DepositCard): Boolean {
        val d = room.deposit ?: return false
        return !d.isTeacher && d.canCancel && d.depositId == card.depositId
    }
}

@Composable
fun rememberChatDepositHost(room: ChatRoomViewModel): ChatDepositController {
    val ctx = LocalContext.current
    val vm: ChatDepositViewModel = koinViewModel(key = "deposit-${room.roomId}") { parametersOf(room.roomId) }
    // 결제 창이 닫히며 돌려준 결과(결제됨·안 됨 + 예약금 번호)를 받은 뒤 이 방을 다시 읽는다. '내 예약'으로 보내지 않는다.
    val payLauncher = rememberLauncherForActivityResult(LessonPaymentActivity.DepositContract()) { r -> vm.onPaymentClosed(r.paid) }
    val title = stringResource(R.string.deposit_payment_title)
    val controller = remember(vm, room) {
        ChatDepositController(vm, room) { id -> payLauncher.launch(id to title) }
    }
    LaunchedEffect(vm) {
        vm.events.collect { e ->
            when (e) {
                is DepositEvent.Changed -> {
                    e.doneRes?.let { room.toast = ctx.getString(it) }
                    room.reloadMessagesAndContext()
                }
                is DepositEvent.Message -> room.toast = e.text
            }
        }
    }
    val sheet by vm.sheet.collectAsStateWithLifecycle()
    sheet?.let { s ->
        DepositSettingSheet(
            state = s,
            lessonFee = room.deposit?.lessonFee,
            onPick = vm::pick,
            onConsent = vm::toggleConsent,
            onViewTerms = { doc -> com.muyeon.app.ui.policy.PolicyActivity.start(ctx, doc) },
            onSend = vm::send,
            onRetry = vm::retryOptions,
            onDismiss = vm::closeSheet,
        )
    }
    val confirm by vm.confirm.collectAsStateWithLifecycle()
    confirm?.let { DepositConfirmDialog(it, onOk = vm::confirmCurrent, onDismiss = vm::dismissConfirm) }
    return controller
}

/** 확인 창 — 요청 취소(강사) / 예약금 취소(학생, 예상 환불). */
@Composable
fun DepositConfirmDialog(c: DepositConfirm, onOk: () -> Unit, onDismiss: () -> Unit) {
    when (c) {
        is DepositConfirm.CancelRequest -> MuyeonDialog(
            title = stringResource(R.string.deposit_cancel_request_q),
            message = stringResource(R.string.deposit_cancel_request_body),
            actions = listOf(
                MuyeonDialogAction(stringResource(R.string.deposit_cancel_request_ok), MuyeonDialogKind.DESTRUCTIVE, onOk),
                MuyeonDialogAction(stringResource(R.string.deposit_keep), MuyeonDialogKind.CANCEL),
            ),
            onDismiss = onDismiss,
        )
        is DepositConfirm.StudentCancel -> MuyeonDialog(
            title = stringResource(R.string.deposit_student_cancel_q),
            message = c.refundAmount?.let { stringResource(R.string.deposit_student_cancel_body, HomeLabels.won(it), c.reason.orEmpty()).trim() },
            actions = listOf(
                MuyeonDialogAction(stringResource(R.string.deposit_student_cancel_ok), MuyeonDialogKind.DESTRUCTIVE, onOk),
                MuyeonDialogAction(stringResource(R.string.deposit_keep), MuyeonDialogKind.CANCEL),
            ),
            onDismiss = onDismiss,
        )
    }
}

/** 연타 막기 — 앞 탭에서 [windowMs] 안의 탭은 버린다(시간 비교만, 기다림 없음). 요청 중 막기는 VM busy 가 따로 한다. */
class TapGate(private val windowMs: Long = 600L, private val now: () -> Long = SystemClock::elapsedRealtime) {
    private var last = Long.MIN_VALUE / 2
    fun pass(): Boolean {
        val t = now()
        if (t - last < windowMs) return false
        last = t
        return true
    }
}
