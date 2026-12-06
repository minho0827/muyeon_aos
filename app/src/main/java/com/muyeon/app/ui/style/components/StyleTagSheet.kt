package com.muyeon.app.ui.style.components

import com.muyeon.app.ui.common.rememberMuyeonSheetState

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.focus.onFocusChanged
import com.muyeon.domain.model.style.StyleLinkStatus
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.muyeon.app.R
import com.muyeon.app.ui.style.feed.displayLabel
import com.muyeon.app.ui.common.FormFieldHeader
import com.muyeon.app.ui.common.FormTextField
import com.muyeon.app.ui.components.SheetAction
import com.muyeon.app.ui.components.SheetButton
import com.muyeon.app.ui.style.StyleLogoSlot
import com.muyeon.app.ui.style.StyleTagSheetState
import com.muyeon.domain.model.style.StyleBrand
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.style.StyleLimits

/**
 * ★ 2026-12-05 상품 태그 입력 시트 — 브랜드 · 상품 이름(둘 중 하나 필수) · 쇼핑몰 주소(필수) → [붙이기].
 *   고치기면 [태그 지우기]도.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StyleTagSheet(
    state: StyleTagSheetState,
    brands: List<StyleBrand>,
    logo: StyleLogoSlot,
    onPickBrand: (StyleBrand?) -> Unit,
    /** ★ 12-05 팝업 "새 브랜드로 넣기" */
    onNewBrand: (String) -> Unit,
    onClearBrand: () -> Unit,
    /** ★ 12-05 팝업 검색(q) — 실패면 null */
    searchBrands: suspend (String) -> List<StyleBrand>?,
    onPickLogo: () -> Unit,
    onRemoveLogo: () -> Unit,
    onPickProduct: () -> Unit,
    onRemoveProduct: () -> Unit,
    onPrice: (String) -> Unit,
    onBrand: (String) -> Unit,
    onName: (String) -> Unit,
    onUrl: (String) -> Unit,
    onUrlBlur: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    /** ★ 12-05 3차 종류 고르기 줄. */
    categories: List<com.muyeon.domain.model.style.StyleCategory> = com.muyeon.domain.model.style.StyleCategories.DEFAULT,
    onPickCategory: (String) -> Unit = {},
) {
    // ★ 12-05 키보드가 가격·주소 칸을 가리지 않게 — 시트가 키보드 높이만큼 비키고, 안은 스크롤
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true), containerColor = AppColors.Surface,
        contentWindowInsets = { WindowInsets.ime.union(WindowInsets.navigationBars) },
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingS),
            verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
        ) {
            Text(stringResource(R.string.style_tag_editor_title), style = AppTypography.Title18, color = AppColors.TextHead)
            // ★ 12-05 3차 종류(브랜드 위) — 하나만, 다시 누르면 해제. 안내 줄은 늘 같은 자리.
            CategoryPicker(categories, state.category, onPickCategory)
            FormFieldHeader(stringResource(R.string.style_tag_brand))
            // ★ 12-05 브랜드 고르기(누르면 검색 팝업) + 직접 입력. 목록이 비면 글자 칸만(예전과 같다).
            if (brands.isNotEmpty()) BrandPicker(state, brands, onPickBrand, onNewBrand, onClearBrand, searchBrands)
            if (brands.isEmpty()) {
                val focus = remember { FocusRequester() }
                Box(Modifier.focusRequester(focus)) {
                    FormTextField(state.brand, onBrand, stringResource(R.string.style_tag_brand), max = StyleLimits.BRAND_MAX, tag = "style.tag.brand")
                }
                // 셀렉트에서 "직접 입력"을 고른 바로 그때만 키보드를 올린다.
                if (brands.isNotEmpty()) LaunchedEffect(Unit) { delay(150); runCatching { focus.requestFocus() } }
            }
            // ★ 12-05 로고 칸은 늘 같은 자리·높이 — 브랜드를 안 골랐으면 보이지만 않게(invisible). 고를 때 아래가 밀리지 않는다.
            BrandLogoSlot(logo, state.logoUploading, onPickLogo, onRemoveLogo)
            FormFieldHeader(stringResource(R.string.style_tag_name))
            FormTextField(state.name, onName, stringResource(R.string.style_tag_name), max = StyleLimits.NAME_MAX, tag = "style.tag.name")
            // ★ 12-05 상품 사진(선택)·가격(선택)
            OptionalHeader(stringResource(R.string.style_product_image))
            // ★ 12-06 사진 칸 오른쪽 — 안내 한 줄 + 지금 입력값으로 그린 말풍선 미리보기(실제 말풍선 부품)
            Row(verticalAlignment = Alignment.CenterVertically) {
                ImageSlot(state.productImage, state.productUploading, stringResource(R.string.style_product_image_add), onPickProduct, onRemoveProduct, "style.tag.product")
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.style_tag_photo_hint), style = AppTypography.Caption12, color = AppColors.TextSub, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    StyleTagBubble(
                        com.muyeon.app.ui.style.StylePreviewMapper.sheetTag(state, logo),
                        Modifier.height(56.dp).widthIn(max = 240.dp).fillMaxWidth().testTag("style.tag.preview"),
                    )
                }
            }
            OptionalHeader(stringResource(R.string.style_price))
            // ★ 12-05 입력하는 동안 쉼표 자동(2,599,000), "원"은 칸 안 오른쪽에 늘 고정
            FormTextField(
                state.price, onPrice, stringResource(R.string.style_price_hint), max = 10, tag = "style.tag.price",
                keyboardType = KeyboardType.Number,
                visualTransformation = com.muyeon.app.ui.common.ThousandsCommaTransformation,
                suffix = stringResource(R.string.style_price_unit),
            )
            FormFieldHeader(stringResource(R.string.style_tag_url), required = true)
            // ★ 12-05 쇼핑몰 주소 확인 — 포커스가 빠지면 확인, 열리지 않는 주소면 빨간 테두리. 공용 입력칸은 그대로 두고 바깥에서 감싼다.
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                var hadFocus by remember { mutableStateOf(false) }
                Box(
                    Modifier
                        .onFocusChanged { f ->
                            if (hadFocus && !f.hasFocus) onUrlBlur()
                            hadFocus = f.hasFocus
                        }
                        .let { m -> if (state.linkBroken) m.border(1.dp, AppColors.Danger, RoundedCornerShape(10.dp)) else m },
                ) {
                    FormTextField(state.url, onUrl, "https://", max = StyleLimits.URL_MAX, tag = "style.tag.url", keyboardType = KeyboardType.Uri, last = true)
                }
                LinkCheckLine(state)
            }
            state.errorRes?.let { Text(stringResource(it), style = AppTypography.Sub13, color = AppColors.Danger) }
            Row(horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS), modifier = Modifier.padding(top = Dimensions.spacingS, bottom = Dimensions.spacingL)) {
                if (state.tagIndex != null) SheetButton(SheetAction(stringResource(R.string.style_tag_delete), false, onDelete), Modifier.weight(1f))
                SaveButton(saving = state.saving, enabled = !state.linkBroken && !state.saving, onClick = onSave, modifier = Modifier.weight(1f))
            }
        }
    }
}

