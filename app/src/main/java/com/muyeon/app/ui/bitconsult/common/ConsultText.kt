package com.muyeon.app.ui.bitconsult.common

import android.graphics.Paint
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import com.muyeon.app.R
import com.muyeon.app.ui.bitconsult.room.BoldText

/** 비트 글 — `**굵게**` 를 읽는다. */
@Composable
fun ConsultText(raw: String, style: TextStyle, modifier: Modifier = Modifier, drawHeart: Boolean = !WhiteHeart.supported) =
    WordText(raw, remember(raw) { BoldText.parts(raw) }, style, modifier, null, drawHeart)

/** 서버 · 회원 글 — 있는 그대로. */
@Composable
fun KeepText(text: String, style: TextStyle, modifier: Modifier = Modifier, textAlign: TextAlign? = null) =
    WordText(text, remember(text) { listOf(BoldText.Part(text, false)) }, style, modifier, textAlign, !WhiteHeart.supported)

/**
 * 한글은 낱말 가운데서 줄을 바꾸지 않는다([keepWords]). 읽어 주기 · 화면 시험에는 원래 글([BoldText] 표시만 뺀 것)을 준다.
 *   흰 하트(🤍, 유니코드 12)는 안드로이드 9 이하 글꼴에 없어 네모로 보이므로, 이 기기 글꼴에 없으면([drawHeart]) 같은 모양 그림을 글자 자리에 넣는다.
 */
@Composable
private fun WordText(key: String, parts: List<BoldText.Part>, style: TextStyle, modifier: Modifier, textAlign: TextAlign?, drawHeart: Boolean) {
    val shown = remember(key, drawHeart) {
        buildAnnotatedString {
            parts.forEach { p ->
                val text = keepWords(p.text)
                if (p.bold) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { appendWithHeart(text, drawHeart) } else appendWithHeart(text, drawHeart)
            }
        }
    }
    val plain = remember(key) { AnnotatedString(parts.joinToString("") { it.text }) }
    Text(shown, modifier.clearAndSetSemantics { text = plain }, style = style, textAlign = textAlign, inlineContent = if (drawHeart) HeartInline else emptyMap())
}

/** 붙어 있는 한글 사이에 '줄 바꾸지 않음' 표시(폭 0)를 넣는다. 낱말 하나가 줄보다 길면 안드로이드가 알아서 자른다. */
internal fun keepWords(text: String): String = HANGUL_PAIR.replace(text, "$1\u2060")

private val HANGUL_PAIR = Regex("([가-힣])(?=[가-힣])")

private fun AnnotatedString.Builder.appendWithHeart(text: String, drawHeart: Boolean) {
    if (!drawHeart) { append(text); return }
    text.replace(WhiteHeart.EMOJI + "\uFE0F", WhiteHeart.EMOJI).split(WhiteHeart.EMOJI).forEachIndexed { i, part ->
        if (i > 0) appendInlineContent(HEART_ID, WhiteHeart.EMOJI)
        append(part)
    }
}

object WhiteHeart {
    const val EMOJI = "\uD83E\uDD0D"
    val supported: Boolean by lazy { Paint().hasGlyph(EMOJI) }
}

private const val HEART_ID = "whiteHeart"
private val HeartInline = mapOf(
    HEART_ID to InlineTextContent(Placeholder(1.15.em, 1.15.em, PlaceholderVerticalAlign.TextCenter)) {
        Image(painterResource(R.drawable.ic_bitc_white_heart), null, Modifier.fillMaxSize())
    },
)
