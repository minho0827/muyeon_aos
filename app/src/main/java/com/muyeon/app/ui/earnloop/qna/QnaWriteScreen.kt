package com.muyeon.app.ui.earnloop.qna

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.common.FormField
import com.muyeon.app.ui.common.FormTextField
import com.muyeon.app.ui.common.MuyeonDialog
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.common.WriteExitDialog
import com.muyeon.app.ui.components.ChipOption
import com.muyeon.app.ui.components.ChipRow
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.components.MdButton
import com.muyeon.app.ui.earnloop.QnaGenre
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/**
 * ★ 2026-12-17 무용 질문 올리기 · 답변 쓰기(글쓰기 규칙) — 뒤로(버튼 · 시스템 뒤로 · 제스처) = 나가기 팝업 3버튼.
 *   [onDone] = 올림(앞 화면이 다시 받는다). [onClose] = 그냥 나감.
 */
@Composable
fun QnaWriteScreen(vm: QnaWriteViewModel, onClose: () -> Unit, onDone: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(vm) { vm.events.collect { if (it is QnaWriteEvent.Done) done() } }
    val tryExit = { if (vm.requestExit()) onClose() }
    BackHandler(onBack = tryExit)
    Column(Modifier.fillMaxSize().background(AppColors.Surface).navigationBarsPadding().imePadding().testTag(if (vm.isQuestion) "qna.writeQ" else "qna.writeA")) {
        MainTopBar(title = stringResource(if (vm.isQuestion) R.string.qna_write else R.string.qna_answer_write), primary = false, onBack = tryExit)
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(Dimensions.gutter),
            verticalArrangement = Arrangement.spacedBy(Dimensions.spacingL),
        ) {
            if (vm.isQuestion) {
                FormField(stringResource(R.string.qna_field_title), required = true) {
                    FormTextField(s.draft.title, vm::title, stringResource(R.string.qna_field_title_hint), QnaWriteViewModel.TITLE_MAX, tag = "qna.fTitle")
                }
                FormField(stringResource(R.string.qna_genre)) {
                    val genres = listOf(
                        QnaGenre.BALLET to R.string.qna_genre_ballet, QnaGenre.MODERN to R.string.qna_genre_modern, QnaGenre.KOREAN to R.string.qna_genre_korean,
                        QnaGenre.STREET to R.string.qna_genre_street, QnaGenre.ETC to R.string.qna_genre_etc,
                    )
                    ChipRow(
                        options = genres.map { (g, r) -> ChipOption(g.code, stringResource(r)) }, selected = s.draft.genre.orEmpty(), onSelect = vm::genre,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    )
                }
                FormField(stringResource(R.string.qna_field_body), required = true) {
                    FormTextField(s.draft.body, vm::body, stringResource(R.string.qna_field_body_hint), QnaWriteViewModel.BODY_MAX, tag = "qna.fBody", minLines = 8, last = true)
                }
            } else {
                Text(stringResource(R.string.qna_answer_tip), style = AppTypography.Sub13, color = MuyeonTone.OR800, modifier = Modifier.background(MuyeonTone.OR50).padding(Dimensions.spacingM).fillMaxWidth().testTag("qna.answerTip"))
                FormTextField(s.draft.body, vm::body, stringResource(R.string.qna_answer_hint), QnaWriteViewModel.BODY_MAX, tag = "qna.fBody", minLines = 10, last = true)
            }
            Text(stringResource(R.string.qna_count, s.draft.body.length, QnaWriteViewModel.BODY_MAX), style = AppTypography.Caption12, color = AppColors.TextHint)
            s.error?.let {
                Text(
                    if (it == QnaWriteViewModel.TOO_MANY) stringResource(R.string.qna_too_many) else it,
                    style = AppTypography.Sub13, color = MuyeonTone.OR800, modifier = Modifier.testTag("qna.writeError"),
                )
            }
        }
        MdButton(stringResource(R.string.qna_submit), vm::submit, Modifier.padding(Dimensions.gutter), enabled = vm.canSubmit, loading = s.submitting, tag = "qna.submit")
    }
    if (s.askExit) WriteExitDialog(onKeepAndLeave = { vm.keepAndExit(); onClose() }, onDeleteAndLeave = { vm.deleteAndExit(); onClose() }, onDismiss = vm::cancelExit)
    s.noReward?.let { r ->
        MuyeonDialog(
            title = stringResource(R.string.qna_answer_posted), message = stringResource(QnaWriteViewModel.reasonText(r)),
            actions = listOf(MuyeonDialogAction(stringResource(R.string.earn_pickup_ok))), onDismiss = vm::noRewardSeen,
        )
    }
}
