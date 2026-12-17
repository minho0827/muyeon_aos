package com.muyeon.app.ui.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.BrandTopBar
import com.muyeon.app.ui.components.ChipOption
import com.muyeon.app.ui.components.SegmentToggle
import com.muyeon.app.ui.benefits.components.PointCoin
import com.muyeon.app.ui.home.HomeMode
import com.muyeon.app.ui.theme.AppColors

/**
 * 홈 위 바 — [DANCE] [강사 | 레슨] [🔔(안 읽음 점)] [✈ 채팅(안 읽음 점)]. 지역 고르기는 MY 로 옮겼다(사용자 결정).
 *   ★ 2026-11-08 채팅은 떠 있는 버튼 대신 알림 옆 인스타그램식 종이비행기 아이콘(로그인했을 때만).
 *   ★ 2026-12-17 알림 종 왼쪽 P 동전(에이블리 홈 오른쪽 위처럼) → 혜택. [onPoints] 가 null 이면(비회원 · 포인트 꺼짐) 칸 자체가 없다.
 */
@Composable
fun HomeTopBar(
    mode: HomeMode, onMode: (HomeMode) -> Unit, unread: Int, onBell: () -> Unit,
    chatUnread: Int, onChat: (() -> Unit)?, modifier: Modifier = Modifier,
    onPoints: (() -> Unit)? = null,
) {
    BrandTopBar(
        modifier,
        center = {
            SegmentToggle(
                listOf(ChipOption(HomeMode.TEACHERS.name, stringResource(R.string.home_mode_teachers)), ChipOption(HomeMode.LESSONS.name, stringResource(R.string.home_mode_lessons))),
                mode.name, { onMode(HomeMode.valueOf(it)) },
            )
        },
    ) {
        if (onPoints != null) HomePointsButton(onPoints)
        Box(Modifier.size(36.dp).clickable(onClick = onBell), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_web_bell), stringResource(R.string.home_notifications), tint = AppColors.TextHead, modifier = Modifier.size(26.dp))
            if (unread > 0) Box(Modifier.align(Alignment.TopEnd).offset(x = (-4).dp, y = 4.dp).size(7.dp).background(AppColors.Danger, CircleShape))
        }
        if (onChat != null) Box(Modifier.size(36.dp).clickable(onClick = onChat), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_chat_bubble), stringResource(R.string.home_chat), tint = AppColors.TextHead, modifier = Modifier.size(25.dp))
            // 안 읽은 채팅이 있으면 점(알림 종과 같은 모양) — 소켓으로 새 메시지가 오면 바로 켜진다.
            if (chatUnread > 0) Box(Modifier.align(Alignment.TopEnd).offset(x = (-3).dp, y = 4.dp).size(7.dp).background(AppColors.Danger, CircleShape))
        }
    }
}

/** ★ 2026-12-17 P 동전 버튼 — 종 버튼과 같은 36dp 칸, 동전은 혜택 화면과 같은 그림(PointCoin, 주황·흰색 그대로). */
@Composable
private fun HomePointsButton(onClick: () -> Unit) {
    val label = stringResource(R.string.home_points)
    Box(
        Modifier.size(36.dp).testTag("home.points")
            .semantics(mergeDescendants = true) { contentDescription = label }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        PointCoin(size = 24.dp)
    }
}
