package com.muyeon.app.ui.style.tag

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.FormFieldHeader
import com.muyeon.app.ui.common.FormTextField
import com.muyeon.app.ui.style.StyleTagSheetState
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.style.StyleLimits
import com.muyeon.domain.model.style.StyleLinkStatus

/** 쇼핑몰 주소(필수) — 포커스가 빠지면 확인, 열리지 않는 주소면 빨간 테두리. */
@Composable
fun TagUrlField(state: StyleTagSheetState, onChange: (String) -> Unit, onBlur: () -> Unit) {
    FormFieldHeader(stringResource(R.string.style_tag_url), required = true)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        var hadFocus by remember { mutableStateOf(false) }
        Box(
            Modifier
                .onFocusChanged { f ->
                    if (hadFocus && !f.hasFocus) onBlur()
                    hadFocus = f.hasFocus
                }
                .let { m -> if (state.linkBroken) m.border(1.dp, AppColors.Danger, RoundedCornerShape(10.dp)) else m },
        ) {
            FormTextField(state.url, onChange, "https://", max = StyleLimits.URL_MAX, tag = "style.tag.url", keyboardType = KeyboardType.Uri, last = true)
        }
        LinkCheckLine(state)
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
