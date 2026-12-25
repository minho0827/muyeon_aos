package com.muyeon.app.ui.bitconsult.room

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bitconsult.common.ConsultTags
import com.muyeon.app.ui.bitconsult.common.GlassCircleButton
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

/** 머리 — 뒤로 · 비트와 이름표(누르면 기억 창). */
@Composable
fun RoomHeader(state: RoomUiState.Content, top: Dp, stage: ArrivalStage, onBack: () -> Unit, onMemory: () -> Unit, onArrived: () -> Unit) {
    RoomHeaderFrame(top, onBack) {
        Box(Modifier.fillMaxWidth()) {
            HeadBit(state.name, state.head, state.arriving, stage, onArrived, onMemory, Modifier.align(Alignment.TopCenter))
        }
    }
}
