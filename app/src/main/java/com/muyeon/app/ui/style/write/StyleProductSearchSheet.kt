package com.muyeon.app.ui.style.write

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.style.StyleProductSearchState
import com.muyeon.app.ui.style.components.StyleBrandLogo
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.style.StyleBrand
import com.muyeon.domain.model.style.StyleUserProduct
import com.muyeon.domain.model.style.formatStylePrice
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-06 상품 찾기 시트(참고 영상 31~35초) — 아래에서 거의 전체 높이, 검색칸 "브랜드명, 상품명" + [취소], 키보드 바로.
 *   검색어가 있으면 맨 위 "'검색어' 직접 입력" · "내가 태그한 상품"(누르면 바로 태그) · "브랜드"(누르면 상품 입력 시트, 브랜드 채움).
 *   받는 동안 회색 뼈대 줄. 고르면 위에 회색 막과 도는 표시가 잠깐 보이고 시트가 내려간다(그동안 사진에 새 태그가 나타남).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StyleProductSearchSheet(
    state: StyleProductSearchState,
    myProducts: List<StyleUserProduct>?,
    initialBrands: List<StyleBrand>,
    onQuery: (String) -> Unit,
    onPickProduct: (StyleUserProduct) -> Unit,
    onPickBrand: (String, StyleBrand?) -> Unit,
    onClosed: () -> Unit,
) {
    val sheet = rememberMuyeonSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { sheet.hide() }.invokeOnCompletion { onClosed() } }
    // 상품·브랜드를 골랐다 — 0.1초 회색 막 뒤 내린다(사진 위 새 태그는 그동안 나타난다).
    LaunchedEffect(state.closing) {
        if (state.closing) { delay(PICK_HOLD_MS); runCatching { sheet.hide() }; onClosed() }
    }
    ModalBottomSheet(
        onDismissRequest = onClosed, sheetState = sheet, containerColor = AppColors.Surface, dragHandle = null,
        contentWindowInsets = { WindowInsets.ime.union(WindowInsets.navigationBars) },
    ) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(0.92f)) {
            Column(Modifier.fillMaxSize()) {
                SearchBar(state.query, onQuery, onCancel = close)
                val q = state.query.trim()
                LazyColumn(Modifier.fillMaxSize().testTag("style.search.list")) {
                    if (q.isNotEmpty()) item(key = "direct") {
                        Row(
                            Modifier.fillMaxWidth().clickable { onPickBrand(q, null) }.padding(horizontal = Dimensions.gutter, vertical = 14.dp).testTag("style.search.direct"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Search, null, tint = AppColors.TextSub, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(stringResource(R.string.style_search_direct, q), style = AppTypography.Body14SemiBold, color = AppColors.TextHead, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    val mine = myProducts?.filter { q.isEmpty() || it.name.orEmpty().contains(q, true) || it.brand.orEmpty().contains(q, true) }
                    if (mine == null || mine.isNotEmpty()) {
                        header("mineH", R.string.style_search_mine)
                        if (mine == null) skeleton("mineS", 3)
                        else items(mine.size, key = { "mine${mine[it].tagId}" }) { i -> ProductRow(mine[i]) { onPickProduct(mine[i]) } }
                    }
                    header("brandH", R.string.style_search_brands)
                    val brands = if (q.isEmpty()) initialBrands else state.brands
                    when {
                        q.isNotEmpty() && state.brandsLoading && state.brands.isEmpty() -> skeleton("brandS", 4)
                        brands.isEmpty() && q.isNotEmpty() -> item(key = "none") {
                            Text(stringResource(R.string.style_search_none), style = AppTypography.Sub13, color = AppColors.TextHint,
                                modifier = Modifier.padding(horizontal = Dimensions.gutter, vertical = 16.dp))
                        }
                        else -> items(brands.size, key = { "brand${brands[it].brand}" }) { i -> BrandRow(brands[i]) { onPickBrand(brands[i].brand, brands[i]) } }
                    }
                    item(key = "end") { Spacer(Modifier.height(24.dp)) }
                }
            }
            if (state.closing) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp), color = AppColors.TextSub, strokeWidth = 2.dp)
                }
            }
        }
    }
}

private const val PICK_HOLD_MS = 100L

@Composable
private fun SearchBar(query: String, onQuery: (String) -> Unit, onCancel: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(150); runCatching { focus.requestFocus() } }
    Row(Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(20.dp)).background(AppColors.SurfaceMuted).padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) Text(stringResource(R.string.style_product_search_hint), style = AppTypography.Body14, color = AppColors.TextHint)
            BasicTextField(
                query, onQuery, singleLine = true, textStyle = AppTypography.Body14.copy(color = AppColors.TextHead),
                cursorBrush = SolidColor(AppColors.Primary), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("style.search.field"),
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            stringResource(R.string.common_cancel), style = AppTypography.Body14SemiBold, color = AppColors.TextHead,
            modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onCancel).padding(horizontal = 8.dp, vertical = 8.dp).testTag("style.search.cancel"),
        )
    }
}

private fun LazyListScope.header(key: String, res: Int) = item(key = key) {
    Text(stringResource(res), style = AppTypography.Sub13SemiBold, color = AppColors.TextHead,
        modifier = Modifier.padding(start = Dimensions.gutter, end = Dimensions.gutter, top = 14.dp, bottom = 6.dp))
}

/** 회색 뼈대 줄 — 네모와 두 줄 막대. */
private fun LazyListScope.skeleton(key: String, n: Int) = items(n, key = { "$key$it" }) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(6.dp)).background(AppColors.SurfaceMuted))
        Spacer(Modifier.width(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.fillMaxWidth(0.7f).height(10.dp).clip(RoundedCornerShape(3.dp)).background(AppColors.SurfaceMuted))
            Box(Modifier.fillMaxWidth(0.4f).height(10.dp).clip(RoundedCornerShape(3.dp)).background(AppColors.SurfaceMuted))
        }
    }
}

@Composable
private fun ProductRow(p: StyleUserProduct, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Dimensions.gutter, vertical = 8.dp).testTag("style.search.product"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProductThumb(p.productImage, p.brandLogo, 44)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text((p.name ?: p.brand).orEmpty(), style = AppTypography.Sub13, color = AppColors.TextHead, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(p.brand?.takeIf { p.name != null }, p.price?.let { stringResource(R.string.style_price_format, formatStylePrice(it)) }).joinToString(" · "),
                style = AppTypography.Caption12, color = AppColors.TextHint, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BrandRow(b: StyleBrand, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Dimensions.gutter, vertical = 8.dp).testTag("style.search.brand"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (b.logoUrl != null) StyleBrandLogo(b.logoUrl!!, 44.dp) else ProductThumb(null, null, 44)
        Spacer(Modifier.width(12.dp))
        Text(b.brand, style = AppTypography.Body14, color = AppColors.TextHead, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
