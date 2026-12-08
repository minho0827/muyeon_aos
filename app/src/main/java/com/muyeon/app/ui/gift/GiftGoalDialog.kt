package com.muyeon.app.ui.gift

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonDialog
import com.muyeon.app.ui.theme.AppColors

/**
 * ★ 2026-12-08 좋아요 10개 달성 팝업(시안 Popup.dc.html) — 공통 [MuyeonDialog] 에 사진 머리를 얹는다.
 *   머리: 초록 띠(작은 글 · 큰 제목) + 커피 사진. 본문: 받기 가능 · 받는 번호 · 안내 3줄 · [나중에] [기프티콘 요청 보내기].
 *   요청 중에는 두 버튼과 바깥 닫기를 잠근다(두 번 요청 막기).
 */
@Composable
fun GiftGoalDialog(state: GiftPopupUiState.Open, onLater: () -> Unit, onRequest: () -> Unit) {
    MuyeonDialog(
        title = "",
        actions = emptyList(),
        force = state.requesting,
        header = { GiftGoalHeader(state.goal) },
        content = { GiftGoalBody(state, onLater, onRequest) },
        onDismiss = onLater,
    )
}

@Composable
private fun GiftGoalHeader(goal: Int) {
    Column(
        Modifier.fillMaxWidth().background(GiftEventColors.Green).padding(top = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            stringResource(R.string.gift_popup_eyebrow), fontFamily = customFontFamily, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            color = GiftEventColors.GreenSoft, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 20.dp),
        )
        Text(
            stringResource(R.string.gift_popup_title, goal), fontFamily = customFontFamily, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold,
            color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 20.dp),
        )
        // 장식 사진 — 화면 읽기에는 제목만으로 충분하다.
        Image(
            painterResource(R.drawable.gift_coffee), contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(180.dp),
        )
    }
}

@Composable
private fun GiftGoalBody(state: GiftPopupUiState.Open, onLater: () -> Unit, onRequest: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.gift_popup_sub), fontFamily = customFontFamily, fontSize = 17.sp, fontWeight = FontWeight.Bold,
            color = AppColors.TextHead, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        state.phoneMasked?.let { GiftPhoneRow(it) }
        Column {
            listOf(R.string.gift_popup_bullet_sms, R.string.gift_popup_bullet_vendor, R.string.gift_popup_bullet_order).forEach { id ->
                Text(stringResource(id), fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 19.sp, color = AppColors.TextSub)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GiftLaterButton(enabled = !state.requesting, onClick = onLater, modifier = Modifier.weight(1f))
            GiftRequestButton(enabled = !state.requesting, onClick = onRequest, modifier = Modifier.weight(2f))
        }
    }
}

/** 받는 번호 줄 — 가린 번호(010-****-1234). 번호가 없으면 줄을 그리지 않는다(요청 때 서버가 본인인증 번호 필요로 답한다). */
@Composable
private fun GiftPhoneRow(phone: String) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(GiftEventColors.PhoneBg).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(stringResource(R.string.gift_popup_phone_label), fontFamily = customFontFamily, fontSize = 14.sp, color = AppColors.TextSub)
        Text(phone, fontFamily = customFontFamily, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = AppColors.TextHead,
            modifier = Modifier.testTag("gift.popup.phone"))
    }
}

@Composable
private fun GiftLaterButton(enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.heightIn(min = 52.dp).clip(shape).border(1.dp, GiftEventColors.OutlineButton, shape).background(Color.White)
            .clickable(enabled = enabled, onClick = onClick).testTag("gift.popup.later").padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.gift_popup_later), fontFamily = customFontFamily, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            color = if (enabled) AppColors.TextHead else AppColors.TextDisabled, textAlign = TextAlign.Center)
    }
}

@Composable
private fun GiftRequestButton(enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Box(
        modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp)).background(if (enabled) AppColors.Primary else AppColors.TextDisabled)
            .clickable(enabled = enabled, onClick = onClick).testTag("gift.popup.request").padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.gift_popup_request), fontFamily = customFontFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold,
            color = Color.White, textAlign = TextAlign.Center)
    }
}
