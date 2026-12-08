package com.muyeon.app.ui.gift

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
 * ★ 2026-12-08 스타일 탭 칩 목록 안 이벤트 카드(시안 AdCards.dc.html '1. 사진 꽉 채움').
 *   커피 사진이 칸 전체 · 위아래 어둡게 — 위: [오픈 이벤트] 배지 + 흰 제목 2줄 · 아래: 기간 · 버튼 글.
 *   상태마다 따로 된 부품 — [GiftEventIntroCard](진행 중 · 비회원) · [GiftEventReachedCard](달성) · [GiftEventRequestedCard](요청 완료).
 *   [GiftEventCard] 는 상태에 맞는 부품 하나만 고른다. 모양(틀)은 [GiftAdCardFrame] 하나를 같이 쓴다(글자만 다르다).
 */

private val CardShape = RoundedCornerShape(10.dp)
/** 칸 높이 — 글 칸과 같은 224(시안). 큰 글자에서는 제목 2줄 · 아래 줄 1줄로 묶고 말줄임. */
private val CardHeight = 224.dp

@Composable
fun GiftEventCard(state: GiftCardUiState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    when (state) {
        is GiftCardUiState.Intro -> GiftEventIntroCard(state, onClick, modifier)
        is GiftCardUiState.Reached -> GiftEventReachedCard(state, onClick, modifier)
        is GiftCardUiState.Requested -> GiftEventRequestedCard(state, onClick, modifier)
    }
}

/** 진행 중 — "좋아요 10개면 커피 한 잔" · 기간 · [참여하기 ›]. */
@Composable
fun GiftEventIntroCard(state: GiftCardUiState.Intro, onClick: () -> Unit, modifier: Modifier = Modifier) {
    GiftAdCardFrame(
        title = stringResource(R.string.gift_card_ad_title, state.goal),
        left = periodText(state.period),
        right = stringResource(R.string.gift_card_cta),
        onClick = onClick,
        modifier = modifier.testTag("style.gift.intro"),
    )
}

/** 달성 — "좋아요 10개 달성!" · 기간 · [기프티콘 요청 ›]. */
@Composable
fun GiftEventReachedCard(state: GiftCardUiState.Reached, onClick: () -> Unit, modifier: Modifier = Modifier) {
    GiftAdCardFrame(
        title = stringResource(R.string.gift_card_reached, state.goal),
        left = periodText(state.period),
        right = stringResource(R.string.gift_card_request_cta),
        onClick = onClick,
        modifier = modifier.testTag("style.gift.reached"),
    )
}

/** 요청 완료 — "요청 완료" · 아래 줄 "확인 후 문자 발송"(오른쪽 비움). */
@Composable
fun GiftEventRequestedCard(state: GiftCardUiState.Requested, onClick: () -> Unit, modifier: Modifier = Modifier) {
    GiftAdCardFrame(
        title = stringResource(R.string.gift_card_requested),
        left = stringResource(R.string.gift_card_requested_sub),
        right = null,
        onClick = onClick,
        modifier = modifier.testTag("style.gift.requested"),
    )
}

/** 첫 스타일 올리기 — "오늘의 스타일 올리고 500P 받기" · [올리기 ›](글쓰기, 비회원은 로그인). */
@Composable
fun FirstPostRewardCard(amount: Long, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(min = CardHeight)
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
/** 기간 "12.9 ~ 3.8" — 읽지 못하면 빈 글. */
@Composable
private fun periodText(period: GiftPeriod?): String =
    if (period == null) "" else stringResource(R.string.gift_card_period, period.start, period.end)

/**
 * 틀 — 커피 사진이 칸 전체(가운데 자름) · 위아래 어둡게(글자 읽히게) · 왼쪽 위 배지 · 위에서 40 흰 제목 2줄 ·
 *   아래 12 줄(왼쪽 [left] · 오른쪽 굵게 [right]).
 */
@Composable
private fun GiftAdCardFrame(title: String, left: String, right: String?, onClick: () -> Unit, modifier: Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(CardHeight)
            .clip(CardShape)
            .background(GiftEventColors.Green)
            .clickable(onClick = onClick),
    ) {
        // 장식 사진 — 제목이 이미 내용을 말한다.
        Image(
            painterResource(R.drawable.gift_coffee), contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(*PhotoShade)))
        Column(Modifier.align(Alignment.TopStart).padding(start = 12.dp, end = 12.dp, top = 12.dp)) {
            GiftBadge()
            Text(
                title, fontFamily = customFontFamily, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = Color.White,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                // 배지(약 22) 아래 — 위에서 40(시안)
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(left, fontFamily = customFontFamily, fontSize = 12.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (right != null) Text(right, fontFamily = customFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
        }
    }
}

/** 위아래 어둡게(시안: 0% 0.75 → 45% 0 → 55% 0 → 100% 0.85). */
private val PhotoShade = arrayOf(
    0f to GiftEventColors.PhotoShade.copy(alpha = 0.75f),
    0.45f to GiftEventColors.PhotoShade.copy(alpha = 0f),
    0.55f to GiftEventColors.PhotoShade.copy(alpha = 0f),
    1f to GiftEventColors.PhotoShade.copy(alpha = 0.85f),
)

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
private fun GiftCta(text: String, color: Color) {
    Text(text, fontFamily = customFontFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = color)
}
