package com.muyeon.app.ui.bitconsult.entry

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.bitconsult.model.ConsultNote
import com.muyeon.app.ui.bitconsult.note.RequesterNoteSection
import com.muyeon.app.ui.bitconsult.room.BitConsultContract
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** 입구를 붙인 화면이 쓰는 손잡이 — 그릴 것이 없으면 아무것도 그리지 않는다. */
class BitConsultEntry internal constructor(private val vm: BitConsultEntryViewModel, private val ui: EntryUiState) {
    /** 요청 상세에서 비트 자리가 있나(빈 칸 간격이 생기지 않게 목록이 먼저 본다). */
    fun hasSection(note: ConsultNote?): Boolean = note != null || ui.entry?.button != null

    @Composable
    fun Button(modifier: Modifier = Modifier) {
        ui.entry?.button?.let { BitConsultEntryButton(it, enabled = !ui.opening, onClick = vm::open, modifier = modifier) }
    }

    /** 요청자 요청 상세 — 전한 내용 · 이어하기 · 빼기. */
    @Composable
    fun RequesterSection(note: ConsultNote?, modifier: Modifier = Modifier) {
        RequesterNoteSection(note, removing = ui.removing, onRemove = vm::removeNote, modifier = modifier) { Button(it) }
    }
}

/**
 * 비트 상담 입구를 화면에 붙인다 — 팝업·동의 창·상담 방 열기까지 여기서 한다.
 * @param popup 완료 화면이면 true(1초 뒤 팝업). [popupHeld] 동안은 미룬다(알림 허용 창).
 * @param onReturned 상담 방에서 돌아옴 · 견적서에서 뺌 → 요청을 다시 읽을 때.
 */
@Composable
fun rememberBitConsultEntry(
    quoteId: Int,
    popup: Boolean = false,
    popupHeld: Boolean = false,
    onOpenQuote: () -> Unit = {},
    onReturned: () -> Unit = {},
): BitConsultEntry {
    val context = LocalContext.current
    val vm: BitConsultEntryViewModel = koinViewModel(key = "bit-consult-entry-$quoteId") { parametersOf(quoteId) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val openQuote by rememberUpdatedState(onOpenQuote)
    val returned by rememberUpdatedState(onReturned)
    val room = rememberLauncherForActivityResult(BitConsultContract()) { out ->
        vm.onReturned()
        returned()
        if (out.openQuote) openQuote()
    }
    LaunchedEffect(vm) {
        vm.events.collect { e ->
            when (e) {
                is EntryEvent.OpenRoom -> room.launch(e.conversationId)
                EntryEvent.NoteRemoved -> { Toast.makeText(context, R.string.bitc_note_removed, Toast.LENGTH_SHORT).show(); returned() }
                is EntryEvent.Message -> Toast.makeText(context, e.text ?: context.getString(R.string.common_error_network), Toast.LENGTH_SHORT).show()
            }
        }
    }
    if (popup) LaunchedEffect(vm, popupHeld) { vm.holdPopup(popupHeld); vm.onScreenShown() }
    EntryOverlay(ui, vm)
    return BitConsultEntry(vm, ui)
}

/** 입구 위에 뜨는 창 — 단계마다 따로 만든 창을 고르기만. */
@Composable
private fun EntryOverlay(ui: EntryUiState, vm: BitConsultEntryViewModel) {
    val entry = ui.entry ?: return
    when (ui.stage) {
        EntryStage.NONE -> Unit
        EntryStage.POPUP -> entry.popup?.let { BitConsultPopup(it, onYes = vm::popupYes, onLater = vm::popupLater) }
        EntryStage.CONSENT -> entry.consent?.let { BitConsultConsentSheet(it, ui.starting, onAgree = vm::agree, onDismiss = vm::dismissConsent) }
    }
}
