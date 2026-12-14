package com.muyeon.app.ui.chat.deposit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import androidx.compose.ui.graphics.Color
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.common.MuyeonSize
import androidx.compose.ui.text.style.TextOverflow
import com.muyeon.app.ui.home.HomeLabels
import com.muyeon.domain.model.deposit.DepositCard
import com.muyeon.domain.model.deposit.DepositCardStatus

/**
 * ★ 2026-12-14 채팅 예약금 카드(메시지 type DEPOSIT_REQUEST) — LESSON_PROPOSAL 카드(LessonProposalBubble)와 같은 자리·모양.
 *  버튼은 카드의 서버 status 만 믿는다(같은 방에 더 새 요청이 생기면 서버가 이 카드를 CANCELED 로 고친다).
 *  상태 없는 그리기 — 동작은 ChatDepositViewModel(요청 중 [busy] 면 버튼을 막는다).
 *
 * @param viewerIsTeacher 이 카드를 보낸 사람(강사)인가 — 카드는 늘 강사가 보낸다.
 * @param studentCanCancel 학생 · 결제 완료 · 방 deposit 이 이 카드이고 canCancel.
 */
@Composable
fun DepositRequestCard(
    card: DepositCard,
    viewerIsTeacher: Boolean,
    studentCanCancel: Boolean,
    busy: Boolean,
    onPay: () -> Unit,
    onCancelRequest: () -> Unit,
    onStudentCancel: () -> Unit,
) {
    // 크기 규칙: 너비 고정(화면 너비 − 좌우 여백, 최대 320) — 내용에 따라 바뀌지 않는다. 안쪽 여백 16 · 모서리 16.
    val shape = RoundedCornerShape(MuyeonSize.chatCardRadius)
    Column(
        Modifier
            .widthIn(max = MuyeonSize.chatCardMaxWidth)
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White)
            .border(1.dp, MuyeonTone.OR200, shape)
            .padding(MuyeonSize.chatCardPadding)
            .testTag("deposit.card.${card.depositId}"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(painterResource(R.drawable.ic_deposit_won), null, tint = MuyeonTone.OR500, modifier = Modifier.size(16.dp))
            Text(
                stringResource(R.string.deposit_card_title), color = MuyeonTone.OR900, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 16.sp,
            )
            DepositStatusBadge(card.status)
        }
        Text(
            stringResource(R.string.deposit_card_amount, HomeLabels.won(card.amount)), color = MuyeonTone.OR700,
            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp,
        )
        val fee = card.lessonFee
        val rest = card.remainingAmount
        if (fee != null && rest != null) {
            Text(
                stringResource(R.string.deposit_card_sub, HomeLabels.won(fee), HomeLabels.won(rest)),
                color = MuyeonColors.textSub, fontFamily = customFontFamily, fontSize = 13.sp, lineHeight = 18.sp,
            )
        }
        when {
            card.status == DepositCardStatus.REQUESTED && !viewerIsTeacher -> StudentRequestedPart(busy, onPay)
            card.status == DepositCardStatus.REQUESTED && viewerIsTeacher -> TeacherRequestedPart(busy, onCancelRequest)
            card.status == DepositCardStatus.PAID && !viewerIsTeacher && studentCanCancel -> StudentPaidPart(busy, onStudentCancel)
            else -> Unit
        }
    }
}

/** 학생 · 결제 대기 — 안내 두 줄 + [예약금 결제하기]. */
@Composable
private fun StudentRequestedPart(busy: Boolean, onPay: () -> Unit) {
    Column(Modifier.padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        NoteLine(stringResource(R.string.deposit_card_student_note1))
        NoteLine(stringResource(R.string.deposit_card_student_note2))
    }
    SheetButton(stringResource(R.string.deposit_card_pay), enabled = !busy, filled = true, onClick = onPay, tag = "deposit.card.pay", size = DepositButtonSize.CARD, modifier = Modifier.padding(top = 6.dp))
}

/** 강사 · 결제 대기 — "학생 결제 대기" + [요청 취소]. */
@Composable
private fun TeacherRequestedPart(busy: Boolean, onCancel: () -> Unit) {
    NoteLine(stringResource(R.string.deposit_card_teacher_waiting))
    SheetButton(stringResource(R.string.deposit_card_cancel_request), enabled = !busy, filled = false, onClick = onCancel, tag = "deposit.card.cancelRequest", size = DepositButtonSize.CARD, modifier = Modifier.padding(top = 6.dp))
}

/** 학생 · 결제 완료 — [예약금 취소](확인 창에 예상 환불). */
@Composable
private fun StudentPaidPart(busy: Boolean, onCancel: () -> Unit) {
    SheetButton(stringResource(R.string.deposit_card_student_cancel), enabled = !busy, filled = false, onClick = onCancel, tag = "deposit.card.studentCancel", size = DepositButtonSize.CARD, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun NoteLine(text: String) {
    Text(text, color = MuyeonColors.body, fontFamily = customFontFamily, fontSize = 13.sp, lineHeight = 18.sp)
}

@Composable
fun DepositStatusBadge(status: DepositCardStatus) {
    // 색 규칙: 결제 대기 = OR100 + OR800 / 결제 완료 = OR700 + 흰 / 끝난 상태 = WARM100 + WARM700.
    val label = when (status) {
        DepositCardStatus.REQUESTED -> R.string.deposit_card_status_requested
        DepositCardStatus.PAID -> R.string.deposit_card_status_paid
        DepositCardStatus.REFUNDED -> R.string.deposit_card_status_refunded
        DepositCardStatus.PARTIAL_REFUNDED -> R.string.deposit_card_status_partial
        DepositCardStatus.CANCELED -> R.string.deposit_card_status_canceled
        DepositCardStatus.EXPIRED -> R.string.deposit_card_status_expired
        DepositCardStatus.UNKNOWN -> return
    }
    val (bg, color) = when (status) {
        DepositCardStatus.REQUESTED -> MuyeonTone.OR100 to MuyeonTone.OR800
        DepositCardStatus.PAID -> MuyeonTone.OR700 to Color.White
        else -> MuyeonTone.WARM100 to MuyeonTone.WARM700
    }
    // 크기 규칙: 높이 24 · 좌우 여백 8 · 글자 12 SemiBold · 모서리 12.
    Box(
        Modifier.height(MuyeonSize.badgeHeight).clip(RoundedCornerShape(MuyeonSize.badgeRadius)).background(bg)
            .padding(horizontal = MuyeonSize.badgePadH).testTag("deposit.card.status.${status.name}"),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(label), color = color, maxLines = 1,
            fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = MuyeonSize.badgeText, lineHeight = 14.sp,
        )
    }
}
