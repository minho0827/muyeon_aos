package com.muyeon.app.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.muyeon.app.R

/** Pretendard — 웹과 같은 글꼴(res/font). */
object AppFonts {
    val Pretendard = FontFamily(
        Font(R.font.pretendard_regular, FontWeight.Normal),
        Font(R.font.pretendard_medium, FontWeight.Medium),
        Font(R.font.pretendard_semibold, FontWeight.SemiBold),
        Font(R.font.pretendard_bold, FontWeight.Bold),
    )

    /** 주아 — 비트의 감정 이름에만(OFL 1.1, assets/licenses/jua_OFL.txt). */
    val Jua = FontFamily(Font(R.font.jua_regular, FontWeight.Normal))
}
