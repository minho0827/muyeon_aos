package com.muyeon.app.ui.earnloop.beet.grow.card

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.muyeon.app.ui.theme.AppColors

/** 비트 색에서 만드는 옅은 색들 — 길마다 [strong] 하나만 정하면 나머지가 따라온다. */
internal object BeetColors {
    /** [strong] 을 흰 바탕에 [part] 만큼 섞은 색. */
    fun tint(strong: Color, part: Float) = lerp(Color.White, strong, part)
    fun ink(strong: Color) = lerp(AppColors.TextHead, strong, .55f)
    val Idle = Color(0xFFDAD6DC)
    val Unknown = Color(0xFFF4F2F6)
    val UnknownText = Color(0xFF7A7380)
    val Off = Color(0xFFEDEBEE)
}
