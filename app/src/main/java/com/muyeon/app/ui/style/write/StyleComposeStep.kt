package com.muyeon.app.ui.style.write

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.style.StyleWriteUiState
import com.muyeon.app.ui.style.feed.displayLabel
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.style.StyleLimits

/**
 * ★ 2026-12-06 글쓰기 "스타일 올리기"(참고 영상 69~96초) — 위 바(← · 가운데 제목 · 검정 알약 [등록]) ·
 *   사진 썸네일 줄(오른쪽 위 ✕) · 제목(20) · 본문(2000) · 추천 해시태그 칩(누르면 본문 끝에 "#이름 ") ·
 *   체형 정보 줄(처음 "등록하기 ›" + 설명, 등록 뒤 "172cm/78kg ›") · 유형 칩(하나) · 스타일 칩(여러 개, 최대 5).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StyleComposeStep(
    s: StyleWriteUiState,
    isEdit: Boolean,
    onBack: () -> Unit,
    onSubmit: () -> Unit,
    onRemovePhoto: (Int) -> Unit,
    onTitle: (String) -> Unit,
    onBody: (String) -> Unit,
    onHashtag: (String) -> Unit,
    onBodyInfo: () -> Unit,
    onGenre: (String) -> Unit,
    onStyle: (String) -> Unit,
) {
    Column(Modifier.fillMaxSize().background(AppColors.Surface).navigationBarsPadding().imePadding()) {
        StyleFlowTopBar(
            leftIcon = R.drawable.ic_web_arrow, leftLabel = stringResource(R.string.common_back), onLeft = onBack,
            center = { Text(stringResource(if (isEdit) R.string.style_edit_title else R.string.style_write_title), style = AppTypography.Section16, color = AppColors.TextHead) },
            right = { StyleFlowPill(stringResource(R.string.style_post_submit), dark = true, enabled = s.images.isNotEmpty(), loading = s.submitting, tag = "style.compose.submit", onClick = onSubmit) },
        )
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            // 사진 썸네일 줄
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Dimensions.gutter, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                s.images.forEachIndexed { i, img ->
                    Box(Modifier.size(56.dp).clip(RoundedCornerShape(4.dp)).background(AppColors.ImagePlaceholder)) {
                        RemoteImage(img.photo.url, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        if (s.images.size > 1) Box(
                            Modifier.align(Alignment.TopEnd).padding(3.dp).size(16.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))
                                .clickable { onRemovePhoto(i) }.testTag("style.compose.thumbRemove"),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Filled.Close, stringResource(R.string.style_photo_remove), tint = Color.White, modifier = Modifier.size(11.dp)) }
                    }
                }
            }
            PlainField(
                s.title, onTitle, stringResource(R.string.style_compose_title_hint, com.muyeon.domain.model.style.StyleLimits.TITLE_MAX), AppTypography.Body15.copy(fontSize = 17.sp),
                singleLine = true, tag = "style.compose.title", modifier = Modifier.padding(horizontal = Dimensions.gutter, vertical = 8.dp),
            )
            PlainField(
                s.body, onBody, stringResource(R.string.style_compose_body_hint), AppTypography.Body14,
                singleLine = false, tag = "style.compose.body",
                modifier = Modifier.padding(horizontal = Dimensions.gutter).heightIn(min = 120.dp),
            )
            if (s.body.length > StyleLimits.BODY_MAX - 200) {
                Text(stringResource(R.string.b3_cwrite_count, s.body.length, StyleLimits.BODY_MAX), style = AppTypography.Caption12, color = AppColors.TextHint,
                    modifier = Modifier.padding(horizontal = Dimensions.gutter))
            }
            // 추천 해시태그 칩 — 옆으로 밀림
            if (s.hashtags.isNotEmpty()) Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Dimensions.gutter, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                s.hashtags.forEach { c ->
                    val label = c.displayLabel()
                    Box(
                        Modifier.height(30.dp).clip(RoundedCornerShape(6.dp)).border(1.dp, AppColors.ChipBorder, RoundedCornerShape(6.dp))
                            .clickable { onHashtag(label) }.padding(horizontal = 10.dp).testTag("style.compose.hashtag"),
                        contentAlignment = Alignment.Center,
                    ) { Text(stringResource(R.string.style_hashtag_chip, label), style = AppTypography.Caption12, color = AppColors.TextHead, maxLines = 1) }
                }
            }
            HorizontalDivider(color = AppColors.Divider)
            BodyInfoRow(s.bodyLabel, onBodyInfo)
            HorizontalDivider(color = AppColors.Divider)
            Section(stringResource(R.string.style_genre)) {
                s.options.genres.forEach { o -> StyleSelectChip(o.displayLabel(), s.genre == o.code, "style.compose.genre.${o.code}") { onGenre(o.code) } }
            }
            Section(stringResource(R.string.style_styles)) {
                s.options.styles.forEach { o -> StyleSelectChip(o.displayLabel(), o.code in s.styles, "style.compose.style.${o.code}") { onStyle(o.code) } }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Section(title: String, chips: @Composable () -> Unit) {
    Column(Modifier.padding(horizontal = Dimensions.gutter).padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = AppTypography.Body14SemiBold, color = AppColors.TextHead)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { chips() }
    }
}

/** 체형 정보 줄 — 값이 없으면 설명 + "등록하기 ›", 있으면 "172cm/78kg ›"(설명 없음). */
@Composable
private fun BodyInfoRow(label: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Dimensions.gutter, vertical = 14.dp).testTag("style.compose.bodyInfo"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.style_body_info), style = AppTypography.Body14SemiBold, color = AppColors.TextHead)
            if (label == null) Text(stringResource(R.string.style_body_info_desc), style = AppTypography.Caption12, color = AppColors.TextHint)
        }
        Spacer(Modifier.width(8.dp))
        Text(label ?: stringResource(R.string.style_body_register), style = AppTypography.Sub13, color = if (label == null) AppColors.TextHint else AppColors.TextHead)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = AppColors.TextHint, modifier = Modifier.size(18.dp))
    }
}

/** 테두리 없는 글자 칸 — 비었을 때 회색 안내. */
@Composable
private fun PlainField(
    value: String, onChange: (String) -> Unit, hint: String, style: androidx.compose.ui.text.TextStyle,
    singleLine: Boolean, tag: String, modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxWidth()) {
        if (value.isEmpty()) Text(hint, style = style, color = AppColors.TextHint)
        BasicTextField(
            value, onChange, singleLine = singleLine, textStyle = style.copy(color = AppColors.TextHead), cursorBrush = SolidColor(AppColors.Primary),
            keyboardOptions = KeyboardOptions(imeAction = if (singleLine) ImeAction.Next else ImeAction.Default),
            modifier = Modifier.fillMaxWidth().testTag(tag),
        )
    }
}