/**
 * ★ 12-05 주소 칸 아래 안내 줄 — 확인 중(회색)·broken(빨강, 서버 문구)·unknown(회색, 서버 문구)·ok(초록 "열리는 주소예요").
 *   결과가 없어도 한 줄 높이는 늘 잡아 둔다(레이아웃이 흔들리지 않게).
 */
@Composable
private fun LinkCheckLine(state: StyleTagSheetState) {
    val link = state.link
    val (text, color) = when {
        state.linkChecking -> stringResource(R.string.style_link_checking) to AppColors.TextHint
        link == null -> null to AppColors.TextHint
        link.status == StyleLinkStatus.BROKEN -> (link.message ?: stringResource(R.string.style_link_broken)) to AppColors.Danger
        link.status == StyleLinkStatus.OK -> stringResource(R.string.style_link_ok) to AppColors.Positive
        else -> link.message to AppColors.TextHint
    }
    // 빈 글자도 한 줄 높이를 차지한다(글자 크기 배율을 따라감) — 그래서 결과가 없어도 자리가 그대로다.
    Text(
        text.orEmpty(), style = AppTypography.Caption12, color = color,
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp).testTag("style.tag.urlCheck"),
    )
}

/** [붙이기] — 확인을 기다리는 동안 버튼 안 로딩(SheetButton 주 버튼과 같은 모양). */
@Composable
private fun SaveButton(saving: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick, enabled = enabled, shape = RoundedCornerShape(Dimensions.spacingS), modifier = modifier.height(48.dp).testTag("style.tag.save"),
        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Primary, contentColor = AppColors.TextOnPrimary),
    ) {
        if (saving) CircularProgressIndicator(Modifier.size(20.dp), color = AppColors.TextOnPrimary, strokeWidth = 2.dp)
        else Text(stringResource(R.string.style_tag_save), style = AppTypography.CardTitle16)
    }
}

