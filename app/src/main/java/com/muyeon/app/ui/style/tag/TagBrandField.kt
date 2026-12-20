package com.muyeon.app.ui.style.tag

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.FormFieldHeader
import com.muyeon.app.ui.common.FormTextField
import com.muyeon.app.ui.style.StyleLogoSlot
import com.muyeon.app.ui.style.StyleTagSheetState
import com.muyeon.app.ui.style.components.StyleBrandLogo
import com.muyeon.app.ui.style.components.StyleBrandPickerSheet
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.style.StyleBrand
import com.muyeon.domain.model.style.StyleLimits

/** 브랜드 칸에서 올라오는 일들. */
class TagBrandActions(
    val onPick: (StyleBrand?) -> Unit,
    /** 팝업 "새 브랜드로 넣기". */
    val onNew: (String) -> Unit,
    val onClear: () -> Unit,
    /** 팝업 검색 — 실패면 null. */
    val search: suspend (String) -> List<StyleBrand>?,
    val onType: (String) -> Unit,
    val onPickLogo: () -> Unit,
    val onRemoveLogo: () -> Unit,
)

/** 브랜드 칸 — 고르기(목록을 못 받았으면 글자 칸) + 로고. */
@Composable
fun TagBrandField(state: StyleTagSheetState, brands: List<StyleBrand>, logo: StyleLogoSlot, actions: TagBrandActions) {
    FormFieldHeader(stringResource(R.string.style_tag_brand))
    if (brands.isEmpty()) BrandTextField(state.brand, actions.onType)
    else BrandPicker(state, brands, actions.onPick, actions.onNew, actions.onClear, actions.search)
    // ★ 12-05 로고 칸은 늘 같은 자리·높이 — 브랜드를 안 골랐으면 보이지만 않게(invisible). 고를 때 아래가 밀리지 않는다.
    BrandLogoSlot(logo, state.logoUploading, actions.onPickLogo, actions.onRemoveLogo)
}

@Composable
private fun BrandTextField(value: String, onChange: (String) -> Unit) =
    FormTextField(value, onChange, stringResource(R.string.style_tag_brand), max = StyleLimits.BRAND_MAX, tag = "style.tag.brand")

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
    var open by rememberSaveable { mutableStateOf(false) }
    val label = when {
        state.brand.isNotBlank() -> state.brand
        else -> null
    }
    val picked = brands.firstOrNull { it.brand.equals(state.brand.trim(), ignoreCase = true) }
    TagSelectBox(onClick = { open = true }, tag = "style.tag.brandPick") {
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
            Modifier.size(Dimensions.iconM).fadeAlpha(if (label != null) 1f else 0f).clip(CircleShape)
                .clickable(enabled = label != null, onClick = onClear).testTag("style.tag.brandClear"),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.Close, stringResource(R.string.style_brand_clear), tint = AppColors.TextSub, modifier = Modifier.size(16.dp)) }
        Box(Modifier.width(4.dp))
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
    Column(Modifier.fadeAlpha(if (on) 1f else 0f), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXS)) {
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
