package com.muyeon.app.ui.shop

import com.muyeon.app.ui.common.fadeAlpha

import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.shop.benefit.ShopBenefitBanner
import com.muyeon.app.ui.shop.benefit.ShopBenefitBannerActions
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.shop.ShopBrandDetail
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

/** 위 바 가운데 이름이 서서히 나타나는 시간(영상 118~140초). */
internal const val BRAND_TITLE_FADE_MS = 150

/**
 * ★ 2026-12-06 브랜드 상세 — 4상태(받는 중 · 내용 · 오류; 상품이 없으면 탭 안에서 빈 화면).
 *   스크롤하면 헤더가 위로 접히고 탭 줄은 위 바 아래에 붙는다. 헤더 이름이 위 바 밑으로 사라지면 위 바 가운데 이름이 0.15초에 나타난다.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ShopBrandDetailScreen(actions: ShopActions, vm: ShopBrandDetailViewModel = koinViewModel()) {
    val ui by vm.state.collectAsStateWithLifecycle()
    val guard = rememberShopGuard()
    ShopResultEffect(actions.entry) { vm.applyChange(it) }
    // 관심이 바뀌면 앞 화면(브랜드 탭)에 알린다 — 돌아가면 그 줄만 바뀐다.
    LaunchedEffect(ui.change) { ui.change?.let(actions.sendResult) }
    val toast = shopToastData(ui.toast, onGoBrands = { guard(actions.openSavedBrands) }, onGoProducts = { guard(actions.openSavedProducts) })

    Box(Modifier.fillMaxSize().background(AppColors.Surface)) {
        when (val d = ui.detail) {
            ShopUiState.Loading -> ShopBrandDetailSkeleton(actions.back)
            is ShopUiState.Content -> ShopBrandDetailContent(d.data, ui, vm, actions, guard)
            ShopUiState.Empty -> ShopBrandDetailSkeleton(actions.back)
            is ShopUiState.Error -> Column(Modifier.fillMaxSize()) {
                ShopTopBar(onBack = actions.back)
                ShopError(d.message, onRetry = vm::load)
            }
        }
        MuyeonToastHost(toast, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
    val sheet by vm.filter.sheet.collectAsStateWithLifecycle()
    sheet?.let { sh ->
        ShopFilterSheet(
            draft = sh.draft,
            tab = sh.tab,
            options = ui.options,
            count = sh.count,
            tabs = ShopRules.BRAND_DETAIL_TABS,
            actions = remember(vm) {
                ShopFilterSheetActions(
                    onTab = vm::selectSheetTab,
                    onEdit = vm::editDraft,
                    onReset = vm::resetDraft,
                    onApply = { vm.applyDraft(vm.activeKey) },
                    onDismiss = vm::closeSheet,
                )
            },
        )
    }
    if (ui.sortOpen) ShopSortSheet(ui.query.sort, onSelect = { s -> vm.selectSort(s, vm.activeKey) }, onDismiss = { vm.setSortOpen(false) })
}

@Composable
private fun ShopBrandDetailSkeleton(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().testTag("shop.brand.loading")) {
        ShopTopBar(onBack = onBack)
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(AppColors.ImagePlaceholder))
            Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { ShopBar(120.dp, 16.dp); ShopBar(90.dp, 10.dp) }
        }
        Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)).background(AppColors.ImagePlaceholder))
        ShopProductGridSkeleton(columns = 3)
    }
}

@Composable
private fun ShopBrandDetailContent(d: ShopBrandDetail, ui: ShopBrandDetailUi, vm: ShopBrandDetailViewModel, actions: ShopActions, guard: (() -> Unit) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val benefitActions = remember(vm, actions) {
        ShopBenefitBannerActions(
            onCopied = vm::benefitCopied,
            onOpenCoupon = { u -> guard { actions.openUrl(u) } },
            onClaim = { if (!vm.claimBenefit()) actions.login() },
            onLogin = actions.login,
        )
    }
    val tabs = ui.tabs
    val pager = rememberPagerState { tabs.size }
    val pages by vm.lists.pages.collectAsStateWithLifecycle()
    val grids = remember { mutableStateMapOf<Int, LazyGridState>() }
    // ★ 12-06 내 브랜드면 [상품 관리](GET /shop/manage/brands 에 이 브랜드가 있을 때만).
    val manageAccess = org.koin.compose.koinInject<com.muyeon.app.ui.shop.manage.ShopManageAccess>()
    val manageBrands by manageAccess.brands.collectAsStateWithLifecycle()
    LaunchedEffect(manageAccess) { manageAccess.refresh() }

    // 접히는 헤더 — offset 은 0(다 펼침) ~ -headerH(다 접힘).
    var headerH by rememberSaveable { mutableIntStateOf(0) }
    var offset by rememberSaveable { mutableFloatStateOf(0f) }
    var nameBottom by remember { mutableFloatStateOf(0f) }
    val currentGrid by rememberUpdatedState(grids[pager.currentPage])
    val connection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f) { // 위로 밀기 — 헤더부터 접는다
                    val next = (offset + available.y).coerceAtLeast(-headerH.toFloat())
                    val c = next - offset
                    offset = next
                    return Offset(0f, c)
                }
                // 아래로 밀기 — 목록이 맨 위면 당겨서 새로 고침보다 헤더 펴기가 먼저.
                if (available.y > 0f && offset < 0f && currentGrid?.canScrollBackward != true) {
                    val next = (offset + available.y).coerceAtMost(0f)
                    val c = next - offset
                    offset = next
                    return Offset(0f, c)
                }
                return Offset.Zero
            }
        }
    }
    val titleOn = headerH > 0 && -offset >= nameBottom && nameBottom > 0f
    val titleAlpha by animateFloatAsState(if (titleOn) 1f else 0f, tween(BRAND_TITLE_FADE_MS), label = "brandTitle")

    Column(Modifier.fillMaxSize()) {
        ShopTopBar(
            onBack = actions.back,
            center = { TextEllipsis(d.row.name, AppTypography.Section16, AppColors.TextHead, modifier = Modifier.fadeAlpha(titleAlpha).testTag("shop.brand.barTitle")) },
            right = {
                ShopIconButton(stringResource(R.string.shop_brand_share), { shareBrand(context, d) }, tag = "shop.brand.shareTop") {
                    Icon(painterResource(R.drawable.ic_shop_share), null, tint = AppColors.TextHead, modifier = Modifier.size(22.dp))
                }
            },
        )
        CollapsingLayout(
            offset = offset,
            onHeaderHeight = { headerH = it },
            modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds().nestedScroll(connection),
            header = {
                BrandHeader(
                    d, ui.scrapBusy,
                    canManage = manageBrands.any { it.id == d.row.id },
                    onManage = { guard { actions.openManage(d.row.id) } },
                    onNameBottom = { nameBottom = it },
                    onScrap = { if (!vm.toggleBrandScrap()) actions.login() },
                    onShare = { shareBrand(context, d) },
                    onStyles = { guard { actions.openPath("/style?brand=" + android.net.Uri.encode(d.row.name)) } },
                    // ★ 12-07 자사몰은 상품 [판매처 가기] 처럼 앱 안 브라우저, 인스타그램은 밖으로 열어 앱이 있으면 인스타그램 앱으로.
                    onShopUrl = { u -> guard { actions.openMall(u, d.row.name) } },
                    onInstagram = { u -> guard { openExternal(context, u) } },
                    // ★ 2026-12-22 Brand Story 위 혜택 배너(혜택이 없으면 아무것도 그리지 않는다).
                    benefit = { ShopBenefitBanner(ui.benefitVariant, benefitActions) },
                )
            },
            tabs = {
                val labels = tabs.map {
                    when (it) {
                        ShopBrandTabKey.Home -> stringResource(R.string.shop_brand_home)
                        ShopBrandTabKey.All -> stringResource(R.string.shop_brand_all_tab)
                        is ShopBrandTabKey.Category -> it.name
                    }
                }
                ShopTextTabs(labels, pager.currentPage, onSelect = { i -> scope.launch { pager.animateScrollToPage(i) } }, tagPrefix = "shop.brandTab")
            },
            body = {
                HorizontalPager(pager, modifier = Modifier.fillMaxSize(), key = { tabs.getOrNull(it)?.toString() ?: "$it" }) { p ->
                    val key = tabs.getOrNull(p) ?: ShopBrandTabKey.Home
                    LaunchedEffect(key) { vm.ensure(key) }
                    val grid = rememberLazyGridState()
                    ScrollTopOnChange(ui.query, grid)
                    LaunchedEffect(grid) { grids[p] = grid }
                    val page = pages[key] ?: ShopProductPage()
                    Column(Modifier.fillMaxSize()) {
                        if (key != ShopBrandTabKey.Home) {
                            // 전체·카테고리 탭 — 필터 칩(브랜드 탭 없음) · 체크 줄 · 정렬. 조건은 두 탭이 같이 쓴다.
                            ShopFilterChipsBar(ui.query, onOpen = { t -> vm.openSheet(t, key) }, onReset = { vm.resetFilters(key) }, tabs = ShopRules.BRAND_DETAIL_TABS)
                            ShopCheckRow(ui.query.onSale, ui.query.inStock, sortName(ui.query.sort), { vm.toggleOnSale(key) }, { vm.toggleInStock(key) }, onSort = { vm.openSort(key) })
                        }
                        ShopProductGridPage(
                            page = page,
                            state = grid,
                            onRefresh = { vm.refresh(key) },
                            onRetry = { vm.retry(key) },
                            onLoadMore = { if (key != ShopBrandTabKey.Home) vm.loadMore(key) },
                            onOpen = { c -> guard { actions.openProductCard(c, "brand") } },
                            onScrap = { c -> if (!vm.toggleProductScrap(c)) actions.login() },
                            emptyTitle = stringResource(R.string.shop_empty_products),
                            columns = if (key == ShopBrandTabKey.Home) 3 else 2,
                            bottomPadding = 96.dp,
                            header = if (key == ShopBrandTabKey.Home) ({
                                item(span = { GridItemSpan(maxLineSpan) }, key = "homeTitle") {
                                    Text(stringResource(R.string.shop_brand_all_products), style = AppTypography.Body14SemiBold, color = AppColors.TextHead, modifier = Modifier.padding(bottom = 4.dp))
                                }
                            }) else null,
                        )
                    }
                }
            },
        )
    }
}

/** 헤더 · 탭 줄 · 본문을 세로로 — 본문 높이는 "탭 줄 아래 남은 칸"(헤더가 다 접혔을 때 화면을 꽉 채우게). */
@Composable
private fun CollapsingLayout(
    offset: Float,
    onHeaderHeight: (Int) -> Unit,
    modifier: Modifier,
    header: @Composable () -> Unit,
    tabs: @Composable () -> Unit,
    body: @Composable () -> Unit,
) {
    Layout(contents = listOf(header, tabs, body), modifier = modifier) { (h, t, b), c ->
        val loose = c.copy(minHeight = 0, maxHeight = Constraints.Infinity)
        val hp = h.first().measure(loose)
        val tp = t.first().measure(loose)
        val bodyH = (c.maxHeight - tp.height).coerceAtLeast(0)
        val bp = b.first().measure(c.copy(minHeight = bodyH, maxHeight = bodyH))
        onHeaderHeight(hp.height)
        layout(c.maxWidth, c.maxHeight) {
            val y = offset.toInt().coerceIn(-hp.height, 0)
            hp.place(0, y)
            tp.place(0, hp.height + y)
            bp.place(0, hp.height + tp.height + y)
        }
    }
}

