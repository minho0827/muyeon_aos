package com.muyeon.app.ui.submanner

import androidx.compose.ui.graphics.Color
import com.muyeon.app.ui.common.MuyeonTone

/**
 * ★ 2026-12-21 대타 매너 온도 · 대타 평가 색 — 웹 components/muyeon/subManner/SubManner.scss 와 같은 값.
 *   주황 톤온톤 + 따뜻한 회색만(초록·빨강 안 씀). 같은 값이 [MuyeonTone] 에 있으면 그것을 쓴다.
 */
object MannerTone {
    /** 40℃ 이상 · 온도 숫자 · 고른 글자. */
    val Hot = Color(0xFFC95300)
    /** 36.5℃ 이상 · 고른 테두리. */
    val Warm = MuyeonTone.OR500
    /** 36.5℃ 아래. */
    val Mild = Color(0xFFFFA262)
    /** 관·구슬 바탕 · 고른 얼굴 바탕 · 페이 상자 바탕. */
    val TubeBg = MuyeonTone.OR50
    val TubeBorder = Color(0xFFFFCAA5)
    /** 36.5 점선 눈금 · 흐린 안내 글자. */
    val Tick = Color(0xFFA89E96)
    /** 라벨 · 보조 글자. */
    val Label = Color(0xFF8A7F76)
    /** 버튼·칩 기본 테두리. */
    val Line = Color(0xFFE6DED7)
    /** 버튼·칩 기본 글자. */
    val Ink = Color(0xFF4A433D)
    /** 고른 칩 바탕. */
    val ChipOn = com.muyeon.app.ui.common.MuyeonColors.tileHeld
    /** 많이 받은 좋은 점 칩 바탕(읽기). */
    val TagBg = Color(0xFFFDEEE3)
    /** 안내 상자 바탕 · 글자. */
    val InfoBg = Color(0xFFF8F5F2)
    val InfoText = Color(0xFF6D6560)
    /** 상대 평가 상자 테두리 · 줄 구분선. */
    val CardLine = Color(0xFFF0E8E1)
    val RowLine = Color(0xFFF2EDE8)

    /** 웹 thermoColor — 40 이상 진한 주황, 36.5 이상 주황, 아래는 연한 주황. */
    fun of(t: Double): Color = when {
        t >= 40.0 -> Hot
        t >= com.muyeon.domain.model.account.SubManner.BASE -> Warm
        else -> Mild
    }
}
