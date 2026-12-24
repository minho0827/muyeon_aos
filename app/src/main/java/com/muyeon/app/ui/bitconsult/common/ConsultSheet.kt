package com.muyeon.app.ui.bitconsult.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.portfolio.FullScreenDialog

/** 화면 전체를 덮는 어두운 바탕 — 바깥을 누르거나 뒤로가면 [onDismiss]. */
@Composable
fun ConsultDim(onDismiss: () -> Unit, dismissOnOutside: Boolean = true, content: @Composable () -> Unit) {
    FullScreenDialog(dark = false, onDismiss = onDismiss) {
        val fade = remember { Animatable(0f) }
        LaunchedEffect(Unit) { fade.animateTo(1f, tween(170)) }
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }.background(ConsultColors.dim)
                    .clickable(remember { MutableInteractionSource() }, indication = null, enabled = dismissOnOutside, onClick = onDismiss),
            )
            content()
        }
    }
}

/**
 * 아래에서 올라오는 떠 있는 창 — 좌우·아래 10, 둥글기 32/44, 높이 최대 76%. 본문만 스크롤하고 [footer] 는 늘 보인다.
 *   키보드가 올라오면 그 위로 올라가고 높이도 남은 자리에 맞춘다.
 */
@Composable
fun ConsultSheet(
    title: String,
    subtitle: String?,
    onDismiss: () -> Unit,
    footer: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    ConsultDim(onDismiss) {
        val up = remember { Animatable(1.05f) }
        LaunchedEffect(Unit) { up.animateTo(0f, tween(370, easing = SheetEasing)) }
        val bars = WindowInsets.navigationBars.union(WindowInsets.ime)
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars.union(bars)), contentAlignment = Alignment.BottomCenter) {
            val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
            Box(
                Modifier.padding(10.dp).fillMaxWidth()
                    .heightIn(max = if (typing) maxHeight else maxHeight * SHEET_MAX_FRACTION)
                    .graphicsLayer { translationY = up.value * size.height }
                    .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp, bottomStart = 44.dp, bottomEnd = 44.dp))
                    .background(ConsultColors.bg)
                    .clickable(remember { MutableInteractionSource() }, indication = null) { }
                    .semantics { paneTitle = title },
            ) {
                Column {
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 8.dp)) {
                        KeepText(title, consultText(17f, 22f, weight = FontWeight.Bold), modifier = Modifier.padding(end = 44.dp))
                        if (!subtitle.isNullOrEmpty()) {
                            KeepText(subtitle, consultText(13f, 18f, ConsultColors.sub), modifier = Modifier.padding(top = 4.dp, end = 44.dp))
                        }
                        Column(Modifier.padding(top = 12.dp), content = content)
                    }
                    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = footer)
                }
                GlassCircleButton(
                    R.drawable.ic_bitc_close, 16.dp, stringResource(R.string.bitc_close), onDismiss,
                    Modifier.align(Alignment.TopEnd).padding(10.dp),
                )
            }
        }
    }
}

private const val SHEET_MAX_FRACTION = 0.76f
private val SheetEasing = CubicBezierEasing(.2f, .85f, .25f, 1f)
