package com.muyeon.app.ui.bitconsult.room

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bitconsult.common.ConsultColors
import com.muyeon.app.ui.bitconsult.common.ConsultTags
import com.muyeon.app.ui.bitconsult.common.GlassCircleButton
import com.muyeon.app.ui.bitconsult.common.consultText
import com.muyeon.app.ui.bitconsult.common.glass
import com.muyeon.app.ui.bitconsult.room.head.ArrivalStage
import com.muyeon.app.ui.bitconsult.room.head.HeadBit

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

/** 머리 — 뒤로 · 비트와 이름표(누르면 기억 창) · 남은 질문. */
@Composable
fun RoomHeader(state: RoomUiState.Content, top: Dp, stage: ArrivalStage, onBack: () -> Unit, onMemory: () -> Unit, onArrived: () -> Unit) {
    RoomHeaderFrame(top, onBack) {
        Box(Modifier.fillMaxWidth()) {
            QuotaPill(state.quota.remaining, Modifier.align(Alignment.TopEnd))
            HeadBit(state.name, state.head, state.arriving, stage, onArrived, onMemory, Modifier.align(Alignment.TopCenter))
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
