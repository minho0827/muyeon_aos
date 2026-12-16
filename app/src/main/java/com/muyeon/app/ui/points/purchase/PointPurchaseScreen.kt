package com.muyeon.app.ui.points.purchase

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.CollectGoal
import com.muyeon.app.ui.benefits.components.ContinueDialog
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.components.MdButton
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.app.ui.points.components.PointsEmpty
import com.muyeon.app.ui.points.components.PointsError
import com.muyeon.app.ui.points.components.PointsLoading
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import org.koin.compose.viewmodel.koinViewModel

/**
 * ★ 2026-12-17 포인트 구매(고르기 S10 A안) — 위 보유 포인트 · 상품 줄(받는 포인트 굵게 · 보너스 칩 · 오른쪽 가격) ·
 *   아래 고정 [n원 결제] · 맨 아래 유의사항. 서버 확인 중에는 화면 전체를 막는다(뒤로도 막음).
 *   [onContinue] = 부족 시트에서 와서 목표를 채우고 [이동] → 하던 화면으로.
 */
@Composable
fun PointPurchaseScreen(
    onBack: () -> Unit,
    onContinue: () -> Unit = {},
    onCharged: () -> Unit = {},
    viewModel: PointPurchaseViewModel = koinViewModel(),
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val activity = LocalContext.current as Activity
    var toast by remember { mutableStateOf<MuyeonToastData?>(null) }
    var seq by remember { mutableLongStateOf(0L) }
    val charged = stringResource(R.string.purchase_charged, "%s")
    val pending = stringResource(R.string.purchase_pending)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { e ->
            if (e is PurchaseEvent.Charged) onCharged()
            toast = MuyeonToastData(++seq, if (e is PurchaseEvent.Charged) charged.format(PointsFormat.number(e.points)) else pending)
        }
    }
    BackHandler { if (!s.pay.busy) onBack() }
    Box(Modifier.fillMaxSize().background(AppColors.Surface)) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            MainTopBar(title = stringResource(R.string.purchase_title), primary = false, onBack = { if (!s.pay.busy) onBack() })
            when (val ui = s.ui) {
                PointsUiState.Loading -> PointsLoading(rows = 4)
                PointsUiState.Empty -> PointsEmpty(stringResource(R.string.purchase_off))
                is PointsUiState.Error -> PointsError(stringResource(R.string.purchase_error), ui.message, viewModel::load)
                is PointsUiState.Content -> Content(ui.data, s, onSelect = viewModel::select, onPay = { viewModel.pay(activity) }, onRetry = viewModel::retryVerify, Modifier.weight(1f))
            }
        }
        MuyeonToastHost(toast, Modifier.align(Alignment.BottomCenter), bottomPadding = 96.dp)
        if (s.pay is PayStep.Verifying) Verifying()
    }
    if (s.enough) {
        val bal = (s.ui as? PointsUiState.Content)?.data?.balance ?: 0L
        ContinueDialog(CollectGoal(s.required, s.label), bal, onGo = { viewModel.dismissEnough(); onContinue() }, onLater = viewModel::dismissEnough)
    }
}

@Composable
private fun Content(c: PurchaseContent, s: PointPurchaseUi, onSelect: (String) -> Unit, onPay: () -> Unit, onRetry: () -> Unit, modifier: Modifier) {
    val list = rememberLazyListState()
    Column(modifier.fillMaxWidth()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("purchase.list"), state = list) {
            item(key = "balance") { Balance(c.balance) }
            items(c.catalog.products, key = { it.productId }) { p ->
                ProductRow(p, selected = s.selected == p.productId, enabled = !s.pay.busy) { onSelect(p.productId) }
            }
            item(key = "notice") { Notice(c.catalog.notice) }
        }
        PayBar(c, s, onPay, onRetry)
    }
}

@Composable
private fun Balance(balance: Long?) {
    var target by remember { mutableLongStateOf(balance ?: 0L) }
    LaunchedEffect(balance) { if (balance != null) target = balance }
    // 충전되면 숫자가 굴러 올라간다(0.6초).
    val shown by animateIntAsState(target.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), tween(600), label = "balance")
    Column(Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingL)) {
        Text(stringResource(R.string.purchase_balance), style = AppTypography.Sub13, color = AppColors.TextSub)
        Spacer(Modifier.height(Dimensions.spacingXS))
        Text(
            if (balance == null) "-" else stringResource(R.string.purchase_points, PointsFormat.number(shown.toLong())),
            style = AppTypography.Title20, color = AppColors.TextHead, modifier = Modifier.testTag("purchase.balance"),
        )
    }
}

