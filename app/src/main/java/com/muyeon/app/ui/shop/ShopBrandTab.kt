package com.muyeon.app.ui.shop

import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.shop.ShopBrandLang
import com.muyeon.domain.model.shop.ShopBrandRow
import com.muyeon.domain.model.shop.ShopBrandTabKind
import kotlinx.coroutines.flow.distinctUntilChanged

/** 목록 위 고정 칸 수(칩 · 검색 · 색인 줄) — 브랜드 줄 i 는 LazyColumn 의 HEAD + i 번. */
private const val HEAD = 3
private val IndexBarHeight = 44.dp

class ShopBrandTabActions(
    val onTab: (ShopBrandTabKind) -> Unit,
    val onInput: (String) -> Unit,
    val onLetter: (String) -> Unit,
    val onSwapLang: () -> Unit,
    val onRefresh: () -> Unit,
    val onRetry: () -> Unit,
    val onVisible: (Int, Int) -> Unit,
    val onTopRow: (Int) -> Unit,
    val onOpen: (ShopBrandRow) -> Unit,
    val onScrap: (ShopBrandRow) -> Unit,
    val onLogin: () -> Unit,
)

/**
 * ★ 2026-12-06 브랜드 탭(영상 89~117초) — 원형 칩 3개 · 검색 칸은 스크롤하면 위로 접히고, 색인 줄은 위에 붙어 남는다.
 *   글자를 누르면 그 글자 첫 줄로 바로 간다(아직 안 받은 줄은 회색 자리표시 → 받으면 채움).
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ShopBrandTab(ui: ShopBrandTabUi, actions: ShopBrandTabActions, modifier: Modifier = Modifier, list: LazyListState = rememberLazyListState()) {
    val density = LocalDensity.current
    val barPx = with(density) { IndexBarHeight.roundToPx() }
    LaunchedEffect(ui.jump?.seq) {
        val j = ui.jump ?: return@LaunchedEffect
        // 색인 줄이 위에 붙어 있어 그 높이만큼 덜 올린다(첫 줄이 색인 줄 밑에 가리지 않게).
        list.scrollToItem(HEAD + j.index, -barPx)
    }
    LaunchedEffect(list) {
        snapshotFlow {
            val vis = list.layoutInfo.visibleItemsInfo
            // 붙어 있는 색인 줄(stickyHeader)도 보이는 칸에 끼므로, 맨 위 줄은 색인 줄 밑에 보이는 첫 브랜드 줄로 본다.
            val top = vis.firstOrNull { it.index >= HEAD && it.offset + it.size > barPx }?.index
            Triple(vis.firstOrNull()?.index ?: 0, vis.lastOrNull()?.index ?: 0, top)
        }.distinctUntilChanged().collect { (first, last, top) ->
            actions.onVisible((first - HEAD).coerceAtLeast(0), (last - HEAD).coerceAtLeast(0))
            // 목록 끝이라 고른 글자를 맨 위로 못 올리면, 누른 글자를 그대로 굵게 둔다.
            val pinned = list.firstVisibleItemIndex >= HEAD - 1
            if (top != null && pinned && list.canScrollForward) actions.onTopRow(top - HEAD)
            else if (!pinned) actions.onTopRow(0)
        }
    }
    PullToRefreshBox(isRefreshing = ui.refreshing, onRefresh = actions.onRefresh, modifier = modifier.fillMaxSize()) {
        LazyColumn(state = list, contentPadding = androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues(), modifier = Modifier.fillMaxSize().testTag("shop.brands")) {
            item(key = "chips") { ShopBrandHeaderChips(ui.tab, actions.onTab) }
            item(key = "search") { BrandSearchField(ui.input, actions.onInput) }
            stickyHeader(key = "index") {
                ShopIndexBar(ui.lang, ShopRules.indexKeys(ui.lang, ui.letters), ui.selectedLetter, actions.onLetter, actions.onSwapLang)
            }
            when (val s = ui.list) {
                ShopUiState.Loading -> brandSkeletonItems()
                is ShopUiState.Content -> brandRowItems(s.data, ui, actions)
                ShopUiState.Empty -> brandEmptyItem(ui, actions)
                is ShopUiState.Error -> brandErrorItem(s.message, actions.onRetry)
            }
        }
    }
}

private fun LazyListScope.brandSkeletonItems() {
    items(10, key = { "sk$it" }) { ShopBrandRowSkeleton() }
}

private fun LazyListScope.brandRowItems(total: Int, ui: ShopBrandTabUi, actions: ShopBrandTabActions) {
    items(total, key = { i -> ui.rows[i]?.let { "b${it.id}" } ?: "p$i" }) { i ->
        val row = ui.rows[i]
        if (row != null) ShopBrandRow(row, ui.lang, onOpen = { actions.onOpen(row) }, onScrap = { actions.onScrap(row) })
        else ShopBrandRowSkeleton()
    }
    item(key = "bottom") { Spacer(Modifier.height(32.dp)) }
}

private fun LazyListScope.brandEmptyItem(ui: ShopBrandTabUi, actions: ShopBrandTabActions) {
    item(key = "empty") {
        val saved = ui.tab == ShopBrandTabKind.SAVED
        EmptyView(
            title = stringResource(
                when {
                    ui.input.isNotBlank() -> R.string.shop_empty_brand_search // 검색 결과 없음
                    saved -> R.string.shop_empty_saved_brands
                    else -> R.string.shop_empty_brands
                },
            ),
            content = if (ui.loginNeeded) stringResource(R.string.shop_login_needed) else null,
            buttonText = if (ui.loginNeeded) stringResource(R.string.shop_login) else null,
            onButton = if (ui.loginNeeded) actions.onLogin else null,
            modifier = Modifier.testTag("shop.brands.empty"),
        )
    }
}

private fun LazyListScope.brandErrorItem(message: String, onRetry: () -> Unit) {
    item(key = "error") {
        EmptyView(title = stringResource(R.string.shop_error), content = message, buttonText = stringResource(R.string.shop_retry), onButton = onRetry)
    }
}

/** 원형 칩 3개 — ALL 전체 브랜드 / 관심 브랜드 / 입점 브랜드. 누르기로 바꾼다(가로 밀기는 위 카테고리|브랜드 페이저가 쓴다). */
@Composable
fun ShopBrandHeaderChips(selected: ShopBrandTabKind, onSelect: (ShopBrandTabKind) -> Unit) {
    Row(Modifier.fillMaxWidth().background(AppColors.Surface).padding(top = 14.dp, bottom = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        ShopBrandTabKind.entries.forEach { k ->
            val on = k == selected
            val label = stringResource(
                when (k) { ShopBrandTabKind.ALL -> R.string.shop_brand_chip_all; ShopBrandTabKind.SAVED -> R.string.shop_brand_chip_saved; ShopBrandTabKind.PARTNER -> R.string.shop_brand_chip_partner },
            )
            Column(
                Modifier.width(96.dp).clip(RoundedCornerShape(8.dp)).clickable { onSelect(k) }
                    .semantics { this.selected = on; role = Role.Tab; contentDescription = label }
                    .testTag("shop.brandChip.${k.code}")
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(AppColors.Surface)
                        .border(if (on) 1.6.dp else 1.dp, if (on) AppColors.TextHead else AppColors.ChipBorder, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    val tint = if (on) AppColors.TextHead else AppColors.TextSub
                    when (k) {
                        ShopBrandTabKind.ALL -> Text(stringResource(R.string.shop_brand_all_badge), style = AppTypography.Body14SemiBold.copy(fontWeight = FontWeight.Bold), color = tint)
                        ShopBrandTabKind.SAVED -> Icon(painterResource(R.drawable.ic_shop_saved_chip), null, tint = tint, modifier = Modifier.size(24.dp))
                        ShopBrandTabKind.PARTNER -> Icon(painterResource(R.drawable.ic_shop_partner_chip), null, tint = tint, modifier = Modifier.size(24.dp))
                    }
                }
                Text(label, style = AppTypography.Caption12.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium), color = if (on) AppColors.TextHead else AppColors.TextSub, maxLines = 1)
            }
        }
    }
}

