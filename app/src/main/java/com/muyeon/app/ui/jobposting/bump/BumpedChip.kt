package com.muyeon.app.ui.jobposting.bump

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.theme.AppTypography

/** ★ 2026-12-17 끌어올린 공고(24시간) 작은 칩 — OR100 바탕 · OR800 글자 · 높이 22 고정. 공개 목록 카드 세 종류가 같이 쓴다. */
@Composable
fun BumpedChip(modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.bump_chip), style = AppTypography.Pill11, color = MuyeonTone.OR800, maxLines = 1,
        modifier = modifier.testTag("bump.chip").height(22.dp).background(MuyeonTone.OR100, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp).wrapContentHeight(),
    )
}

/** 끌어올린 공고 카드 테두리 — OR300 1.5dp. 강조가 아니면 원래 테두리([fallback]). */
fun Modifier.bumpedBorder(highlighted: Boolean, shape: Shape, fallback: Modifier.() -> Modifier = { this }): Modifier =
    if (highlighted) this.border(1.5.dp, MuyeonTone.OR300, shape).testTag("bump.highlighted") else fallback()
