package com.muyeon.app.ui.style.write

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.style.StyleComposeOption

/** ★ 12-06 올리기 흐름 위 바 — 왼쪽 동그란 아이콘(✕·←) · 가운데 · 오른쪽 알약. 높이 52. */
@Composable
fun StyleFlowTopBar(
    /** 왼쪽 단추 그림. null 이면 뒤로(←, 상세 화면과 같은 ArrowBack). */
    leftIcon: Int?,
    leftLabel: String,
    onLeft: () -> Unit,
    modifier: Modifier = Modifier,
    center: @Composable RowScope.() -> Unit = {},
    right: @Composable () -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().height(52.dp).padding(horizontal = Dimensions.spacingS),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // ★ 12-06 참고 영상·iOS StyleCircleButton 과 같게 — 흰 동그라미 36 + 연한 테두리 1, 누르는 자리 44
        Box(
            Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onLeft).testTag("style.flow.left"),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(AppColors.Surface).border(1.dp, AppColors.Divider, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (leftIcon != null) Icon(painterResource(leftIcon), leftLabel, tint = AppColors.TextHead, modifier = Modifier.size(20.dp))
                else Icon(Icons.AutoMirrored.Filled.ArrowBack, leftLabel, tint = AppColors.TextHead, modifier = Modifier.size(20.dp))
            }
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically, content = center)
        Box(Modifier.heightIn(min = 40.dp), contentAlignment = Alignment.CenterEnd) { right() }
    }
}

/**
 * 오른쪽 알약 — [다음](회색) · [등록](검정). 누를 수 없으면 흐리게, [loading] 이면 안에 도는 표시.
 */
@Composable
fun StyleFlowPill(text: String, dark: Boolean, enabled: Boolean, loading: Boolean, tag: String, onClick: () -> Unit) {
    val bg = if (dark) AppColors.ChipSelectedBg else AppColors.SurfaceMuted
    val fg = if (dark) AppColors.TextOnPrimary else AppColors.TextHead
    Box(
        Modifier.height(34.dp).clip(RoundedCornerShape(17.dp)).background(bg).fadeAlpha(if (enabled || loading) 1f else 0.5f)
            .clickable(enabled = enabled && !loading, onClick = onClick).padding(horizontal = 16.dp).testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) CircularProgressIndicator(Modifier.size(16.dp), color = fg, strokeWidth = 2.dp)
        else Text(text, style = AppTypography.Sub13SemiBold, color = fg)
    }
}

/** 칩 하나 — 고르면 검정 바탕 흰 글자, 아니면 테두리(영상의 유형·스타일 칩). */
@Composable
fun StyleSelectChip(text: String, on: Boolean, tag: String, onClick: () -> Unit) {
    // ★ 12-06 참고 영상·iOS 와 같게 — 테두리 없는 채운 알약(높이 30): 안 고름 = 연회색 바탕 + 진한 글자, 고름 = 검정 바탕 + 흰 굵은 글자
    Box(
        Modifier.height(30.dp).clip(CircleShape)
            .background(if (on) AppColors.ChipSelectedBg else AppColors.SurfaceMuted)
            .clickable(onClick = onClick).padding(horizontal = 12.dp).testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, style = if (on) AppTypography.Sub13SemiBold else AppTypography.Sub13,
            color = if (on) AppColors.TextOnPrimary else AppColors.TextBody, maxLines = 1,
        )
    }
}

/** 유형·스타일 칩 이름 — 아는 코드는 앱 문구(나라말), 모르면 서버 이름. */
@Composable
fun StyleComposeOption.displayLabel(): String {
    val res = when (code) {
        "ballet" -> R.string.style_genre_ballet
        "contemporary" -> R.string.style_genre_contemporary
        "korean" -> R.string.style_genre_korean
        "street" -> R.string.style_genre_street
        "jazz" -> R.string.style_genre_jazz
        "kpop" -> R.string.style_genre_kpop
        "etc" -> R.string.style_genre_etc
        "practice" -> R.string.style_style_practice
        "stage" -> R.string.style_style_stage
        "daily" -> R.string.style_style_daily
        "minimal" -> R.string.style_style_minimal
        "colorful" -> R.string.style_style_colorful
        "layered" -> R.string.style_style_layered
        "sporty" -> R.string.style_style_sporty
        "classic" -> R.string.style_style_classic
        "warmup" -> R.string.style_style_warmup
        else -> null
    }
    return res?.let { stringResource(it) } ?: label.ifBlank { code }
}

/** ★ 12-06 상세 본문 아래 유형·스타일 칩(보기 전용, 회색 테두리). 모르는 코드는 빼고 보낸다(DTO 가 이미 거름). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun StylePostChips(genre: String?, styles: List<String>, modifier: Modifier = Modifier) {
    val opts = com.muyeon.domain.model.style.StyleComposeOptions.DEFAULT
    val items = listOfNotNull(genre?.let { g -> opts.genres.firstOrNull { it.code == g } }) +
        styles.mapNotNull { c -> opts.styles.firstOrNull { it.code == c } }
    if (items.isEmpty()) return
    androidx.compose.foundation.layout.FlowRow(
        modifier.testTag("style.post.chips"),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items.forEach { o ->
            Box(
                Modifier.height(28.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, AppColors.ChipBorder, RoundedCornerShape(14.dp)).padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) { Text(o.displayLabel(), style = AppTypography.Caption12, color = AppColors.ChipText) }
        }
    }
}
