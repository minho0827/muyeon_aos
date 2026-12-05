@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.muyeon.app.ui.shop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.shop.ShopFilterOptions
import com.muyeon.domain.model.shop.ShopGender
import com.muyeon.domain.model.shop.ShopQuery
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** 화면 높이의 약 72%(영상 45~69초). */
private const val SHEET_FRACTION = 0.72f

class ShopFilterSheetActions(
    val onTab: (ShopRules.FilterTab) -> Unit,
    val onEdit: ((ShopQuery) -> ShopQuery) -> Unit,
    val onReset: () -> Unit,
    val onApply: () -> Unit,
    val onDismiss: () -> Unit,
)

/**
 * ★ 2026-12-06 필터 시트 — 위 탭(성별/색상/브랜드/사이즈/가격대, 고른 개수 붙음) · 탭 내용(누르기·밀기) ·
 *   아래 선택 칩 줄 · [초기화] [N개 상품보기]. 시트는 앱 공용 [rememberMuyeonSheetState](끌어 닫기 기준 같음).
 *   칩은 누르는 즉시 검정으로 채워지고 아래 칩 줄에 붙는다. 버튼 숫자는 0.3초 뒤 서버 count — 세는 동안 버튼은 꺼진다.
 */
@Composable
fun ShopFilterSheet(
    draft: ShopQuery,
    tab: ShopRules.FilterTab,
    options: ShopFilterOptions?,
    count: ShopCountState,
    actions: ShopFilterSheetActions,
    /** 보일 탭 — 브랜드 상세는 [브랜드] 탭을 뺀다. */
    tabs: List<ShopRules.FilterTab> = ShopRules.FilterTab.entries,
    sheetState: SheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true),
) {
    val scope = rememberCoroutineScope()
    // 닫히는 애니메이션이 끝난 뒤 적용·닫기를 알린다(시트가 먼저 사라지고 목록이 바뀐다).
    fun closeThen(after: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { after() }
    }
    ModalBottomSheet(
        onDismissRequest = actions.onDismiss,
        sheetState = sheetState,
        containerColor = AppColors.Surface,
        scrimColor = AppColors.Scrim,
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(SHEET_FRACTION).testTag("shop.filterSheet")) {
            val tabIndex = tabs.indexOf(tab).coerceAtLeast(0)
            val pager = rememberPagerState(initialPage = tabIndex) { tabs.size }
            LaunchedEffect(tabIndex) { if (pager.currentPage != tabIndex) pager.animateScrollToPage(tabIndex) }
            LaunchedEffect(pager) { snapshotFlow { pager.currentPage }.distinctUntilChanged().collect { actions.onTab(tabs[it]) } }
            ShopTextTabs(
                labels = tabs.map { ShopRules.tabLabel(filterTabName(it), ShopRules.selectedCount(it, draft)) },
                selected = pager.currentPage,
                onSelect = { i -> scope.launch { pager.animateScrollToPage(i) } },
                tagPrefix = "shop.sheetTab",
            )
            HorizontalPager(pager, modifier = Modifier.weight(1f).fillMaxWidth(), key = { it }) { page ->
                when (tabs[page]) {
                    ShopRules.FilterTab.GENDER -> ShopFilterGender(draft, actions.onEdit)
                    ShopRules.FilterTab.COLOR -> ShopFilterColor(draft, options, actions.onEdit)
                    ShopRules.FilterTab.BRAND -> ShopFilterBrand(draft, options, actions.onEdit)
                    ShopRules.FilterTab.SIZE -> ShopFilterSize(draft, options, actions.onEdit)
                    ShopRules.FilterTab.PRICE -> ShopFilterPrice(draft, options, actions.onEdit)
                }
            }
            SelectedChipsRow(draft, options, actions.onEdit)
            ShopDivider()
            SheetButtons(count, onReset = actions.onReset, onApply = { closeThen(actions.onApply) })
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = AppTypography.Body14SemiBold, color = AppColors.TextHead, modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 12.dp))
}

