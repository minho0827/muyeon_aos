package com.muyeon.app.ui.style

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.common.UploadImagePreparer
import com.muyeon.app.ui.style.tag.StyleTagSheet
import com.muyeon.app.ui.style.tag.TagBrandActions
import com.muyeon.app.ui.style.write.StyleBodySheet
import com.muyeon.app.ui.style.write.StyleComposeStep
import com.muyeon.app.ui.style.write.StyleLeaveDialog
import com.muyeon.app.ui.style.write.StylePickStep
import com.muyeon.app.ui.style.write.StyleProductSearchSheet
import com.muyeon.app.ui.style.write.StyleTagStep
import com.muyeon.app.ui.style.write.StyleTopToast
import com.muyeon.app.ui.style.write.StyleWriteStep
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.utils.TokenManager
import com.muyeon.domain.model.style.StyleLimits
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * ★ 2026-12-06 스타일 올리기 흐름 화면(계획: Muyeon/docs/style-upload-flow-plan-2026-12-06.md) — 단계마다 가로로 밀려 바뀐다.
 *   사진 고르기([StylePickStep]) → 상품 태그([StyleTagStep]) → 글쓰기([StyleComposeStep]). 고치기는 태그 단계부터.
 *   ← · 시스템 뒤로 = 앞 단계. 첫 단계에서 고른 게 있으면 나가기 확인([StyleLeaveDialog]). 백그라운드로 가면 쓰던 글을 기기에 둔다.
 */
