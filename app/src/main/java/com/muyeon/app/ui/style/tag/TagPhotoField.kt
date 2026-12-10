package com.muyeon.app.ui.style.tag

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R

/** 상품 사진(선택). */
@Composable
fun TagPhotoField(url: String?, uploading: Boolean, onPick: () -> Unit, onRemove: () -> Unit) {
    OptionalHeader(stringResource(R.string.style_product_image))
    ImageSlot(url, uploading, stringResource(R.string.style_product_image_add), onPick, onRemove, "style.tag.product")
}
