package com.muyeon.app.ui.earnloop.beet.grow.card

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.RewardAnchor
import com.muyeon.app.ui.benefits.motion.RewardAnchors
import com.muyeon.app.ui.benefits.motion.rewardAnchor
import com.muyeon.app.ui.earnloop.beet.grow.BeetText
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/** 하트 줄 — 간식을 주면 찬다. 한 번에 여러 칸이 차면 왼쪽부터 차례로 튀고, 다 차면 포인트로 바꾼다. */
@Composable
internal fun BeetHearts(cells: Int, goal: Int, note: BeetText, strong: Color, popMs: Int, anchors: RewardAnchors) {
    val state = stringResource(R.string.beet_grow_heart_state, goal, cells)
    var before by remember { mutableIntStateOf(cells) }
    LaunchedEffect(cells) { before = cells }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
        Text(stringResource(R.string.beet_grow_heart), style = AppTypography.Body14, color = AppColors.TextHead)
        Row(Modifier.rewardAnchor(anchors, RewardAnchor.HEARTS).testTag("beet.cells").semantics { contentDescription = state }, horizontalArrangement = Arrangement.spacedBy(HEART_GAP)) {
            repeat(goal) { i -> BeetHeart(if (i < cells) strong else BeetColors.tint(strong, .24f), Modifier.beetPop(if (i < cells) 1 else 0, popMs + (i - before).coerceAtLeast(0) * STAGGER_MS)) }
        }
        Text(note.text(), style = AppTypography.Body14SemiBold, color = BeetColors.ink(strong), maxLines = 2, modifier = Modifier.weight(1f).testTag("beet.hearts.note"), textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}

@Composable
internal fun BeetHeart(color: Color, modifier: Modifier = Modifier) = Icon(painterResource(R.drawable.ic_beet_heart), null, modifier.size(HEART_W, HEART_H), tint = color)

@Composable
internal fun BeetText.text(): String = if (n == null) stringResource(res) else stringResource(res, n)

private const val STAGGER_MS = 60
internal val HEART_W = 19.dp
internal val HEART_H = 18.dp
internal val HEART_GAP = 5.dp