@Composable
fun StyleWriteScreen(
    editId: Long?,
    resume: Boolean,
    section: String? = null,
    onBack: () -> Unit,
    onDone: (Long) -> Unit,
    onPosted: () -> Unit,
    vm: StyleWriteViewModel = koinViewModel { parametersOf(editId, resume, section) },
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val owner = LocalLifecycleOwner.current
    var askLeave by rememberSaveable { mutableStateOf(false) }
    var topToast by remember { mutableStateOf<String?>(null) }
    var topToastSeq by remember { mutableLongStateOf(0L) }

    val exit: (Boolean) -> Unit = { keep -> vm.leave(keep); onBack() }
    val tryBack: () -> Unit = {
        if (!vm.stepBack()) {
            if (vm.isEdit || vm.hasContent) askLeave = true else exit(false)
        }
    }
    BackHandler(onBack = tryBack)

    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) vm.persist() }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(vm) {
        vm.events.collect { e ->
            when (e) {
                is StyleWriteEvent.ToastRes -> Toast.makeText(context, e.res, Toast.LENGTH_SHORT).show()
                is StyleWriteEvent.Toast -> Toast.makeText(context, e.text, Toast.LENGTH_SHORT).show()
                is StyleWriteEvent.TopToastRes -> { topToast = context.getString(e.res); topToastSeq++ }
                is StyleWriteEvent.Done -> onDone(e.postId)
                StyleWriteEvent.Posted -> onPosted()
                StyleWriteEvent.Abandon -> exit(false)
            }
        }
    }

    // 시스템 사진 고르기(권한 없음 — 매니페스트가 READ_MEDIA_IMAGES 를 일부러 빼 두었다). 한 번에 최대 10장.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxItems = StyleLimits.PHOTOS_MAX)) { vm.onPicked(it) }
    val openPicker = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    LaunchedEffect(s.loading) {
        if (!s.loading && !vm.isEdit && s.step == StyleWriteStep.PICK && s.picks.isEmpty() && !vm.autoPickDone) {
            vm.autoPickDone = true
            openPicker()
        }
    }
    // ★ 12-05 브랜드 로고·상품 사진 1장 — 자르지 않고 바로 올린다(작은 사진이라 띠를 기다리지 않는다).
    fun singleUpload(onStart: () -> Unit, onFail: () -> Unit, onUrl: (String) -> Unit) =
        { uri: android.net.Uri? ->
            if (uri != null) {
                onStart()
                scope.launch {
                    val api = com.muyeon.app.ui.jobposting.JobPostingApi(TokenManager.getAccessToken(context))
                    val bytes = UploadImagePreparer.prepare(context, uri)
                    if (bytes == null) { onFail(); Toast.makeText(context, R.string.style_upload_failed, Toast.LENGTH_SHORT).show(); return@launch }
                    api.uploadImage(bytes).onSuccess(onUrl)
                        .onFailure { onFail(); Toast.makeText(context, it.message ?: context.getString(R.string.style_upload_failed), Toast.LENGTH_SHORT).show() }
                }
            }
        }
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia(),
        singleUpload({ vm.onLogoUploading(true) }, { vm.onLogoUploading(false) }, vm::setLogo))
    val productPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia(),
        singleUpload({ vm.onProductUploading(true) }, { vm.onProductUploading(false) }, vm::setProductImage))

    val pager = rememberPagerState { s.images.size }

    Box(Modifier.fillMaxSize().background(AppColors.Surface).statusBarsPadding()) {
        if (s.loading) {
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = AppColors.Primary)
        } else {
            AnimatedContent(
                s.step, Modifier.fillMaxSize(), label = "styleStep",
                transitionSpec = {
                    val forward = targetState.ordinal > initialState.ordinal
                    slideInHorizontally(tween(STEP_MS)) { if (forward) it else -it } togetherWith slideOutHorizontally(tween(STEP_MS)) { if (forward) -it else it }
                },
            ) { step ->
                when (step) {
                    StyleWriteStep.PICK -> StylePickStep(
                        s, onClose = tryBack, onAddPhotos = openPicker, onTap = vm::tapPick, onMulti = vm::setMulti, onRatio = vm::setRatio,
                        onCrop = vm::setCrop, claimRatioPop = vm::claimRatioPop, onNext = vm::pickNext,
                    )
                    StyleWriteStep.TAG -> StyleTagStep(
                        s, pager, backIcon = if (vm.isEdit) R.drawable.ic_web_close else null, onBack = tryBack, onNext = vm::toCompose,
                        onTapAt = vm::startTag, onAddTag = { vm.startTag(it) }, onDrag = vm::dragTag, onRelease = vm::releaseTag,
                        onEditTag = vm::editTag, onRemoveTag = vm::removeTag,
                    )
                    StyleWriteStep.COMPOSE -> StyleComposeStep(
                        s, isEdit = vm.isEdit, onBack = tryBack, onSubmit = vm::submit, onRemovePhoto = vm::removePhoto,
                        onTitle = vm::onTitle, onBody = vm::onBody, onHashtag = vm::onHashtag, onBodyInfo = vm::openBodySheet,
                        onGenre = vm::pickGenre, onStyle = vm::toggleStyle, onSection = vm::pickSection,
                    )
                }
            }
        }
        StyleTopToast(topToast, topToastSeq, Modifier.align(Alignment.TopCenter))
    }

    s.search?.let { sh ->
        StyleProductSearchSheet(
            state = sh, myProducts = s.myProducts, initialBrands = s.brands, onQuery = vm::onSearchQuery,
            onPickProduct = vm::pickMyProduct, onPickBrand = vm::pickSearchBrand, onClosed = vm::closeSearch,
        )
    }
    if (s.search == null) s.sheet?.let { sh ->
        StyleTagSheet(
            state = sh,
            brands = s.brands, logo = vm.logoSlot(sh),
            brandActions = TagBrandActions(
                onPick = vm::pickBrand, onNew = vm::newBrand, onClear = vm::clearBrand, search = vm::searchBrands,
                onType = { vm.onSheet(brand = it) },
                onPickLogo = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onRemoveLogo = { vm.setLogo(null) },
            ),
            categories = s.categories, onPickCategory = vm::pickCategory, onRetryCategories = vm::loadCategories,
            onName = { vm.onSheet(name = it) },
            onPickProduct = { productPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onRemoveProduct = { vm.setProductImage(null) }, onPrice = vm::onPrice,
            onUrl = { vm.onSheet(url = it) }, onUrlBlur = vm::onUrlBlur,
            onSave = vm::saveSheet, onDelete = vm::deleteSheetTag, onDismiss = vm::dismissSheet,
        )
    }
    s.bodySheet?.let { b ->
        StyleBodySheet(
            b, onHeight = vm::onBodyHeight, onWeight = vm::onBodyWeight, onConsent = vm::toggleBodyConsent,
            onInfo = vm::showBodyInfo, onConsentDoc = vm::showConsent,
            onPolicy = { com.muyeon.app.ui.policy.PolicyActivity.start(context, "privacy") },
            onSave = vm::saveBody, onRemove = vm::removeBody, onClosed = vm::closeBodySheet,
        )
    }
    if (askLeave) {
        // ★ 12-06 고치기 · 넘긴 사진이 아직 없는 새 글(고르기만 함) — 남길 쓰던 글이 없으니 "작성 중인 내용이 사라져요" [취소] [나가기].
        if (!vm.canKeepDraft) {
            com.muyeon.app.common_components.dialog.CustomDialog(
                title = stringResource(R.string.style_leave_q), content = null,
                leftButtonText = stringResource(R.string.common_cancel), rightButtonText = stringResource(R.string.style_leave_ok),
                buttonCount = 2, alignment = com.muyeon.app.common_components.dialog.ContentAlignment.Middle,
                onDismiss = { askLeave = false }, onLeftButtonClick = { askLeave = false },
                onRightButtonClick = { askLeave = false; exit(false) }, showPopup = true,
            )
        } else {
            StyleLeaveDialog(
                onKeep = { askLeave = false; exit(true) },
                onDelete = { askLeave = false; exit(false) },
                onCancel = { askLeave = false },
            )
        }
    }
}

private const val STEP_MS = 250