@Composable
private fun BrandHeader(
    d: ShopBrandDetail, busy: Boolean, canManage: Boolean, onManage: () -> Unit, onNameBottom: (Float) -> Unit, onScrap: () -> Unit, onShare: () -> Unit, onStyles: () -> Unit,
    onShopUrl: (String) -> Unit, onInstagram: (String) -> Unit,
    benefit: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(AppColors.Surface).padding(bottom = 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            ShopBrandLogo(d.row.logoUrl, d.row.name, 56.dp)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.onGloballyPositioned { onNameBottom(it.positionInParent().y + it.size.height + 8f) },
                ) {
                    Text(d.row.name, style = AppTypography.Title20, color = AppColors.TextHead, modifier = Modifier.weight(1f, fill = false).testTag("shop.brand.name"))
                    if (d.row.verified) ShopVerifiedBadge(18.dp)
                }
                d.row.nameKo?.let { Text(it, style = AppTypography.Caption12.copy(fontWeight = FontWeight.Normal), color = AppColors.TextSub) }
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.shop_brand_scraps, ShopRules.groupDigits(d.row.scrapCount)), style = AppTypography.Caption12, color = AppColors.TextBody)
                    Text("  ·  ", style = AppTypography.Caption12, color = AppColors.TextHint)
                    Row(Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onStyles).padding(vertical = 4.dp).testTag("shop.brand.styles"), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.shop_brand_styles, ShopRules.groupDigits(d.styleCount)), style = AppTypography.Caption12, color = AppColors.TextBody)
                        Icon(painterResource(R.drawable.ic_web_arrow), null, tint = AppColors.TextHint, modifier = Modifier.size(10.dp).rotate(-90f))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val on = d.row.scrapped
            HeaderButton(
                text = stringResource(if (on) R.string.shop_brand_saved else R.string.shop_brand_save),
                icon = if (on) R.drawable.ic_shop_bookmark_filled else R.drawable.ic_shop_bookmark,
                filled = on, enabled = !busy, tag = "shop.brand.save", onClick = onScrap, modifier = Modifier.weight(1f),
            )
            HeaderButton(stringResource(R.string.shop_brand_share), R.drawable.ic_shop_share, filled = false, enabled = true, tag = "shop.brand.share", onClick = onShare, modifier = Modifier.weight(1f))
        }
        // ★ 12-07 [자사몰] [인스타그램] — [브랜드 공유] 와 같은 테두리 버튼(iOS 와 같이 아이콘 없이). 값이 없는 버튼은 숨기고, 둘 다 없으면 줄째 없다.
        val shopUrl = d.shopUrl
        val instagramUrl = d.instagramUrl
        if (shopUrl != null || instagramUrl != null) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (shopUrl != null) {
                    HeaderButton(stringResource(R.string.shop_brand_shop_url), null, filled = false, enabled = true, tag = "shop.brand.shopUrl", onClick = { onShopUrl(shopUrl) }, modifier = Modifier.weight(1f))
                }
                if (instagramUrl != null) {
                    HeaderButton(stringResource(R.string.shop_brand_instagram), null, filled = false, enabled = true, tag = "shop.brand.instagram", onClick = { onInstagram(instagramUrl) }, modifier = Modifier.weight(1f))
                }
            }
        }
        // ★ 12-06 내 브랜드(VERIFIED)면 [상품 관리] — 휴대폰으로 상품 등록 · 수정(iOS 와 같이 공유 줄 아래 연회색 버튼).
        if (canManage) {
            Row(
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp).fillMaxWidth().height(40.dp).clip(RoundedCornerShape(8.dp))
                    .background(AppColors.SurfaceMuted).clickable(onClick = onManage).testTag("shop.brand.manage"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_web_edit), null, tint = AppColors.TextHead, modifier = Modifier.size(16.dp))
                Text(stringResource(R.string.shop_manage_open), style = AppTypography.Body14SemiBold, color = AppColors.TextHead, modifier = Modifier.padding(start = 6.dp))
            }
        }
        benefit()
        if (d.bannerUrl != null || d.story != null) BrandStory(d)
    }
}

