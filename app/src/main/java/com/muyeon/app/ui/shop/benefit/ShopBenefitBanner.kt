package com.muyeon.app.ui.shop.benefit

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.MdButton
import com.muyeon.app.ui.components.Pill
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.PillColors

/** ★ 2026-12-22 혜택 배너 동작 — 복사(클립보드에 넣은 뒤 부른다) · 쿠폰 받기 주소 열기 · 코드 받기 · 로그인(없으면 글자만). */
class ShopBenefitBannerActions(
    val onCopied: (String) -> Unit,
    val onOpenCoupon: (String) -> Unit,
    val onClaim: () -> Unit,
    val onLogin: (() -> Unit)? = null,
)

/**
 * ★ 2026-12-22 혜택 배너 — 종류마다 다른 컴포넌트를 고르기만 한다(한 컴포넌트 안에서 if/else 로 바꾸지 않는다).
 *   [variant] 가 null 이면 아무것도 그리지 않는다(옛 서버 · 혜택 없음 · 모르는 종류).
 */
@Composable
fun ShopBenefitBanner(variant: ShopBenefitVariant?, actions: ShopBenefitBannerActions, modifier: Modifier = Modifier) {
    when (variant) {
        null -> Unit
        is ShopBenefitVariant.Code -> BenefitCodeBanner(variant, actions, modifier)
        is ShopBenefitVariant.CouponLink -> BenefitCouponLinkBanner(variant, actions, modifier)
        is ShopBenefitVariant.Memo -> BenefitMemoBanner(variant, actions, modifier)
        is ShopBenefitVariant.Auto -> BenefitAutoBanner(variant, modifier)
        is ShopBenefitVariant.Pool -> BenefitPoolBanner(variant, actions, modifier)
        is ShopBenefitVariant.Locked -> BenefitLockedBanner(variant, actions, modifier)
    }
}

@Composable
private fun BenefitCodeBanner(v: ShopBenefitVariant.Code, actions: ShopBenefitBannerActions, modifier: Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    BenefitFrame(v, modifier.testTag("shop.benefit.code")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BenefitCodeBox(v.code, Modifier.weight(1f))
            MdButton(
                stringResource(R.string.shop_benefit_copy),
                onClick = { ShopClipboard.copy(context, v.code); actions.onCopied(v.code) },
                modifier = Modifier.width(COPY_BUTTON_WIDTH),
                tag = "shop.benefit.copy",
            )
        }
        BenefitGuide(v.guide ?: stringResource(R.string.shop_benefit_guide_default))
    }
}

@Composable
private fun BenefitCouponLinkBanner(v: ShopBenefitVariant.CouponLink, actions: ShopBenefitBannerActions, modifier: Modifier) {
    BenefitFrame(v, modifier.testTag("shop.benefit.coupon")) {
        v.guide?.let { BenefitGuide(it) }
        MdButton(stringResource(R.string.shop_benefit_coupon), onClick = { actions.onOpenCoupon(v.url) }, tag = "shop.benefit.couponOpen")
    }
}

@Composable
private fun BenefitMemoBanner(v: ShopBenefitVariant.Memo, actions: ShopBenefitBannerActions, modifier: Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    BenefitFrame(v, modifier.testTag("shop.benefit.memo")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(v.memo, style = AppTypography.Body14, color = AppColors.TextBody, modifier = Modifier.weight(1f))
            MdButton(
                stringResource(R.string.shop_benefit_copy_short),
                onClick = { ShopClipboard.copy(context, v.memo); actions.onCopied(v.memo) },
                modifier = Modifier.width(MEMO_BUTTON_WIDTH),
                filled = false,
                tag = "shop.benefit.memoCopy",
            )
        }
    }
}

@Composable
private fun BenefitAutoBanner(v: ShopBenefitVariant.Auto, modifier: Modifier) {
    BenefitFrame(v, modifier.testTag("shop.benefit.auto")) {
        v.guide?.let { BenefitGuide(it) }
    }
}

@Composable
private fun BenefitPoolBanner(v: ShopBenefitVariant.Pool, actions: ShopBenefitBannerActions, modifier: Modifier) {
    BenefitFrame(v, modifier.testTag("shop.benefit.pool")) {
        v.guide?.let { BenefitGuide(it) }
        MdButton(stringResource(R.string.shop_benefit_claim), onClick = actions.onClaim, loading = v.busy, tag = "shop.benefit.claim")
    }
}

@Composable
private fun BenefitLockedBanner(v: ShopBenefitVariant.Locked, actions: ShopBenefitBannerActions, modifier: Modifier) {
    BenefitFrame(v, modifier.testTag("shop.benefit.locked")) {
        BenefitGuide(stringResource(R.string.shop_benefit_locked))
        actions.onLogin?.let { login ->
            MdButton(stringResource(R.string.shop_benefit_login), onClick = login, filled = false, tag = "shop.benefit.login")
        }
    }
}

/** 배너 공통 틀 — 주황 6% 바탕 · 둥근 모서리 · [배지] 제목. */
@Composable
private fun BenefitFrame(v: ShopBenefitVariant, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(shape)
            .background(AppColors.PrimaryTint).border(1.dp, AppColors.PrimarySoft, shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            v.label.takeIf { it.isNotBlank() }?.let { Pill(it, PillColors(AppColors.Primary, AppColors.TextOnPrimary)) }
            Text(v.title, style = AppTypography.Body14SemiBold, color = AppColors.TextHead, modifier = Modifier.testTag("shop.benefit.title"))
        }
        content()
    }
}

/** 코드 — 점선 상자 안 굵은 글자. */
@Composable
private fun BenefitCodeBox(code: String, modifier: Modifier) {
    val a11y = stringResource(R.string.shop_benefit_code_a11y, code)
    Box(
        modifier.height(48.dp).clip(RoundedCornerShape(8.dp)).background(AppColors.Surface)
            .drawBehind {
                drawRoundRect(
                    AppColors.Primary, cornerRadius = CornerRadius(8.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
                )
            }
            .semantics { contentDescription = a11y }
            .testTag("shop.benefit.codeText"),
        contentAlignment = Alignment.Center,
    ) { Text(code, style = AppTypography.Section16, color = AppColors.TextHead, maxLines = 1) }
}

@Composable
private fun BenefitGuide(text: String) {
    Text(text, style = AppTypography.Caption12, color = AppColors.TextSub)
}

private val COPY_BUTTON_WIDTH = 104.dp
private val MEMO_BUTTON_WIDTH = 72.dp

/** ★ 2026-12-22 클립보드에 글자 넣기 — 앱 안 브라우저 [주소 복사]와 같은 방법(ClipboardManager). */
object ShopClipboard {
    fun copy(context: Context, text: String) {
        (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.setPrimaryClip(ClipData.newPlainText("muyeon", text))
    }
}
