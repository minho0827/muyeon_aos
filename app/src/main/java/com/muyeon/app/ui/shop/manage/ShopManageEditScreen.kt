package com.muyeon.app.ui.shop.manage

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonDialog
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind
import com.muyeon.app.ui.common.ThousandsCommaTransformation
import com.muyeon.app.ui.common.WriteExitDialog
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.shop.ShopCheckMark
import com.muyeon.app.ui.shop.ShopColorDot
import com.muyeon.app.ui.shop.ShopColors
import com.muyeon.app.ui.shop.ShopError
import com.muyeon.app.ui.shop.ShopSheet
import com.muyeon.app.ui.shop.ShopSheetMotion
import com.muyeon.app.ui.shop.ShopTopBar
import com.muyeon.app.ui.shop.colorName
import com.muyeon.app.ui.shop.rememberShopSheetMotionState
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.shop.ShopCategory
import com.muyeon.domain.model.shop.ShopManageStatus
import com.muyeon.domain.model.shop.ShopSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import kotlin.math.roundToInt

/** 입력 칸(키보드 [다음] 순서: 이름 → 정가 → 할인가 → 주소, iOS nextField 와 같다). */
private enum class Input { NAME, PRICE, SALE, SIZE, URL }

/**
 * ★ 2026-12-06 상품 등록 · 수정(iOS ShopManageEditScreen 과 같은 순서·모양).
 *   사진(10장 · 길게 눌러 끌어 순서 · 첫 장 대표) · 브랜드 · 카테고리(시트: 1단 → 2단) · 이름 · 정가 · 할인가(숫자 자판, 1,000 꼴, 할인율) ·
 *   성별 · 색상 18 · 사이즈(직접 · 자주 쓰는 값 · 순서 · 품절) · 쇼핑몰 주소 · 상태 · 아래 고정 [저장].
 *   사진 고르기는 OS 사진 고르기(PickMultipleVisualMedia — 저장소 권한이 필요 없다). 처음 한 번 앱 안내를 먼저 보여 준다(iOS 권한 안내와 같은 문구).
 *   나가기: 바뀐 내용이 있으면 공용 WriteExitDialog(나가기 = 임시 저장 유지 · 삭제하고 나가기 · 취소).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShopManageEditScreen(actions: ShopManageActions, vm: ShopManageEditViewModel = koinViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val fieldY = remember { mutableStateMapOf<ShopManageField, Int>() }
    val requesters = remember { Input.entries.associateWith { FocusRequester() } }
    var focused by remember { mutableStateOf<Input?>(null) }
    var askLeave by rememberSaveable { mutableStateOf(false) }
    var categoryOpen by rememberSaveable { mutableStateOf(false) }
    var photoGuide by rememberSaveable { mutableStateOf(false) }
    // 고른 칸 표시(검정 테두리) — 키보드를 닫아 칸을 벗어나면 지운다.
    val focusOf: (Input) -> (Boolean) -> Unit = { i -> { f -> if (f) focused = i else if (focused == i) focused = null } }
    val tryBack: () -> Unit = {
        focus.clearFocus()
        if (s.dirty && !s.saving) askLeave = true else actions.back()
    }
    BackHandler(enabled = !categoryOpen, onBack = tryBack)

    LaunchedEffect(vm) {
        vm.events.collect { e ->
            when (e) {
                is ShopManageEditEvent.Done -> { actions.sendResult(e.result); actions.back() }
                is ShopManageEditEvent.Changed -> actions.sendResult(e.result)
                is ShopManageEditEvent.ScrollTo -> {
                    focus.clearFocus()
                    fieldY[e.field]?.let { y -> scope.launch { scroll.animateScrollTo((y - with(density) { 20.dp.roundToPx() }).coerceAtLeast(0)) } }
                }
                is ShopManageEditEvent.Toast -> Toast.makeText(context, e.text ?: e.res?.let(context::getString).orEmpty(), Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 사진 고르기 — 남은 자리가 1장이면 한 장 고르기(여러 장 고르기는 최대 2장 이상이어야 한다).
    val multi = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxItems = ShopManageRules.IMAGES_MAX)) { uris -> vm.addPicked(uris.map { it.toString() }) }
    val single = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> vm.addPicked(listOfNotNull(u?.toString())) }
    val prefs = remember { context.getSharedPreferences("shop_manage_drafts", android.content.Context.MODE_PRIVATE) }
    val openPicker: () -> Unit = {
        val req = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        if (ShopManageRules.photoRoom(vm.state.value.form) == 1) single.launch(req) else multi.launch(req)
    }
    val tapAddPhoto: () -> Unit = {
        focus.clearFocus()
        if (prefs.getBoolean(KEY_PHOTO_GUIDE, false)) openPicker() else photoGuide = true
    }

    Box(Modifier.fillMaxSize().background(AppColors.Surface)) {
        Column(Modifier.fillMaxSize().imePadding()) {
            ShopTopBar(
                onBack = tryBack,
                center = { Text(stringResource(if (vm.productId == null) R.string.shop_manage_edit_title_new else R.string.shop_manage_edit_title), style = AppTypography.Section16.copy(fontSize = 17.sp), color = AppColors.TextHead, maxLines = 1) },
            )
            when {
                s.loading -> Box(Modifier.weight(1f)) { ShopManageListSkeleton() }
                s.loadError != null -> ShopError(s.loadError, onRetry = vm::load, modifier = Modifier.weight(1f))
                else -> androidx.compose.runtime.CompositionLocalProvider(LocalManageReadOnly provides s.locked) {
                    val f = s.form
                    if (s.locked) LockedBanner()
                    fun Modifier.at(field: ShopManageField) = onGloballyPositioned { fieldY[field] = it.positionInParent().y.toInt() }
                    // 바깥(칸이 아닌 곳)을 누르면 키보드를 닫는다.
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)
                            .pointerInput(Unit) { detectTapGestures { focus.clearFocus() } }
                            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp)
                            .testTag("shop.manage.form"),
                        verticalArrangement = Arrangement.spacedBy(26.dp),
                    ) {
                        Section(ShopManageField.IMAGES, stringResource(R.string.shop_manage_photos), true, s, Modifier.at(ShopManageField.IMAGES)) {
                            PhotoStrip(f, onAdd = tapAddPhoto, onRemove = vm::removePhoto, onRetry = vm::retryPhoto, onMove = vm::movePhoto)
                        }
                        Section(ShopManageField.BRAND, stringResource(R.string.shop_manage_brand), true, s, Modifier.at(ShopManageField.BRAND)) {
                            if (s.brandFixed) {
                                Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp)).background(AppColors.SurfaceMuted).padding(horizontal = 14.dp).testTag("shop.manage.brand.fixed"), Alignment.CenterStart) {
                                    Text(s.brandName, style = AppTypography.Body15, color = AppColors.TextBody, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            } else {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    s.brands.forEach { b -> ShopManagePill(b.name, f.brandId == b.id, "shop.manage.edit.brand.${b.id}") { vm.setBrand(b.id) } }
                                }
                            }
                        }
                        Section(ShopManageField.CATEGORY, stringResource(R.string.shop_manage_category), true, s, Modifier.at(ShopManageField.CATEGORY)) {
                            val label = listOfNotNull(f.parentCategoryName, f.categoryName).joinToString(" > ").takeIf { f.categoryId != null && it.isNotEmpty() }
                            Row(
                                Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(8.dp))
                                    .border(1.dp, if (s.errors[ShopManageField.CATEGORY] != null) AppColors.Danger else AppColors.ChipBorder, RoundedCornerShape(8.dp))
                                    .clickable(enabled = !s.locked) { focus.clearFocus(); categoryOpen = true }.testTag("shop.manage.category").padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(label ?: stringResource(R.string.shop_manage_category_pick), style = AppTypography.Body15, color = if (label == null) AppColors.TextHint else AppColors.TextBody, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Icon(painterResource(R.drawable.ic_web_arrow), null, tint = AppColors.TextHint, modifier = Modifier.size(16.dp).rotate(-90f))
                            }
                        }
                        Section(ShopManageField.NAME, stringResource(R.string.shop_manage_name), true, s, Modifier.at(ShopManageField.NAME)) {
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                ManageField(
                                    f.name, vm::setName, stringResource(R.string.shop_manage_name_hint), "shop.manage.name",
                                    border = border(s, ShopManageField.NAME, focused == Input.NAME), requester = requesters.getValue(Input.NAME),
                                    onFocus = focusOf(Input.NAME), singleLine = false, maxLines = 4,
                                    ime = ImeAction.Next, onIme = { requesters.getValue(Input.PRICE).requestFocus() },
                                )
                                Text("${f.name.length}/${ShopManageRules.NAME_MAX}", style = AppTypography.Caption12, color = AppColors.TextHint, modifier = Modifier.testTag("shop.manage.name.count"))
                            }
                        }
                        Section(ShopManageField.PRICE, stringResource(R.string.shop_manage_price), true, s, Modifier.at(ShopManageField.PRICE)) {
                            PriceField(f.price, vm::setPrice, "0", "shop.manage.price", border(s, ShopManageField.PRICE, focused == Input.PRICE), requesters.getValue(Input.PRICE),
                                onFocus = focusOf(Input.PRICE), onNext = { requesters.getValue(Input.SALE).requestFocus() })
                        }
                        Section(ShopManageField.SALE_PRICE, stringResource(R.string.shop_manage_sale_price), false, s, Modifier.at(ShopManageField.SALE_PRICE)) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                PriceField(f.salePrice, vm::setSalePrice, stringResource(R.string.shop_manage_sale_hint), "shop.manage.salePrice", border(s, ShopManageField.SALE_PRICE, focused == Input.SALE), requesters.getValue(Input.SALE),
                                    onFocus = focusOf(Input.SALE), onNext = { requesters.getValue(Input.URL).requestFocus() })
                                val rate = ShopManageRules.discount(f)
                                if (rate > 0) Text(stringResource(R.string.shop_manage_discount, rate), style = AppTypography.Sub13.copy(fontWeight = FontWeight.Bold), color = AppColors.Danger, modifier = Modifier.testTag("shop.manage.discount"))
                            }
                        }
                        Section(ShopManageField.GENDER, stringResource(R.string.shop_manage_gender), false, s, Modifier.at(ShopManageField.GENDER)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("F" to R.string.shop_gender_f, "M" to R.string.shop_gender_m, "K" to R.string.shop_gender_k).forEach { (code, res) ->
                                    ShopManagePill(stringResource(res), code in f.gender, "shop.manage.gender.$code") { vm.toggleGender(code) }
                                }
                            }
                        }
                        Section(ShopManageField.COLORS, stringResource(R.string.shop_manage_colors), false, s, Modifier.at(ShopManageField.COLORS)) { ColorGrid(f.colors, vm::toggleColor) }
                        Section(ShopManageField.SIZES, stringResource(R.string.shop_manage_sizes), false, s, Modifier.at(ShopManageField.SIZES)) {
                            SizeEditor(s, vm, border = if (focused == Input.SIZE) AppColors.TextHead else AppColors.ChipBorder, requester = requesters.getValue(Input.SIZE), onFocus = focusOf(Input.SIZE))
                        }
                        Section(ShopManageField.URL, stringResource(R.string.shop_manage_url), true, s, Modifier.at(ShopManageField.URL)) {
                            ManageField(
                                f.url, vm::setUrl, stringResource(R.string.shop_manage_url_hint), "shop.manage.url",
                                border = border(s, ShopManageField.URL, focused == Input.URL), requester = requesters.getValue(Input.URL),
                                onFocus = focusOf(Input.URL), keyboard = KeyboardType.Uri, ime = ImeAction.Done, onIme = { focus.clearFocus() },
                            )
                        }
                        Section(ShopManageField.STATUS, stringResource(R.string.shop_manage_status), false, s, Modifier.at(ShopManageField.STATUS)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ShopManageStatus.entries.forEach { st -> ShopManagePill(statusName(st), f.status == st, "shop.manage.edit.status.${st.code}") { vm.setStatus(st) } }
                            }
                        }
                    }
                    if (!s.locked) SaveBar(s) { focus.clearFocus(); vm.submit() }
                }
            }
        }
        // 저장 중 — 폼은 그대로 두고 누름만 막는다(두 번 보내기 막기는 ViewModel 도 한다).
        if (s.saving) {
            BackHandler {}
            Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() } }.testTag("shop.manage.saving"))
        }
    }

    if (categoryOpen) CategorySheet(s.categories, s.form.categoryId, onPick = { p, sub -> vm.setCategory(p, sub) }, onDismiss = { categoryOpen = false })
    if (photoGuide) {
        MuyeonDialog(
            title = stringResource(R.string.shop_manage_perm_title),
            message = stringResource(R.string.shop_manage_perm_body),
            actions = listOf(
                MuyeonDialogAction(stringResource(R.string.shop_manage_perm_allow), MuyeonDialogKind.PRIMARY) { prefs.edit().putBoolean(KEY_PHOTO_GUIDE, true).apply(); openPicker() },
                MuyeonDialogAction(stringResource(R.string.shop_manage_later), MuyeonDialogKind.CANCEL),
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

/** 사진 고르기 안내를 한 번 봤는지(브랜드 정보 화면과 함께 쓴다). */
internal const val KEY_PHOTO_GUIDE = "photoGuideShown"
private val TILE = 88.dp
private val TILE_GAP = 8.dp

