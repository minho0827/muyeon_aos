package com.muyeon.app.ui.shop.manage

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonDialog
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind
import com.muyeon.app.ui.common.WriteExitDialog
import com.muyeon.app.ui.shop.ShopEmpty
import com.muyeon.app.ui.shop.ShopError
import com.muyeon.app.ui.shop.ShopTopBar
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.shop.ShopBrandProfileRules
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

/** 입력 칸(키보드 [다음] 순서: 한글명 → 스토리, 자사몰 주소 → 인스타그램 → 완료). */
private enum class ProfileInput { NAME_KO, STORY, SHOP_URL, INSTAGRAM }

/**
 * ★ 2026-12-07 내 브랜드 정보(iOS 와 같은 순서).
 *   브랜드 이름(읽기 전용) · 로고(정사각형) · 한글명(60) · 브랜드 스토리(500, 여러 줄) · 배너(3:1) · 자사몰 주소 · 인스타그램 · 아래 고정 [저장].
 *   상태 4가지는 따로 그린다(로딩 · 내용 · 빈 화면 · 오류). 사진 고르기는 상품 등록과 같은 OS 사진 고르기 + 처음 한 번 안내.
 *   나가기: 바뀐 내용이 있으면 공용 WriteExitDialog(나가기 = 임시 저장 유지 · 삭제하고 나가기 · 취소).
 */
@Composable
fun ShopBrandProfileScreen(actions: ShopManageActions, vm: ShopBrandProfileViewModel = koinViewModel()) {
    val ui by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val fieldY = remember { mutableStateMapOf<ShopBrandProfileField, Int>() }
    var askLeave by rememberSaveable { mutableStateOf(false) }
    var photoGuide by rememberSaveable { mutableStateOf(false) }
    // 어느 칸 사진을 고르는 중인지 — 사진 고르기에서 돌아오기 전에 화면이 다시 만들어져도 남게 저장한다.
    var pickTarget by rememberSaveable { mutableStateOf<String?>(null) }

    val content = ui as? ShopBrandProfileUiState.Content
    val tryBack: () -> Unit = {
        focus.clearFocus()
        if (content != null && content.dirty && !content.saving) askLeave = true else actions.back()
    }
    BackHandler(onBack = tryBack)

    LaunchedEffect(vm) {
        vm.events.collect { e ->
            when (e) {
                is ShopBrandProfileEvent.Saved -> actions.sendBrandProfileChanged(e.brandId)
                is ShopBrandProfileEvent.ScrollTo -> {
                    focus.clearFocus()
                    fieldY[e.field]?.let { y -> scope.launch { scroll.animateScrollTo((y - with(density) { 20.dp.roundToPx() }).coerceAtLeast(0)) } }
                }
                is ShopBrandProfileEvent.Toast -> Toast.makeText(context, e.text ?: e.res?.let(context::getString).orEmpty(), Toast.LENGTH_SHORT).show()
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u ->
        when (pickTarget) {
            ShopBrandProfileField.LOGO.server -> vm.pickLogo(u?.toString())
            ShopBrandProfileField.BANNER.server -> vm.pickBanner(u?.toString())
        }
        pickTarget = null
    }
    val prefs = remember { context.getSharedPreferences("shop_manage_drafts", android.content.Context.MODE_PRIVATE) }
    val openPicker: () -> Unit = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val tapPick: (ShopBrandProfileField) -> Unit = { field ->
        focus.clearFocus()
        pickTarget = field.server
        if (prefs.getBoolean(KEY_PHOTO_GUIDE, false)) openPicker() else photoGuide = true
    }

    Box(Modifier.fillMaxSize().background(AppColors.Surface)) {
        Column(Modifier.fillMaxSize().imePadding()) {
            ShopTopBar(
                onBack = tryBack,
                center = { Text(stringResource(R.string.shop_brand_profile_title), style = AppTypography.Section16.copy(fontSize = 17.sp), color = AppColors.TextHead, maxLines = 1) },
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (val s = ui) {
                    ShopBrandProfileUiState.Loading -> BrandProfileLoading()
                    ShopBrandProfileUiState.Empty -> BrandProfileEmpty()
                    is ShopBrandProfileUiState.Error -> ShopError(s.message, onRetry = vm::load)
                    is ShopBrandProfileUiState.Content -> BrandProfileContent(
                        s, vm, scroll, onPick = tapPick,
                        onPlaced = { field, y -> fieldY[field] = y },
                    )
                }
            }
            content?.let { c -> BrandProfileSaveBar(c) { focus.clearFocus(); vm.submit() } }
        }
        // 저장 중 — 폼은 그대로 두고 누름만 막는다(두 번 보내기 막기는 ViewModel 도 한다).
        if (content?.saving == true) {
            BackHandler {}
            Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() } }.testTag("shop.brandProfile.saving"))
        }
    }

    if (photoGuide) {
        MuyeonDialog(
            title = stringResource(R.string.shop_manage_perm_title),
            message = stringResource(R.string.shop_brand_profile_perm_body),
            actions = listOf(
                MuyeonDialogAction(stringResource(R.string.shop_manage_perm_allow), MuyeonDialogKind.PRIMARY) { prefs.edit().putBoolean(KEY_PHOTO_GUIDE, true).apply(); openPicker() },
                MuyeonDialogAction(stringResource(R.string.shop_manage_later), MuyeonDialogKind.CANCEL) { pickTarget = null },
            ),
            onDismiss = { photoGuide = false },
        )
    }
    if (askLeave) {
        WriteExitDialog(
            onKeepAndLeave = actions.back,
            onDeleteAndLeave = { vm.discardDraft(); actions.back() },
            onDismiss = { askLeave = false },
        )
    }
}

