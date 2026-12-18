package com.muyeon.app.ui.reqlist

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect

/**
 * ★ 2026-12-18 요청 카드 색 — 채용 공고 사진 없을 때 쓰는 썸네일 바탕색(전공별)보다 한 단계 더 연한 값(시안 JOBC 그대로).
 *   무용연 주황 톤온톤 규칙의 예외(사용자 결정 12-18): 이 목록 · 상세 시트 · 견적 작성 화면만.
 *   [c1]→[c2](62%)→[c3] 135도 그라데이션 바탕 · [acc] 전공 진한 색(전공 칩 · 버튼 · 물결).
 */
data class ReqPalette(val c1: Color, val c2: Color, val c3: Color, val acc: Color) {
    /** 135도(왼쪽 위 → 오른쪽 아래) — 시안 linear-gradient(135deg, c1 0%, c2 62%, c3 100%). */
    fun brush(size: Size): Brush = Brush.linearGradient(
        0f to c1, 0.62f to c2, 1f to c3,
        start = Offset.Zero, end = Offset(size.width, size.height),
    )

    /** 버튼 — 전공 색 → 78% 섞은 흰색(시안 linear-gradient(135deg, acc, acc 78% + #fff)). */
    val buttonBrush: Brush get() = Brush.linearGradient(listOf(acc, mix(acc, Color.White, 0.22f)))

    /** 작성 화면 요청 요약 바탕(전공 색 6%). */
    val soft: Color get() = mix(Color.White, acc, 0.06f)

    /** 작은 전공 칩 바탕(전공 색 10%). */
    val chipBg: Color get() = mix(Color.White, acc, 0.10f)

    companion object {
        val Ink = Color(0xFF221A15)
        val Sub = Color(0xFF7A6A60)
        val Deadline = Color(0xFFC2540F)
        val Muted = Color(0xFF8E7F75)
        val PageBg = Color(0xFFF6F4F2)

        private val BALLET = ReqPalette(Color(0xFFFEF4F7), Color(0xFFFDEEF3), Color(0xFFFAE4EC), Color(0xFFB8406A))
        private val MODERN = ReqPalette(Color(0xFFF4F7FE), Color(0xFFEEF2FD), Color(0xFFE4EAFB), Color(0xFF4560C4))
        private val KOREAN = ReqPalette(Color(0xFFF3FAF5), Color(0xFFEDF6F0), Color(0xFFE2F0E7), Color(0xFF3B8350))
        private val PRACTICAL = ReqPalette(Color(0xFFF8F4FE), Color(0xFFF3EEFD), Color(0xFFEAE2FB), Color(0xFF6E4FCF))
        private val BARRE = ReqPalette(Color(0xFFFFF7EF), Color(0xFFFEF2E7), Color(0xFFFCE8D7), Color(0xFFC9632A))
        private val OTHER = ReqPalette(Color(0xFFF8F7FB), Color(0xFFF3F1F7), Color(0xFFEAE7F1), Color(0xFF5F5776))

        /** 전공 id → 색(발레 분홍 · 현대무용 파랑 · 한국무용 초록 · 실용무용 보라 · 바레 살구 · 그 밖 연보라회색). */
        fun of(categoryId: String?): ReqPalette = when (categoryId) {
            "ballet" -> BALLET
            "modern" -> MODERN
            "korean" -> KOREAN
            "practical" -> PRACTICAL
            "barre" -> BARRE
            else -> OTHER
        }

        fun mix(a: Color, b: Color, t: Float): Color = Color(
            red = a.red + (b.red - a.red) * t,
            green = a.green + (b.green - a.green) * t,
            blue = a.blue + (b.blue - a.blue) * t,
            alpha = 1f,
        )
    }
}

/**
 * D 물결 — 칸 아래쪽에 전공 색 7~9% 타원 셋(시안 rl-p-wave). 그림 파일 없이 그린다.
 *   CSS radial-gradient(ellipse rx% ry% at cx% cy%) 를 그대로 옮겼다(반지름 = 칸 너비 · 높이 비율).
 */
fun DrawScope.drawReqWave(acc: Color) = clipRect {
    fun oval(rx: Float, ry: Float, cx: Float, cy: Float, a: Float) {
        val w = size.width; val h = size.height
        drawOval(acc.copy(alpha = a), topLeft = Offset(w * (cx - rx), h * (cy - ry)), size = Size(w * rx * 2, h * ry * 2))
    }
    oval(0.95f, 0.34f, 0.70f, 1.04f, 0.09f)
    oval(0.70f, 0.30f, 1.05f, 0.92f, 0.08f)
    oval(0.55f, 0.22f, 0.20f, 1.12f, 0.07f)
}
