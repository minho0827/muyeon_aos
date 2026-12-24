package com.muyeon.app.ui.bitconsult.room

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bit.character.BitCharacter
import com.muyeon.app.ui.bit.character.BitMood
import com.muyeon.app.ui.bitconsult.common.ConsultColors
import com.muyeon.app.ui.bitconsult.common.ConsultTags
import com.muyeon.app.ui.bitconsult.common.GlassCircleButton
import com.muyeon.app.ui.bitconsult.common.consultText
import com.muyeon.app.ui.bitconsult.common.glass

/** 떠 있는 머리 바탕 — 상태바부터 흰색에서 투명으로. [top] = 상태바 높이. */
@Composable
fun RoomHeaderFrame(top: Dp, onBack: () -> Unit, content: @Composable () -> Unit = {}) {
    Box(
        Modifier.fillMaxWidth().background(Brush.verticalGradient(.45f to Color.White, 1f to Color.White.copy(alpha = 0f)))
            .padding(start = 16.dp, end = 16.dp, top = top + 6.dp, bottom = 34.dp),
    ) {
        GlassCircleButton(R.drawable.ic_bitc_back, 18.dp, stringResource(R.string.bit_a11y_back), onBack, Modifier.testTag(ConsultTags.BACK))
        content()
    }
}

/** 머리 — 뒤로 · 비트 얼굴과 지금 상태(누르면 기억 창) · 남은 질문. */
@Composable
fun RoomHeader(state: RoomUiState.Content, top: Dp, onBack: () -> Unit, onMemory: () -> Unit) {
    RoomHeaderFrame(top, onBack) {
        Box(Modifier.fillMaxWidth()) {
            val typing = state.typing
            val status = if (typing == null) null else typing.status ?: stringResource(R.string.bitc_thinking)
            BitFace(state.name, status, if (typing == null) state.mood else ConsultTimeline.waitingMood(typing.status), onMemory, Modifier.align(Alignment.TopCenter))
            QuotaPill(state.quota.remaining, Modifier.align(Alignment.TopEnd))
        }
    }
}

@Composable
private fun BitFace(name: String, status: String?, mood: BitMood, onClick: () -> Unit, modifier: Modifier) {
    val label = stringResource(R.string.bitc_a11y_memory)
    Column(
        modifier.clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClickLabel = label, onClick = onClick)
            .testTag(ConsultTags.MEMORY),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BitCharacter(mood, 60.dp)
        Column(
            Modifier.offset(y = (-10).dp).widthIn(min = 54.dp, max = 180.dp).glass(RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(name, style = consultText(14f, 17f, weight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(status ?: stringResource(R.string.bitc_ready), style = consultText(12f, 17f, ConsultColors.muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun QuotaPill(left: Int, modifier: Modifier) {
    val label = stringResource(R.string.bitc_quota)
    Column(
        modifier.widthIn(min = 60.dp).heightIn(min = 44.dp).glass(RoundedCornerShape(22.dp)).semantics(mergeDescendants = true) { contentDescription = "$label $left" }
            .padding(start = 12.dp, end = 12.dp, top = 5.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = consultText(10f, 13f, ConsultColors.sub), maxLines = 1)
        Text("$left", style = consultText(16f, 18f, weight = FontWeight.Bold), maxLines = 1)
    }
}
