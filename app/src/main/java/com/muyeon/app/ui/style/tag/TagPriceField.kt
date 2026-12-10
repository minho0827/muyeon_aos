package com.muyeon.app.ui.style.tag

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.muyeon.app.R
import com.muyeon.app.ui.common.FormTextField
import com.muyeon.app.ui.common.ThousandsCommaTransformation

/** 가격(선택) — 입력하는 동안 쉼표 자동(2,599,000), "원"은 칸 안 오른쪽에 늘 고정. */
@Composable
fun TagPriceField(value: String, onChange: (String) -> Unit) {
    OptionalHeader(stringResource(R.string.style_price))
    FormTextField(
        value, onChange, stringResource(R.string.style_price_hint), max = 10, tag = "style.tag.price",
        keyboardType = KeyboardType.Number, visualTransformation = ThousandsCommaTransformation, suffix = stringResource(R.string.style_price_unit),
    )
}
