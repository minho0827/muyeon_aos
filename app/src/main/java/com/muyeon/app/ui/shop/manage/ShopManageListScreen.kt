package com.muyeon.app.ui.shop.manage

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.shop.ShopEmpty
import com.muyeon.app.ui.shop.ShopError
import com.muyeon.app.ui.shop.ShopRules
import com.muyeon.app.ui.shop.ShopSheet
import com.muyeon.app.ui.shop.ShopSheetMotion
import com.muyeon.app.ui.shop.ShopTopBar
import com.muyeon.app.ui.shop.rememberShopGuard
import com.muyeon.app.ui.shop.rememberShopSheetMotionState
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.shop.ShopManageRow
import com.muyeon.domain.model.shop.ShopManageStatus
import org.koin.androidx.compose.koinViewModel
import kotlin.math.abs

/**
 * ★ 2026-12-06 내 브랜드 상품 관리 목록(iOS ShopManageListScreen 과 같은 구성).
 *   브랜드 칩(여러 개일 때만, 맨 앞 '전체') · 상태 탭(판매중 · 품절 · 숨김, 누르기와 좌우 밀기) · 검색 ·
 *   상품 줄(사진 64 · 이름 2줄 · 카테고리 · 가격 · [⋯] 상태 바꾸기) · 오른쪽 아래 [상품 등록] · 당겨서 새로 고침.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopManageListScreen(actions: ShopManageActions, vm: ShopManageListViewModel = koinViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val guard = rememberShopGuard()
    ShopManageResultEffect(actions.entry) { vm.applyResult(it) }
    ShopBrandProfileResultEffect(actions.entry) { vm.applyBrandProfileChanged(it) }
    // 다른 화면에서 돌아오면 화면이 새로 그려져 마지막 알림이 다시 뜬다 — 들어올 때 이미 띄운 알림(seq)은 다시 띄우지 않는다.
    var seenSeq by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableLongStateOf(s.message?.seq ?: 0L) }
    val seenAtEntry = remember { seenSeq }
    LaunchedEffect(s.message?.seq) { s.message?.let { seenSeq = it.seq } }
    val msg = s.message?.takeIf { it.seq != seenAtEntry }?.let { m ->
        val text = m.text ?: if (m.argRes != null) stringResource(m.res!!, stringResource(m.argRes)) else stringResource(m.res ?: R.string.shop_manage_saved)
        MuyeonToastData(m.seq, text)
    }

    Box(Modifier.fillMaxSize().background(AppColors.Surface)) {
        Column(Modifier.fillMaxSize()) {
            ShopTopBar(onBack = actions.back, center = { Text(stringResource(R.string.shop_manage_title), style = AppTypography.Section16.copy(fontSize = 17.sp), color = AppColors.TextHead, maxLines = 1) })
            if (s.brands.size > 1) BrandChips(s, vm::selectBrand)
            StatusTabs(s.status, vm::selectStatus)
            // 검색 칸 + [내 브랜드 정보](브랜드가 있을 때만 — 상태 칩과 같은 둥근 칩).
            Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShopManageSearchField(s.query, stringResource(R.string.shop_manage_search_hint), "shop.manage.search", vm::setQuery, Modifier.weight(1f))
                if (s.brands.isNotEmpty()) ShopManagePill(stringResource(R.string.shop_brand_profile_menu), on = false, tag = "shop.manage.brandProfile") {
                    vm.brandForProfile()?.let { id -> guard { actions.openBrandProfile(id) } }
                }
            }
            // 상태 탭 좌우 밀기 — 화면 왼쪽 끝(뒤로 가기 손짓 자리)에서 시작한 손짓은 무시.
            val status by rememberUpdatedState(s.status)
            val density = LocalDensity.current
            Box(
                Modifier.weight(1f).fillMaxWidth().pointerInput(Unit) {
                    var startX = 0f
                    var dx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { startX = it.x; dx = 0f },
                        onHorizontalDrag = { _, d -> dx += d },
                        onDragEnd = {
                            if (startX > with(density) { 32.dp.toPx() } && abs(dx) > with(density) { 80.dp.toPx() }) {
                                val all = ShopManageStatus.entries
                                val j = all.indexOf(status) + if (dx < 0) 1 else -1
                                if (j in all.indices) vm.selectStatus(all[j])
                            }
                        },
                    )
                },
            ) {
                when {
                    !s.brandsLoading && s.brands.isEmpty() && s.error != null -> ShopError(s.error, onRetry = vm::loadBrands)
                    s.noBrand -> ShopEmpty(stringResource(R.string.shop_manage_forbidden), Modifier.testTag("shop.manage.noBrand"))
                    s.brandsLoading || (s.loading && s.rows.isEmpty()) -> ShopManageListSkeleton()
                    s.error != null && s.rows.isEmpty() -> ShopError(s.error, onRetry = { vm.reload() })
                    else -> PullToRefreshBox(isRefreshing = s.refreshing, onRefresh = { vm.reload(pull = true) }, modifier = Modifier.fillMaxSize()) {
                        if (s.rows.isEmpty()) ShopEmpty(stringResource(if (s.query.isBlank()) R.string.shop_manage_empty else R.string.shop_manage_empty_search), Modifier.testTag("shop.manage.empty"))
                        else ListBody(s, vm, onOpen = { r -> guard { actions.openEdit(r.brandId.takeIf { it > 0 } ?: s.brandId, r.id) } })
                    }
                }
            }
        }
        if (s.brands.isNotEmpty()) AddButton(Modifier.align(Alignment.BottomEnd)) { guard { actions.openEdit(s.brandId, null) } }
        MuyeonToastHost(msg, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 80.dp))
    }
    s.statusSheet?.let { row -> StatusSheet(row, onPick = { vm.changeStatus(row, it) }, onDismiss = { vm.openStatusSheet(null) }) }
}

@Composable
private fun BrandChips(s: ShopManageListState, onPick: (Long?) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "all") { ShopManagePill(stringResource(R.string.common_all), s.brandId == null, "shop.manage.brand.all") { onPick(null) } }
        items(s.brands, key = { it.id }) { b -> ShopManagePill(b.name, b.id == s.brandId, "shop.manage.brand.${b.id}") { onPick(b.id) } }
    }
}

/** 판매중 · 품절 · 숨김 — 같은 폭, 고른 탭은 굵게 + 아래 2dp 선. */
@Composable
private fun StatusTabs(selected: ShopManageStatus, onSelect: (ShopManageStatus) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            ShopManageStatus.entries.forEach { st ->
                val on = st == selected
                Column(
                    Modifier.weight(1f).height(44.dp).clickable { onSelect(st) }
                        .semantics { this.selected = on; role = Role.Tab }.testTag("shop.manage.tab.${st.code}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.weight(1f))
                    Text(statusName(st), style = AppTypography.Body15.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Normal), color = if (on) AppColors.TextHead else AppColors.TextSub, modifier = Modifier.padding(bottom = 10.dp))
                    Box(Modifier.fillMaxWidth().height(2.dp).background(if (on) AppColors.TextHead else Color.Transparent))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(AppColors.Divider))
    }
}

