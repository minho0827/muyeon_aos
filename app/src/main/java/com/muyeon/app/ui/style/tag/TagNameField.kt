package com.muyeon.app.ui.style.tag

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.common.FormFieldHeader
import com.muyeon.app.ui.common.FormTextField
import com.muyeon.domain.model.style.StyleLimits

@Composable
fun TagNameField(value: String, onChange: (String) -> Unit) {
    FormFieldHeader(stringResource(R.string.style_tag_name))
    FormTextField(value, onChange, stringResource(R.string.style_tag_name), max = StyleLimits.NAME_MAX, tag = "style.tag.name")
}