/** 로딩 — 칸 자리표시(제목 줄 + 칸). */
@Composable
private fun BrandProfileLoading() {
    Column(Modifier.fillMaxSize().padding(16.dp).testTag("shop.brandProfile.loading"), verticalArrangement = Arrangement.spacedBy(26.dp)) {
        listOf(48.dp, 88.dp, 48.dp, 140.dp).forEach { h ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.width(90.dp).height(14.dp).clip(CircleShape).background(AppColors.Placeholder))
                Box(Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(8.dp)).background(AppColors.Placeholder))
            }
        }
    }
}

/** 빈 화면 — 연결된 브랜드가 없다(내 브랜드가 아니거나 없는 브랜드). */
@Composable
private fun BrandProfileEmpty() {
    ShopEmpty(stringResource(R.string.shop_brand_profile_empty), Modifier.testTag("shop.brandProfile.empty"))
}

/** 내용 — 위→아래: 브랜드 이름 · 로고 · 한글명 · 스토리 · 배너 · 자사몰 · 인스타그램. 바깥을 누르면 키보드를 닫는다. */
@Composable
private fun BrandProfileContent(
    s: ShopBrandProfileUiState.Content,
    vm: ShopBrandProfileViewModel,
    scroll: androidx.compose.foundation.ScrollState,
    onPick: (ShopBrandProfileField) -> Unit,
    onPlaced: (ShopBrandProfileField, Int) -> Unit,
) {
    val f = s.form
    val focus = LocalFocusManager.current
    val requesters = remember { ProfileInput.entries.associateWith { FocusRequester() } }
    var focused by remember { mutableStateOf<ProfileInput?>(null) }
    val focusOf: (ProfileInput) -> (Boolean) -> Unit = { i -> { on -> if (on) focused = i else if (focused == i) focused = null } }
    fun Modifier.at(field: ShopBrandProfileField) = onGloballyPositioned { onPlaced(field, it.positionInParent().y.toInt()) }
    fun border(field: ShopBrandProfileField, input: ProfileInput): Color =
        if (s.errors[field] != null) AppColors.Danger else if (focused == input) AppColors.TextHead else AppColors.ChipBorder

    Column(
        Modifier.fillMaxSize().verticalScroll(scroll)
            .pointerInput(Unit) { detectTapGestures { focus.clearFocus() } }
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp)
            .testTag("shop.brandProfile.form"),
        verticalArrangement = Arrangement.spacedBy(26.dp),
    ) {
        ProfileSection(stringResource(R.string.shop_brand_profile_name), null, Modifier) {
            Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp)).background(AppColors.SurfaceMuted).padding(horizontal = 14.dp, vertical = 12.dp).testTag("shop.brandProfile.name"), Alignment.CenterStart) {
                Text(f.name, style = AppTypography.Body15, color = AppColors.TextBody, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(stringResource(R.string.shop_brand_profile_name_note), style = AppTypography.Caption12, color = AppColors.TextHint)
        }
        ProfileSection(stringResource(R.string.shop_brand_profile_logo), s.errors[ShopBrandProfileField.LOGO], Modifier.at(ShopBrandProfileField.LOGO)) {
            ProfileImageSlot(
                f.logo, Modifier.size(88.dp), RoundedCornerShape(8.dp), "shop.brandProfile.logo",
                onPick = { onPick(ShopBrandProfileField.LOGO) }, onRemove = vm::removeLogo, onRetry = vm::retryLogo,
            )
            Text(stringResource(R.string.shop_brand_profile_logo_hint), style = AppTypography.Caption12, color = AppColors.TextHint)
        }
        ProfileSection(stringResource(R.string.shop_brand_profile_name_ko), s.errors[ShopBrandProfileField.NAME_KO], Modifier.at(ShopBrandProfileField.NAME_KO)) {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ManageField(
                    f.nameKo, vm::setNameKo, stringResource(R.string.shop_brand_profile_name_ko_hint), "shop.brandProfile.nameKo",
                    border = border(ShopBrandProfileField.NAME_KO, ProfileInput.NAME_KO), requester = requesters.getValue(ProfileInput.NAME_KO),
                    onFocus = focusOf(ProfileInput.NAME_KO), ime = ImeAction.Next, onIme = { requesters.getValue(ProfileInput.STORY).requestFocus() },
                )
                Counter(f.nameKo.length, ShopBrandProfileRules.NAME_KO_MAX, "shop.brandProfile.nameKo.count")
            }
        }
        ProfileSection(stringResource(R.string.shop_brand_profile_story), s.errors[ShopBrandProfileField.STORY], Modifier.at(ShopBrandProfileField.STORY)) {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // 여러 줄 — 줄 수 제한 없이 칸이 늘고, 바깥 화면이 함께 스크롤된다(엔터 = 줄바꿈).
                ManageField(
                    f.story, vm::setStory, stringResource(R.string.shop_brand_profile_story_hint), "shop.brandProfile.story",
                    border = border(ShopBrandProfileField.STORY, ProfileInput.STORY), requester = requesters.getValue(ProfileInput.STORY),
                    onFocus = focusOf(ProfileInput.STORY), singleLine = false, maxLines = Int.MAX_VALUE, ime = ImeAction.Default, minHeight = 140,
                )
                Counter(f.story.length, ShopBrandProfileRules.STORY_MAX, "shop.brandProfile.story.count")
            }
        }
        ProfileSection(stringResource(R.string.shop_brand_profile_banner), s.errors[ShopBrandProfileField.BANNER], Modifier.at(ShopBrandProfileField.BANNER)) {
            ProfileImageSlot(
                f.banner, Modifier.fillMaxWidth().aspectRatio(3f), RoundedCornerShape(8.dp), "shop.brandProfile.banner", thumbnail = false,
                onPick = { onPick(ShopBrandProfileField.BANNER) }, onRemove = vm::removeBanner, onRetry = vm::retryBanner,
            )
            Text(stringResource(R.string.shop_brand_profile_banner_hint), style = AppTypography.Caption12, color = AppColors.TextHint)
        }
        ProfileSection(stringResource(R.string.shop_brand_profile_shop_url), s.errors[ShopBrandProfileField.SHOP_URL], Modifier.at(ShopBrandProfileField.SHOP_URL)) {
            ManageField(
                f.shopUrl, vm::setShopUrl, stringResource(R.string.shop_brand_profile_shop_url_hint), "shop.brandProfile.shopUrl",
                border = border(ShopBrandProfileField.SHOP_URL, ProfileInput.SHOP_URL), requester = requesters.getValue(ProfileInput.SHOP_URL),
                onFocus = focusOf(ProfileInput.SHOP_URL), keyboard = KeyboardType.Uri, ime = ImeAction.Next, onIme = { requesters.getValue(ProfileInput.INSTAGRAM).requestFocus() },
            )
        }
        ProfileSection(stringResource(R.string.shop_brand_profile_instagram), s.errors[ShopBrandProfileField.INSTAGRAM], Modifier.at(ShopBrandProfileField.INSTAGRAM)) {
            ManageField(
                f.instagram, vm::setInstagram, stringResource(R.string.shop_brand_profile_instagram_hint), "shop.brandProfile.instagram",
                border = border(ShopBrandProfileField.INSTAGRAM, ProfileInput.INSTAGRAM), requester = requesters.getValue(ProfileInput.INSTAGRAM),
                onFocus = focusOf(ProfileInput.INSTAGRAM), keyboard = KeyboardType.Uri, ime = ImeAction.Done, onIme = { focus.clearFocus() },
            )
        }
    }
}

