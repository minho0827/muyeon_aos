package com.muyeon.app.ui.invite

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonDialog
import com.muyeon.app.ui.theme.AppColors

/**
 * ★ 2026-12-09 친구 초대 이벤트 팝업(시안 C-2) — 공통 [MuyeonDialog] 에 그라데이션 머리를 얹는다(GiftGoalDialog 와 같은 구조).
 *   머리: 닫기 X · '무용연 친구 초대' 배지 · 제목 · 부제 · 발레리나 영상(도와준 수에 맞는 장면, 반복).
 *   본문: '도와준 친구 n / 목표명' + 사람 칸 · [친구 부르기] · '다시 보지 않기'.
 *   X · 바깥 · 뒤로 = 닫기(다음 날 다시).
 */
@Composable
fun InvitePopupDialog(state: InvitePopupUiState.Open, onClose: () -> Unit, onInvite: () -> Unit, onNeverShow: () -> Unit) {
    MuyeonDialog(
        title = "",
        actions = emptyList(),
        header = { InvitePopupHeader(state, onClose) },
        content = { InvitePopupBody(state, onInvite, onNeverShow) },
        onDismiss = onClose,
    )
}

@Composable
private fun InvitePopupHeader(state: InvitePopupUiState.Open, onClose: () -> Unit) {
    Box(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(InviteEventColors.GradientTop, InviteEventColors.GradientBottom))),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(top = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.invite_popup_badge), fontFamily = customFontFamily, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                color = InviteEventColors.Ink,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(InviteEventColors.BadgeBg).padding(horizontal = 12.dp, vertical = 5.dp),
            )
            Text(
                stringResource(R.string.invite_popup_title), fontFamily = customFontFamily, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold,
                color = InviteEventColors.Ink, textAlign = TextAlign.Center, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp),
            )
            Text(
                stringResource(R.string.invite_popup_sub, state.goal), fontFamily = customFontFamily, fontSize = 15.sp, lineHeight = 21.sp,
                color = InviteEventColors.InkSub, textAlign = TextAlign.Center, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp),
            )
            InviteStretchVideo(
                scene = InvitePopupRules.scene(state.qualified),
                modifier = Modifier.fillMaxWidth().height(220.dp).padding(top = 8.dp).testTag("invite.popup.video"),
            )
        }
        // 닫기 X — 누르는 자리 44dp.
        Box(
            Modifier.align(Alignment.TopEnd).padding(4.dp).size(44.dp).clip(RoundedCornerShape(50))
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.common_close), onClick = onClose).testTag("invite.popup.close"),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painterResource(R.drawable.ic_web_close), contentDescription = stringResource(R.string.common_close),
                colorFilter = ColorFilter.tint(InviteEventColors.InkSub), modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun InvitePopupBody(state: InvitePopupUiState.Open, onInvite: () -> Unit, onNeverShow: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        InviteProgressRow(state)
        Box(
            Modifier.padding(top = 14.dp).fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp)).background(AppColors.Primary)
                .clickable(role = Role.Button, onClick = onInvite).testTag("invite.popup.invite").padding(horizontal = 8.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.invite_popup_cta), fontFamily = customFontFamily, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                color = AppColors.TextOnPrimary, textAlign = TextAlign.Center)
        }
        Text(
            stringResource(R.string.invite_popup_never), fontFamily = customFontFamily, fontSize = 13.sp, color = AppColors.TextSub,
            modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onNeverShow)
                .testTag("invite.popup.never").padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

/** '도와준 친구 n / 목표명' + 사람 칸(채운 칸 = 도와준 수, 주황) — 칸 사이는 짧은 선으로 잇는다. */
@Composable
private fun InviteProgressRow(state: InvitePopupUiState.Open) {
    val label = stringResource(R.string.invite_popup_progress_label)
    val count = stringResource(R.string.invite_popup_progress_count, state.qualified, state.goal)
    val slots = InvitePopupRules.slots(state.goal)
    val filled = InvitePopupRules.filled(state.qualified, state.goal)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(InviteEventColors.ProgressBg)
            .padding(horizontal = 14.dp, vertical = 12.dp).testTag("invite.popup.progress"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            buildAnnotatedString {
                append(label)
                append(' ')
                withStyle(SpanStyle(color = AppColors.Primary, fontWeight = FontWeight.Bold)) { append(count) }
            },
            fontFamily = customFontFamily, fontSize = 15.sp, color = AppColors.TextHead, modifier = Modifier.weight(1f),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            repeat(slots) { i ->
                if (i > 0) Box(Modifier.width(8.dp).height(1.5.dp).background(InviteEventColors.SlotOff))
                InviteSlot(on = i < filled)
            }
        }
    }
}

/** 사람 칸 하나 — 앱 MY 탭 아이콘(ic_tab_my, 채운 사람)을 주황·회색으로 칠한다. */
@Composable
private fun InviteSlot(on: Boolean) {
    Image(
        painterResource(R.drawable.ic_tab_my), contentDescription = null,
        colorFilter = ColorFilter.tint(if (on) AppColors.Primary else InviteEventColors.SlotOff),
        modifier = Modifier.size(24.dp),
    )
}

