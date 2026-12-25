package com.muyeon.app.ui.bit.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.bit.BitDimens
import com.muyeon.app.ui.bit.BitHint
import com.muyeon.app.ui.common.MuyeonColors

/*
 * ★ 2026-12-15 위저드 추가 작성 칸 아래 — 힌트 칩(8개 + [새로고침] 글자 버튼) · 비트 버튼(보라 + 얼굴).
 *   설명 문장 없음(칩·버튼만).
 */

/** 힌트 칩 — 선택(맨 앞 고정) = 주황 채움, 아니면 테두리. 칩 글자는 두 줄까지. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BitHintChips(
    hints: List<BitHint>,
    selectedIds: Set<String>,
    onToggle: (BitHint) -> Unit,
    onRefresh: (() -> Unit)?,
    modifier: Modifier = Modifier,
    /** 넣으면 글자 수를 넘는 칩 — 누를 수 없고 흐리게. */
    disabledIds: Set<String> = emptySet(),
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(BitDimens.hintChipGap),
            verticalArrangement = Arrangement.spacedBy(BitDimens.hintChipGap),
        ) {
            hints.forEach { h -> HintChip(h, h.id in selectedIds, enabled = h.id !in disabledIds) { onToggle(h) } }
        }
        onRefresh?.let { RefreshText(it, Modifier.align(Alignment.End)) }
    }
}

@Composable
private fun RefreshText(onClick: () -> Unit, modifier: Modifier) {
    Text(
        stringResource(R.string.bit_hint_refresh),
        fontFamily = customFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        color = MuyeonColors.textSub,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(BitTags.HINT_REFRESH)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    )
}

private const val DISABLED_ALPHA = 0.4f

@Composable
private fun HintChip(hint: BitHint, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .heightIn(min = BitDimens.hintChipMinHeight)
            .clip(shape)
            .background(if (selected) MuyeonColors.bitMain else MuyeonColors.bitSoft)
            .border(1.dp, MuyeonColors.bitMain, shape)
            // 켜고 끄는 칩 — 접근성·UI 테스트에 '선택됨(checked)'으로 보인다.
            .toggleable(value = selected, enabled = enabled, role = Role.Checkbox, onValueChange = { onClick() })
            .testTag(BitTags.HINT_CHIP)
            .padding(horizontal = BitDimens.hintChipPadH, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            hint.label,
            fontFamily = customFontFamily,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = 14.sp,
            color = if (selected) MuyeonColors.surface else MuyeonColors.textHead,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * [비트의 도움받아 자세한 진단하기] — 보라 #7A3FB0 · 흰 글씨. 비트 얼굴(정지)이 왼쪽 위로 버튼 위에 다 보이게 올라온다.
 *  [enabled]=false 면 눌림 막기(띄우는 중 연타 방지).
 */
@Composable
fun BitRefineCta(enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(top = BitDimens.ctaFaceHeight - BitDimens.ctaFaceOverlap)) {
        val shape = RoundedCornerShape(BitDimens.buttonRadius)
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = BitDimens.ctaHeight)
                .clip(shape)
                .background(MuyeonColors.bitMain)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .testTag(BitTags.CTA)
                .padding(start = BitDimens.ctaFaceStart + BitDimens.ctaFaceWidth, end = 16.dp, top = 12.dp, bottom = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                stringResource(R.string.bit_refine_cta),
                fontFamily = customFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = androidx.compose.ui.graphics.Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Image(
            painter = painterResource(R.drawable.bit_face),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .offset(x = BitDimens.ctaFaceStart, y = -(BitDimens.ctaFaceHeight - BitDimens.ctaFaceOverlap))
                .size(BitDimens.ctaFaceWidth, BitDimens.ctaFaceHeight),
        )
    }
}