/** 칸 테두리 — 오류면 빨강, 고른 칸이면 검정, 아니면 연회색. */
private fun border(s: ShopManageEditState, f: ShopManageField, focused: Boolean): Color =
    if (s.errors[f] != null) AppColors.Danger else if (focused) AppColors.TextHead else AppColors.ChipBorder

/** 칸 머리(제목 15 굵게 · 필수 빨간 *) + 내용 + 오류(빨강 12). */
@Composable
private fun Section(field: ShopManageField, title: String, required: Boolean, s: ShopManageEditState, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val err = s.errors[field]
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = AppTypography.Body15.copy(fontWeight = FontWeight.Bold), color = if (err != null) AppColors.Danger else AppColors.TextHead)
            if (required) {
                val req = stringResource(R.string.shop_manage_required)
                Text("*", style = AppTypography.Body15.copy(fontWeight = FontWeight.Bold), color = AppColors.Danger, modifier = Modifier.semantics { contentDescription = req })
            }
        }
        content()
        err?.let { Text(errorText(it), style = AppTypography.Caption12, color = AppColors.Danger, modifier = Modifier.testTag("shop.manage.err.${field.server}")) }
    }
}

@Composable
private fun errorText(e: ShopManageFieldError): String = e.serverMessage ?: stringResource(
    when (e.kind) {
        ShopManageError.IMAGES -> R.string.shop_manage_err_images
        ShopManageError.IMAGES_MAX -> R.string.shop_manage_err_images_max
        ShopManageError.BRAND -> R.string.shop_manage_err_brand
        ShopManageError.CATEGORY -> R.string.shop_manage_err_category
        ShopManageError.NAME -> R.string.shop_manage_err_name
        ShopManageError.NAME_MAX -> R.string.shop_manage_err_name_max
        ShopManageError.PRICE -> R.string.shop_manage_err_price
        ShopManageError.PRICE_MAX -> R.string.shop_manage_err_price_max
        ShopManageError.SALE -> R.string.shop_manage_err_sale
        ShopManageError.GENDER -> R.string.shop_manage_err_gender
        ShopManageError.COLORS -> R.string.shop_manage_err_colors
        ShopManageError.SIZES_MAX -> R.string.shop_manage_err_sizes_max
        ShopManageError.SIZES_DUP -> R.string.shop_manage_err_sizes_dup
        ShopManageError.URL -> R.string.shop_manage_err_url
        ShopManageError.URL_BAD -> R.string.shop_manage_err_url_bad
        ShopManageError.SERVER -> R.string.shop_manage_err_name
    },
)