@Composable
private fun BrandSearchField(value: String, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    val hint = stringResource(R.string.shop_brand_search_hint)
    Row(
        Modifier.fillMaxWidth().background(AppColors.Surface).padding(horizontal = 16.dp, vertical = 8.dp)
            .height(44.dp).clip(RoundedCornerShape(10.dp)).background(AppColors.SurfaceMuted).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Filled.Search, null, tint = AppColors.TextHint, modifier = Modifier.size(20.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text(hint, style = AppTypography.Body14, color = AppColors.TextHint, maxLines = 1)
            BasicTextField(
                value = value, onValueChange = onChange, singleLine = true,
                textStyle = AppTypography.Body14.copy(color = AppColors.TextHead),
                cursorBrush = SolidColor(AppColors.TextHead),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint }.testTag("shop.brandSearch"),
            )
        }
        if (value.isNotEmpty()) {
            Box(Modifier.size(28.dp).clip(CircleShape).clickable { onChange("") }, contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_web_close), null, tint = AppColors.TextSub, modifier = Modifier.size(14.dp))
            }
        }
    }
}

/** 색인 줄 — 글자들(가로 스크롤) + 오른쪽 "영문명 ⇄"/"한글명 ⇄". 고른 글자는 굵게, 없는 글자는 흐리게. */
@Composable
fun ShopIndexBar(lang: ShopBrandLang, keys: List<ShopRules.IndexKey>, selected: String?, onLetter: (String) -> Unit, onSwap: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(AppColors.Surface)) {
        Row(Modifier.fillMaxWidth().height(IndexBarHeight - 1.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                keys.forEach { k ->
                    val on = k.letter == selected
                    Box(
                        Modifier.heightIn(min = 40.dp).width(26.dp).clickable(enabled = k.enabled) { onLetter(k.letter) }
                            .semantics { this.selected = on }
                            .testTag("shop.index.${k.letter}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            k.letter,
                            style = AppTypography.Sub13.copy(fontWeight = if (on) FontWeight.ExtraBold else FontWeight.Normal),
                            color = when { on -> AppColors.TextHead; k.enabled -> AppColors.TextSub; else -> AppColors.TextDisabled },
                            maxLines = 1,
                        )
                    }
                }
            }
            Row(
                Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onSwap).padding(horizontal = 10.dp, vertical = 8.dp).testTag("shop.index.swap"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(stringResource(if (lang == ShopBrandLang.EN) R.string.shop_index_en else R.string.shop_index_ko), style = AppTypography.Caption12, color = AppColors.TextBody, maxLines = 1)
                Icon(painterResource(R.drawable.ic_shop_lang_swap), stringResource(R.string.shop_index_swap_a11y), tint = AppColors.TextBody, modifier = Modifier.size(14.dp).rotate(90f))
            }
        }
        ShopDivider()
    }
}

