package com.muyeon.app.ui.bitconsult.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.quote.QuoteColors

/** 비트 상담 색 — 시제품 style.css 의 휴대폰 값. 주황·흰색·테두리는 앱 색(QuoteColors). */
object ConsultColors {
    val bg = QuoteColors.white
    val ink = Color(0xFF111214)
    val sub = Color(0xFF6B6C70)
    val muted = Color(0xFF77787D)
    val faint = Color(0xFF8E8F93)
    val bubble = Color(0xFFF1F2F4)
    val orange = QuoteColors.f58232
    val line = QuoteColors.cEAEAEA
    val glass = Color(0xFAF7F7F8)
    val glassLine = Color(0xFFE2E3E6)
    val chipLine = Color(0xFFDCDDE1)
    val dash = Color(0xFFA9ABB1)
    val pressed = Color(0x0F111214)
    val disabled = Color(0xFFDADCE0)
    val onDisabled = Color(0xFF55565B)
    val failed = Color(0xFFB0400A)
    val rated = Color(0xFFC55A0F)
    val safetyBg = Color(0xFFFFF1EC)
    val safetyLine = Color(0xFFF0B8A5)
    val noteBg = MuyeonColors.bitSoft
    val heart = MuyeonColors.bitMain
    val dim = Color(0x4D000000)
}

/** 글자 — 크기/줄 높이는 style.css, 글꼴은 앱(Pretendard). 한글 줄바꿈은 [KeepText]. */
fun consultText(size: Float, line: Float, color: Color = ConsultColors.ink, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = customFontFamily, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, color = color,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

/** 머리·입력칸의 반투명 바탕. */
fun Modifier.glass(shape: Shape) = clip(shape).background(ConsultColors.glass).border(1.dp, ConsultColors.glassLine, shape)

/** 선택 카드 점선. */
fun Modifier.dashedBorder(color: Color, radius: Dp) = drawBehind {
    val w = 1.dp.toPx()
    drawRoundRect(
        color, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(radius.toPx()),
        style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))),
    )
}

/** UI 확인용 표시. */
object ConsultTags {
    const val ENTRY_BUTTON = "bitc.entry"
    const val POPUP_YES = "bitc.popup.yes"
    const val POPUP_LATER = "bitc.popup.later"
    const val AGREE = "bitc.agree"
    const val INPUT = "bitc.input"
    const val SEND = "bitc.send"
    const val STOP = "bitc.stop"
    const val LIST = "bitc.list"
    const val JUMP = "bitc.jump"
    const val BACK = "bitc.back"
    const val MEMORY = "bitc.memory"
    const val NOTE = "bitc.note"
    const val NOTE_REMOVE = "bitc.note.remove"
}