/** 테두리 입력 칸(모서리 8 · 15sp · 고른 칸은 검정 선, 오류는 빨강). 여러 줄 칸은 위에서부터 쓴다([minHeight] — 브랜드 스토리처럼 큰 칸). */
@Composable
internal fun ManageField(
    value: String, onChange: (String) -> Unit, hint: String, tag: String, border: Color, requester: FocusRequester, onFocus: (Boolean) -> Unit,
    singleLine: Boolean = true, maxLines: Int = 1, keyboard: KeyboardType = KeyboardType.Text, ime: ImeAction = ImeAction.Next, onIme: () -> Unit = {},
    textAlign: TextAlign = TextAlign.Start, transformation: VisualTransformation = VisualTransformation.None, suffix: String? = null,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None, height: Int? = 48, minHeight: Int = 48,
) {
    val readOnly = LocalManageReadOnly.current
    val style = AppTypography.Body15.copy(color = if (readOnly) AppColors.TextSub else AppColors.TextHead, textAlign = textAlign)
    // 키보드가 올라온 뒤 칸 전체(테두리까지)가 저장 버튼 위로 보이게 — 글 칸만 맞추면 아래 테두리가 가려진다.
    val bring = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    Row(
        Modifier.bringIntoViewRequester(bring).fillMaxWidth().let { if (singleLine && height != null) it.height(height.dp) else it.heightIn(min = minHeight.dp) }
            .clip(RoundedCornerShape(8.dp)).border(1.dp, border, RoundedCornerShape(8.dp))
            .padding(horizontal = 14.dp, vertical = if (singleLine) 0.dp else 13.dp),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.weight(1f), contentAlignment = if (textAlign == TextAlign.End) Alignment.CenterEnd else if (singleLine) Alignment.CenterStart else Alignment.TopStart) {
            if (value.isEmpty()) Text(hint, style = style.copy(color = AppColors.TextHint), maxLines = 1)
            BasicTextField(
                value = value, onValueChange = onChange, textStyle = style, enabled = !readOnly, readOnly = readOnly, cursorBrush = SolidColor(AppColors.TextHead),
                singleLine = singleLine, maxLines = if (singleLine) 1 else maxLines,
                keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ime, capitalization = capitalization, autoCorrectEnabled = keyboard != KeyboardType.Uri),
                keyboardActions = KeyboardActions(onNext = { onIme() }, onDone = { onIme() }),
                visualTransformation = transformation,
                modifier = Modifier.fillMaxWidth().focusRequester(requester).onFocusChanged {
                    onFocus(it.isFocused)
                    if (it.isFocused) scope.launch { delay(300); bring.bringIntoView() }
                }.testTag(tag),
            )
        }
        if (suffix != null) Text(suffix, style = AppTypography.Body15, color = AppColors.TextSub)
    }
}

