package com.muyeon.app.ui.deposit.payout.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.muyeon.app.R
import com.muyeon.app.ui.common.FormField
import com.muyeon.app.ui.common.FormTextField
import com.muyeon.app.ui.common.MuyeonSize
import com.muyeon.app.ui.chat.deposit.SheetButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import com.muyeon.app.ui.deposit.payout.PayoutAccountScreenUi
import com.muyeon.app.ui.deposit.payout.PayoutAccountViewModel
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.deposit.DepositRules
import com.muyeon.domain.model.deposit.PayoutAccount

/**
 * ★ 2026-12-14 정산 계좌 입력(내용·빈 상태가 같이 쓴다). [saved] 가 있으면 맨 위에 저장된 계좌(끝 4자리만).
 *   계좌번호(숫자 키패드 · [다음]) → 예금주([완료]: 키보드 내림). 저장은 아래 고정 버튼(요청 중 막힘).
 */
/** 내용 — 등록된 계좌가 있다(맨 위에 가린 번호). */
@Composable
fun PayoutAccountContent(s: PayoutAccountScreenUi, saved: PayoutAccount, vm: PayoutAccountViewModel, onIdentity: () -> Unit) = PayoutAccountForm(s, saved, vm, onIdentity)

/** 빈 상태 — 아직 등록한 계좌가 없다(빈 칸부터). */
@Composable
fun PayoutAccountEmpty(s: PayoutAccountScreenUi, vm: PayoutAccountViewModel, onIdentity: () -> Unit) = PayoutAccountForm(s, null, vm, onIdentity)

@Composable
private fun PayoutAccountForm(s: PayoutAccountScreenUi, saved: PayoutAccount?, vm: PayoutAccountViewModel, onIdentity: () -> Unit) {
    // 본인인증 전이면 저장 버튼 꺼짐(서버도 409 로 막는다).
    val canSave = !s.saving && s.identityVerified && DepositRules.payoutInputValid(DepositRules.bankOf(s.form.bankCode), s.form.accountNumber, s.form.holderName)
    Column(Modifier.fillMaxSize().testTag(if (saved != null) "payout.content" else "payout.empty")) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingL),
            verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXL),
        ) {
            if (!s.identityVerified) IdentityStrip(s.identityError, enabled = !s.saving, onIdentity = onIdentity)
            SavedLine(saved)
            Fields(s, vm)
            Text(stringResource(R.string.payout_note), style = AppTypography.Sub13, color = AppColors.TextSub)
        }
        // 크기 규칙: 화면 아래 주 버튼 52 · 모서리 12 · 16 Bold · 너비 가득.
        Box(Modifier.fillMaxWidth().background(AppColors.Surface).navigationBarsPadding().padding(horizontal = MuyeonSize.listRowPadH, vertical = 12.dp)) {
            SheetButton(stringResource(R.string.payout_save), enabled = canSave, filled = true, loading = s.saving, onClick = vm::save, tag = "payout.save")
        }
    }
}

@Composable
private fun SavedLine(saved: PayoutAccount?) {
    val masked = saved?.accountNumberMasked ?: return
    val line = listOfNotNull(saved.bankName, masked, saved.holderName).joinToString(" · ")
    Text(stringResource(R.string.payout_saved_number, line), style = AppTypography.Body14SemiBold, color = AppColors.TextHead, modifier = Modifier.testTag("payout.saved"))
}

@Composable
private fun ColumnScope.Fields(s: PayoutAccountScreenUi, vm: PayoutAccountViewModel) {
    FormField(stringResource(R.string.payout_bank), required = true) {
        val bank = DepositRules.bankOf(s.form.bankCode)
        // 입력 칸과 같은 회색 상자 + 직접 만든 화살표(시스템 아이콘 금지).
        Row(
            Modifier.fillMaxWidth().height(MuyeonSize.inputHeight).clip(RoundedCornerShape(MuyeonSize.inputRadius)).background(AppColors.SurfaceMuted)
                .clickable(enabled = !s.saving) { vm.showBankSheet(true) }.padding(horizontal = 12.dp).testTag("payout.bank"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                bank?.name ?: stringResource(R.string.payout_bank_pick), style = AppTypography.Body15.copy(fontSize = MuyeonSize.inputText),
                color = if (bank != null) AppColors.TextHead else AppColors.TextSub, maxLines = 1, modifier = Modifier.weight(1f),
            )
            Icon(painterResource(R.drawable.ic_web_arrow_right_bold), null, tint = AppColors.TextHint, modifier = Modifier.size(16.dp))
        }
    }
    FormField(stringResource(R.string.payout_number), required = true) {
        FormTextField(
            value = s.form.accountNumber, onValueChange = vm::onNumber, placeholder = stringResource(R.string.payout_number_hint),
            max = PayoutAccountViewModel.MAX_NUMBER, tag = "payout.number", keyboardType = KeyboardType.Number,
            modifier = Modifier.height(MuyeonSize.inputHeight),
        )
    }
    FormField(stringResource(R.string.payout_holder), required = true) {
        FormTextField(
            value = s.form.holderName, onValueChange = vm::onHolder, placeholder = stringResource(R.string.payout_holder_hint),
            max = PayoutAccountViewModel.MAX_HOLDER, tag = "payout.holder", last = true,
            modifier = Modifier.height(MuyeonSize.inputHeight),
        )
        // 422 — 서버 글 그대로. 없으면 본인인증 이름 도움말.
        when {
            s.holderError != null -> FieldError(s.holderError, "payout.holderError")
            s.identityVerified && s.verifiedNameMasked != null -> Text(
                stringResource(R.string.payout_identity_name, s.verifiedNameMasked), style = AppTypography.Sub13, color = AppColors.TextSub,
                modifier = Modifier.testTag("payout.verifiedName"),
            )
        }
    }
}

/**
 * ★ 12-14 본인인증 전 안내 띠(OR50 바탕 · OR800 글자) + [본인인증 하기](보조 버튼 규칙). 409 면 그 아래 서버 글.
 */
@Composable
private fun IdentityStrip(error: String?, enabled: Boolean, onIdentity: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(MuyeonSize.inputRadius)).background(com.muyeon.app.ui.common.MuyeonTone.OR50)
            .padding(horizontal = MuyeonSize.hintPadH, vertical = 12.dp).testTag("payout.identityStrip"),
        verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXS),
    ) {
        Text(stringResource(R.string.payout_identity_line1), style = AppTypography.Sub13, color = com.muyeon.app.ui.common.MuyeonTone.OR800)
        Text(stringResource(R.string.payout_identity_line2), style = AppTypography.Sub13, color = com.muyeon.app.ui.common.MuyeonTone.OR800)
        SheetButton(
            stringResource(R.string.payout_identity_go), enabled = enabled, filled = false, onClick = onIdentity,
            tag = "payout.identityGo", size = com.muyeon.app.ui.chat.deposit.DepositButtonSize.CARD,
            modifier = Modifier.padding(top = Dimensions.spacingS),
        )
        error?.let { FieldError(it, "payout.identityError") }
    }
}

/** 칸 아래 오류 글 — 색 규칙상 빨강 대신 OR700(예약금 UI 는 주황 단계만). */
@Composable
private fun FieldError(text: String, tag: String) {
    Text(text, style = AppTypography.Sub13, color = com.muyeon.app.ui.common.MuyeonTone.OR700, modifier = Modifier.testTag(tag))
}