/** 알약 칩(성별·사이즈·가격대) — 고르면 검정 채움. */
@Composable
private fun Pill(text: String, on: Boolean, tag: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(18.dp))
            .background(if (on) AppColors.ChipSelectedBg else AppColors.Surface)
            .border(1.dp, if (on) AppColors.ChipSelectedBg else AppColors.ChipBorder, RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { selected = on; role = Role.Checkbox }
            .testTag(tag)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = AppTypography.Sub13.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal), color = if (on) AppColors.Surface else if (enabled) AppColors.TextBody else AppColors.TextDisabled)
    }
}

@Composable
fun ShopFilterGender(q: ShopQuery, onEdit: ((ShopQuery) -> ShopQuery) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SectionLabel(stringResource(R.string.shop_filter_gender))
        FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ShopGender.entries.forEach { g ->
                Pill(genderName(g), g in q.genders, "shop.f.gender.${g.code}") { onEdit { it.copy(genders = ShopRules.toggle(it.genders, g)) } }
            }
        }
    }
}

/** 색 원 5열 + 이름. 고르면 바깥 검정 고리. */
@Composable
fun ShopFilterColor(q: ShopQuery, options: ShopFilterOptions?, onEdit: ((ShopQuery) -> ShopQuery) -> Unit) {
    val swatches = ShopColors.ordered(options?.colors.orEmpty())
    LazyVerticalGrid(
        columns = GridCells.Fixed(5),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(swatches, key = { it.code }) { sw ->
            val on = sw.code in q.colors
            val name = colorName(sw.code)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { onEdit { it.copy(colors = ShopRules.toggle(it.colors, sw.code)) } }
                    .semantics { selected = on; role = Role.Checkbox; contentDescription = name }
                    .testTag("shop.f.color.${sw.code}")
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).border(if (on) 2.dp else 0.dp, if (on) AppColors.TextHead else AppColors.Surface, CircleShape).padding(3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ShopColorDot(sw.code, 34.dp)
                    if (on) ShopCheckMark(if (sw.code in setOf("white", "ivory", "yellow", "beige", "mint", "skyblue", "pink")) AppColors.TextHead else AppColors.Surface, 18.dp)
                }
                Text(name, style = AppTypography.Caption12.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Normal), color = AppColors.TextBody, maxLines = 1, textAlign = TextAlign.Center)
            }
        }
    }
}

/** 검색 + 목록 + 네모 체크(이름순, 검색은 이 화면 안에서 거른다). */
@Composable
fun ShopFilterBrand(q: ShopQuery, options: ShopFilterOptions?, onEdit: ((ShopQuery) -> ShopQuery) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val all = options?.brands.orEmpty()
    val shown = remember(all, text) {
        val t = text.trim()
        all.filter { t.isEmpty() || it.name.contains(t, ignoreCase = true) || (it.nameKo?.contains(t) == true) }.sortedBy { it.name.lowercase() }
    }
    Column(Modifier.fillMaxSize()) {
        val hint = stringResource(R.string.shop_brand_search_hint)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).height(42.dp).clip(RoundedCornerShape(10.dp)).background(AppColors.SurfaceMuted).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Filled.Search, null, tint = AppColors.TextHint, modifier = Modifier.size(18.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (text.isEmpty()) Text(hint, style = AppTypography.Body14, color = AppColors.TextHint, maxLines = 1)
                BasicTextField(text, { text = it }, singleLine = true, textStyle = AppTypography.Body14.copy(color = AppColors.TextHead), cursorBrush = SolidColor(AppColors.TextHead),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint }.testTag("shop.f.brand.search"))
            }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(shown, key = { it.id }) { b ->
                val on = b.id in q.brands
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onEdit { it.copy(brands = ShopRules.toggle(it.brands, b.id)) } }
                        .semantics { selected = on; role = Role.Checkbox }
                        .testTag("shop.f.brand.${b.id}")
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        TextEllipsis(b.name, AppTypography.Body14.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium), AppColors.TextHead)
                        b.nameKo?.let { TextEllipsis(it, AppTypography.Caption12.copy(fontWeight = FontWeight.Normal), AppColors.TextHint) }
                    }
                    ShopCheckBox(on)
                }
            }
        }
    }
}