/** 정가 · 할인가 — 숫자 자판, 오른쪽 정렬, 1,000 꼴로 보여 준다(값은 숫자만), 끝에 '원'. */
@Composable
private fun PriceField(value: String, onChange: (String) -> Unit, hint: String, tag: String, border: Color, requester: FocusRequester, onFocus: (Boolean) -> Unit, onNext: () -> Unit) {
    ManageField(
        value, onChange, hint, tag, border, requester, onFocus, keyboard = KeyboardType.Number, ime = ImeAction.Next, onIme = onNext,
        textAlign = TextAlign.End, transformation = ThousandsCommaTransformation, suffix = stringResource(R.string.shop_manage_won),
    )
}

/**
 * 사진 줄 — 앞에 [사진 추가](점선 · n/10), 그다음 사진 88. 첫 장에 '대표'.
 *   길게 눌러 끌어 놓으면 그 자리로 옮긴다(iOS 끌어 놓기와 같다). 접근성 동작 '위로 · 아래로' 도 있다.
 */
@Composable
private fun PhotoStrip(f: ShopManageForm, onAdd: () -> Unit, onRemove: (String) -> Unit, onRetry: (String) -> Unit, onMove: (Int, Int) -> Unit) {
    val density = LocalDensity.current
    val step = with(density) { (TILE + TILE_GAP).toPx() }
    var dragKey by remember { mutableStateOf<String?>(null) }
    var dragX by remember { mutableFloatStateOf(0f) }
    val photos by rememberUpdatedState(f.photos)
    val ro = LocalManageReadOnly.current
    val up = stringResource(R.string.shop_manage_up)
    val down = stringResource(R.string.shop_manage_down)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
            if (f.photos.size < ShopManageRules.IMAGES_MAX && !ro) {
                val add = stringResource(R.string.shop_manage_photo_add)
                Column(
                    Modifier.size(TILE).drawBehind {
                        drawRoundRect(AppColors.ChipBorder, cornerRadius = CornerRadius(8.dp.toPx()), style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
                    }.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAdd).semantics { contentDescription = add }.testTag("shop.manage.photo.add"),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                ) {
                    Icon(painterResource(R.drawable.ic_chat_photos), null, tint = AppColors.TextSub, modifier = Modifier.size(24.dp))
                    Text("${f.photos.size}/${ShopManageRules.IMAGES_MAX}", style = AppTypography.Caption12, color = AppColors.TextHint)
                }
            }
            f.photos.forEachIndexed { i, p ->
                val dragging = dragKey == p.key
                Box(
                    Modifier.size(TILE).zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer { translationX = if (dragging) dragX else 0f; scaleX = if (dragging) 1.06f else 1f; scaleY = scaleX; alpha = if (dragging) 0.85f else 1f }
                        .pointerInput(p.key, ro) {
                            if (ro) return@pointerInput
                            detectDragGesturesAfterLongPress(
                                onDragStart = { dragKey = p.key; dragX = 0f },
                                onDrag = { c, d -> c.consume(); dragX += d.x },
                                onDragEnd = {
                                    val from = photos.indexOfFirst { it.key == p.key }
                                    val to = (from + (dragX / step).roundToInt()).coerceIn(0, photos.size - 1)
                                    dragKey = null; dragX = 0f
                                    if (from >= 0 && to != from) onMove(from, to)
                                },
                                onDragCancel = { dragKey = null; dragX = 0f },
                            )
                        }
                        .semantics {
                            if (!ro) customActions = listOfNotNull(
                                if (i > 0) CustomAccessibilityAction(up) { onMove(i, i - 1); true } else null,
                                if (i < f.photos.size - 1) CustomAccessibilityAction(down) { onMove(i, i + 1); true } else null,
                            )
                        }
                        .testTag("shop.manage.photo.$i"),
                ) {
                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)).background(AppColors.ImagePlaceholder)) {
                        PhotoImage(p.url ?: p.localUri)
                        when (p.state) {
                            ShopManagePhoto.State.UPLOADING -> {
                                val lbl = stringResource(R.string.shop_manage_photo_uploading)
                                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)).semantics { contentDescription = lbl }.testTag("shop.manage.photo.uploading.$i"), Alignment.Center) {
                                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                }
                            }
                            ShopManagePhoto.State.FAILED -> {
                                val lbl = stringResource(R.string.shop_manage_photo_failed)
                                Column(
                                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable { onRetry(p.key) }.semantics { contentDescription = lbl }.testTag("shop.manage.photo.retry.$i"),
                                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                                ) {
                                    Icon(painterResource(R.drawable.ic_chat_retry), null, tint = Color.White, modifier = Modifier.size(20.dp))
                                    Text(stringResource(R.string.shop_manage_photo_retry), style = AppTypography.Caption12.copy(fontSize = 11.sp), color = Color.White)
                                }
                            }
                            ShopManagePhoto.State.DONE -> Unit
                        }
                        if (i == 0) {
                            Box(Modifier.align(Alignment.BottomStart).padding(5.dp).height(18.dp).clip(CircleShape).background(AppColors.TextHead).padding(horizontal = 6.dp).testTag("shop.manage.photo.main"), Alignment.Center) {
                                Text(stringResource(R.string.shop_manage_photo_main), style = AppTypography.Caption12.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = Color.White)
                            }
                        }
                    }
                    val rm = stringResource(R.string.shop_manage_photo_remove)
                    if (!ro) Box(
                        Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f))
                            .clickable { onRemove(p.key) }.semantics { contentDescription = rm }.testTag("shop.manage.photo.remove.$i"),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Close, null, tint = Color.White, modifier = Modifier.size(12.dp)) }
                }
            }
        }
        Text(stringResource(R.string.shop_manage_photos_hint), style = AppTypography.Caption12, color = AppColors.TextHint)
    }
}

