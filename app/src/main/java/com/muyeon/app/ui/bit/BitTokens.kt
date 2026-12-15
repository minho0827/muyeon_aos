package com.muyeon.app.ui.bit

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import kotlin.math.PI

/**
 * ★ 2026-12-15 비트 대화 화면 수치·색·글자·움직임 — PACERA 페이서 대화방(ui/concierge/ConciergeTokens.kt) 값을 그대로 옮김.
 *   색은 페이서 라이트 팔레트(무용연 앱은 라이트 고정 — MuyeonTokens '다크모드 미지원'). 강조 주황만 무용연 primary.
 */
@Immutable
object BitColors {
    val bg = Color(0xFFFFFFFF)
    val surface1 = Color(0xFFF2F3F5)
    val surface2 = Color(0xFFE8EAED)
    val surface3 = Color(0xFFDCDFE3)
    val badge = Color(0xFFD5D8DC)
    val glass = Color(0xFFFFFFFF).copy(alpha = 0.97f)
    val glassBorder = Color(0xFFE3E4E7)
    val skeleton = Color(0xFFECEDEF)
    val textPrimary = Color(0xFF111214)
    val textSecondary = Color(0xFF6B6C70)
    val textTertiary = Color(0xFF8A8B90)
    val placeholder = Color(0xFF8E8F93)
    val sendDisabled = Color(0xFFE3E4E7)
    val onSendDisabled = Color(0xFFA9AAAE)
    val sendActive = Color(0xFF111214)
    val onSendActive = Color(0xFFF5F5F7)
    val userBubble = MuyeonColors.primary
    val onUserBubble = Color(0xFF111214)
    val accent = MuyeonColors.primary
    val main = MuyeonColors.bitMain
    val onMain = Color.White
    val soft = MuyeonColors.bitSoft
    val disabledButton = Color(0xFFE3E4E7)
    val onDisabledButton = Color(0xFFA9AAAE)
}

/** 글자 단계 — 페이서 크기·줄 피치 그대로, 글꼴만 무용연(customFontFamily). */
object BitType {
    private fun style(size: TextUnit, line: TextUnit, weight: FontWeight = FontWeight.Normal) = TextStyle(
        fontFamily = customFontFamily,
        fontSize = size,
        lineHeight = line,
        fontWeight = weight,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )

    val headline = style(16.sp, 20.sp, FontWeight.SemiBold)
    val body = style(16.sp, 22.sp)
    val callout = style(15.sp, 20.sp)
    val caption = style(13.sp, 17.sp)
    val button = style(16.sp, 20.sp, FontWeight.Bold)
}

object BitDimens {
    val screenH = 16.dp
    val headerHeight = 56.dp
    val headerButton = 44.dp
    val headerAvatar = 32.dp
    val agentAvatar = 32.dp
    val avatarGap = 8.dp

    val bubbleRadius = 20.dp
    val bubblePadH = 16.dp
    val bubblePadV = 12.dp
    val agentMax = 348.dp
    const val AGENT_MAX_FRACTION = 348f / 402f
    val choiceCardMax = 312.dp
    const val CHOICE_CARD_FRACTION = 312f / 402f
    val userMax = 282.dp
    const val USER_MAX_FRACTION = 282f / 402f
    val otherSenderGap = 16.dp

    val typingWidth = 48.dp
    val typingHeight = 32.dp
    val typingDot = 6.dp
    val typingDotGap = 3.dp
    val typingBounce = 5.dp

    val cardRadius = 20.dp
    val cardPad = 16.dp
    val rowInset = 8.dp
    val rowRadius = 14.dp
    val rowGap = 4.dp
    val rowPadV = 9.dp
    val rowPadEnd = 12.dp
    val badge = 24.dp
    val badgeRadius = 6.dp
    val badgeToText = 10.dp

    val inputMinHeight = 52.dp
    val inputSide = 16.dp
    val inputPadStart = 20.dp
    val inputPadEnd = 7.dp
    val sendButton = 38.dp
    val sendIcon = 18.dp
    val inputBorder = 1.dp
    const val INPUT_MAX_LINES = 6

    val scrollButton = 44.dp
    val scrollButtonEnd = 12.dp

    val bottomBarPadV = 12.dp
    val buttonHeight = 52.dp
    val buttonRadius = 12.dp

    /** 위저드 비트 버튼 — 얼굴 너비(원본 760×650 비율), 버튼 위로 얼굴 전체가 보이게. */
    /** 상황 그림(돋보기·손 흔들기·별·생각) — 비율 맞춤. */
    val poseWidth = 96.dp
    val poseHeight = 80.dp
    val ctaFaceWidth = 56.dp
    val ctaFaceHeight = 48.dp
    val ctaFaceStart = 12.dp
    val ctaFaceOverlap = 10.dp
    val ctaHeight = 52.dp

    val hintChipMinHeight = 34.dp
    val hintChipPadH = 12.dp
    val hintChipGap = 8.dp
}

/** 화면 폭에 맞춘 최대 폭(작은 기기에서도 비율 유지). */
@Immutable
data class BitWidths(val agent: Dp, val choiceCard: Dp, val user: Dp) {
    companion object {
        fun forScreen(width: Dp) = BitWidths(
            agent = minOf(BitDimens.agentMax, width * BitDimens.AGENT_MAX_FRACTION),
            choiceCard = minOf(BitDimens.choiceCardMax, width * BitDimens.CHOICE_CARD_FRACTION),
            user = minOf(BitDimens.userMax, width * BitDimens.USER_MAX_FRACTION),
        )
    }
}

/** 움직임 — 페이서 §4 값 그대로. */
object BitMotion {
    private fun stiffness(response: Float): Float = ((2 * PI / response) * (2 * PI / response)).toFloat()
    fun <T> sendSpring(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = stiffness(0.35f))
    fun <T> arriveSpring(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = stiffness(0.4f))
    const val INPUT_GROW_MS = 150
    const val STATUS_FADE_MS = 100
    const val SEND_FADE_MS = 200
    val sendRise = 60.dp
    val arriveRise = 80.dp
    const val TYPING_PERIOD_MS = 1200
    const val TYPING_STAGGER_MS = 200
    const val TYPING_BOUNCE_MS = 600
    const val TYPING_IN_MS = 150
    const val DIM_MS = 200
    const val SCROLL_BUTTON_MS = 200
    const val SKELETON_PERIOD_MS = 1200
    val EaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)
    val EaseInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
}