@Composable
private fun HeaderButton(text: String, icon: Int?, filled: Boolean, enabled: Boolean, tag: String, onClick: () -> Unit, modifier: Modifier) {
    Row(
        modifier.height(40.dp).clip(RoundedCornerShape(8.dp))
            .background(if (filled) AppColors.TextHead else AppColors.Surface)
            .border(1.dp, if (filled) AppColors.TextHead else AppColors.ChipBorder, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(tag),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val c = if (filled) AppColors.Surface else AppColors.TextHead
        if (icon != null) Icon(painterResource(icon), null, tint = c, modifier = Modifier.size(18.dp))
        Text(text, style = AppTypography.Sub13SemiBold, color = c, modifier = Modifier.padding(start = if (icon != null) 4.dp else 0.dp), maxLines = 1)
    }
}

/** Brand Story 배너 — 사진 위 어두운 막 + 제목 + 이야기(가운데). */
@Composable
private fun BrandStory(d: ShopBrandDetail) {
    Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)).background(AppColors.TextBody).testTag("shop.brand.story")) {
        d.bannerUrl?.let { RemoteImage(it, Modifier.fillMaxSize(), crossfadeMillis = 300) }
        Box(Modifier.fillMaxSize().background(AppColors.TextHead.copy(alpha = 0.45f)))
        Column(Modifier.align(Alignment.Center).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.shop_brand_story), style = AppTypography.Body14SemiBold.copy(fontWeight = FontWeight.Bold), color = AppColors.Surface)
            d.story?.let { TextEllipsis(it, AppTypography.Caption12.copy(fontWeight = FontWeight.Normal, textAlign = TextAlign.Center), AppColors.Surface, maxLines = 4) }
        }
    }
}

/** 브랜드 공유 — 안드로이드 공유 시트(이름 + 웹 주소, 앱이 있으면 앱 링크로 열린다). */
/** 밖 앱(인스타그램 앱 · 없으면 브라우저)으로 연다. 열 앱이 없어도 죽지 않게 runCatching. */
private fun openExternal(context: android.content.Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
}

private fun shareBrand(context: android.content.Context, d: ShopBrandDetail) {
    val url = "${com.muyeon.app.BuildConfig.API_BASE_URL}/style/shop/brand/${d.row.id}"
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "${d.row.name}\n$url")
    runCatching { context.startActivity(Intent.createChooser(send, null)) }
}