/** 올린 사진(서버 주소)은 RemoteImage, 아직 기기 사진(content://)이면 그 주소를 그대로 읽는다. */
@Composable
internal fun PhotoImage(src: String?, thumbnail: Boolean = true) {
    if (src != null && (src.startsWith("content:") || src.startsWith("file:"))) {
        coil3.compose.AsyncImage(model = src, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    } else RemoteImage(src, Modifier.fillMaxSize(), thumbnail = thumbnail, crossfadeMillis = 200)
}

/** 색 18개 — 6열, 원 30 + 이름 10sp. 고르면 바깥 고리 + 체크. */
@Composable
private fun ColorGrid(selected: List<String>, onToggle: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ShopColors.ALL.chunked(6).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { sw ->
                    val on = sw.code in selected
                    val name = colorName(sw.code)
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).clickable(enabled = !LocalManageReadOnly.current) { onToggle(sw.code) }
                            .semantics { this.selected = on; role = Role.Checkbox; contentDescription = name }
                            .testTag("shop.manage.color.${sw.code}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(Modifier.size(36.dp).clip(CircleShape).border(if (on) 2.dp else 0.dp, if (on) AppColors.TextHead else Color.Transparent, CircleShape), Alignment.Center) {
                            ShopColorDot(sw.code, 30.dp)
                            if (on) ShopCheckMark(if (sw.code in LIGHT_COLORS) AppColors.TextHead else Color.White, 16.dp)
                        }
                        Text(name, style = AppTypography.Caption12.copy(fontSize = 10.sp), color = if (on) AppColors.TextHead else AppColors.TextSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

private val LIGHT_COLORS = setOf("white", "ivory", "yellow", "beige", "mint", "skyblue", "pink")

/** 사이즈 — 직접 넣기 + [추가] · 자주 쓰는 칩(누르면 넣고 다시 누르면 뺀다) · 넣은 줄(품절 · 위로 · 아래로 · 빼기) · n/30. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SizeEditor(s: ShopManageEditState, vm: ShopManageEditViewModel, border: Color, requester: FocusRequester, onFocus: (Boolean) -> Unit) {
    val sizes = s.form.sizes
    val ro = LocalManageReadOnly.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!ro) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                ManageField(
                    s.sizeInput, vm::setSizeInput, stringResource(R.string.shop_manage_size_hint), "shop.manage.size.input", border, requester, onFocus,
                    ime = ImeAction.Done, onIme = { vm.addSize(vm.state.value.sizeInput) }, capitalization = KeyboardCapitalization.Characters, height = 44,
                )
            }
            Box(
                Modifier.height(44.dp).clip(RoundedCornerShape(8.dp)).background(AppColors.TextHead).clickable { vm.addSize(s.sizeInput) }
                    .padding(horizontal = 16.dp).testTag("shop.manage.size.add"),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.shop_manage_size_add), style = AppTypography.Body14SemiBold, color = Color.White) }
        }
        if (!ro) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ShopManageRules.QUICK_SIZES.forEach { q ->
                ShopManagePill(q, sizes.any { it.label.equals(q, ignoreCase = true) }, "shop.manage.size.quick.$q") { vm.toggleQuickSize(q) }
            }
        }
        if (sizes.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).border(1.dp, AppColors.Divider, RoundedCornerShape(8.dp))) {
                sizes.forEachIndexed { i, sz -> SizeRow(sz, i, last = i == sizes.lastIndex, vm) }
            }
        }
        Text(stringResource(R.string.shop_manage_size_count, sizes.size), style = AppTypography.Caption12, color = AppColors.TextHint)
    }
}

@Composable
private fun SizeRow(sz: ShopSize, index: Int, last: Boolean, vm: ShopManageEditViewModel) {
    val ro = LocalManageReadOnly.current
    Column {
        Row(Modifier.fillMaxWidth().height(48.dp).padding(start = 14.dp, end = 4.dp).testTag("shop.manage.size.row.$index"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                sz.label, style = AppTypography.Body15.copy(fontWeight = FontWeight.SemiBold, textDecoration = if (sz.soldOut) TextDecoration.LineThrough else null),
                color = if (sz.soldOut) AppColors.TextDisabled else AppColors.TextHead, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            Box(
                Modifier.height(28.dp).clip(CircleShape).background(if (sz.soldOut) AppColors.TextHead else AppColors.Surface)
                    .border(1.dp, if (sz.soldOut) Color.Transparent else AppColors.ChipBorder, CircleShape)
                    .clickable(enabled = !ro) { vm.toggleSizeSoldOut(sz.label) }.semantics { selected = sz.soldOut }.testTag("shop.manage.size.soldOut.${sz.label}").padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.shop_manage_size_sold_out), style = AppTypography.Caption12.copy(fontWeight = if (sz.soldOut) FontWeight.Bold else FontWeight.Normal), color = if (sz.soldOut) Color.White else AppColors.TextSub)
            }
            SizeIcon(stringResource(R.string.shop_manage_up), "shop.manage.size.up.${sz.label}", enabled = index > 0 && !ro, rotate = 180f) { vm.moveSize(sz.label, -1) }
            SizeIcon(stringResource(R.string.shop_manage_down), "shop.manage.size.down.${sz.label}", enabled = !last && !ro, rotate = 0f) { vm.moveSize(sz.label, 1) }
            val rm = stringResource(R.string.shop_remove_chip, sz.label)
            if (!ro) Box(Modifier.width(36.dp).height(44.dp).clickable { vm.removeSize(sz.label) }.semantics { contentDescription = rm }.testTag("shop.manage.size.remove.${sz.label}"), Alignment.Center) {
                Icon(Icons.Rounded.Close, null, tint = AppColors.TextSub, modifier = Modifier.size(16.dp))
            }
        }
        if (!last) Box(Modifier.fillMaxWidth().height(1.dp).background(AppColors.Divider))
    }
}

@Composable
private fun SizeIcon(label: String, tag: String, enabled: Boolean, rotate: Float, onClick: () -> Unit) {
    Box(Modifier.width(36.dp).height(44.dp).clickable(enabled = enabled, onClick = onClick).semantics { contentDescription = label }.testTag(tag), Alignment.Center) {
        Icon(painterResource(R.drawable.ic_web_arrow), null, tint = if (enabled) AppColors.TextSub else AppColors.TextDisabled, modifier = Modifier.size(14.dp).rotate(rotate))
    }
}

/** 아래 고정 [저장] — 필수 값이 차야 켜지고(검정), 저장 중에는 스피너 + '저장 중'. */
@Composable
private fun SaveBar(s: ShopManageEditState, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().drawBehind { drawRect(Color.Black.copy(alpha = 0.06f), topLeft = androidx.compose.ui.geometry.Offset(0f, -2.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx())) }
            .background(AppColors.Surface).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(10.dp)).background(if (s.canSave) AppColors.TextHead else AppColors.TextDisabled)
                .clickable(enabled = s.canSave, interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick).testTag("shop.manage.save"),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (s.saving) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            Text(stringResource(if (s.saving) R.string.shop_manage_saving else R.string.shop_manage_save), style = AppTypography.Body15.copy(fontWeight = FontWeight.Bold), color = Color.White)
        }
    }
}

