package com.muyeon.app.ui.bit

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.bit.components.BitHintChips
import com.muyeon.app.ui.bit.components.BitRefineCta

/**
 * ★ 2026-12-15 위저드 ↔ 추가 작성 칸 비트 부품 연결 — 상태(풀·덱·로그인·띄우는 중)와 동작을 한 묶음으로 넘긴다.
 *   덱은 위저드가 rememberSaveable 로 들고 있다(회전·프로세스 종료 뒤 같은 칩 · 같은 hintIds).
 */
class BitWizardBinding(
    val pool: BitHintPool,
    val deck: BitHintDeck,
    val loggedIn: Boolean,
    /** 비트 화면을 띄우는 중 — 버튼 연타 막기. */
    val launching: Boolean,
    /** 칩 칸이 처음 그려질 때(풀 도착·복원 뒤) 빈자리 채우기. */
    val onShowChips: () -> Unit,
    val onToggleHint: (BitHint) -> Unit,
    val onRefreshHints: () -> Unit,
    /** 사용자가 칸 글을 고쳤을 때(문장을 지우면 칩 선택 해제). */
    val onTextEdited: (String) -> Unit,
    val onOpenBit: () -> Unit,
)

/** 칸 아래 — 힌트 칩(풀이 있을 때) + 비트 버튼(조건이 모두 참일 때만 컴포넌트가 있다). */
@Composable
fun BitDetailExtras(binding: BitWizardBinding, text: String, bitEnabled: Boolean) {
    val hasPool = binding.pool.hints.isNotEmpty()
    LaunchedEffect(binding.pool) { if (hasPool) binding.onShowChips() }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (hasPool) {
            BitHintChips(
                hints = binding.deck.visible(binding.pool),
                selectedIds = binding.deck.selectedIds.toSet(),
                onToggle = binding.onToggleHint,
                onRefresh = binding.onRefreshHints,
            )
        }
        if (BitDetailRules.showBitButton(text, binding.loggedIn, bitEnabled)) {
            BitRefineCta(enabled = !binding.launching, onClick = binding.onOpenBit)
        }
    }
}

/**
 * 추가 작성 칸 + 칩 + 비트 버튼 한 덩어리. 칸에 포커스가 있고 키보드가 떠 있으면(또는 칩 줄이 바뀌면) 덩어리 전체를 화면 안으로 끌어온다.
 *  덩어리가 화면보다 크면(작은 기기·최대 글자) 위쪽(칸)부터 보이고 칩은 스크롤로 닿는다.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun BitDetailBlock(field: @Composable () -> Unit, binding: BitWizardBinding, text: String, bitEnabled: Boolean) {
    val requester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val ime = WindowInsets.isImeVisible
    val chipKey = binding.deck.visible(binding.pool).map { it.id }
    LaunchedEffect(ime, focused) {
        if (ime && focused) {
            // 키보드 높이만큼 창이 줄어드는 것(adjustResize)을 기다린 뒤.
            delay(KEYBOARD_SETTLE_MS)
            requester.bringIntoView()
        }
    }
    LaunchedEffect(chipKey.size, binding.pool.hints.size) { if (focused) requester.bringIntoView() }
    Column(
        Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(requester)
            .onFocusChanged { focused = it.hasFocus },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        field()
        BitDetailExtras(binding, text, bitEnabled)
    }
}

private const val KEYBOARD_SETTLE_MS = 250L
