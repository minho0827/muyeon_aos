package com.muyeon.app.ui.jobposting

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.muyeon.app.R
import com.muyeon.app.ui.blocks.BlockToastHost
import com.muyeon.app.ui.blocks.BlockToastState
import com.muyeon.app.ui.blocks.blockImeHideOnDrag
import com.muyeon.app.ui.blocks.rememberBlockEditor
import com.muyeon.app.ui.common.AiAutofillCard
import com.muyeon.app.ui.common.AiAutofillKind
import com.muyeon.app.ui.jobposting.power.keepPlace
import com.muyeon.app.ui.common.rememberRequiredForm
import com.muyeon.app.ui.common.withoutMembershipCopy
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.jobposting.form.JobContentSection
import com.muyeon.app.ui.jobposting.form.JobDeadlinePicker
import com.muyeon.app.ui.jobposting.form.JobFormBottomBar
import com.muyeon.app.ui.jobposting.form.JobFormEvent
import com.muyeon.app.ui.jobposting.form.JobFormViewModel
import com.muyeon.app.ui.jobposting.form.JobMoreSection
import com.muyeon.app.ui.jobposting.form.JobPhotoRow
import com.muyeon.app.ui.jobposting.form.JobSubmitLabel
import com.muyeon.app.ui.jobposting.form.JobTeacherSection
import com.muyeon.app.ui.jobposting.form.JobWorkSection
import com.muyeon.app.ui.jobposting.form.PostingExitDialog
import com.muyeon.app.ui.jobposting.form.PostingLimitPrompt
import com.muyeon.app.ui.jobposting.form.PostingResumeDialog
import com.muyeon.app.ui.jobposting.form.aiContext
import com.muyeon.app.ui.jobposting.form.photos
import com.muyeon.app.ui.jobposting.power.PowerConfirmSheet
import com.muyeon.app.ui.jobposting.power.PowerGuideSheet
import com.muyeon.app.ui.jobposting.power.PowerWriteEvent
import com.muyeon.app.ui.jobposting.power.PowerWriteSection
import com.muyeon.app.ui.jobposting.power.PowerWriteViewModel
import com.muyeon.app.ui.points.PointCostTable
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.app.ui.points.rememberPointCosts
import com.muyeon.app.ui.points.shortage.PointShortageHost
import com.muyeon.app.ui.points.shortage.rememberPointShortage
import com.muyeon.app.ui.postingai.PostingAiButton
import com.muyeon.app.ui.postingai.PostingAiHost
import com.muyeon.app.ui.postingai.PostingAiKind
import com.muyeon.app.ui.postingai.PostingAiViewModel
import com.muyeon.app.ui.quote.QuoteDialog
import com.muyeon.app.ui.theme.AppColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import org.koin.core.qualifier.named

/**
 * ★ 2026-12-24 채용공고 등록 · 수정 — 한 페이지(종전 4단계). 위에서 아래로 쓰고 아래 [등록하기] 한 번.
 *   모집 정보 → 근무 조건 → 공고 내용(+ AI로 쓰기) → 사진(선택) → 추가 작성(선택) → 파워 공고(새 공고만).
 *   묶음은 jobposting/form/, 상태는 [JobFormViewModel], AI 는 postingai/.
 */
