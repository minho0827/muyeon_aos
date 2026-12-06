package com.muyeon.app.ui.shop

import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import android.view.animation.OvershootInterpolator
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.shop.ShopBrandRow
import com.muyeon.domain.model.shop.ShopCategory
import com.muyeon.domain.model.shop.ShopCategoryHome
import com.muyeon.domain.model.shop.ShopProductCard

/** 다음 페이지가 올라올 때 — 0.3초 ease-out, 끝에서 살짝 넘쳤다 제자리(영상 9~36초). */
internal object ShopPageTimings {
    const val SLIDE_MS = 300
    private val overshoot = OvershootInterpolator(0.9f)
    val Easing: Easing = Easing { overshoot.getInterpolation(it) }
}

/** 페이지 안 동작. */
class ShopCategoryPageActions(
    val onSeeAll: (ShopCategory) -> Unit,
    val onChild: (parent: ShopCategory, child: ShopCategory) -> Unit,
    val onBrand: (ShopBrandRow) -> Unit,
    val onProduct: (ShopProductCard) -> Unit,
    val onScrap: (ShopProductCard) -> Unit,
    val onRetry: (ShopCategory) -> Unit,
    val onPrev: () -> Unit,
    val onNext: () -> Unit,
)

/**
 * ★ 2026-12-06 오른쪽 카테고리 페이지 묶음 — 고른 카테고리가 바뀌면 바꿔 그린다.
 *   레일 탭: 바로 바뀐다(애니메이션 없음). 끝에서 당기기: 지금 페이지는 바로 비우고 다음 페이지가 아래(이전은 위)에서 0.3초 올라온다.
 */
@Composable
fun ShopCategoryPages(
    ui: ShopBrowseUi,
    actions: ShopCategoryPageActions,
    modifier: Modifier = Modifier,
) {
    val cats = ui.categoryList
    AnimatedContent(
        targetState = ui.selected,
        transitionSpec = { pageTransition(ui.move) },
        modifier = modifier.fillMaxSize(),
        label = "shopCategoryPage",
    ) { index ->
        val cat = cats.getOrNull(index) ?: return@AnimatedContent
        ShopPullToNext(
            hasPrev = index > 0,
            hasNext = index < cats.lastIndex,
            onPrev = actions.onPrev,
            onNext = actions.onNext,
            modifier = Modifier.fillMaxSize(),
        ) {
            ShopCategoryPage(cat, ui.homeOf(cat.id), hasNext = index < cats.lastIndex, actions = actions)
        }
    }
}

private fun androidx.compose.animation.AnimatedContentTransitionScope<Int>.pageTransition(move: ShopPageMove): ContentTransform {
    val instant = fadeIn(snap()) togetherWith fadeOut(snap())
    if (move == ShopPageMove.NONE || initialState == targetState) return instant using SizeTransform(clip = true)
    val down = move == ShopPageMove.NEXT
    return (slideInVertically(tween(ShopPageTimings.SLIDE_MS, easing = ShopPageTimings.Easing)) { h -> if (down) h else -h } togetherWith fadeOut(snap()))
        .using(SizeTransform(clip = true))
}

