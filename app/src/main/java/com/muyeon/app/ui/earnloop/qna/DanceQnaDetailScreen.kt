package com.muyeon.app.ui.earnloop.qna

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonDialog
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.components.MdButton
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.earnloop.QnaAnswer
import com.muyeon.app.ui.earnloop.QnaDetail
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.app.ui.points.components.PointsError
import com.muyeon.app.ui.points.components.PointsLoading
import com.muyeon.app.ui.quote.QuoteUi
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/**
 * ★ 2026-12-17 무용 질문 상세 — 질문 · 답변 목록 · 아래 [답변 쓰기](남의 열린 질문 · 아직 안 썼을 때).
 *   [onLessonRequest] = 강사 프로필(기존 1:1 레슨 요청 길). [onDeleted] = 질문을 지움(목록에서 그 줄 빼고 닫음).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DanceQnaDetailScreen(
    vm: DanceQnaDetailViewModel,
    onBack: () -> Unit,
    onAnswer: () -> Unit,
    onLessonRequest: (Int) -> Unit,
    onDeleted: (Int) -> Unit,
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var toast by remember { mutableStateOf<MuyeonToastData?>(null) }
    var seq by remember { mutableLongStateOf(0L) }
    val deleted by rememberUpdatedState(onDeleted)
    LaunchedEffect(vm) {
        vm.events.collect { e ->
            when (e) {
                is QnaDetailEvent.Toast -> toast = MuyeonToastData(++seq, if (e.arg != null) context.getString(e.res, e.arg) else context.getString(e.res))
                is QnaDetailEvent.Message -> toast = MuyeonToastData(++seq, e.text)
                is QnaDetailEvent.Deleted -> deleted(e.id)
            }
        }
    }
    Box(Modifier.fillMaxSize().background(AppColors.Surface).navigationBarsPadding()) {
        Column(Modifier.fillMaxSize().testTag("qna.detail")) {
            MainTopBar(title = stringResource(R.string.qna_title), primary = false, onBack = onBack)
            PullToRefreshBox(isRefreshing = s.refreshing, onRefresh = vm::refresh, modifier = Modifier.fillMaxWidth().weight(1f)) {
                when (val c = s.content) {
                    PointsUiState.Loading, PointsUiState.Empty -> PointsLoading(header = false, rows = 4)
                    is PointsUiState.Error -> PointsError(stringResource(R.string.qna_detail_error), c.message, vm::load)
                    is PointsUiState.Content -> DetailBody(c.data, s.busy, vm, onLessonRequest)
                }
            }
            val d = (s.content as? PointsUiState.Content)?.data
            if (d != null && !d.question.mine && d.myAnswerId == null && d.question.status == "OPEN") {
                MdButton(stringResource(R.string.qna_answer_write), onAnswer, Modifier.padding(Dimensions.gutter), enabled = !s.busy, tag = "qna.answerWrite")
            }
        }
        MuyeonToastHost(toast, Modifier.align(Alignment.BottomCenter))
    }
    s.adoptAsk?.let { a ->
        // 0P 가 되는 까닭이 있으면 채택 전에 미리 알린다(답변자가 강사·무용수 아님 → 질문자 본인 인증 전 → 기본).
        val msg = when {
            !a.earnable -> R.string.qna_adopt_msg_role
            (s.content as? com.muyeon.app.ui.points.PointsUiState.Content)?.data?.askerVerified == false -> R.string.qna_adopt_msg_unverified
            else -> R.string.qna_adopt_msg
        }
        MuyeonDialog(
            title = stringResource(R.string.qna_adopt_q), message = stringResource(msg),
            actions = listOf(MuyeonDialogAction(stringResource(R.string.qna_adopt), MuyeonDialogKind.PRIMARY) { vm.adopt(a) }, MuyeonDialogAction(stringResource(R.string.qna_cancel), MuyeonDialogKind.CANCEL)),
            onDismiss = vm::dismiss,
        )
    }
    s.reportAsk?.let {
        // 신고 시트는 앱 공용(사유 하나 + 상세) — 사유 코드와 상세를 한 줄로 보낸다.
        com.muyeon.app.ui.components.ReportSheet(busy = s.busy, onSubmit = { r, d -> vm.report(if (d.isBlank()) r else "$r: ${d.trim()}".take(200)) }, onDismiss = vm::dismiss)
    }
    s.deleteAsk?.let { t ->
        MuyeonDialog(
            title = stringResource(R.string.qna_delete_q), message = stringResource(R.string.qna_delete_msg),
            actions = listOf(MuyeonDialogAction(stringResource(R.string.qna_delete), MuyeonDialogKind.DESTRUCTIVE) { vm.delete(t) }, MuyeonDialogAction(stringResource(R.string.qna_cancel), MuyeonDialogKind.CANCEL)),
            onDismiss = vm::dismiss,
        )
    }
}

@Composable
private fun DetailBody(d: QnaDetail, busy: Boolean, vm: DanceQnaDetailViewModel, onLessonRequest: (Int) -> Unit) {
    val q = d.question
    LazyColumn(Modifier.fillMaxSize().testTag("qna.detailList")) {
        item(key = "q") {
            Column(Modifier.fillMaxWidth().padding(Dimensions.gutter), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingXS), verticalAlignment = Alignment.CenterVertically) {
                    qnaGenreLabel(q.genre)?.let { QnaPill(it, MuyeonTone.OR50, MuyeonTone.OR800) }
                    QnaStatusPill(q.status, Modifier.testTag("qna.status"))
                }
                Text(q.title, style = AppTypography.Title22, color = AppColors.TextHead, modifier = Modifier.testTag("qna.qTitle"))
                Text(listOf(q.author.name, QuoteUi.relativeTime(q.createdAt)).filter { it.isNotBlank() }.joinToString(" · "), style = AppTypography.Caption12, color = AppColors.TextHint)
                Text(q.body, style = AppTypography.Body15, color = AppColors.TextBody, modifier = Modifier.testTag("qna.qBody"))
                Row(horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
                    if (q.mine) QnaSmallButton(stringResource(R.string.qna_delete), "qna.qDelete", BTN_W, enabled = !busy) { vm.askDelete(QnaTarget(DanceQnaDetailViewModel.TYPE_QUESTION, q.id)) }
                    else QnaSmallButton(stringResource(R.string.qna_report), "qna.qReport", BTN_W, enabled = !busy) { vm.askReport(QnaTarget(DanceQnaDetailViewModel.TYPE_QUESTION, q.id)) }
                }
            }
            HorizontalDivider(thickness = Dimensions.spacingS, color = AppColors.SurfaceMuted)
            Text(
                stringResource(R.string.qna_answers, d.answers.size), style = AppTypography.Section16, color = AppColors.TextHead,
                modifier = Modifier.padding(start = Dimensions.gutter, end = Dimensions.gutter, top = Dimensions.spacingL),
            )
        }
        if (d.answers.isEmpty()) item(key = "none") {
            Text(stringResource(R.string.qna_no_answers), style = AppTypography.Sub13, color = AppColors.TextHint, modifier = Modifier.padding(Dimensions.gutter).testTag("qna.noAnswers"))
        }
        items(d.answers, key = { it.id }) { a -> AnswerCard(a, d.canAdopt, busy, vm, onLessonRequest) }
        item(key = "end") { Spacer(Modifier.height(Dimensions.spacing3XL)) }
    }
}

@Composable
private fun AnswerCard(a: QnaAnswer, canAdopt: Boolean, busy: Boolean, vm: DanceQnaDetailViewModel, onLessonRequest: (Int) -> Unit) {
    val shape = RoundedCornerShape(Dimensions.cardRadius)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingS)
            .border(1.dp, if (a.adopted) MuyeonTone.OR500 else AppColors.Divider, shape)
            .background(if (a.adopted) MuyeonTone.OR50 else AppColors.Surface, shape)
            .padding(Dimensions.spacingL).testTag("qna.answer.${a.id}"),
        verticalArrangement = Arrangement.spacedBy(Dimensions.spacingS),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingXS)) {
            if (a.adopted) QnaPill(stringResource(R.string.qna_adopted_label), MuyeonTone.OR700, androidx.compose.ui.graphics.Color.White, Modifier.testTag("qna.adopted.${a.id}"))
            Text(a.author.name, style = AppTypography.Sub13SemiBold, color = AppColors.TextHead, maxLines = 1)
            Text(QuoteUi.relativeTime(a.createdAt), style = AppTypography.Caption12, color = AppColors.TextHint, maxLines = 1)
        }
        Text(if (a.hidden) stringResource(R.string.qna_hidden_answer) else a.body, style = AppTypography.Body15, color = if (a.hidden) AppColors.TextHint else AppColors.TextBody)
        Row(horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
            if (canAdopt && !a.mine && !a.adopted && !a.hidden) QnaSmallButton(stringResource(R.string.qna_adopt), "qna.adopt.${a.id}", BTN_W, filled = true, enabled = !busy) { vm.askAdopt(a) }
            if (a.mine && !a.adopted) QnaSmallButton(stringResource(R.string.qna_delete), "qna.aDelete.${a.id}", BTN_W, enabled = !busy) { vm.askDelete(QnaTarget(DanceQnaDetailViewModel.TYPE_ANSWER, a.id)) }
            if (!a.mine) QnaSmallButton(stringResource(R.string.qna_report), "qna.aReport.${a.id}", BTN_W, enabled = !busy) { vm.askReport(QnaTarget(DanceQnaDetailViewModel.TYPE_ANSWER, a.id)) }
        }
        if (a.author.isTeacher && !a.mine) {
            QnaSmallButton(stringResource(R.string.qna_lesson_request), "qna.lesson.${a.id}", LESSON_W, enabled = !busy) { onLessonRequest(a.author.id) }
        }
    }
}

private val BTN_W = 64.dp
private val LESSON_W = 160.dp
