@file:OptIn(ExperimentalLayoutApi::class)

package com.muyeon.app.ui.shop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.shop.benefit.ShopBenefitBanner
import com.muyeon.app.ui.shop.benefit.ShopBenefitBannerActions
import com.muyeon.app.ui.shop.benefit.ShopClipboard
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.shop.ShopProductDetail
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 2026-12-06 상품 상세(영상에 없음 — 최소 구성). 사진 넘기기 · 브랜드 > · 이름 · 가격 · 색상/사이즈 칩 ·
 *   아래 [관심 n] [쇼핑몰에서 보기](스타일 상품 태그와 같은 앱 안 브라우저 — 장바구니·결제 화면 규칙도 같다).
 */
@Composable
fun ShopProductDetailScreen(actions: ShopActions, vm: ShopProductDetailViewModel = koinViewModel()) {
    val ui by vm.state.collectAsStateWithLifecycle()
    val guard = rememberShopGuard()
    LaunchedEffect(ui.change) { ui.change?.let(actions.sendResult) }
    val toast = shopToastData(ui.toast, onGoBrands = { guard(actions.openSavedBrands) }, onGoProducts = { guard(actions.openSavedProducts) })
    val context = LocalContext.current
    val autoCopied = stringResource(R.string.shop_benefit_toast_copied)
    // ★ 2026-12-22 혜택 배너 — 복사 · 쿠폰 받기(앱 안 브라우저) · 코드 받기(로그인 전이면 로그인).
    val benefitActions = remember(vm, actions) {
        ShopBenefitBannerActions(
            onCopied = vm::benefitCopied,
            onOpenCoupon = { u -> guard { actions.openUrl(u) } },
            onClaim = { if (!vm.claimBenefit()) actions.login() },
            onLogin = actions.login,
        )
    }
    Box(Modifier.fillMaxSize().background(AppColors.Surface)) {
        Column(Modifier.fillMaxSize()) {
            ShopTopBar(onBack = actions.back)
            when (val d = ui.detail) {
                ShopUiState.Loading -> ShopProductDetailSkeleton()
                is ShopUiState.Content -> ShopProductDetailContent(d.data, ui.scrapBusy, Modifier.weight(1f),
                    onBrand = { guard { actions.openBrand(d.data.card.brand.id, "product") } },
                    onScrap = { if (!vm.toggleScrap()) actions.login() },
                    // ★ 12-06 서버 나가기 주소로 연다(기록·이름표). 옛 서버면 원래 주소.
                    // ★ 2026-12-22 쓸 수 있는 할인 코드가 있으면 먼저 복사하고, 브라우저가 열리자마자 "○○ 복사 완료" 알림. 없으면 예전 그대로.
                    onMall = {
                        d.data.outboundUrl(vm.from)?.let { u ->
                            guard {
                                vm.mallOpening()?.let { code ->
                                    ShopClipboard.copy(context, code)
                                    actions.openUrlWithNotice(u, String.format(autoCopied, code))
                                } ?: actions.openUrl(u)
                            }
                        }
                    },
                    benefit = { ShopBenefitBanner(ui.benefitVariant, benefitActions) },
                )
                ShopUiState.Empty -> ShopProductDetailSkeleton()
                is ShopUiState.Error -> ShopError(d.message, onRetry = vm::load)
            }
        }
        MuyeonToastHost(toast, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 72.dp))
    }
}

@Composable
private fun ShopProductDetailSkeleton() {
    Column(Modifier.fillMaxSize().testTag("shop.product.loading"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).background(AppColors.ImagePlaceholder))
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { ShopBar(80.dp); ShopBar(220.dp, 16.dp); ShopBar(120.dp, 16.dp) }
    }
}