/** 한 카테고리 페이지의 4상태 — 받는 중 · 내용 · 빈 화면 · 오류. */
@Composable
fun ShopCategoryPage(category: ShopCategory, state: ShopUiState<ShopCategoryHome>, hasNext: Boolean, actions: ShopCategoryPageActions) {
    when (state) {
        ShopUiState.Loading -> ShopCategoryPageSkeleton(category)
        is ShopUiState.Content -> ShopCategoryPageContent(category, state.data, hasNext, actions)
        ShopUiState.Empty -> ShopCategoryPageEmpty(category, hasNext, actions)
        is ShopUiState.Error -> ShopError(state.message, onRetry = { actions.onRetry(category) })
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShopCategoryPageContent(category: ShopCategory, home: ShopCategoryHome, hasNext: Boolean, actions: ShopCategoryPageActions) {
    val list = rememberLazyListState()
    // 끝 넘침(늘어남) 효과를 끈다 — 당겨 넘기기와 겹치지 않게.
    CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
        // 맨 아래 "다음으로 이동" 안내가 시스템 내비 막대에 가리지 않게.
        LazyColumn(state = list, contentPadding = androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues(), modifier = Modifier.fillMaxSize().testTag("shop.page.${category.id}")) {
            item(key = "title") { PageTitle(category) { actions.onSeeAll(category) } }
            if (home.children.isNotEmpty()) {
                item(key = "childrenTitle") { SectionTitle(stringResource(R.string.shop_section_category)) }
                gridRows("child", home.children, 3) { c -> ChildCell(c) { actions.onChild(category, c) } }
            }
            if (home.brands.isNotEmpty()) {
                item(key = "brandsTitle") { SectionTitle(stringResource(R.string.shop_section_brands)) }
                gridRows("brand", home.brands, 3) { b -> BrandCell(b) { actions.onBrand(b) } }
            }
            if (home.popular.isNotEmpty()) {
                item(key = "popularTitle") { SectionTitle(stringResource(R.string.shop_section_popular)) }
                gridRows("popular", home.popular, 3, rowGap = 16.dp) { p ->
                    ShopProductCard(p, onOpen = { actions.onProduct(p) }, onScrap = { actions.onScrap(p) }, compact = true)
                }
            }
            if (hasNext) item(key = "next") { ShopNextHint(Modifier.padding(top = 20.dp, bottom = 24.dp)) }
            else item(key = "end") { Spacer(Modifier.height(32.dp)) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShopCategoryPageEmpty(category: ShopCategory, hasNext: Boolean, actions: ShopCategoryPageActions) {
    CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
        LazyColumn(Modifier.fillMaxSize().testTag("shop.page.empty")) {
            item { PageTitle(category) { actions.onSeeAll(category) } }
            item { EmptyView(title = stringResource(R.string.shop_empty_products)) }
            if (hasNext) item { ShopNextHint(Modifier.padding(bottom = 24.dp)) }
        }
    }
}

/** 사진 받기 전 회색 자리표시(영상 5.8초 프레임) — 같은 배치. */
@Composable
private fun ShopCategoryPageSkeleton(category: ShopCategory) {
    Column(Modifier.fillMaxSize().testTag("shop.page.loading")) {
        PageTitle(category) {}
        SectionTitle(stringResource(R.string.shop_section_category))
        repeat(3) {
            Row(Modifier.fillMaxWidth().padding(horizontal = PagePad, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(CellGap)) {
                repeat(3) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(6.dp)).background(AppColors.ImagePlaceholder))
                        ShopBar(40.dp, 10.dp)
                    }
                }
            }
        }
    }
}

private val PagePad = 14.dp
private val CellGap = 8.dp

@Composable
private fun PageTitle(category: ShopCategory, onSeeAll: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = PagePad, end = 6.dp, top = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(category.name, style = AppTypography.Title20, color = AppColors.TextHead, modifier = Modifier.weight(1f), maxLines = 2)
        Row(
            Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onSeeAll).padding(horizontal = 8.dp, vertical = 8.dp).testTag("shop.seeAll"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.shop_see_all), style = AppTypography.Sub13, color = AppColors.TextSub, maxLines = 1)
            Icon(painterResource(R.drawable.ic_web_arrow), null, tint = AppColors.TextSub, modifier = Modifier.size(12.dp).rotate(-90f))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = AppTypography.Body14SemiBold, color = AppColors.TextHead, modifier = Modifier.padding(start = PagePad, end = PagePad, top = 18.dp, bottom = 10.dp))
}

/** 3열 줄 — LazyColumn 안에서 줄 단위로(긴 목록도 보이는 줄만 그린다). */
private fun <T> LazyListScope.gridRows(keyPrefix: String, items: List<T>, columns: Int, rowGap: androidx.compose.ui.unit.Dp = 14.dp, cell: @Composable (T) -> Unit) {
    val rows = items.chunked(columns)
    rows.forEachIndexed { r, row ->
        item(key = "$keyPrefix.$r") {
            Row(Modifier.fillMaxWidth().padding(start = PagePad, end = PagePad, bottom = rowGap), horizontalArrangement = Arrangement.spacedBy(CellGap)) {
                row.forEach { Box(Modifier.weight(1f)) { cell(it) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ChildCell(c: ShopCategory, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).testTag("shop.child.${c.id}"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(6.dp)).background(AppColors.ImagePlaceholder)) {
            RemoteImage(c.imageUrl, Modifier.fillMaxSize(), thumbnail = true, crossfadeMillis = 300, contentDescription = c.name)
        }
        Text(c.name, style = AppTypography.Caption12.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = AppColors.TextBody, maxLines = 2, textAlign = TextAlign.Center,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

@Composable
private fun BrandCell(b: ShopBrandRow, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).testTag("shop.brandCell.${b.id}"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BoxWithAspect { ShopBrandLogo(b.logoUrl, b.name, 64.dp) }
        Text(b.nameKo ?: b.name, style = AppTypography.Caption12.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = AppColors.TextBody, maxLines = 2, textAlign = TextAlign.Center,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

@Composable
private fun BoxWithAspect(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) { content() }
}
