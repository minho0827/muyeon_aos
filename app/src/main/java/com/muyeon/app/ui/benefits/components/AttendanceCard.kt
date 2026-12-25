package com.muyeon.app.ui.benefits.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.BenefitsRules
import com.muyeon.app.ui.benefits.RewardAnchor
import com.muyeon.app.ui.benefits.motion.RewardAnchors
import com.muyeon.app.ui.benefits.motion.rewardAnchor
import com.muyeon.app.ui.components.MdButton
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.BenefitAttendance

/**
 * ★ 2026-12-16 출석 체크(시안 attend) — 제목 · 연속 일수 · 7칸 도장(3·6일째 2배) · [10P 받기].
 *   누르면 동전이 잔액으로 날아가고 오늘 도장이 튀어 오른다(0.6 → 1.3 → 1). 오늘 했으면 버튼 대신 '오늘 출석 완료'.
 */
@Composable
fun AttendanceCard(
    attendance: BenefitAttendance,
    busy: Boolean,
    stampPop: Boolean,
    anchors: RewardAnchors,
    onAttend: () -> Unit,
    onStampShown: () -> Unit,
    modifier: Modifier = Modifier,
    /** ★ 12-25 비트를 키우는 동안의 제목 · 설명. null 이면 지금 글 그대로. */
    words: Pair<String, String>? = null,
) {
    val filled = BenefitsRules.stampsFilled(attendance)
    val costs = com.muyeon.app.ui.points.rememberPointCosts()
    val base = BenefitsRules.attendBase(attendance)
    val bonus = base * costs.streakBonus
    Column(
        modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter).background(AppColors.Surface, RoundedCornerShape(Dimensions.cardRadius))
            .border(1.dp, AppColors.Divider, RoundedCornerShape(Dimensions.cardRadius))
            .padding(Dimensions.spacingL).testTag("benefits.attendance"),
        verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS)) {
                Text(words?.first ?: stringResource(R.string.benefits_attend_title), style = AppTypography.Section16, color = AppColors.TextHead)
                Text(words?.second ?: stringResource(R.string.benefits_attend_sub, costs.streakDays, PointsFormat.number(bonus)), style = AppTypography.Sub13, color = AppColors.TextSub)
            }
            if (attendance.streak > 0) {
                Text(
                    stringResource(R.string.benefits_attend_streak, attendance.streak), style = AppTypography.Caption12, color = AppColors.Primary,
                    modifier = Modifier.background(AppColors.PrimaryTint, CircleShape).padding(horizontal = Dimensions.spacingS, vertical = Dimensions.spacingXS),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            (1..BenefitsRules.STAMP_DAYS).forEach { day ->
                val today = attendance.checkedToday && day == filled
                Stamp(day, checked = day <= filled, pop = today && stampPop, doubleAmount = bonus, every = costs.streakDays, onPopShown = onStampShown)
            }
        }
        Box(Modifier.fillMaxWidth().rewardAnchor(anchors, RewardAnchor.ATTENDANCE)) {
            if (attendance.checkedToday) AttendDone(attendance.todayAmount) else AttendButton(attendance.todayAmount, busy, onAttend)
        }
    }
}

@Composable
private fun AttendButton(amount: Long, busy: Boolean, onAttend: () -> Unit) {
    MdButton(
        stringResource(R.string.benefits_attend_button, PointsFormat.number(amount)), onAttend,
        enabled = !busy, loading = busy, tag = "benefits.attend",
    )
}

@Composable
private fun AttendDone(amount: Long) {
    // ★ 12-17 A안(C15) — "10P 적립".
    MdButton(stringResource(R.string.benefits_attend_done, PointsFormat.number(amount)), {}, enabled = false, tag = "benefits.attendDone")
}

/** 도장 한 칸 — 찍은 날은 P 동전, 아니면 날짜 숫자. 3·6일째는 받는 포인트(★ 12-17 A안 "20P"). */
@Composable
private fun Stamp(day: Int, checked: Boolean, pop: Boolean, doubleAmount: Long, every: Int, onPopShown: () -> Unit) {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(pop) {
        if (!pop) return@LaunchedEffect
        scale.snapTo(0.6f)
        scale.animateTo(1f, keyframes { durationMillis = POP_MS; 1.3f at (POP_MS * 0.6f).toInt() })
        onPopShown()
    }
    val isDouble = BenefitsRules.isDoubleDay(day, every)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXS)) {
        Box(
            Modifier.size(STAMP).scale(scale.value)
                .background(if (checked) AppColors.PrimarySoft else AppColors.SurfaceMuted, CircleShape)
                .testTag(if (checked) "benefits.stamp.on.$day" else "benefits.stamp.$day"),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) Image(painterResource(R.drawable.ic_point_coin), contentDescription = null, modifier = Modifier.size(Dimensions.iconL))
            else Text(
                if (isDouble) stringResource(R.string.benefits_attend_double, PointsFormat.number(doubleAmount)) else day.toString(),
                style = AppTypography.Caption12, color = if (isDouble) MuyeonTone.OR700 else AppColors.TextHint, textAlign = TextAlign.Center,
            )
        }
        Text(stringResource(R.string.benefits_attend_day, day), style = AppTypography.Tiny10, color = AppColors.TextHint)
    }
}

private val STAMP = 36.dp
private const val POP_MS = 400
