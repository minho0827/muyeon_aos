package com.muyeon.app.ui.bitconsult.room

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.ui.bitconsult.common.ConsultColors
import com.muyeon.app.ui.bitconsult.room.head.ArrivalStage
import com.muyeon.app.ui.bitconsult.room.sheets.ClearMemoryDialog
import com.muyeon.app.ui.bitconsult.room.sheets.EditSummarySheet
import com.muyeon.app.ui.bitconsult.room.sheets.MemorySheet
import com.muyeon.app.ui.bitconsult.room.sheets.PersonSheet
import com.muyeon.app.ui.bitconsult.room.sheets.RequestNoteSheet
import com.muyeon.app.ui.bitconsult.room.timeline.ConsultList
import com.muyeon.app.ui.bitconsult.room.timeline.ConsultListActions
import com.muyeon.app.ui.bitconsult.room.timeline.WelcomeView

/** 상담 방 — 상태마다 만든 본문을 고르기만. 대화는 상태바 · 내비게이션 바 뒤까지 지나간다. */
@Composable
fun BitConsultRoomScreen(vm: BitConsultRoomViewModel, onBack: () -> Unit, onProfile: (String) -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val focus = LocalFocusManager.current
    Box(Modifier.fillMaxSize().background(ConsultColors.bg).pointerInput(Unit) { detectTapGestures { focus.clearFocus() } }) {
        when (val s = state) {
            RoomUiState.Loading -> { RoomLoadingBody(top + HEADER_SPACE); RoomHeaderFrame(top, onBack) }
            is RoomUiState.Error -> { RoomErrorBody(s.message, vm::load); RoomHeaderFrame(top, onBack) }
            is RoomUiState.Content -> RoomContent(s, vm, top, onBack, onProfile)
        }
    }
}

@Composable
private fun RoomContent(state: RoomUiState.Content, vm: BitConsultRoomViewModel, top: Dp, onBack: () -> Unit, onProfile: (String) -> Unit) {
    val actions = remember(vm) {
        ConsultListActions(
            onChip = vm::tapChip, onChoose = vm::choose, onResend = vm::resend, onResume = vm::resume,
            onEdit = vm::openEdit, onAdd = vm::addSummary, onPerson = vm::openPerson, onRate = vm::rate,
        )
    }
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val ime = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val typing = ime > nav
    val inputBottom = if (typing) ime + 8.dp else maxOf(nav + 8.dp, INPUT_BOTTOM)
    // 입력칸이 여러 줄로 늘면 목록 아래 여백도 같이 는다.
    var inputPx by remember { mutableStateOf(0) }
    val listBottom = with(LocalDensity.current) { inputPx.toDp() }.coerceAtLeast(52.dp) + inputBottom + LIST_GAP

    val stage = remember { ArrivalStage() }

    Box(Modifier.fillMaxSize()) {
        val welcome = state.welcome
        if (state.showWelcome && welcome != null) WelcomeView(welcome, state.moreOpen, top + HEADER_SPACE, listBottom, vm::tapChip, vm::openMore, stage, typing)
        else ConsultList(state, actions, top + HEADER_SPACE, listBottom, typing)
        BottomFade(listBottom, Modifier.align(Alignment.BottomCenter))
        RoomHeader(state, top, stage, onBack, vm::openMemory, vm::arrived)
        RoomInputBar(
            state, vm::setDraft, vm::sendText, vm::stop,
            Modifier.align(Alignment.BottomCenter).padding(bottom = inputBottom).onSizeChanged { inputPx = it.height },
        )
    }
    RoomSheetHost(state, vm, onProfile)
}

/** 입력칸 뒤 흰 바탕 — 지나가는 대화가 입력칸 글 · 시스템 버튼과 겹쳐 보이지 않게(머리 뒤 바탕과 같은 방식). 누름은 막지 않는다. */
@Composable
private fun BottomFade(height: Dp, modifier: Modifier) {
    Box(modifier.fillMaxWidth().height(height).background(Brush.verticalGradient(0f to ConsultColors.bg.copy(alpha = 0f), .4f to ConsultColors.bg)))
}

/** 방 위에 뜨는 창 — 종류마다 만든 창을 고르기만. */
@Composable
private fun RoomSheetHost(state: RoomUiState.Content, vm: BitConsultRoomViewModel, onProfile: (String) -> Unit) {
    when (val sheet = state.sheet) {
        null -> Unit
        is RoomSheet.Edit -> EditSummarySheet(sheet.item, sheet.saving, vm::saveEdit, vm::closeSheet)
        is RoomSheet.Person -> PersonSheet(
            sheet.person, enabled = !state.busy, onRequest = { vm.requestPerson(sheet.person) }, onAsk = { vm.ask(sheet.person) },
            onProfile = onProfile, onDismiss = vm::closeSheet,
        )
        is RoomSheet.RequestNote -> RequestNoteSheet(sheet.summary, enabled = !state.busy, onAnswer = vm::answerRequestNote, onDismiss = vm::closeSheet)
        is RoomSheet.Memory -> MemorySheet(sheet, enabled = !state.busy, onClear = vm::askClearMemory, onRetry = vm::openMemory, onDismiss = vm::closeSheet)
        is RoomSheet.ClearMemory -> ClearMemoryDialog(onConfirm = vm::clearMemory, onDismiss = vm::closeSheet)
    }
}

/** 머리(얼굴 · 이름)가 차지하는 높이 — 상태바 아래 130. */
private val HEADER_SPACE = 130.dp
private val INPUT_BOTTOM = 26.dp
private val LIST_GAP = 26.dp
