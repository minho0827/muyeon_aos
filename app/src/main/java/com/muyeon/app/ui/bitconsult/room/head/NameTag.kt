package com.muyeon.app.ui.bitconsult.room.head

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bitconsult.common.ConsultColors
import com.muyeon.app.ui.bitconsult.common.consultText
import com.muyeon.app.ui.bitconsult.common.glass
import com.muyeon.app.ui.bitconsult.common.tagShadow

/** 비트 앞의 이름표 — 쉴 때는 이름만, 기다리는 동안만 아래로 늘어난다. */
@Composable
fun NameTag(name: String, label: HeadLabel, modifier: Modifier = Modifier) {
    // 방을 열 때부터 있던 글자는 나타나는 움직임 없이.
    val shown = remember { mutableStateOf(false) }
    Column(
        modifier.tagShadow(RADIUS).glass(RoundedCornerShape(RADIUS))
            .animateContentSize(tween(GROW_MS, easing = Overshoot), Alignment.TopCenter)
            .widthIn(min = 54.dp, max = 180.dp).padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(name, style = consultText(14f, 17f, weight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
        label.text()?.let { StatusText(it, appear = shown.value) }
        LaunchedEffect(Unit) { shown.value = true }
    }
}

/** 상태 글자 — 바뀔 때 흐릿했다가 또렷해진다. */
@Composable
private fun StatusText(text: String, appear: Boolean) {
    val clear = remember { Animatable(if (appear) 0f else 1f) }
    val first = remember { text }
    LaunchedEffect(text) {
        if (text == first) { clear.animateTo(1f, tween(GROW_MS)); return@LaunchedEffect }
        clear.snapTo(0f)
        clear.animateTo(1f, tween(SWAP_MS))
    }
    Text(
        text, style = consultText(12f, 17f, ConsultColors.muted), maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.blur(2.dp * (1f - clear.value), BlurredEdgeTreatment.Unbounded).graphicsLayer { alpha = clear.value },
    )
}

@Composable
private fun HeadLabel.text(): String? = when (this) {
    HeadLabel.None -> null
    HeadLabel.Ready -> stringResource(R.string.bitc_ready)
    is HeadLabel.Waiting -> status ?: stringResource(R.string.bitc_thinking)
}

private val RADIUS = 16.dp
private const val GROW_MS = 260
private const val SWAP_MS = 160
private val Overshoot = CubicBezierEasing(.3f, 1.35f, .5f, 1f)