@Composable
private fun ListBody(s: ShopManageListState, vm: ShopManageListViewModel, onOpen: (ShopManageRow) -> Unit) {
    val list = rememberLazyListState()
    val nearEnd by remember { derivedStateOf { list.layoutInfo.visibleItemsInfo.lastOrNull()?.index?.let { it >= list.layoutInfo.totalItemsCount - 4 } == true } }
    LaunchedEffect(nearEnd, s.nextCursor) { if (nearEnd) vm.loadMore() }
    // 새로 등록하거나 고친 상품은 맨 위에 붙는다 — 목록이 위쪽이면 맨 위로 맞춘다(목록은 보던 줄을 붙잡고 있어서 새 줄이 위로 숨는다).
    LaunchedEffect(s.rows.firstOrNull()?.id) { if (list.firstVisibleItemIndex <= 1) list.scrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize().testTag("shop.manage.rows"), state = list, contentPadding = PaddingValues(bottom = 100.dp)) {
        items(s.rows, key = { it.id }) { r ->
            ManageRow(r, busy = r.id in s.busyIds, onOpen = { onOpen(r) }, onMore = { vm.openStatusSheet(r) })
            Box(Modifier.padding(start = 92.dp).fillMaxWidth().height(1.dp).background(AppColors.Divider))
        }
        if (s.loadingMore) item(key = "more") { Box(Modifier.fillMaxWidth().padding(16.dp), Alignment.Center) { CircularProgressIndicator(color = AppColors.TextHint, strokeWidth = 2.dp, modifier = Modifier.size(22.dp)) } }
    }
}

