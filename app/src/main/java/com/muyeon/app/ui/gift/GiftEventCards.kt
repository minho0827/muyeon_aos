package com.muyeon.app.ui.gift

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.theme.AppColors

/*
 * ★ 2026-12-08 스타일 탭 칩 목록 안 카드(시안 Main.dc.html 'A. 피드 칸 카드').
 *   상태마다 따로 된 부품 — [GiftEventIntroCard](진행 중 · 비회원) · [GiftEventReachedCard](달성) · [GiftEventRequestedCard](요청 완료).
 *   [GiftEventCard] 는 상태에 맞는 부품 하나만 고른다. 모양(틀)은 [GiftCardFrame] 하나를 같이 쓴다.
 *   시안의 경품 줄 컵 아이콘은 넣지 않고 글자만(iOS 와 같게, 12-08 결정).
 */

private val CardShape = RoundedCornerShape(10.dp)
/** 시안 칸 높이 224 — 큰 글자에서는 늘어난다. */
private val CardMinHeight = 224.dp

@Composable
fun GiftEventCard(state: GiftCardUiState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    when (state) {
        is GiftCardUiState.Intro -> GiftEventIntroCard(state, onClick, modifier)
        is GiftCardUiState.Reached -> GiftEventReachedCard(state, onClick, modifier)
        is GiftCardUiState.Requested -> GiftEventRequestedCard(state, onClick, modifier)
    }
}

/** 진행 중 — "무용복 스타일 좋아요 10개" · 스타벅스 기프티콘 · 기간 · [참여하기 ›]. */
@Composable
fun GiftEventIntroCard(state: GiftCardUiState.Intro, onClick: () -> Unit, modifier: Modifier = Modifier) {
    GiftCardFrame(
        onClick, modifier.testTag("style.gift.intro"),
        top = { GiftBadge(); GiftCardTitle(stringResource(R.string.gift_card_title, state.goal)); GiftPrizeLine() },
        bottom = { GiftPeriodLine(state.period); GiftCta(stringResource(R.string.gift_card_cta), AppColors.Primary) },
    )
}

/** 달성 — "좋아요 10개 달성!" · [기프티콘 요청 ›]. */
@Composable
fun GiftEventReachedCard(state: GiftCardUiState.Reached, onClick: () -> Unit, modifier: Modifier = Modifier) {
    GiftCardFrame(
        onClick, modifier.testTag("style.gift.reached"),
        top = { GiftBadge(); GiftCardTitle(stringResource(R.string.gift_card_reached, state.goal)); GiftPrizeLine() },
        bottom = { GiftPeriodLine(state.period); GiftCta(stringResource(R.string.gift_card_request_cta), AppColors.Primary) },
    )
}

/** 요청 완료 — "요청 완료" · "확인 후 문자 발송". */
@Composable
fun GiftEventRequestedCard(state: GiftCardUiState.Requested, onClick: () -> Unit, modifier: Modifier = Modifier) {
    GiftCardFrame(
        onClick, modifier.testTag("style.gift.requested"),
        top = { GiftBadge(); GiftCardTitle(stringResource(R.string.gift_card_requested)); GiftPrizeLine() },
        bottom = { GiftPeriodLine(state.period); GiftCta(stringResource(R.string.gift_card_requested_sub), AppColors.TextSub) },
    )
}

/** 첫 스타일 올리기 — "오늘의 스타일 올리고 500P 받기" · [올리기 ›](글쓰기, 비회원은 로그인). */
@Composable
fun FirstPostRewardCard(amount: Long, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(min = CardMinHeight)
            .clip(CardShape)
            .background(AppColors.SurfaceMuted)
            .border(1.dp, AppColors.ChipBorder, CardShape)
            .clickable(onClick = onClick)
            .testTag("style.firstPost")
            .padding(horizontal = 14.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        GiftCardTitle(stringResource(R.string.first_post_card_title, amount.toInt()))
        GiftCta(stringResource(R.string.first_post_card_cta), AppColors.Primary)
    }
}

/** 틀 — 위 묶음(뱃지·제목·경품)은 위에, 아래 묶음(기간·버튼 글)은 칸 맨 아래에(칸이 224 보다 크면 사이가 벌어진다). */
@Composable
private fun GiftCardFrame(
    onClick: () -> Unit,
    modifier: Modifier,
    top: @Composable ColumnScope.() -> Unit,
    bottom: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(min = CardMinHeight)
            .clip(CardShape)
            .background(GiftEventColors.CardBg)
            .border(1.dp, GiftEventColors.CardBorder, CardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = top)
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = bottom)
    }
}

@Composable
private fun GiftBadge() {
    Text(
        stringResource(R.string.gift_card_badge),
        fontFamily = customFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1,
        modifier = Modifier.clip(CircleShape).background(AppColors.Primary).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
private fun GiftCardTitle(text: String) {
    Text(text, fontFamily = customFontFamily, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, color = AppColors.TextHead)
}

@Composable
private fun GiftPrizeLine() {
    Text(stringResource(R.string.gift_card_prize), fontFamily = customFontFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = GiftEventColors.Prize)
}

/** 기간 "12.9 ~ 3.8" — 읽지 못하면 줄을 그리지 않는다. */
@Composable
private fun GiftPeriodLine(period: GiftPeriod?) {
    if (period == null) return
    Text(stringResource(R.string.gift_card_period, period.start, period.end), fontFamily = customFontFamily, fontSize = 11.sp, color = AppColors.TextSub, maxLines = 1)
}

@Composable
private fun GiftCta(text: String, color: Color) {
    Text(text, fontFamily = customFontFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = color)
}
