package com.muyeon.app.ui.earnloop.qna

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.earnloop.QnaGenre
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography

/** 장르 코드 → 이름(모르는 코드는 그대로). */
@Composable
fun qnaGenreLabel(code: String?): String? = when (QnaGenre.from(code)) {
    QnaGenre.BALLET -> stringResource(R.string.qna_genre_ballet)
    QnaGenre.MODERN -> stringResource(R.string.qna_genre_modern)
    QnaGenre.KOREAN -> stringResource(R.string.qna_genre_korean)
    QnaGenre.STREET -> stringResource(R.string.qna_genre_street)
    QnaGenre.ETC -> stringResource(R.string.qna_genre_etc)
    null -> code?.takeIf { it.isNotBlank() }
}

/** 상태 알약 — 채택 완료(OR700 흰 글자) · 마감 · 숨김(따뜻한 회색). 답변 대기는 알약 없음. */
@Composable
fun QnaStatusPill(status: String, modifier: Modifier = Modifier) {
    val (text, colors) = when (status) {
        "ADOPTED" -> stringResource(R.string.qna_status_adopted) to (MuyeonTone.OR700 to Color.White)
        "CLOSED" -> stringResource(R.string.qna_status_closed) to (MuyeonTone.WARM100 to MuyeonTone.WARM700)
        "HIDDEN" -> stringResource(R.string.qna_status_hidden) to (MuyeonTone.WARM100 to MuyeonTone.WARM700)
        else -> return
    }
    QnaPill(text, colors.first, colors.second, modifier)
}

@Composable
fun QnaPill(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Text(
        text, style = AppTypography.Caption12.copy(fontWeight = FontWeight.SemiBold), color = fg, maxLines = 1,
        modifier = modifier.background(bg, RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

/** 작은 글자 버튼(채택 · 신고 · 삭제 · 레슨 요청) — 높이 30 고정, 너비는 [width](같은 줄은 같은 너비), 글자 줄이지 않음. */
@Composable
fun QnaSmallButton(text: String, tag: String, width: Dp, filled: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Text(
        text, maxLines = 1, textAlign = TextAlign.Center,
        style = AppTypography.Caption12.copy(fontWeight = FontWeight.Bold),
        color = when { !enabled -> AppColors.TextDisabled; filled -> AppColors.TextOnPrimary; else -> MuyeonTone.OR800 },
        modifier = Modifier.testTag(tag).width(width).height(30.dp).clip(shape)
            .background(when { !enabled -> AppColors.SurfaceMuted; filled -> MuyeonTone.OR500; else -> MuyeonTone.OR50 })
            .semantics { role = Role.Button }.clickable(enabled = enabled, onClick = onClick).wrapContentHeight(),
    )
}
