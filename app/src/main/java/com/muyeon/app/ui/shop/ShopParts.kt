package com.muyeon.app.ui.shop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.shop.ShopGender
import com.muyeon.domain.model.shop.ShopSort

/** 쇼핑 화면 위 바 높이(영상 기준 — 상태바 아래 56). */
internal val ShopBarHeight = 56.dp

/** 위 바 — [←] 가운데 내용 [오른쪽]. 흰 바탕이 상태바 뒤까지. */
@Composable
internal fun ShopTopBar(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    right: @Composable BoxScope.() -> Unit = {},
    center: @Composable BoxScope.() -> Unit = {},
) {
    Box(modifier.fillMaxWidth().background(AppColors.Surface).statusBarsPadding().height(ShopBarHeight)) {
        ShopIconButton(stringResource(R.string.shop_back), onBack, Modifier.align(Alignment.CenterStart).padding(start = 4.dp), tag = "shop.back") {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = AppColors.TextHead, modifier = Modifier.size(24.dp))
        }
        Box(Modifier.fillMaxSize().padding(horizontal = 56.dp), contentAlignment = Alignment.Center, content = center)
        Box(Modifier.align(Alignment.CenterEnd).padding(end = 4.dp), content = right)
    }
}

@Composable
internal fun ShopIconButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, tag: String? = null, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier.size(48.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label; role = Role.Button }
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/** 관심 북마크 아이콘(채움/빈) — 누르면 바로 바뀐다. */
@Composable
internal fun ShopBookmark(on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = AppColors.TextHead, touch: Dp = 40.dp) {
    val label = stringResource(R.string.shop_bookmark_a11y)
    Box(
        modifier.size(touch).clip(CircleShape).clickable(onClick = onClick)
            .semantics { contentDescription = label; selected = on; role = Role.Checkbox }
            .testTag("shop.bookmark"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(if (on) R.drawable.ic_shop_bookmark_filled else R.drawable.ic_shop_bookmark), null, tint = tint, modifier = Modifier.size(size))
    }
}

/** 브랜드 로고 원 — 로고가 없으면 이름 첫 글자. */
@Composable
internal fun ShopBrandLogo(url: String?, name: String, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(CircleShape).background(AppColors.SurfaceMuted).border(0.5.dp, AppColors.DividerStrong, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null) RemoteImage(url, Modifier.fillMaxSize(), thumbnail = true, crossfadeMillis = 250)
        else Text(name.trim().take(1).uppercase(), style = AppTypography.Sub13SemiBold, color = AppColors.TextSub, maxLines = 1)
    }
}

/** 인증 배지(주황 원 + 흰 체크). */
@Composable
internal fun ShopVerifiedBadge(size: Dp = 14.dp) {
    val label = stringResource(R.string.shop_verified)
    Icon(painterResource(R.drawable.ic_shop_verified), label, tint = Color.Unspecified, modifier = Modifier.size(size))
}

/** 색 동그라미 — 흰·아이보리는 테두리, 멀티는 무지개. */
@Composable
internal fun ShopColorDot(code: String, size: Dp, modifier: Modifier = Modifier) {
    val sw = ShopColors.of(code)
    val base = modifier.size(size).clip(CircleShape)
    val filled = if (sw?.argb != null) base.background(Color(sw.argb))
    else base.background(Brush.sweepGradient(listOf(Color(0xFFE53935), Color(0xFFFDD835), Color(0xFF43A047), Color(0xFF1E63E9), Color(0xFF8E44AD), Color(0xFFE53935))))
    Box(if (ShopColors.needsBorder(code)) filled.border(1.dp, AppColors.ChipBorder, CircleShape) else filled)
}

