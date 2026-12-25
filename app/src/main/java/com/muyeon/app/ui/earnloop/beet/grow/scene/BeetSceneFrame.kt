package com.muyeon.app.ui.earnloop.beet.grow.scene

import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.muyeon.app.ui.earnloop.beet.grow.card.BeetButton
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/** 화면을 다 덮는 장면의 틀 — 비트 색 바탕 · 가운데 비트와 말 · 아래 버튼. 뒤로 가기는 버튼과 같다([onBack]). */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun BeetSceneFrame(soft: Color, tag: String, onBack: () -> Unit, button: @Composable () -> Unit, over: @Composable BoxScope.() -> Unit = {}, content: @Composable () -> Unit) {
    Dialog(onBack, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnClickOutside = false)) {
        // 키보드가 뜨면 장면이 그만큼 줄어 이름 칸과 버튼이 늘 보인다.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        @Suppress("DEPRECATION") SideEffect { window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE) }
        Box(
            Modifier.fillMaxSize().drawBehind {
                val at = Offset(size.width / 2, size.height * GLOW_Y)
                drawRect(Brush.radialGradient(0f to Color.White, .75f to soft, center = at, radius = size.height * (1 - GLOW_Y) * 1.1f))
            }.semantics { testTagsAsResourceId = true }.testTag(tag),
        ) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = Dimensions.spacingL), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { content() }
                Box(Modifier.fillMaxWidth().padding(bottom = Dimensions.spacingL).heightIn(min = 50.dp)) { button() }
            }
            over()
        }
    }
}

/** 비트의 말이 나오는 자리 — 처음부터 비워 둬서 말이 나와도 비트가 밀리지 않는다. */
@Composable
internal fun BeetWordsBox(content: @Composable () -> Unit) = Column(
    Modifier.padding(top = Dimensions.spacingM).heightIn(min = 84.dp).widthIn(max = 306.dp).semantics { liveRegion = LiveRegionMode.Polite }, horizontalAlignment = Alignment.CenterHorizontally,
) { content() }

/** 작은 머리말과 비트가 하는 말. */
@Composable
internal fun BeetLineText(text: String, tag: String) =
    Text(text, style = AppTypography.Title18.copy(fontWeight = FontWeight.SemiBold, lineBreak = androidx.compose.ui.text.style.LineBreak.Heading), color = AppColors.TextHead, textAlign = TextAlign.Center, modifier = Modifier.testTag(tag))

@Composable
internal fun BeetSmallHead(text: String) = Text(text, style = AppTypography.Body15.copy(fontWeight = FontWeight.Bold), color = AppColors.TextSub, textAlign = TextAlign.Center, modifier = Modifier.padding(bottom = Dimensions.spacingXS))

@Composable
internal fun BeetSceneButton(text: String, onClick: () -> Unit, loading: Boolean = false) = BeetButton(text, onClick, loading = loading, tag = "beet.scene.ok")

/** 빛과 바탕의 한가운데 높이. */
internal const val GLOW_Y = .42f