/** 칸 머리(제목 15 굵게) + 내용 + 오류(빨강 12). */
@Composable
private fun ProfileSection(title: String, err: ShopBrandProfileFieldError?, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = AppTypography.Body15.copy(fontWeight = FontWeight.Bold), color = if (err != null) AppColors.Danger else AppColors.TextHead)
        content()
        err?.let { Text(profileErrorText(it), style = AppTypography.Caption12, color = AppColors.Danger, modifier = Modifier.testTag("shop.brandProfile.err")) }
    }
}

@Composable
private fun profileErrorText(e: ShopBrandProfileFieldError): String = e.serverMessage ?: stringResource(
    when (e.kind) {
        ShopBrandProfileError.IMAGE_FAILED -> R.string.shop_brand_profile_err_image
        ShopBrandProfileError.NAME_KO_MAX -> R.string.shop_brand_profile_err_name_ko_max
        ShopBrandProfileError.STORY_MAX -> R.string.shop_brand_profile_err_story_max
        ShopBrandProfileError.SHOP_URL_BAD -> R.string.shop_brand_profile_err_shop_url
        ShopBrandProfileError.INSTAGRAM_BAD -> R.string.shop_brand_profile_err_instagram
        ShopBrandProfileError.SERVER -> R.string.shop_error
    },
)