/** 관리 목록 한 줄 — 사진 64 · 이름 2줄 · 카테고리 · 가격(할인율) · 오른쪽 [⋯]. 숨김은 사진을 흐리게. */
@Composable
private fun ManageRow(r: ShopManageRow, busy: Boolean, onOpen: () -> Unit, onMore: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen).testTag("shop.manage.row.${r.id}").padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(6.dp)).background(AppColors.ImagePlaceholder).fadeAlpha(if (r.status == ShopManageStatus.HIDDEN) 0.5f else 1f)) {
            RemoteImage(r.thumbnailUrl, Modifier.fillMaxSize(), thumbnail = true, crossfadeMillis = 250)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(r.name, style = AppTypography.Body14SemiBold, color = AppColors.TextHead, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("shop.manage.row.name.${r.id}"))
            Text(listOfNotNull(r.parentCategoryName, r.categoryName).joinToString(" > "), style = AppTypography.Caption12, color = AppColors.TextHint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            // 운영자가 숨긴 상품 — 빨간 표시(iOS 와 같은 자리).
            if (r.adminLocked) Text(stringResource(R.string.shop_manage_locked), style = AppTypography.Caption12.copy(fontWeight = FontWeight.Bold), color = AppColors.Danger, modifier = Modifier.testTag("shop.manage.row.locked.${r.id}"))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val rate = ShopRules.discountRate(r.price, r.salePrice)
                val bold = AppTypography.Sub13.copy(fontWeight = FontWeight.Bold)
                if (rate > 0) Text("$rate%", style = bold, color = AppColors.Danger)
                Text(stringResource(R.string.shop_price_won, ShopRules.groupDigits(r.salePrice ?: r.price)), style = bold, color = AppColors.TextHead)
            }
        }
        val more = stringResource(R.string.shop_manage_change_status)
        // 잠긴 상품은 상태 메뉴를 끈다(자리만 둔다).
        if (r.adminLocked) Box(Modifier.size(44.dp)) else Box(Modifier.size(44.dp).clip(CircleShape).clickable(enabled = !busy, onClick = onMore).semantics { contentDescription = more }.testTag("shop.manage.row.more.${r.id}"), Alignment.Center) {
            if (busy) CircularProgressIndicator(color = AppColors.TextHint, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            else Icon(painterResource(R.drawable.ic_chat_more), null, tint = AppColors.TextSub, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
internal fun ShopManageListSkeleton() {
    Column(Modifier.fillMaxSize().testTag("shop.skeleton")) {
        repeat(6) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(64.dp).clip(RoundedCornerShape(6.dp)).background(AppColors.Placeholder))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.width(180.dp).height(12.dp).clip(CircleShape).background(AppColors.Placeholder))
                    Box(Modifier.width(100.dp).height(10.dp).clip(CircleShape).background(AppColors.Placeholder))
                    Box(Modifier.width(70.dp).height(10.dp).clip(CircleShape).background(AppColors.Placeholder))
                }
            }
        }
    }
}

/** 오른쪽 아래 [+ 상품 등록] — 검정 캡슐(높이 50). */
@Composable
private fun AddButton(modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.navigationBarsPadding().padding(end = 16.dp, bottom = 24.dp)
            .shadow(8.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.18f), spotColor = Color.Black.copy(alpha = 0.18f))
            .clip(CircleShape).background(AppColors.TextHead).clickable(onClick = onClick)
            .height(50.dp).padding(horizontal = 18.dp).testTag("shop.manage.add"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(painterResource(R.drawable.ic_add), null, tint = Color.White, modifier = Modifier.size(20.dp))
        Text(stringResource(R.string.shop_manage_add), style = AppTypography.Body15.copy(fontWeight = FontWeight.Bold), color = Color.White)
    }
}

/** 상태 바꾸기 — 지금 상태를 뺀 둘(iOS 행동 시트와 같다). 정렬 시트와 같은 움직임(0.35초). */
@Composable
private fun StatusSheet(row: ShopManageRow, onPick: (ShopManageStatus) -> Unit, onDismiss: () -> Unit) {
    val state = rememberShopSheetMotionState()
    ShopSheet(state, onDismiss = onDismiss, open = ShopSheetMotion.SORT_OPEN, scrimMs = ShopSheetMotion.SORT_SCRIM_MS) {
        Column(Modifier.fillMaxWidth().testTag("shop.manage.statusSheet")) {
            Text(stringResource(R.string.shop_manage_change_status), style = AppTypography.Section16, color = AppColors.TextHead, modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp))
            ShopManageStatus.entries.filter { it != row.status }.forEach { st ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable { state.hide { onPick(st) } }.testTag("shop.manage.status.pick.${st.code}").padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) { Text(statusName(st), style = AppTypography.Body15, color = AppColors.TextHead) }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
