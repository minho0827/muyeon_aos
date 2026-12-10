package com.muyeon.app.ui.style.feed

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.domain.model.style.StyleCategories
import com.muyeon.domain.model.style.StyleCategory
import com.muyeon.domain.model.style.StyleChip
import com.muyeon.domain.model.style.StyleChipKind

/** ★ 12-05 3차 종류 코드 → 앱 문구(서버 이름이 없을 때). 모르는 코드면 null. */
@StringRes
fun categoryLabelRes(code: String?): Int? = when (StyleCategories.normalize(code)) {
    StyleCategories.TOP -> R.string.style_cat_top
    StyleCategories.BOTTOM -> R.string.style_cat_bottom
    StyleCategories.DRESS -> R.string.style_cat_dress
    StyleCategories.OUTER -> R.string.style_cat_outer
    StyleCategories.LEOTARD -> R.string.style_cat_leotard
    StyleCategories.SKIRT -> R.string.style_cat_skirt
    StyleCategories.TIGHTS -> R.string.style_cat_tights
    StyleCategories.SHOES -> R.string.style_cat_shoes
    StyleCategories.WARMER -> R.string.style_cat_warmer
    StyleCategories.HAT -> R.string.style_cat_hat
    StyleCategories.BAG -> R.string.style_cat_bag
    StyleCategories.ACC -> R.string.style_cat_acc
    else -> null
}

/** 칩 이름 — 서버 이름이 있으면 그대로, 비었으면(기본 칩) 앱 문구. */
@Composable
fun StyleChip.displayLabel(): String {
    if (label.isNotBlank()) return label
    val res = when (kind) {
        StyleChipKind.LATEST -> R.string.style_chip_all
        StyleChipKind.POPULAR -> R.string.style_chip_popular
        StyleChipKind.CATEGORY -> categoryLabelRes(value)
        StyleChipKind.EVENT -> R.string.style_chip_event
        else -> null
    }
    return res?.let { stringResource(it) } ?: value.orEmpty()
}

/** ★ 12-10 보여 줄 이름이 있나 — 서버 이름도 앱 문구도 없는 종류는 칩을 그리지 않는다. */
val StyleCategory.hasName: Boolean get() = label.isNotBlank() || categoryLabelRes(code) != null

@Composable
fun StyleCategory.displayLabel(): String = label.ifBlank { categoryLabelRes(code)?.let { stringResource(it) } ?: code }
