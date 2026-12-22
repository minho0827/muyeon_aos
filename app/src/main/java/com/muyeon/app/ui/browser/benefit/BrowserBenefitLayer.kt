package com.muyeon.app.ui.browser.benefit

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.jobposting.power.rememberReduceMotion
import com.muyeon.app.ui.shop.benefit.ShopClipboard
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 2026-12-22 앱 안 브라우저 혜택 층(확정 A안) — 장바구니·주문·결제 화면에서만 오른쪽 아래 주황 원(56) + 배지("7%").
 *   누르면 코드 복사 · 알림 · 2초 체크(어두운 바탕) → 작고 옅게(누르는 칸도 같이 작아져 쇼핑몰 결제 버튼을 가리지 않는다).
 *   혜택이 없거나 잠겼으면 아무것도 그리지 않는다.
 */
@Composable
fun BrowserBenefitLayer(currentUrl: String, modifier: Modifier = Modifier, vm: BrowserBenefitViewModel = koinViewModel()) {
    LaunchedEffect(currentUrl) { vm.onUrl(currentUrl) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val code = BrowserBenefitRules.fabCode(currentUrl, ui.benefit)
    val toastText = ui.toastCode?.let { stringResource(R.string.browser_benefit_toast_copied, it) }
    val toast = toastText?.takeIf { ui.toastSeq > 0 }?.let { MuyeonToastData(ui.toastSeq, it) }
    Box(modifier.fillMaxSize()) {
        code?.let { c ->
            BenefitCopyFab(
                code = c,
                label = ui.benefit?.label.orEmpty(),
                phase = ui.phase,
                onTap = { vm.tap()?.let { ShopClipboard.copy(context, it) } },
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
            )
        }
        MuyeonToastHost(toast, Modifier.align(Alignment.BottomCenter), bottomPadding = TOAST_BOTTOM)
    }
}

@Composable
private fun BenefitCopyFab(code: String, label: String, phase: BenefitFabPhase, onTap: () -> Unit, modifier: Modifier) {
    val look = BrowserBenefitRules.look(phase)
    val still = rememberReduceMotion()
    val size by animateDpAsState(FAB_SIZE * look.scale, tween(if (still) 0 else ANIM_MS), label = "benefitFabSize")
    val alpha by animateFloatAsState(look.alpha, tween(if (still) 0 else ANIM_MS), label = "benefitFabAlpha")
    val a11y = stringResource(R.string.browser_benefit_copy_a11y, code)
    // 겉 상자 = 누르는 칸 — 크기가 함께 줄어든다(graphicsLayer 의 scale 이 아니라 실제 크기).
    Box(modifier.size(size).graphicsLayer { this.alpha = alpha }.testTag("browser.benefit.fab")) {
        Box(
            Modifier.fillMaxSize().clip(CircleShape)
                .background(if (look.done) AppColors.TextHead else AppColors.Primary)
                .clickable(onClickLabel = a11y, role = Role.Button, onClick = onTap),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(if (look.done) R.drawable.ic_benefit_check else R.drawable.ic_benefit_ticket),
                contentDescription = a11y,
                tint = AppColors.TextOnPrimary,
                modifier = Modifier.size(ICON_SIZE * look.scale),
            )
        }
        label.takeIf { look.showBadge && it.isNotBlank() }?.let {
            Text(
                it, style = AppTypography.Tiny10, color = AppColors.TextOnPrimary, maxLines = 1,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-4).dp)
                    .background(AppColors.TextHead, RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("browser.benefit.badge"),
            )
        }
    }
}

private val FAB_SIZE = 56.dp
private val ICON_SIZE = 26.dp
private const val ANIM_MS = 200
/** 알림은 버튼 위로 — 버튼(56) + 아래 여백(16) + 간격(12). */
private val TOAST_BOTTOM = 84.dp