/**
 * ★ 12-05 브랜드 고르기 칸 — 모양은 예전 셀렉트 박스 그대로, 누르면 검색 팝업([StyleBrandPickerSheet]).
 *   고른 상태면 오른쪽 작은 x 로 비운다.
 */
@Composable
private fun BrandPicker(
    state: StyleTagSheetState,
    brands: List<StyleBrand>,
    onPick: (StyleBrand?) -> Unit,
    onNewBrand: (String) -> Unit,
    onClear: () -> Unit,
    search: suspend (String) -> List<StyleBrand>?,
) {
    var open by remember { mutableStateOf(false) }
    val label = when {
        state.brand.isNotBlank() -> state.brand
        else -> null
    }
    val picked = brands.firstOrNull { it.brand.equals(state.brand.trim(), ignoreCase = true) }
    Row(
        Modifier.fillMaxWidth().background(AppColors.SurfaceMuted, RoundedCornerShape(10.dp)).clickable { open = true }.padding(12.dp).testTag("style.tag.brandPick"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // ★ 12-05 로고 자리 20 은 늘 잡는다 — 로고가 없으면 회색 바탕 + 태그 아이콘(글자가 옆으로 밀리지 않게)
        Box(Modifier.size(20.dp).clip(RoundedCornerShape(4.dp)).background(AppColors.DividerStrong.copy(alpha = 0.5f)), contentAlignment = Alignment.Center) {
            val url = picked?.logoUrl
            if (url != null) StyleBrandLogo(url, 20.dp)
            else Icon(Icons.Filled.LocalOffer, null, tint = AppColors.TextSub, modifier = Modifier.size(12.dp))
        }
        Box(Modifier.width(8.dp))
        Text(
            label ?: stringResource(R.string.style_tag_brand_pick), style = AppTypography.Body15,
            color = if (label == null) AppColors.TextSub else AppColors.TextHead,
            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        // ★ 12-05 지우기 x 자리는 늘 잡고, 고른 게 없으면 보이지만 않게(invisible)
        Box(
            Modifier.size(Dimensions.iconM).alpha(if (label != null) 1f else 0f).clip(CircleShape)
                .clickable(enabled = label != null, onClick = onClear).testTag("style.tag.brandClear"),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.Close, stringResource(R.string.style_brand_clear), tint = AppColors.TextSub, modifier = Modifier.size(16.dp)) }
        Box(Modifier.width(4.dp))
        Icon(Icons.Filled.KeyboardArrowDown, null, tint = AppColors.TextSub, modifier = Modifier.size(Dimensions.iconM))
    }
    if (open) {
        StyleBrandPickerSheet(
            initial = brands,
            pickedName = state.brand.trim().takeIf { it.isNotEmpty() },
            search = search,
            onPick = { open = false; onPick(it) },
            onNew = { open = false; onNewBrand(it) },
            onCustom = { open = false; onPick(null) },
            onDismiss = { open = false },
        )
    }
}

/**
 * ★ 12-05 브랜드 로고 칸(선택). 로고가 이미 있는 브랜드면 넣는 칸 없이 보여 주기만(내 로고면 "로고 바꾸기").
 *   없으면 "로고 넣기" 칸 + 안내. 이번에 고른 로고는 X 로 뺀다.
 */
@Composable
private fun BrandLogoSlot(slot: StyleLogoSlot, uploading: Boolean, onPick: () -> Unit, onRemove: () -> Unit) {
    // ★ 12-05 늘 같은 모양·높이: 머리글 + 64 칸 + 한 줄. 브랜드가 없으면 자리만 잡고 안 보이게(invisible, 누르기도 막음).
    val on = slot.visible
    val shown = if (on) slot.shown else null
    val fixedLogo = shown != null && !slot.canRemove
    Column(Modifier.alpha(if (on) 1f else 0f), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXS)) {
        OptionalHeader(stringResource(R.string.style_logo_label))
        if (fixedLogo) {
            Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                StyleBrandLogo(shown!!, 64.dp)
                if (uploading) CircularProgressIndicator(Modifier.size(20.dp), color = AppColors.Primary, strokeWidth = 2.dp)
            }
        } else {
            ImageSlot(shown, on && uploading, stringResource(R.string.style_logo_add), { if (on) onPick() }, { if (on) onRemove() }, "style.tag.logo")
        }
        // 아래 한 줄: 남의 로고면 빈 줄, 내 로고면 "로고 바꾸기", 넣을 수 있으면 안내 — 높이는 늘 같다.
        Box(Modifier.fillMaxWidth().height(20.dp), contentAlignment = Alignment.CenterStart) {
            when {
                fixedLogo && slot.canChange -> Text(
                    stringResource(R.string.style_logo_change), style = AppTypography.Sub13, color = AppColors.Primary, maxLines = 1,
                    modifier = Modifier.clickable(enabled = on && !uploading, onClick = onPick).testTag("style.tag.logoChange"),
                )
                fixedLogo -> Unit
                else -> Text(stringResource(R.string.style_logo_hint), style = AppTypography.Caption12, color = AppColors.TextSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * ★ 12-05 3차 종류 고르기 — 머리(선택) + 가로 칩 6개(높이 36 고정) + 안내 한 줄.
 *   고른 칩은 검정 바탕 흰 글자, 아니면 테두리. 고치기로 열면 저장된 종류가 골라져 있다.
 */
@Composable
private fun CategoryPicker(categories: List<com.muyeon.domain.model.style.StyleCategory>, picked: String?, onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXS)) {
        OptionalHeader(stringResource(R.string.style_tag_category))
        androidx.compose.foundation.lazy.LazyRow(
            horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS),
            modifier = Modifier.fillMaxWidth().height(36.dp),
        ) {
            items(categories.size, key = { categories[it].code }) { i ->
                val c = categories[i]
                val on = c.code == picked
                val shape = RoundedCornerShape(18.dp)
                Box(
                    Modifier.height(36.dp).clip(shape)
                        .background(if (on) AppColors.ChipSelectedBg else AppColors.Surface)
                        .border(1.dp, if (on) AppColors.ChipSelectedBg else AppColors.ChipBorder, shape)
                        .clickable { onPick(c.code) }
                        .padding(horizontal = 14.dp)
                        .testTag("style.tag.category.${c.code}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        c.displayLabel(),
                        style = AppTypography.Sub13, color = if (on) AppColors.TextOnPrimary else AppColors.ChipText, maxLines = 1,
                    )
                }
            }
        }
        Text(stringResource(R.string.style_tag_category_hint), style = AppTypography.Caption12, color = AppColors.TextHint, maxLines = 1)
    }
}

/** 라벨 + 회색 "선택". */
@Composable
private fun OptionalHeader(label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = AppTypography.Sub13, color = AppColors.TextHead)
        Text(stringResource(R.string.style_logo_optional), style = AppTypography.Caption12, color = AppColors.TextHint)
    }
}