@Composable
fun JobPostingWizardScreen(
    api: JobPostingApi,
    jobId: Int?,
    onClose: () -> Unit,
    onSaved: () -> Unit,
    /** 공고 공개 한도 — 내 공고 관리 목록으로 보낸다(★ 12-18 멤버십 화면으로는 보내지 않는다). */
    onOpenMyPostings: () -> Unit = {},
    /** ★ 2026-11-10 레슨 요청 → '채용 공고 쓰기'의 미리 채우기 번호. 새 공고 전용. */
    prefillId: String? = null,
    vm: JobFormViewModel = koinViewModel { parametersOf(api, jobId ?: 0, prefillId.orEmpty()) },
    ai: PostingAiViewModel = koinViewModel(qualifier = named(PostingAiKind.JOB)),
    power: PowerWriteViewModel = koinViewModel(),
) {
    val ctx = LocalContext.current
    val required = rememberRequiredForm()
    val form = vm.form
    val aiUi by ai.state.collectAsState()
    val close by rememberUpdatedState(onClose)
    val saved by rememberUpdatedState(onSaved)
    vm.aiIds = { ai.clientKey to ai.runId }

    // ★ 2026-12-18 파워 공고 — 새 공고만(수정 · 임시저장은 서버가 power 를 버림).
    val powerUi by power.state.collectAsState()
    val costs = rememberPointCosts()
    val bill = powerUi.bill(costs.cost(PointCostTable.POSTING), costs.cost(PointCostTable.POSTING_POWER))
    val shortage = rememberPointShortage(onEnough = power::loadBalance)
    val breakdown = stringResource(R.string.power_short_breakdown, PointsFormat.number(bill.post), PointsFormat.number(bill.power))
    val powerOn = !vm.isEdit && powerUi.available
    val powerPending = !vm.isEdit && powerUi.guide is PointsUiState.Loading

    LaunchedEffect(vm) {
        vm.events.collect { e ->
            when (e) {
                is JobFormEvent.Saved -> { if (e.draft) Toast.makeText(ctx, R.string.posting_draft_saved, Toast.LENGTH_SHORT).show(); saved() }
                JobFormEvent.Closed -> close()
                is JobFormEvent.Shortage -> shortage.show(if (power.state.value.sendStyle != null && e.shortage.breakdown == null) e.shortage.copy(breakdown = breakdown) else e.shortage)
                is JobFormEvent.Restored -> ai.restore(e.aiKey, e.aiRunId)
            }
        }
    }
    LaunchedEffect(power) {
        if (vm.isEdit) return@LaunchedEffect
        power.start()
        power.events.collect { e -> if (e is PowerWriteEvent.Skipped) Toast.makeText(ctx, R.string.power_guide_skipped, Toast.LENGTH_SHORT).show() }
    }
    BackHandler(enabled = !vm.askExit) { vm.requestExit() }

    var preview by rememberSaveable { mutableStateOf(false) }
    var deadline by rememberSaveable { mutableStateOf(false) }
    var more by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val toasts = remember { BlockToastState() }
    val editor = rememberBlockEditor(form.blocks.orEmpty(), locked = vm.saving, onBlocks = { b -> vm.edit { it.setBlocks(b) } }, onToast = toasts::show)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(IMAGES_MAX), vm::addPhotos)

    fun submit() {
        if (!required.validate(ctx)) return
        when {
            powerOn && powerUi.on && bill.short -> shortage.show(bill.shortage(breakdown))
            powerOn && powerUi.on -> power.openConfirm()
            else -> vm.save(asDraft = false)
        }
    }

    Column(Modifier.fillMaxSize().background(AppColors.Surface).imePadding()) {
        MainTopBar(stringResource(if (vm.isEdit) R.string.job_form_edit else R.string.job_form_create), primary = false, onBack = vm::requestExit)
        if (vm.loading) { Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { CircularProgressIndicator(color = AppColors.Primary) }; return@Column }
        if (vm.loadFailed) { JobFormLoadFailed(Modifier.weight(1f), vm::load); return@Column }
        Column(
            Modifier.weight(1f).blockImeHideOnDrag().verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 18.dp).testTag("job.form"),
            verticalArrangement = Arrangement.spacedBy(30.dp),
        ) {
            if (!vm.isEdit) AiAutofillCard(kind = AiAutofillKind.JOB, upload = { api.uploadImage(it) }, onDraft = vm::autofill, onBusy = { vm.imageBusy = it })
            JobTeacherSection(form, required, vm::edit)
            JobWorkSection(form, api.token, required, onDeadline = { deadline = true }, vm::edit)
            JobContentSection(form, required, editor, vm.saving, ai = { PostingAiButton(aiUi, ai::open) }, vm::edit)
            JobPhotoRow(form.photos, vm.uploading, { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, vm::removePhoto)
            JobMoreSection(form, more, { more = !more }, vm::edit)
            if (powerOn || powerPending) Box(Modifier.keepPlace(powerOn)) {
                PowerWriteSection(
                    powerUi, bill.power, powerCardText(form),
                    onToggle = {
                        val turningOn = !powerUi.on
                        power.toggle()
                        if (turningOn) scope.launch { delay(60); scroll.animateScrollTo(scroll.maxValue) }
                    },
                    onHelp = power::openGuide, onStyle = power::setStyle,
                )
            }
        }
        JobFormBottomBar(
            label = when {
                vm.isEdit && form.status != "DRAFT" -> JobSubmitLabel.SAVE
                powerOn && powerUi.on && bill.short -> JobSubmitLabel.SHORT
                powerOn -> JobSubmitLabel.POWER
                else -> JobSubmitLabel.SUBMIT
            },
            saving = vm.saving, bill = bill, sum = powerOn.takeIf { powerOn || powerPending }, onPreview = { preview = true }, onSubmit = ::submit,
        )
    }

    PostingAiHost(ai, remember(form) { form.aiContext() }) { vm.putAi(it.title, it.text) }
    if (preview) Dialog({ preview = false }, DialogProperties(usePlatformDefaultWidth = false)) { JobPostingPreviewScreen(form) { preview = false } }
    if (deadline) JobDeadlinePicker(form.deadline, onDismiss = { deadline = false }) { d -> deadline = false; vm.edit { it.copy(deadline = d) } }
    if (vm.askResume) PostingResumeDialog(vm::resume, vm::startNew)
    if (vm.askExit) PostingExitDialog(vm.exitMode, vm::saveAndExit, vm::discardAndExit, vm::cancelExit)
    vm.limit?.let { e -> PostingLimitPrompt(limitMessage(e), onMyPostings = { vm.limit = null; onOpenMyPostings() }, onClose = { vm.limit = null }) }
    vm.error?.let { m -> QuoteDialog("오류", m, "확인", onConfirm = { vm.error = null }, onDismiss = { vm.error = null }) }
    if (!vm.isEdit) {
        powerUi.guidePage?.let { page ->
            PowerGuideSheet(page, powerUi.style, powerCardText(form), bill.copy(on = true), onSkip = power::guideSkip, onPrev = power::guidePrev, onNext = power::guideNext, onDismiss = power::guideDismiss)
        }
        if (powerUi.confirm) PowerConfirmSheet(bill, powerUi.style, sending = vm.saving, onPay = { vm.save(asDraft = false, power = powerUi.sendStyle, onDone = power::closeConfirm) }, onDismiss = power::closeConfirm)
    }
    PointShortageHost(shortage, stringResource(R.string.power_feature_label))
    BlockToastHost(toasts, editor)
}

@Composable
private fun JobFormLoadFailed(modifier: Modifier, onRetry: () -> Unit) = Column(
    modifier.fillMaxWidth().padding(20.dp), Arrangement.spacedBy(12.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
) {
    androidx.compose.material3.Text(stringResource(R.string.job_form_load_failed), color = AppColors.TextSub)
    JobButton(stringResource(R.string.posting_ai_retry), filled = true, enabled = true, modifier = Modifier.fillMaxWidth(), onClick = onRetry)
}

private fun limitMessage(e: PostingLimitException): String = e.serverMessage.takeIf { e.hasData }.withoutMembershipCopy()
    ?: e.limit?.let { "공개 중인 ${e.kindLabel} 공고는 ${it}개까지 등록할 수 있어요(현재 ${e.used ?: 0}개). 마감할 공고를 정리해 주세요." }
    ?: "공개 중인 공고 수가 한도에 도달했어요. 마감할 공고를 정리해 주세요."