@Composable
private fun Counter(n: Int, max: Int, tag: String) {
    Text(stringResource(R.string.shop_brand_profile_count, n, max), style = AppTypography.Caption12, color = AppColors.TextHint, modifier = Modifier.testTag(tag))
}

/**
 * 로고 · 배너 한 칸 — 없으면 점선 [사진 고르기], 있으면 사진(누르면 다른 사진으로 바꾸기) + 오른쪽 위 [X] 빼기.
 *   올리는 중이면 스피너, 실패면 [다시 올리기](상품 사진과 같은 모양).
 */
@Composable
private fun ProfileImageSlot(
    photo: ShopManagePhoto?, modifier: Modifier, shape: Shape, tag: String, thumbnail: Boolean = true,
    onPick: () -> Unit, onRemove: () -> Unit, onRetry: () -> Unit,
) {
    if (photo == null) {
        ProfileImageAdd(modifier, tag, onPick)
        return
    }
    val pickLabel = stringResource(R.string.shop_brand_profile_image_pick)
    Box(modifier.testTag(tag)) {
        Box(
            Modifier.fillMaxSize().clip(shape).background(AppColors.ImagePlaceholder)
                .clickable(enabled = photo.state == ShopManagePhoto.State.DONE, onClick = onPick).semantics { contentDescription = pickLabel },
        ) {
            PhotoImage(photo.url ?: photo.localUri, thumbnail = thumbnail)
            when (photo.state) {
                ShopManagePhoto.State.UPLOADING -> ProfileImageUploading(tag)
                ShopManagePhoto.State.FAILED -> ProfileImageFailed(tag, onRetry)
                ShopManagePhoto.State.DONE -> Unit
            }
        }
        val rm = stringResource(R.string.shop_manage_photo_remove)
        Box(
            Modifier.align(Alignment.TopEnd).padding(4.dp).size(24.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f))
                .clickable(onClick = onRemove).semantics { contentDescription = rm }.testTag("$tag.remove"),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(R.drawable.ic_web_close), null, tint = Color.White, modifier = Modifier.size(12.dp)) }
    }
}

/** 빈 칸 — 점선 테두리 + 사진 아이콘 + [사진 고르기]. */
@Composable
private fun ProfileImageAdd(modifier: Modifier, tag: String, onPick: () -> Unit) {
    val label = stringResource(R.string.shop_brand_profile_image_pick)
    Column(
        modifier.drawBehind {
            drawRoundRect(AppColors.ChipBorder, cornerRadius = CornerRadius(8.dp.toPx()), style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
        }.clip(RoundedCornerShape(8.dp)).clickable(onClick = onPick).semantics { contentDescription = label }.testTag("$tag.add"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Icon(painterResource(R.drawable.ic_chat_photos), null, tint = AppColors.TextSub, modifier = Modifier.size(24.dp))
        Text(label, style = AppTypography.Caption12, color = AppColors.TextHint, maxLines = 1)
    }
}

@Composable
private fun ProfileImageUploading(tag: String) {
    val lbl = stringResource(R.string.shop_manage_photo_uploading)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)).semantics { contentDescription = lbl }.testTag("$tag.uploading"), Alignment.Center) {
        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun ProfileImageFailed(tag: String, onRetry: () -> Unit) {
    val lbl = stringResource(R.string.shop_manage_photo_failed)
    Column(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable(onClick = onRetry).semantics { contentDescription = lbl }.testTag("$tag.retry"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Icon(painterResource(R.drawable.ic_chat_retry), null, tint = Color.White, modifier = Modifier.size(20.dp))
        Text(stringResource(R.string.shop_manage_photo_retry), style = AppTypography.Caption12.copy(fontSize = 11.sp), color = Color.White)
    }
}

/** 아래 고정 [저장] — 바뀐 게 있어야 켜지고(검정), 저장 중에는 스피너 + '저장 중'(상품 등록과 같은 모양). */
@Composable
private fun BrandProfileSaveBar(s: ShopBrandProfileUiState.Content, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().drawBehind { drawRect(Color.Black.copy(alpha = 0.06f), topLeft = androidx.compose.ui.geometry.Offset(0f, -2.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx())) }
            .background(AppColors.Surface).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(10.dp)).background(if (s.canSave) AppColors.TextHead else AppColors.TextDisabled)
                .clickable(enabled = s.canSave, interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick).testTag("shop.brandProfile.save"),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (s.saving) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            Text(stringResource(if (s.saving) R.string.shop_manage_saving else R.string.shop_manage_save), style = AppTypography.Body15.copy(fontWeight = FontWeight.Bold), color = Color.White)
        }
    }
}