/** 할인율(빨강) + 판매가(굵게). 할인 없으면 판매가만. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun ShopPriceLine(price: Int, salePrice: Int?, discountRate: Int, modifier: Modifier = Modifier, big: Boolean = false) {
    val rate = ShopRules.discountRate(price, salePrice, discountRate)
    val sale = salePrice?.takeIf { it in 0 until price } ?: price
    val style = if (big) AppTypography.Title18 else AppTypography.Body14SemiBold.copy(fontWeight = FontWeight.Bold)
    // 좁은 칸(3열)·큰 글자에서는 할인율 뒤 가격이 다음 줄로 내려간다(잘리지 않게).
    androidx.compose.foundation.layout.FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (rate > 0) Text(stringResource(R.string.shop_discount, rate), style = style, color = AppColors.Danger, maxLines = 1)
        Text(stringResource(R.string.shop_price_won, ShopRules.groupDigits(sale)), style = style, color = AppColors.TextHead, maxLines = 1)
    }
}

/** 4상태 공용 — 빈 화면(스크롤 칸 안, 당겨서 새로 고침 가능). */
@Composable
internal fun ShopEmpty(title: String, modifier: Modifier = Modifier, button: String? = null, onButton: (() -> Unit)? = null) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        EmptyView(title = title, buttonText = button, onButton = onButton)
    }
}

@Composable
internal fun ShopError(message: String?, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("shop.error")) {
        EmptyView(title = stringResource(R.string.shop_error), content = message, buttonText = stringResource(R.string.shop_retry), onButton = onRetry)
    }
}

/** 회색 줄 자리표시. */
@Composable
internal fun ShopBar(width: Dp, height: Dp = 12.dp, modifier: Modifier = Modifier) {
    Spacer(modifier.width(width).height(height).clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp)).background(AppColors.Placeholder))
}

@Composable
internal fun genderName(g: ShopGender): String = stringResource(
    when (g) { ShopGender.F -> R.string.shop_gender_f; ShopGender.M -> R.string.shop_gender_m; ShopGender.K -> R.string.shop_gender_k },
)

@Composable
internal fun sortName(s: ShopSort): String = stringResource(
    when (s) {
        ShopSort.RECOMMEND -> R.string.shop_sort_recommend
        ShopSort.POPULAR -> R.string.shop_sort_popular
        ShopSort.NEWEST -> R.string.shop_sort_newest
        ShopSort.PRICE_ASC -> R.string.shop_sort_price_asc
        ShopSort.PRICE_DESC -> R.string.shop_sort_price_desc
        ShopSort.DISCOUNT -> R.string.shop_sort_discount
    },
)

@Composable
internal fun colorName(code: String): String = stringResource(colorNameRes(code))

internal fun colorNameRes(code: String): Int = when (code) {
    "black" -> R.string.shop_color_black
    "gray" -> R.string.shop_color_gray
    "white" -> R.string.shop_color_white
    "ivory" -> R.string.shop_color_ivory
    "beige" -> R.string.shop_color_beige
    "pink" -> R.string.shop_color_pink
    "red" -> R.string.shop_color_red
    "orange" -> R.string.shop_color_orange
    "yellow" -> R.string.shop_color_yellow
    "green" -> R.string.shop_color_green
    "mint" -> R.string.shop_color_mint
    "skyblue" -> R.string.shop_color_skyblue
    "blue" -> R.string.shop_color_blue
    "navy" -> R.string.shop_color_navy
    "purple" -> R.string.shop_color_purple
    "brown" -> R.string.shop_color_brown
    "khaki" -> R.string.shop_color_khaki
    else -> R.string.shop_color_multi
}

/** 가격대 칩 문구 — "3만원 이하" · "3만~5만원" · "20만원 이상"(한국어 줄임) / 영어는 숫자 그대로. */
@Composable
internal fun priceLabel(min: Int?, max: Int?): String {
    val ko = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language == "ko"
    fun n(v: Int) = if (ko) ShopRules.manwon(v) else ShopRules.groupDigits(v)
    return when {
        min == null && max != null -> stringResource(R.string.shop_price_upto, n(max))
        min != null && max == null -> stringResource(R.string.shop_price_from, n(min))
        min != null && max != null -> stringResource(R.string.shop_price_between, n(min), n(max))
        else -> ""
    }
}

@Composable
internal fun shopScrapCount(n: Int): String = stringResource(R.string.shop_scrap_count, ShopRules.groupDigits(n))

@Composable
internal fun TextEllipsis(text: String, style: androidx.compose.ui.text.TextStyle, color: Color, maxLines: Int = 1, modifier: Modifier = Modifier) {
    Text(text, style = style, color = color, maxLines = maxLines, overflow = TextOverflow.Ellipsis, modifier = modifier)
}
