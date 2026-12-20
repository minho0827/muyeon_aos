package com.muyeon.app.ui.chat.dealbar

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.muyeon.app.R
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.common.MuyeonSize
import com.muyeon.app.theme.customFontFamily

/**
 * ★ 2026-11-14 상단 고정 바의 버튼 한 개(당근 '약속잡기' 캡슐, iOS DealBarActionButton 1:1).
 *  [primary] = 내 차례의 첫 버튼 — 주황 채움. 나머지는 흰 바탕 + 테두리.
 */
@Composable
fun DealBarActionButton(
    action: DealAction,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** ★ 2026-12-14 예약금 강조 — 주황 테두리(링) + 오른쪽 위 빨간 점. */
    highlighted: Boolean = false,
    /** ★ 2026-12-14 요청 중 — 누를 수 없고 흐리게. */
    enabled: Boolean = true,
    /**
     * ★ 2026-12-14 예약금 버튼이 든 줄 — 크기 규칙(MuyeonSize) 적용: 높이 40 · 아이콘 16 · 간격 4 · 안쪽 여백 8 · 글자 14 고정.
     *   글자가 길면 줄이지 않고 한 줄 말줄임. 예약금 없는 줄은 예전 그대로.
     */
    sized: Boolean = false,
) {
    val shape = RoundedCornerShape(if (sized) MuyeonSize.dealButtonRadius else 10.dp)
    val bg = if (primary) (if (sized) MuyeonTone.OR500 else MuyeonColors.primary) else Color.White
    val fg = if (primary) Color.White else MuyeonColors.textHead
    val border = when {
        highlighted -> Modifier.border(if (sized) MuyeonSize.highlightRing else 2.dp, MuyeonTone.OR500, shape)
        primary -> Modifier
        else -> Modifier.border(1.dp, MuyeonColors.border, shape)
    }
    val iconSize = if (sized) MuyeonSize.dealButtonIcon else 17.dp
    Box(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(MuyeonSize.dealButtonHeight)
                .clip(shape)
                .background(bg)
                .then(border)
                .fadeAlpha(if (enabled) 1f else 0.5f)
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = if (sized) MuyeonSize.dealButtonPadH else 12.dp)
                .testTag("dealbar.${action.name}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (sized) MuyeonSize.dealButtonIconGap else 6.dp, Alignment.CenterHorizontally),
        ) {
            if (action.isDeposit) {
                // 시스템 아이콘 금지 — 직접 만든 원화 동전(ic_deposit_won), 색은 글자색을 따른다.
                Icon(painterResource(R.drawable.ic_deposit_won), null, tint = fg, modifier = Modifier.size(iconSize))
            } else {
                Icon(iconOf(action), null, tint = fg, modifier = Modifier.size(iconSize))
            }
            Text(
                action.labelRes?.let { stringResource(it) } ?: action.label, color = fg, maxLines = 1, softWrap = false,
                overflow = TextOverflow.Ellipsis,
                fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 17.sp,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        if (highlighted) {
            val dotDesc = stringResource(R.string.deposit_highlight_dot)
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    // 크기 규칙: 버튼 오른쪽 위 모서리 안쪽에 겹친다(버튼 크기를 바꾸지 않음).
                    .offset(x = if (sized) (-4).dp else 2.dp, y = if (sized) 4.dp else (-2).dp)
                    .size(MuyeonSize.highlightDot)
                    .clip(CircleShape)
                    // 색 규칙: 빨간 점 금지 — OR600 점 + 흰 테두리 1.5.
                    .background(MuyeonTone.OR600)
                    .border(MuyeonSize.highlightRing, Color.White, CircleShape)
                    .semantics { contentDescription = dotDesc }
                    .testTag("dealbar.${action.name}.dot"),
            )
        }
    }
}

private fun iconOf(a: DealAction): ImageVector = when (a) {
    DealAction.VIEW_QUOTES, DealAction.VIEW_MY_QUOTE -> Icons.Filled.Description
    DealAction.ACCEPT, DealAction.HIRE -> Icons.Filled.HowToReg
    DealAction.SCHEDULE -> Icons.Filled.CalendarMonth
    DealAction.CHECK_PROPOSAL -> Icons.Filled.EventAvailable
    DealAction.VIEW_LESSON -> Icons.Filled.EventAvailable
    DealAction.COMPLETE_LESSON -> Icons.Filled.CheckCircle
    DealAction.REVIEW -> Icons.Filled.EditNote
    DealAction.CALL -> Icons.Filled.Call
    DealAction.ACADEMY_INFO -> Icons.Filled.School
    // 예약금 버튼은 위에서 ic_deposit_won 으로 그린다(여기 오지 않는다).
    DealAction.DEPOSIT_PAY, DealAction.DEPOSIT_ASK, DealAction.DEPOSIT_SET, DealAction.DEPOSIT_CHANGE -> Icons.Filled.Description
}
