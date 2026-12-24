package com.muyeon.app.ui.bit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.bit.components.BitAskingBody
import com.muyeon.app.ui.bit.components.BitAvatar
import com.muyeon.app.ui.bit.components.BitButton
import com.muyeon.app.ui.bit.components.BitDoneBody
import com.muyeon.app.ui.bit.components.BitErrorBody
import com.muyeon.app.ui.bit.components.BitLoadingBody
import com.muyeon.app.ui.bit.components.BitTags
import com.muyeon.app.ui.common.WriteExitDialog

/**
 * ★ 2026-12-15 비트 대화 화면 — 머리(뒤로 · 비트 얼굴·이름) / 상태별 본문 / 하단 고정 주황 [이대로 저장].
 *   뒤로(머리 단추·시스템 백·예측 뒤로)는 모두 나가기 팝업(공통 WriteExitDialog — 나가기 / 삭제하고 나가기 / 취소).
 *   바깥(목록)을 누르면 키보드가 닫힌다.
 */
@Composable
fun BitRefineScreen(vm: BitRefineViewModel) {
    val s by vm.state.collectAsStateWithLifecycle()
    val other by vm.otherText.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current

    BackHandler(enabled = !s.askExit) { vm.requestExit() }

    Column(Modifier.fillMaxSize().background(BitColors.bg).testTag(BitTags.SCREEN)) {
        BitHeader(onBack = { focus.clearFocus(); vm.requestExit() })
        HorizontalDivider(color = BitColors.glassBorder)
        val body = Modifier
            .weight(1f)
            .fillMaxWidth()
            .pointerInput(Unit) { detectTapGestures(onTap = { focus.clearFocus() }) }
        when (val ui = s.ui) {
            is BitRefineUiState.Loading -> BitLoadingBody(ui, body)
            is BitRefineUiState.Asking -> BitAskingBody(
                state = ui,
                otherText = other,
                onOtherText = vm::setOtherText,
                onSendOther = { focus.clearFocus(); vm.sendOther() },
                onChoose = vm::choose,
                enabled = !s.busy,
                modifier = body,
            )
            is BitRefineUiState.Done -> BitDoneBody(ui, enabled = !s.busy, onFill = vm::fillResult, modifier = body)
            is BitRefineUiState.Error -> BitErrorBody(ui, enabled = !s.working, onRetry = vm::retry, modifier = body)
        }
        BitBottomBar(enabled = !s.busy, onSave = { focus.clearFocus(); vm.saveAsIs() })
    }

    if (s.askExit) {
        WriteExitDialog(
            onKeepAndLeave = vm::keepAndExit,
            onDeleteAndLeave = vm::deleteAndExit,
            onDismiss = vm::cancelExit,
        )
    }
}

@Composable
private fun BitHeader(onBack: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(BitDimens.headerHeight).padding(horizontal = 4.dp)) {
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .size(BitDimens.headerButton)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onBack)
                .testTag(BitTags.BACK),
            contentAlignment = Alignment.Center,
        ) {
            // 프로젝트 아이콘(ic_web_arrow — 아래 화살표)을 돌려 뒤로 화살표로.
            Icon(painterResource(R.drawable.ic_web_arrow), stringResource(R.string.bit_a11y_back), tint = BitColors.textPrimary, modifier = Modifier.size(20.dp).rotate(90f))
        }
        Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BitAvatar(BitDimens.headerAvatar, animated = true)
            Text(stringResource(R.string.bit_name), style = BitType.headline, color = BitColors.textPrimary, maxLines = 1)
        }
    }
}

/** 하단 고정 주황 [이대로 저장] — 늘 보인다. 요청 중에는 비활성(연타 방지). */
@Composable
private fun BitBottomBar(enabled: Boolean, onSave: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(BitColors.bg)) {
        HorizontalDivider(color = BitColors.glassBorder)
        Box(Modifier.padding(horizontal = 20.dp, vertical = BitDimens.bottomBarPadV)) {
            BitButton(stringResource(R.string.bit_save_as_is), BitColors.accent, BitColors.onMain, enabled, onSave, Modifier.testTag(BitTags.SAVE_AS_IS))
        }
    }
}