/** 카테고리 시트 — 왼쪽 1단(130 · 연회색), 오른쪽 그 1단의 2단. 2단을 누르면 고르고 닫힌다(iOS ShopManageCategoryPicker). */
@Composable
private fun CategorySheet(categories: List<ShopCategory>, selected: Long?, onPick: (ShopCategory, ShopCategory) -> Unit, onDismiss: () -> Unit) {
    val state = rememberShopSheetMotionState()
    var parentId by rememberSaveable { mutableStateOf<Long?>(null) }
    val parent = categories.firstOrNull { it.id == (parentId ?: categories.firstOrNull { c -> c.children.any { it.id == selected } }?.id ?: categories.firstOrNull()?.id) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = maxHeight * 0.62f
        ShopSheet(state, onDismiss = onDismiss, open = ShopSheetMotion.FILTER_OPEN, scrimMs = ShopSheetMotion.FILTER_SCRIM_MS) {
            Column(Modifier.fillMaxWidth().height(h).testTag("shop.manage.catSheet")) {
                Text(stringResource(R.string.shop_manage_category_pick), style = AppTypography.Body15.copy(fontWeight = FontWeight.Bold), color = AppColors.TextHead, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(AppColors.Divider))
                if (categories.isEmpty()) Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = AppColors.TextHint, strokeWidth = 2.dp, modifier = Modifier.size(24.dp)) }
                Row(Modifier.fillMaxSize()) {
                    Column(Modifier.width(130.dp).fillMaxSize().background(AppColors.SurfaceMuted).verticalScroll(rememberScrollState())) {
                        categories.forEach { c ->
                            val on = c.id == parent?.id
                            Box(
                                Modifier.fillMaxWidth().heightIn(min = 46.dp).background(if (on) AppColors.Surface else AppColors.SurfaceMuted).clickable { parentId = c.id }
                                    .semantics { this.selected = on; role = Role.Tab }.testTag("shop.manage.cat.parent.${c.id}").padding(start = 16.dp, end = 8.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) { Text(c.name, style = AppTypography.Body14.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Normal), color = if (on) AppColors.TextHead else AppColors.TextSub, maxLines = 2) }
                        }
                    }
                    Column(Modifier.weight(1f).fillMaxSize().verticalScroll(rememberScrollState())) {
                        parent?.children.orEmpty().forEach { sub ->
                            val on = sub.id == selected
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 46.dp).clickable { parent?.let { p -> state.hide { onPick(p, sub); onDismiss() } } }
                                    .semantics { this.selected = on; role = Role.RadioButton }.testTag("shop.manage.cat.child.${sub.id}").padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(sub.name, style = AppTypography.Body14.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Normal), color = AppColors.TextHead, modifier = Modifier.weight(1f))
                                if (on) ShopCheckMark(AppColors.TextHead, 16.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 운영자 잠금 안내 — 맨 위 빨간 띠(읽기 전용 화면). */
@Composable
private fun LockedBanner() {
    Row(
        Modifier.fillMaxWidth().background(AppColors.Danger.copy(alpha = 0.08f)).padding(horizontal = 16.dp, vertical = 12.dp).testTag("shop.manage.locked"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.shop_manage_locked_body), style = AppTypography.Sub13.copy(fontWeight = FontWeight.SemiBold), color = AppColors.Danger)
    }
}
