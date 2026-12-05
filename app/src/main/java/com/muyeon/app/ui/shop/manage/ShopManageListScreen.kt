package com.muyeon.app.ui.shop.manage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonBottomButton
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.shop.ShopEmpty
import com.muyeon.app.ui.shop.ShopError
import com.muyeon.app.ui.shop.ShopPriceLine
import com.muyeon.app.ui.shop.ShopSheet
import com.muyeon.app.ui.shop.ShopSheetMotion
import com.muyeon.app.ui.shop.ShopTextTabs
import com.muyeon.app.ui.shop.ShopTopBar
import com.muyeon.app.ui.shop.rememberShopGuard
import com.muyeon.app.ui.shop.rememberShopSheetMotionState
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.shop.ShopManageRow
import com.muyeon.domain.model.shop.ShopManageStatus
import org.koin.androidx.compose.koinViewModel

/** 상태 탭 순서 — 전체 · 판매 중 · 품절 · 숨김. */
private val STATUS_TABS: List<ShopManageStatus?> = listOf(null, ShopManageStatus.ON_SALE, ShopManageStatus.SOLD_OUT, ShopManageStatus.HIDDEN)

@Composable
internal fun statusName(s: ShopManageStatus?): String = stringResource(
    when (s) {
        null -> R.string.shop_manage_status_all
        ShopManageStatus.ON_SALE -> R.string.shop_manage_status_on_sale
        ShopManageStatus.SOLD_OUT -> R.string.shop_manage_status_sold_out
        ShopManageStatus.HIDDEN -> R.string.shop_manage_status_hidden
    },
)

/**
 * ★ 2026-12-06 내 브랜드 상품 관리 목록(iOS ShopManageListScreen 과 같은 이름·구성).
 *   위: 브랜드 칩(둘 이상일 때) · 검색 · 상태 탭 / 줄: 사진 · 이름 · 카테고리 · 가격 · 상태 칩(눌러 바꾸기) / 아래 고정 [상품 등록].
 */
@Composable
fun ShopManageListScreen(actions: ShopManageActions, vm: ShopManageListViewModel = koinViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val guard = rememberShopGuard()
    ShopManageResultEffect(actions.entry) { vm.applyResult(it) }
    val msg = s.message?.let { m -> MuyeonToastData(m.seq, m.text ?: stringResource(m.res ?: R.string.shop_manage_status_changed)) }

    Box(Modifier.fillMaxSize().background(AppColors.Surface)) {
        Column(Modifier.fillMaxSize()) {
            ShopTopBar(onBack = actions.back, center = { Text(stringResource(R.string.shop_manage_title), style = AppTypography.Section16, color = AppColors.TextHead, maxLines = 1) })
            when {
                s.brandsLoading -> Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { CircularProgressIndicator(color = AppColors.Primary, modifier = Modifier.size(28.dp)) }
                s.brands.isEmpty() && s.error != null -> ShopError(s.error, onRetry = vm::loadBrands, modifier = Modifier.weight(1f))
                s.noBrand -> ShopEmpty(stringResource(R.string.shop_manage_no_brand), Modifier.weight(1f).testTag("shop.manage.noBrand"))
                else -> {
                    if (s.brands.size > 1) BrandChips(s, vm::selectBrand)
                    SearchBox(s.query, vm::setQuery)
                    ShopTextTabs(STATUS_TABS.map { statusName(it) }, STATUS_TABS.indexOf(s.status), onSelect = { vm.selectStatus(STATUS_TABS[it]) }, tagPrefix = "shop.manage.tab")
                    Box(Modifier.weight(1f).fillMaxWidth()) { ListBody(s, vm, onOpen = { r -> guard { actions.openEdit(r.brandId.takeIf { it > 0 } ?: s.brandId!!, r.id) } }) }
                    MuyeonBottomButton(stringResource(R.string.shop_manage_add), "shop.manage.add", enabled = s.brandId != null) {
                        guard { s.brandId?.let { actions.openEdit(it, null) } }
                    }
                }
            }
        }
        // 아래 고정 [상품 등록](52 + 위아래 12) 위에 띄운다.
        MuyeonToastHost(msg, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 76.dp))
    }
    s.statusSheet?.let { row -> StatusSheet(row, onPick = { vm.changeStatus(row, it) }, onDismiss = { vm.openStatusSheet(null) }) }
}

@Composable
private fun BrandChips(s: ShopManageListState, onPick: (Long) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(s.brands, key = { it.id }) { b ->
            val on = b.id == s.brandId
            Box(
                Modifier.height(34.dp).clip(CircleShape)
                    .background(if (on) AppColors.ChipSelectedBg else AppColors.Surface)
                    .border(1.dp, if (on) AppColors.ChipSelectedBg else AppColors.ChipBorder, CircleShape)
                    .clickable { onPick(b.id) }
                    .semantics { selected = on; role = Role.Tab }
                    .testTag("shop.manage.brand.${b.id}")
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(b.name, style = if (on) AppTypography.Chip14Selected else AppTypography.Chip14, color = if (on) AppColors.Surface else AppColors.ChipText, maxLines = 1)
            }
        }
    }
}

