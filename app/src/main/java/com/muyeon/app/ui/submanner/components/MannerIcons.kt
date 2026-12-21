package com.muyeon.app.ui.submanner.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.muyeon.domain.model.account.SubRatingForm

/*
 * ★ 2026-12-21 대타 평가 얼굴 · 자물쇠 — 웹 SubRating.js 의 SVG(24×24)를 그대로 옮겨 그린다(시스템 아이콘 안 씀).
 */

/** 얼굴 — 동그라미 r9 · 눈 r0.9 · 입은 기분마다(좋았어요 웃음 · 보통 일자 · 아쉬워요 내려간 입). */
@Composable
fun MoodFace(mood: String, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        fun p(x: Float, y: Float) = Offset(x * u, y * u)
        val stroke = Stroke(1.8f * u, cap = StrokeCap.Round)
        drawCircle(color, 9f * u, p(12f, 12f), style = stroke)
        drawCircle(color, 0.9f * u, p(9f, 10f))
        drawCircle(color, 0.9f * u, p(15f, 10f))
        val mouth = Path().apply {
            when (mood) {
                SubRatingForm.MOOD_GOOD -> {
                    moveTo(8.5f * u, 14.5f * u)
                    cubicTo(9.5f * u, 15.8f * u, 10.7f * u, 16.5f * u, 12f * u, 16.5f * u)
                    cubicTo(13.3f * u, 16.5f * u, 14.5f * u, 15.8f * u, 15.5f * u, 14.5f * u)
                }
                SubRatingForm.MOOD_BAD -> {
                    moveTo(8.5f * u, 16f * u)
                    cubicTo(9.5f * u, 14.8f * u, 10.7f * u, 14.2f * u, 12f * u, 14.2f * u)
                    cubicTo(13.3f * u, 14.2f * u, 14.5f * u, 14.8f * u, 15.5f * u, 16f * u)
                }
                else -> { moveTo(8.5f * u, 15f * u); lineTo(15.5f * u, 15f * u) }
            }
        }
        drawPath(mouth, color, style = stroke)
    }
}

/** 자물쇠 — 몸통(5,11 · 14×9 · 모서리 2) + 고리(8,11 → 8,8 반원 → 16,8 → 16,11). */
@Composable
fun LockGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = Stroke(2f * u, cap = StrokeCap.Round)
        drawRoundRect(color, Offset(5f * u, 11f * u), Size(14f * u, 9f * u), CornerRadius(2f * u), style = stroke)
        val shackle = Path().apply {
            moveTo(8f * u, 11f * u)
            lineTo(8f * u, 8f * u)
            arcTo(Rect(8f * u, 4f * u, 16f * u, 12f * u), 180f, 180f, false)
            lineTo(16f * u, 11f * u)
        }
        drawPath(shackle, color, style = stroke)
    }
}