/** 브랜드 줄 — 로고 원 · 이름 > (+인증) · "한글명 · 관심 n" · 북마크. */
@Composable
fun ShopBrandRow(row: ShopBrandRow, lang: ShopBrandLang, onOpen: () -> Unit, onScrap: () -> Unit, showCount: Boolean = true) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp).testTag("shop.brandRow.${row.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShopBrandLogo(row.logoUrl, row.name, 40.dp)
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                val title = if (lang == ShopBrandLang.KO) row.nameKo ?: row.name else row.name
                TextEllipsis(title, AppTypography.Body14SemiBold.copy(fontWeight = FontWeight.Bold), AppColors.TextHead, modifier = Modifier.weight(1f, fill = false))
                if (row.verified) ShopVerifiedBadge(14.dp)
                Icon(painterResource(R.drawable.ic_web_arrow), null, tint = AppColors.TextHint, modifier = Modifier.size(11.dp).rotate(-90f))
            }
            val other = if (lang == ShopBrandLang.KO) row.name.takeIf { row.nameKo != null } else row.nameKo
            val count = ShopRules.groupDigits(row.scrapCount)
            // ★ 2026-12-07 찜/관심 화면은 관심 수를 모른다 — 다른 이름만(없으면 줄 없음).
            val sub = when {
                showCount && other != null -> stringResource(R.string.shop_brand_sub, other, count)
                showCount -> stringResource(R.string.shop_brand_sub_count, count)
                else -> other
            }
            if (sub != null) TextEllipsis(
                sub,
                AppTypography.Caption12.copy(fontWeight = FontWeight.Normal), AppColors.TextHint,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        ShopBookmark(row.scrapped, onScrap)
    }
}

@Composable
fun ShopBrandRowSkeleton() {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).testTag("shop.brandRow.loading"), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(AppColors.ImagePlaceholder))
        Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ShopBar(120.dp, 12.dp)
            ShopBar(80.dp, 10.dp)
        }
    }
}
