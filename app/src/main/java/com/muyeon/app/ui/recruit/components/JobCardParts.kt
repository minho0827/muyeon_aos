package com.muyeon.app.ui.recruit.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.SlotText
import com.muyeon.app.ui.recruit.RecruitLabels
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography

/**
 * 채용 공고 카드 조각 — 웹 components/muyeon/JobCardParts(NewBadge · DeadlineBadge · InfoLine).
 *   ★ 12-18 채용 카드([JobCardView])와 레슨을 찾는 회원 카드가 같이 쓴다.
 */
@Composable
fun JobNewBadge(modifier: Modifier = Modifier) = JobCardBadge(stringResource(R.string.home_new), JobBadgeColors.New, modifier)

/** 마감 배지 — D-n · 오늘 마감(3일 안 빨강) · 상시 모집. [deadline] 이 null 이면 그리지 않는다. */
@Composable
fun JobDeadlineBadge(deadline: RecruitLabels.Deadline?, modifier: Modifier = Modifier) {
    val d = deadline ?: return
    JobCardBadge(RecruitLabels.deadlineText(d), if (d.urgent) JobBadgeColors.Urgent else JobBadgeColors.Dim, modifier)
}

@Composable
fun JobCardBadge(text: String, bg: Color, modifier: Modifier = Modifier) =
    Text(text, style = AppTypography.Caption12, color = Color.White, maxLines = 1, modifier = modifier.background(bg, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp))

/** 📍 지역 · ⏰ 요일/시간 같은 카드 글 한 줄(값이 없어도 자리는 남긴다). */
@Composable
fun JobInfoLine(text: String?, modifier: Modifier = Modifier) = SlotText(text, AppTypography.Sub13, AppColors.TextSub, modifier)

/** 웹 JobBoard NewBadge · DeadlineBadge 색. */
object JobBadgeColors {
    val New = Color(0xE6F58232)
    val Urgent = Color(0xEBE2362D)
    val Dim = Color.Black.copy(alpha = 0.55f)
}