@Composable
private fun ProductRow(p: PurchaseProduct, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(Dimensions.cardRadius)
    Row(
        Modifier.padding(horizontal = Dimensions.gutter, vertical = 6.dp).fillMaxWidth().height(72.dp)
            .background(if (selected) MuyeonTone.OR50 else AppColors.Surface, shape)
            .border(if (selected) 2.dp else 1.dp, if (selected) MuyeonTone.OR500 else AppColors.Divider, shape)
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected; contentDescription = p.productId }
            .padding(horizontal = Dimensions.spacingL)
            .testTag("purchase.product.${p.code.ifEmpty { p.productId }}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS),
    ) {
        Box(
            Modifier.size(20.dp).border(2.dp, if (selected) MuyeonTone.OR500 else AppColors.Divider, CircleShape).padding(4.dp)
                .background(if (selected) MuyeonTone.OR500 else Color.Transparent, CircleShape),
        )
        Text(stringResource(R.string.purchase_points, PointsFormat.number(p.points)), style = AppTypography.Section16, color = AppColors.TextHead)
        if (p.bonus > 0) {
            Text(
                stringResource(R.string.purchase_bonus, PointsFormat.number(p.bonus)), style = AppTypography.Caption12, color = MuyeonTone.OR800,
                modifier = Modifier.background(MuyeonTone.OR100, CircleShape).padding(horizontal = Dimensions.spacingS, vertical = 3.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        Text(stringResource(R.string.purchase_price, PointsFormat.number(p.price)), style = AppTypography.Body15Medium, color = AppColors.TextHead)
    }
}

@Composable
private fun Notice(server: List<String>) {
    val lines = server.ifEmpty {
        listOf(
            stringResource(R.string.purchase_notice_1), stringResource(R.string.purchase_notice_2),
            stringResource(R.string.purchase_notice_3), stringResource(R.string.purchase_notice_4),
        )
    }
    Column(
        Modifier.fillMaxWidth().padding(Dimensions.gutter).testTag("purchase.notice"),
        verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXS),
    ) {
        Text(stringResource(R.string.purchase_notice_title), style = AppTypography.Caption12, color = AppColors.TextSub)
        lines.forEach { Text("· $it", style = AppTypography.Caption12, color = AppColors.TextHint) }
    }
}

@Composable
private fun PayBar(c: PurchaseContent, s: PointPurchaseUi, onPay: () -> Unit, onRetry: () -> Unit) {
    val picked = c.catalog.products.firstOrNull { it.productId == s.selected }
    Column(
        Modifier.fillMaxWidth().background(AppColors.Surface).padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingM),
        verticalArrangement = Arrangement.spacedBy(Dimensions.spacingS),
    ) {
        when (val p = s.pay) {
            is PayStep.Failed -> Text(
                stringResource(
                    when (p.reason) {
                        StoreResult.Reason.UNAVAILABLE -> R.string.purchase_fail_unavailable
                        StoreResult.Reason.ITEM_UNAVAILABLE -> R.string.purchase_fail_item
                        StoreResult.Reason.OTHER -> R.string.purchase_fail_other
                    },
                ),
                style = AppTypography.Sub13, color = MuyeonTone.OR800, modifier = Modifier.testTag("purchase.failed"),
            )
            is PayStep.VerifyFailed -> Text(
                stringResource(R.string.purchase_verify_failed), style = AppTypography.Sub13, color = MuyeonTone.OR800,
                modifier = Modifier.testTag("purchase.verifyFailed"),
            )
            else -> Unit
        }
        val label = when {
            s.pay is PayStep.VerifyFailed || s.pay is PayStep.Failed -> stringResource(R.string.purchase_retry)
            picked != null -> stringResource(R.string.purchase_pay, PointsFormat.number(picked.price))
            else -> stringResource(R.string.purchase_pick)
        }
        MdButton(
            label, if (s.pay is PayStep.VerifyFailed) onRetry else onPay,
            modifier = Modifier.fillMaxWidth(),
            enabled = picked != null || s.pay is PayStep.VerifyFailed,
            loading = s.pay is PayStep.Store,
            tag = "purchase.pay",
        )
    }
}

/** 서버 확인 중 — 화면 전체를 막는다(누름 · 뒤로 모두). */
@Composable
private fun Verifying() {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .testTag("purchase.verifying"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.background(AppColors.Surface, RoundedCornerShape(Dimensions.cardRadius)).padding(Dimensions.spacingL),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
        ) {
            CircularProgressIndicator(color = MuyeonTone.OR500, modifier = Modifier.size(28.dp))
            Text(stringResource(R.string.purchase_verifying), style = AppTypography.Body14SemiBold, color = AppColors.TextHead)
        }
    }
}
