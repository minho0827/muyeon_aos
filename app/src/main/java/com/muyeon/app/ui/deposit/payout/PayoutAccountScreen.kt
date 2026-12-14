package com.muyeon.app.ui.deposit.payout

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.WriteExitDialog
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.deposit.payout.components.BankPickerSheet
import com.muyeon.app.ui.deposit.payout.components.PayoutAccountError
import com.muyeon.app.ui.deposit.payout.components.PayoutAccountContent
import com.muyeon.app.ui.deposit.payout.components.PayoutAccountEmpty
import com.muyeon.app.ui.deposit.payout.components.PayoutAccountLoading
import com.muyeon.app.ui.theme.AppColors
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 2026-12-14 강사 정산 계좌(글쓰기 화면 규칙) — 은행 · 계좌번호(숫자 키패드) · 예금주.
 *   뒤로(위 바 · 시스템 뒤로 · 제스처)는 한 길: 쓰던 게 있으면 "이 화면을 나가시겠습니까?" [나가기][삭제하고 나가기][취소].
 *   빈 곳을 누르면 키보드를 내리고, 키보드가 칸을 가리지 않게 imePadding + 스크롤. 저장하면 [onSaved](앞 화면에 결과 키).
 */
@Composable
fun PayoutAccountScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    /** [본인인증 하기] — 앱의 본인인증 화면(개인정보 수정)으로. 돌아오면 [identityReturned]. */
    onIdentity: () -> Unit = {},
    identityReturned: Boolean = false,
    onIdentityReturnHandled: () -> Unit = {},
    viewModel: PayoutAccountViewModel = koinViewModel(),
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val focus = LocalFocusManager.current
    var toast by remember { mutableStateOf<MuyeonToastData?>(null) }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { e ->
            when (e) {
                PayoutEvent.Saved -> onSaved()
                is PayoutEvent.Message -> {
                    val text = e.res?.let(ctx::getString) ?: e.text ?: return@collect
                    toast = MuyeonToastData(System.nanoTime(), text)
                }
            }
        }
    }
    // 본인인증 화면에서 돌아옴(명시적 결과 키) → 계좌 정보를 다시 받는다.
    LaunchedEffect(identityReturned) {
        if (identityReturned) { viewModel.onIdentityReturned(); onIdentityReturnHandled() }
    }
    val tryBack = {
        focus.clearFocus()
        if (viewModel.requestExit()) onBack()
    }
    BackHandler(onBack = tryBack)
    Box(
        Modifier.fillMaxSize().background(AppColors.Surface)
            // 빈 곳을 누르면 키보드를 내린다(칸·버튼이 받은 탭은 거기서 먼저 쓴다).
            .pointerInput(Unit) { detectTapGestures { focus.clearFocus() } }
            .testTag("payout.screen"),
    ) {
        Column(Modifier.fillMaxSize().imePadding()) {
            MainTopBar(title = stringResource(R.string.payout_title), primary = false, onBack = tryBack)
            when (val ui = s.ui) {
                PayoutAccountUiState.Loading -> PayoutAccountLoading()
                is PayoutAccountUiState.Content -> PayoutAccountContent(s, ui.account, viewModel) { focus.clearFocus(); onIdentity() }
                PayoutAccountUiState.Empty -> PayoutAccountEmpty(s, viewModel) { focus.clearFocus(); onIdentity() }
                is PayoutAccountUiState.Error -> PayoutAccountError(ui.message, viewModel::load)
            }
        }
        MuyeonToastHost(toast, Modifier.align(Alignment.BottomCenter).imePadding(), bottomPadding = 96.dp)
    }
    if (s.bankSheet) BankPickerSheet(selected = s.form.bankCode, onPick = viewModel::pickBank, onDismiss = { viewModel.showBankSheet(false) })
    if (s.askExit) {
        WriteExitDialog(
            onKeepAndLeave = { viewModel.keepAndExit(); onBack() },
            onDeleteAndLeave = { viewModel.deleteAndExit(); onBack() },
            onDismiss = viewModel::cancelExit,
        )
    }
}
