package com.muyeon.app.ui.submanner.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.ui.submanner.MannerTone
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.account.SubManner
import java.util.Locale

/** 온도계 크기 — 웹 size-md(지원자 화면) · size-lg(MY). */
enum class ThermoSize(val bulb: Dp, val dot: Dp, val tube: Dp, val overlap: Dp, val value: TextUnit) {
    MD(22.dp, 14.dp, 12.dp, 6.dp, 20.sp),
    LG(30.dp, 20.dp, 16.dp, 8.dp, 28.sp),
}

/** 온도 글자 — 소수 한 자리(38.2). */
fun mannerText(t: Double): String = String.format(Locale.US, "%.1f", t)

/**
 * ★ 2026-12-21 대타 매너 온도계 — 웹 MannerThermo.js.
 *   윗줄: 라벨(왼쪽 · 한 줄 말줄임) + 「38.2℃」(오른쪽 · 굵게). 아랫줄: 구슬 + 가로 관(카드 폭에 맞춰 늘고 준다).
 *   30~45℃, 채움 = (t-30)/15, 36.5 자리에 점선 눈금. 아직 안 보이면(평가 3개 전) 36.5 + 「첫 온도 · 대타 n회」.
 *   관은 남은 폭을 모두 쓰므로 작은 화면에서도 카드 밖으로 나가지 않는다.
 */
@Composable
fun MannerThermo(manner: SubManner, modifier: Modifier = Modifier, size: ThermoSize = ThermoSize.MD, label: String? = null) {
    val t = manner.displayTemperature
    val text = mannerText(t)
    val sub = label ?: when {
        manner.shown -> stringResource(R.string.manner_label_default)
        manner.doneCount > 0 -> stringResource(R.string.manner_label_first_done, manner.doneCount)
        else -> stringResource(R.string.manner_label_first)
    }
    val a11y = if (manner.shown) stringResource(R.string.manner_a11y, text) else stringResource(R.string.manner_a11y_waiting, text)
    Column(
        modifier.fillMaxWidth().testTag("manner.thermo").semantics(mergeDescendants = true) { contentDescription = a11y },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                sub, style = AppTypography.Sub13, color = MannerTone.Label, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).testTag("manner.thermo.label"),
            )
            Text(
                stringResource(R.string.manner_value, text),
                style = AppTypography.Title20.copy(fontSize = size.value, lineHeight = size.value * 1.2f, fontWeight = FontWeight.ExtraBold),
                color = MannerTone.Hot, maxLines = 1, softWrap = false,
                modifier = Modifier.testTag("manner.thermo.value"),
            )
        }
        ThermoGauge(t, size, Modifier.fillMaxWidth().height(size.bulb).clearAndSetSemantics { })
    }
}

/** 구슬 + 관 — 모두 직접 그린다(시스템 아이콘 안 씀). */
@Composable
private fun ThermoGauge(t: Double, size: ThermoSize, modifier: Modifier) {
    val color = MannerTone.of(t)
    val pct = ((t - SubManner.MIN) / (SubManner.MAX - SubManner.MIN)).coerceIn(0.0, 1.0).toFloat()
    val mark = ((SubManner.BASE - SubManner.MIN) / (SubManner.MAX - SubManner.MIN)).toFloat()
    Canvas(modifier) {
        val border = 1.5.dp.toPx()
        val bulb = size.bulb.toPx()
        val tubeH = size.tube.toPx()
        val left = bulb - size.overlap.toPx()
        val tubeW = (this.size.width - left).coerceAtLeast(0f)
        val top = (this.size.height - tubeH) / 2f
        val r = tubeH / 2f
        // 관 바탕 + 테두리(왼쪽 끝은 구슬 밑에 숨는다)
        drawRoundRect(MannerTone.TubeBg, Offset(left, top), Size(tubeW, tubeH), CornerRadius(r))
        drawRoundRect(
            MannerTone.TubeBorder, Offset(left + border / 2, top + border / 2), Size(tubeW - border, tubeH - border),
            CornerRadius(r), style = Stroke(border),
        )
        // 채움 — 위아래 2dp 안쪽, 오른쪽 끝 둥글게
        val inset = 2.dp.toPx() + border / 2
        val fillW = tubeW * pct
        if (fillW > 0f) {
            drawRoundRect(color, Offset(left, top + inset), Size(fillW, tubeH - inset * 2), CornerRadius((tubeH - inset * 2) / 2f))
        }
        // 36.5 점선 눈금
        val x = left + tubeW * mark
        drawLine(
            MannerTone.Tick, Offset(x, top + border), Offset(x, top + tubeH - border), strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.dp.toPx())),
        )
        // 구슬
        val c = Offset(bulb / 2f, this.size.height / 2f)
        drawCircle(MannerTone.TubeBg, bulb / 2f, c)
        drawCircle(MannerTone.TubeBorder, bulb / 2f - border / 2, c, style = Stroke(border))
        drawCircle(color, size.dot.toPx() / 2f, c)
    }
}