@Composable
private fun SearchBox(q: String, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    val hint = stringResource(R.string.shop_manage_search_hint)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).height(42.dp).clip(RoundedCornerShape(10.dp)).background(AppColors.SurfaceMuted).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Filled.Search, null, tint = AppColors.TextHint, modifier = Modifier.size(18.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (q.isEmpty()) Text(hint, style = AppTypography.Body14, color = AppColors.TextHint, maxLines = 1)
            BasicTextField(
                q, { onChange(it.take(120)) }, singleLine = true, textStyle = AppTypography.Body14.copy(color = AppColors.TextHead), cursorBrush = SolidColor(AppColors.TextHead),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint }.testTag("shop.manage.search"),
            )
        }
        if (q.isNotEmpty()) Icon(Icons.Rounded.Close, stringResource(R.string.common_close), tint = AppColors.TextHint, modifier = Modifier.size(18.dp).clickable { onChange("") })
    }
}

@Composable
private fun ListBody(s: ShopManageListState, vm: ShopManageListViewModel, onOpen: (ShopManageRow) -> Unit) {
    val list = rememberLazyListState()
    val nearEnd by remember { derivedStateOf { list.layoutInfo.visibleItemsInfo.lastOrNull()?.index?.let { it >= list.layoutInfo.totalItemsCount - 4 } == true } }
    LaunchedEffect(nearEnd, s.nextCursor) { if (nearEnd) vm.loadMore() }
    when {
        s.loading && s.rows.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = AppColors.Primary, modifier = Modifier.size(28.dp)) }
        s.error != null && s.rows.isEmpty() -> ShopError(s.error, onRetry = vm::reload)
        s.rows.isEmpty() -> ShopEmpty(stringResource(if (s.query.isBlank()) R.string.shop_manage_empty else R.string.shop_manage_empty_search), Modifier.testTag("shop.manage.empty"))
        else -> LazyColumn(Modifier.fillMaxSize().testTag("shop.manage.list"), state = list, contentPadding = PaddingValues(bottom = 16.dp)) {
            item(key = "total") {
                Text(stringResource(R.string.shop_manage_total, s.total), style = AppTypography.Sub13, color = AppColors.TextSub, modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp))
            }
            items(s.rows, key = { it.id }) { r ->
                ManageRow(r, busy = r.id in s.busyIds, onOpen = { onOpen(r) }, onStatus = { vm.openStatusSheet(r) })
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = AppColors.Divider)
            }
            if (s.loadingMore) item(key = "more") { Box(Modifier.fillMaxWidth().padding(16.dp), Alignment.Center) { CircularProgressIndicator(color = AppColors.Primary, modifier = Modifier.size(22.dp)) } }
        }
    }
}

@Composable
private fun ManageRow(r: ShopManageRow, busy: Boolean, onOpen: () -> Unit, onStatus: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen).testTag("shop.manage.row.${r.id}").padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(72.dp).clip(RoundedCornerShape(6.dp)).background(AppColors.ImagePlaceholder)) {
            RemoteImage(r.thumbnailUrl, Modifier.fillMaxSize(), thumbnail = true)
            if (r.status != ShopManageStatus.ON_SALE) Box(Modifier.fillMaxSize().background(AppColors.Surface.copy(alpha = 0.45f)))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val path = listOfNotNull(r.parentCategoryName, r.categoryName).joinToString(" > ")
            if (path.isNotEmpty()) Text(path, style = AppTypography.Caption12.copy(fontWeight = FontWeight.Normal), color = AppColors.TextHint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(r.name, style = AppTypography.Body14, color = AppColors.TextHead, maxLines = 2, overflow = TextOverflow.Ellipsis)
            ShopPriceLine(r.price, r.salePrice, 0)
        }
        StatusChip(r.status, busy, onStatus, Modifier.testTag("shop.manage.status.${r.id}"))
    }
}

@Composable
private fun StatusChip(s: ShopManageStatus, busy: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val on = s == ShopManageStatus.ON_SALE
    Box(
        modifier.heightIn(min = 32.dp).clip(CircleShape)
            .border(1.dp, if (on) AppColors.TextHead else AppColors.ChipBorder, CircleShape)
            .clickable(enabled = !busy, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (busy) CircularProgressIndicator(color = AppColors.TextHead, strokeWidth = 1.5.dp, modifier = Modifier.size(14.dp))
        else Row(verticalAlignment = Alignment.CenterVertically) {
            Text(statusName(s), style = AppTypography.Sub13SemiBold, color = if (on) AppColors.TextHead else AppColors.TextSub, maxLines = 1)
            Icon(painterResource(R.drawable.ic_web_arrow), null, tint = AppColors.TextHint, modifier = Modifier.padding(start = 2.dp).size(10.dp))
        }
    }
}

/** 상태 바꾸기 — 정렬 시트와 같은 움직임(0.35초). */
@Composable
private fun StatusSheet(row: ShopManageRow, onPick: (ShopManageStatus) -> Unit, onDismiss: () -> Unit) {
    val state = rememberShopSheetMotionState()
    ShopSheet(state, onDismiss = onDismiss, open = ShopSheetMotion.SORT_OPEN, scrimMs = ShopSheetMotion.SORT_SCRIM_MS) {
        Column(Modifier.fillMaxWidth().testTag("shop.manage.statusSheet")) {
            Text(stringResource(R.string.shop_manage_change_status), style = AppTypography.Section16, color = AppColors.TextHead, modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
            ShopManageStatus.entries.forEach { st ->
                val on = st == row.status
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        .clickable { state.hide { onPick(st) } }
                        .semantics { selected = on; role = Role.RadioButton }
                        .testTag("shop.manage.setStatus.${st.code}")
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(statusName(st), style = AppTypography.Body15.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Normal), color = AppColors.TextHead, modifier = Modifier.weight(1f))
                    if (on) Icon(Icons.Rounded.Check, null, tint = AppColors.TextHead, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
