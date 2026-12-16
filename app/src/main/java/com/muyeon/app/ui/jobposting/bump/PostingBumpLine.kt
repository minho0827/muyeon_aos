package com.muyeon.app.ui.jobposting.bump

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.format.DateTimeFormatter

/**
 * ★ 2026-12-17 내 공고 카드 아래 한 줄 — 끌어올리기(공개 중) 또는 반려(검수에서 내려감).
 *   스위치 꺼짐(값 없음)이면 아무것도 그리지 않는다.
 */
@Composable
fun PostingBumpLine(bump: PostingBump, tagKey: String, onBump: () -> Unit) {
    // 남은 시간은 1분마다 다시 센다(화면을 켜 둔 채 강조가 끝나도 바로 바뀐다).
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(bump) { while (true) { delay(60_000); now = Instant.now() } }
    val left = bump.highlightLeftMs(now)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) {
            if (left != null) HighlightNote(left, tagKey)
        }
        if (bump.canBump) BumpButton(stringResource(R.string.bump_button, PointsFormat.number(bump.cost)), true, "bump.go.$tagKey", onBump)
        else BumpButton(bump.nextToday(now)?.let { stringResource(R.string.bump_after, TIME.format(it.atZone(PostingBump.SEOUL))) }
            ?: stringResource(R.string.bump_tomorrow), false, "bump.wait.$tagKey") {}
    }
}

@Composable
private fun HighlightNote(leftMs: Long, tagKey: String) {
    val h = (leftMs / 3_600_000).toInt()
    val m = ((leftMs / 60_000) % 60).toInt().coerceAtLeast(1)
    val leftText = if (h > 0) stringResource(R.string.bump_left_hours, h) else stringResource(R.string.bump_left_minutes, m)
    Text(
        stringResource(R.string.bump_highlight_left, leftText), style = AppTypography.Caption12, color = MuyeonTone.OR800,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.testTag("bump.highlight.$tagKey").height(28.dp).background(MuyeonTone.OR50, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp).wrapContentHeight(),
    )
}

/** 카드 안 작은 버튼 — 높이 36 · 너비 140 고정(★ 12-17 "300P로 끌어올리기")(글자가 길면 말줄임, 글자 크기는 그대로). */
@Composable
private fun BumpButton(text: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Text(
        text, style = AppTypography.Sub13SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        color = if (enabled) MuyeonTone.OR800 else AppColors.TextDisabled,
        modifier = Modifier.testTag(tag).width(140.dp).height(36.dp).clip(shape)
            .background(if (enabled) MuyeonTone.OR50 else AppColors.SurfaceMuted)
            .border(1.dp, if (enabled) MuyeonTone.OR200 else AppColors.Divider, shape)
            .semantics { role = Role.Button }
            .clickable(enabled = enabled, onClick = onClick).wrapContentHeight(),
    )
}

/** 반려된 공고 — "반려됨" 회색 칩 · 사유 한 줄 · "200P 돌려줌". */
@Composable
fun PostingRejectLine(reject: PostingReject, tagKey: String) {
    Column(Modifier.fillMaxWidth().testTag("reject.$tagKey"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(R.string.reject_chip), style = AppTypography.Pill11, color = MuyeonTone.WARM700, maxLines = 1,
                modifier = Modifier.height(22.dp).background(MuyeonTone.WARM100, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp).wrapContentHeight(),
            )
            if (reject.refunded > 0) Text(
                stringResource(R.string.reject_refunded, PointsFormat.number(reject.refunded)), style = AppTypography.Caption12,
                color = MuyeonTone.OR700, maxLines = 1,
            )
            Spacer(Modifier.weight(1f))
        }
        reject.reason?.let {
            Text(stringResource(R.string.reject_reason, it), style = AppTypography.Caption12, color = AppColors.TextSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("H:mm")