/** 64dp 사진 칸 — 비었으면 [addLabel] 칸(누르면 고르기), 있으면 미리보기 + X. 로고·상품 사진이 같이 쓴다. */
@Composable
private fun ImageSlot(url: String?, uploading: Boolean, addLabel: String, onPick: () -> Unit, onRemove: () -> Unit, tag: String) {
    Box(Modifier.size(64.dp)) {
        if (url != null) {
            StyleBrandLogo(url, 64.dp)
            Box(
                Modifier.align(Alignment.TopEnd).padding(2.dp).size(20.dp).background(AppColors.TextHead.copy(alpha = 0.7f), CircleShape)
                    .clickable(onClick = onRemove).testTag("$tag.remove"),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Close, stringResource(R.string.common_delete), tint = AppColors.Surface, modifier = Modifier.size(14.dp)) }
        } else {
            Column(
                Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)).background(AppColors.SurfaceMuted)
                    .border(1.dp, AppColors.DividerStrong, RoundedCornerShape(10.dp))
                    .clickable(enabled = !uploading, onClick = onPick).testTag("$tag.add"),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                if (uploading) CircularProgressIndicator(Modifier.size(20.dp), color = AppColors.Primary, strokeWidth = 2.dp)
                else {
                    Icon(Icons.Filled.AddPhotoAlternate, null, tint = AppColors.TextSub, modifier = Modifier.size(20.dp))
                    Text(addLabel, style = AppTypography.Caption12, color = AppColors.TextSub)
                }
            }
        }
    }
}