@Composable
private fun ShopProductDetailContent(
    d: ShopProductDetail, busy: Boolean, modifier: Modifier, onBrand: () -> Unit, onScrap: () -> Unit, onMall: () -> Unit,
    benefit: @Composable () -> Unit,
) {
    val card = d.card
    Column(Modifier.fillMaxSize()) {
        LazyColumn(modifier.fillMaxWidth().testTag("shop.product")) {
            item(key = "photos") {
                val pager = rememberPagerState { d.images.size.coerceAtLeast(1) }
                Box(Modifier.fillMaxWidth().aspectRatio(1f).background(AppColors.ImagePlaceholder)) {
                    HorizontalPager(pager, Modifier.fillMaxSize()) { i ->
                        RemoteImage(d.images.getOrNull(i), Modifier.fillMaxSize(), crossfadeMillis = 300, contentDescription = card.name)
                    }
                    if (d.images.size > 1) {
                        Text(
                            stringResource(R.string.shop_page_indicator, pager.currentPage + 1, d.images.size),
                            style = AppTypography.Caption12, color = AppColors.Surface,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp).clip(RoundedCornerShape(10.dp))
                                .background(AppColors.TextHead.copy(alpha = 0.55f)).padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
            item(key = "info") {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onBrand).padding(vertical = 4.dp).testTag("shop.product.brand"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextEllipsis(card.brand.name, AppTypography.Body14SemiBold.copy(fontWeight = FontWeight.Bold), AppColors.TextHead, modifier = Modifier.weight(1f, fill = false))
                        if (card.brand.verified) ShopVerifiedBadge(14.dp)
                        Icon(painterResource(R.drawable.ic_web_arrow), null, tint = AppColors.TextHint, modifier = Modifier.size(11.dp).rotate(-90f))
                    }
                    Text(card.name, style = AppTypography.Body15, color = AppColors.TextBody)
                    val rate = ShopRules.discountRate(card.price, card.salePrice, card.discountRate)
                    if (rate > 0) Text(stringResource(R.string.shop_price_won, ShopRules.groupDigits(card.price)), style = AppTypography.Sub13.copy(textDecoration = TextDecoration.LineThrough), color = AppColors.TextHint)
                    ShopPriceLine(card.price, card.salePrice, card.discountRate, big = true)
                    if (card.soldOut) Text(stringResource(R.string.shop_sold_out), style = AppTypography.Sub13SemiBold, color = AppColors.Danger)
                }
            }
            // ★ 2026-12-22 가격 아래 혜택 배너(혜택이 없으면 아무것도 그리지 않는다).
            item(key = "benefit") { benefit() }
            if (d.colors.isNotEmpty()) item(key = "colors") {
                DetailSection(stringResource(R.string.shop_detail_colors)) {
                    d.colors.forEach { code ->
                        Row(Modifier.height(32.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, AppColors.ChipBorder, RoundedCornerShape(16.dp)).padding(start = 6.dp, end = 12.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ShopColorDot(code, 18.dp)
                            Text(colorName(code), style = AppTypography.Caption12, color = AppColors.TextBody)
                        }
                    }
                }
            }
            if (d.sizes.isNotEmpty()) item(key = "sizes") {
                DetailSection(stringResource(R.string.shop_detail_sizes)) {
                    d.sizes.forEach { s ->
                        Box(Modifier.height(32.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, AppColors.ChipBorder, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                            Text(s.label, style = AppTypography.Caption12.copy(textDecoration = if (s.soldOut) TextDecoration.LineThrough else null), color = if (s.soldOut) AppColors.TextDisabled else AppColors.TextBody)
                        }
                    }
                }
            }
            item(key = "end") { Box(Modifier.height(24.dp)) }
        }
        ShopDivider()
        Row(Modifier.fillMaxWidth().background(AppColors.Surface).navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(64.dp).clip(RoundedCornerShape(8.dp)).clickable(enabled = !busy, onClick = onScrap).padding(vertical = 2.dp).testTag("shop.product.scrap"), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(painterResource(if (card.scrapped) R.drawable.ic_shop_bookmark_filled else R.drawable.ic_shop_bookmark), stringResource(R.string.shop_bookmark_a11y), tint = AppColors.TextHead, modifier = Modifier.size(24.dp))
                Text(ShopRules.groupDigits(card.scrapCount), style = AppTypography.Caption12, color = AppColors.TextSub, maxLines = 1)
            }
            Box(
                Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(8.dp))
                    .background(if (d.url != null) AppColors.TextHead else AppColors.TextDisabled)
                    .clickable(enabled = d.url != null, onClick = onMall)
                    .testTag("shop.product.mall"),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.shop_open_mall), style = AppTypography.Body15Medium.copy(fontWeight = FontWeight.Bold), color = AppColors.Surface) }
        }
    }
}

@Composable
private fun DetailSection(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = AppTypography.Body14SemiBold, color = AppColors.TextHead)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
    }
}