@Composable
fun ShopFilterSize(q: ShopQuery, options: ShopFilterOptions?, onEdit: ((ShopQuery) -> ShopQuery) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SectionLabel(stringResource(R.string.shop_filter_size))
        FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options?.sizes.orEmpty().forEach { s ->
                Pill(s, s in q.sizes, "shop.f.size.$s") { onEdit { it.copy(sizes = ShopRules.toggle(it.sizes, s)) } }
            }
        }
    }
}

/** 가격대 구간 칩 — 하나만 고른다(다시 누르면 풀림). */
@Composable
fun ShopFilterPrice(q: ShopQuery, options: ShopFilterOptions?, onEdit: ((ShopQuery) -> ShopQuery) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SectionLabel(stringResource(R.string.shop_filter_price))
        FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ShopRules.priceBuckets(options?.price).forEachIndexed { i, b ->
                val on = q.priceMin == b.min && q.priceMax == b.max && (b.min != null || b.max != null)
                Pill(priceLabel(b.min, b.max), on, "shop.f.price.$i") {
                    onEdit { if (on) it.copy(priceMin = null, priceMax = null) else it.copy(priceMin = b.min, priceMax = b.max) }
                }
            }
        }
    }
}

/** 아래 선택 칩 줄 — "XXS ×" 를 누르면 그 값만 빠진다. 고른 것이 없으면 줄을 그리지 않는다. */
@Composable
private fun SelectedChipsRow(q: ShopQuery, options: ShopFilterOptions?, onEdit: ((ShopQuery) -> ShopQuery) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val genderNames = ShopGender.entries.associateWith { genderName(it) }
    val brandNames = options?.brands.orEmpty().associate { it.id to it.name }
    val priceText = priceLabel(q.priceMin, q.priceMax)
    val chips = ShopRules.selectedChips(
        q,
        genderName = { genderNames[it].orEmpty() },
        colorName = { ctx.getString(colorNameRes(it)) },
        brandName = { brandNames[it] ?: "#$it" },
        priceLabel = { _, _ -> priceText },
        sizeOrder = options?.sizes.orEmpty(),
    )
    if (chips.isEmpty()) return
    LazyRow(
        Modifier.fillMaxWidth().testTag("shop.selectedChips"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(chips, key = { it.key }) { c ->
            val a11y = stringResource(R.string.shop_chip_remove_a11y, c.label)
            Row(
                Modifier.height(30.dp).clip(RoundedCornerShape(15.dp)).background(AppColors.SurfaceMuted)
                    .clickable { onEdit(c.remove) }
                    .semantics { contentDescription = a11y; role = Role.Button }
                    .testTag("shop.selected.${c.key}")
                    .padding(start = 12.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(c.label, style = AppTypography.Caption12, color = AppColors.TextHead, maxLines = 1)
                Icon(painterResource(R.drawable.ic_web_close), null, tint = AppColors.TextSub, modifier = Modifier.size(10.dp))
            }
        }
    }
}

/** [초기화] [N개 상품보기] — 세는 동안 버튼은 꺼지고 숫자는 직전 값을 흐리게 둔다. */
@Composable
private fun SheetButtons(count: ShopCountState, onReset: () -> Unit, onApply: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.width(96.dp).height(50.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onReset).testTag("shop.sheet.reset"),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_chat_retry), null, tint = AppColors.TextHead, modifier = Modifier.size(16.dp))
            Text(stringResource(R.string.shop_sheet_reset), style = AppTypography.Body14SemiBold, color = AppColors.TextHead, modifier = Modifier.padding(start = 4.dp))
        }
        val enabled = !count.loading && count.total != null
        val label = count.total?.let { stringResource(R.string.shop_sheet_show, ShopRules.groupDigits(it)) } ?: stringResource(R.string.shop_sheet_counting)
        Box(
            Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(8.dp))
                .background(if (enabled) AppColors.TextHead else AppColors.TextDisabled)
                .clickable(enabled = enabled, onClick = onApply)
                .semantics { role = Role.Button }
                .testTag("shop.sheet.apply"),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = AppTypography.Body15Medium.copy(fontWeight = FontWeight.Bold), color = AppColors.Surface, maxLines = 1)
        }
    }
}
