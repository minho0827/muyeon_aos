package com.muyeon.app.ui.shopdm

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import kotlinx.coroutines.delay

/** 영상 분석 시간(0.1초 단위) — iOS 와 같은 값. */
object StyleDmTimings {
    /** 브라우저가 아래에서 다 올라오는 데 걸리는 시간(영상 5.6~5.8초). */
    const val BROWSER_ENTER_MS = 250L
    /** 줄은 브라우저가 다 올라온 뒤 0.1초 늦게(영상 5.8~5.9초). */
    const val BAR_DELAY_MS = BROWSER_ENTER_MS + 100L
    const val BAR_ENTER_MS = 200
    /** 시트는 0.2초에 올라오고(영상 7.9~8.1초) 인사말 말풍선은 0.5초 늦게 나타난다(영상 8.5~8.6초). */
    const val SHEET_ENTER_MS = 200
    const val GREETING_DELAY_MS = 500L
    const val GREETING_ENTER_MS = 100

    /** 줄 높이·좌우 여백·모서리(영상 수치). 웹 내용 아래 여백도 이만큼 잡는다. */
    const val BAR_HEIGHT_DP = 56
    const val BAR_MARGIN_DP = 16
    const val BAR_CORNER_DP = 20
    /** 줄이 차지하는 아래 자리(줄 높이 + 위아래 여백 8씩). */
    const val BAR_SLOT_DP = BAR_HEIGHT_DP + 16
}

private val BarBg = Color(0xFF1C1C1E)
private val BarButton = Color(0xFF3A3A3C)
private val BarSub = Color(0xFFAEAEB2)
private val Skeleton = Color(0xFFE9E9EC)
private val SkeletonBar = Color(0xFFD9D9DE)

/**
 * ★ 2026-12-05 쇼핑몰 화면 아래 떠 있는 글쓴이 줄(StyleDmBar).
 *   어두운 캡슐(좌우 16 · 모서리 20 · 높이 56) — 사진 36 · 이름(굵게) · 응답 라벨(회색) · [메시지 보내기].
 *   정보가 오기 전에는 같은 크기 뼈대(자리 고정), 못 그리면(옛 서버·내 글·차단·탈퇴) 아무것도 그리지 않는다.
 *   브라우저가 다 올라온 뒤 0.1초 늦게 아래에서 0.2초에 올라온다. 쇼핑몰 안에서 이동해도 자리를 지킨다.
 */
@Composable
fun StyleDmBar(bar: StyleDmBarState, onSend: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    if (bar is StyleDmBarState.Hidden) return
    // 처음 한 번만 올라온다(회전·다시 그리기에는 다시 하지 않는다).
    var entered by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!entered) { delay(StyleDmTimings.BAR_DELAY_MS); entered = true }
    }
    val hidden by animateFloatAsState(if (entered) 0f else 1f, tween(StyleDmTimings.BAR_ENTER_MS), label = "styleDmBar")
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = StyleDmTimings.BAR_MARGIN_DP.dp, vertical = 8.dp)
            .graphicsLayer { translationY = hidden * (size.height + 24.dp.toPx()) }
            .testTag("styleDmBar"),
    ) {
        when (bar) {
            is StyleDmBarState.Ready -> ReadyBar(bar.target, onSend, onClose)
            else -> SkeletonBar()
        }
    }
}

@Composable
private fun ReadyBar(t: StyleDmTarget, onSend: () -> Unit, onClose: () -> Unit) {
    val shape = RoundedCornerShape(StyleDmTimings.BAR_CORNER_DP.dp)
    val sub = t.responseRateLabel ?: t.responseLabel
    Row(
        Modifier
            .fillMaxWidth()
            .height(StyleDmTimings.BAR_HEIGHT_DP.dp)
            .shadow(8.dp, shape)
            .clip(shape)
            .background(BarBg)
            .padding(start = 10.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.muyeon.app.ui.quote.QuoteAvatar(t.recipient.image, t.recipient.name, 36.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                t.recipient.name, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp,
                color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            // 라벨이 없어도 두 줄 자리는 지킨다(invisible) — 이름 위치가 흔들리지 않게.
            Text(
                sub ?: " ", fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 15.sp,
                color = BarSub, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fadeAlpha(if (sub == null) 0f else 1f),
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            stringResource(R.string.shopdm_bar_send),
            fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp, color = Color.White, maxLines = 1,
            // 높이 고정 — 큰 글자에서도 버튼이 줄 위아래 끝에 닿지 않게.
            modifier = Modifier
                .height(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(BarButton)
                .clickable(onClick = onSend)
                .padding(horizontal = 14.dp)
                .wrapContentHeight()
                .testTag("styleDmBar.send"),
        )
        // ★ 2026-12-24 줄 오른쪽 끝 X — 이 화면을 나갔다 다시 들어올 때까지 숨긴다. 누르는 칸 40 × 줄 높이.
        Box(
            Modifier.width(40.dp).fillMaxHeight().clickable(onClick = onClose).testTag("styleDmBar.close"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_pv_close), stringResource(R.string.common_close), Modifier.size(18.dp), tint = BarSub)
        }
    }
}

/** 같은 크기 회색 뼈대 — 정보가 늦게 와도 자리가 흔들리지 않는다(영상 48.4초). */
@Composable
private fun SkeletonBar() {
    val shape = RoundedCornerShape(StyleDmTimings.BAR_CORNER_DP.dp)
    Row(
        Modifier.fillMaxWidth().height(StyleDmTimings.BAR_HEIGHT_DP.dp).clip(shape).background(Skeleton).padding(start = 10.dp, end = 42.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(SkeletonBar))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Box(Modifier.width(96.dp).height(12.dp).clip(RoundedCornerShape(6.dp)).background(SkeletonBar))
            Spacer(Modifier.height(6.dp))
            Box(Modifier.width(64.dp).height(10.dp).clip(RoundedCornerShape(5.dp)).background(SkeletonBar))
        }
        Box(Modifier.width(104.dp).height(36.dp).clip(RoundedCornerShape(12.dp)).background(SkeletonBar))
    }
}
