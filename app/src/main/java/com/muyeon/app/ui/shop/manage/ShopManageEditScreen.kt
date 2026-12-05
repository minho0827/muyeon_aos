package com.muyeon.app.ui.shop.manage

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.common.FormTextField
import com.muyeon.app.ui.common.MuyeonBottomButton
import com.muyeon.app.ui.common.ThousandsCommaTransformation
import com.muyeon.app.ui.common.WriteExitDialog
import com.muyeon.app.ui.components.RemoteImage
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
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 2026-12-06 상품 등록·수정(iOS ShopManageEditScreen 과 같은 이름·순서).
 *   사진 → 카테고리 → 이름 → 정가·할인가 → 성별 → 색상 → 사이즈 → 판매 페이지 주소 → 판매 상태, 아래 고정 [저장].
 *   사진은 OS 사진 고르기(PickMultipleVisualMedia — 저장소 권한이 필요 없다, 앱의 다른 글쓰기와 같다).
 *   쓰던 내용이 있으면 나갈 때 공용 WriteExitDialog(나가기 = 유지 / 삭제하고 나가기 / 취소).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShopManageEditScreen(actions: ShopManageActions, vm: ShopManageEditViewModel = koinViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val fieldY = remember { mutableStateMapOf<ShopManageField, Int>() }
    var askLeave by rememberSaveable { mutableStateOf(false) }
    var categoryOpen by rememberSaveable { mutableStateOf(false) }
    var photoMenu by rememberSaveable { mutableStateOf<String?>(null) }
    val tryBack: () -> Unit = { focus.clearFocus(); if (s.dirty) askLeave = true else actions.back() }
    BackHandler(enabled = !s.saving, onBack = tryBack)

    LaunchedEffect(vm) {
        vm.events.collect { e ->
            when (e) {
                is ShopManageEditEvent.Done -> { actions.sendResult(e.result); actions.back() }
                is ShopManageEditEvent.ScrollTo -> {
                    focus.clearFocus()
                    fieldY[e.field]?.let { y -> scope.launch { scroll.animateScrollTo((y - 24).coerceAtLeast(0)) } }
                }
                is ShopManageEditEvent.Toast -> Toast.makeText(context, e.text ?: e.res?.let(context::getString).orEmpty(), Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 사진 고르기 — 남은 자리가 1장이면 한 장 고르기(여러 장 고르기는 최대 2장 이상이어야 한다).
    val multi = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxItems = ShopManageRules.IMAGES_MAX)) { uris -> vm.addPicked(uris.map { it.toString() }) }
    val single = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> vm.addPicked(listOfNotNull(u?.toString())) }
    val pick: () -> Unit = {
        val room = ShopManageRules.photoRoom(s.form)
        val req = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        when {
            room <= 0 -> Toast.makeText(context, R.string.shop_manage_photo_full, Toast.LENGTH_SHORT).show()
            room == 1 -> single.launch(req)
            else -> multi.launch(req)
        }
    }

    Box(Modifier.fillMaxSize().background(AppColors.Surface)) {
        Column(Modifier.fillMaxSize().imePadding()) {
            ShopTopBar(
                onBack = tryBack,
                center = { Text(stringResource(if (vm.productId == null) R.string.shop_manage_edit_title_new else R.string.shop_manage_edit_title_edit), style = AppTypography.Section16, color = AppColors.TextHead, maxLines = 1) },
            )
            when {
                s.loading -> Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { CircularProgressIndicator(color = AppColors.Primary, modifier = Modifier.size(28.dp)) }
                s.loadError != null -> ShopError(if (s.loadErrorNotFound) stringResource(R.string.shop_manage_not_found) else s.loadError, onRetry = vm::load, modifier = Modifier.weight(1f))
                else -> {
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(bottom = 24.dp).testTag("shop.manage.form"),
                    ) {
                        val f = s.form
                        fun Modifier.at(field: ShopManageField) = onGloballyPositioned { fieldY[field] = it.positionInParent().y.toInt() }

                        Section(stringResource(R.string.shop_manage_field_photos), required = true, s.errors[ShopManageField.IMAGES], Modifier.at(ShopManageField.IMAGES)) {
                            Text(stringResource(R.string.shop_manage_photos_hint), style = AppTypography.Caption12.copy(fontWeight = FontWeight.Normal), color = AppColors.TextHint, modifier = Modifier.padding(horizontal = 20.dp))
                            PhotoRow(f, onAdd = { focus.clearFocus(); pick() }, onTap = { photoMenu = it }, onRemove = vm::removePhoto, onRetry = vm::retryPhoto)
                        }
                        Section(stringResource(R.string.shop_manage_field_category), required = true, s.errors[ShopManageField.CATEGORY], Modifier.at(ShopManageField.CATEGORY)) {
                            val label = listOfNotNull(f.parentCategoryName, f.categoryName).joinToString(" > ").takeIf { f.categoryId != null && it.isNotEmpty() }
                            Row(
                                Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(48.dp).clip(RoundedCornerShape(10.dp)).background(AppColors.SurfaceMuted)
                                    .clickable { focus.clearFocus(); categoryOpen = true }.testTag("shop.manage.category").padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(label ?: stringResource(R.string.shop_manage_category_pick), style = AppTypography.Body15, color = if (label != null) AppColors.TextHead else AppColors.TextHint, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Icon(painterResource(R.drawable.ic_web_arrow), null, tint = AppColors.TextHint, modifier = Modifier.size(12.dp))
                            }
                        }
                        Section(stringResource(R.string.shop_manage_field_name), required = true, s.errors[ShopManageField.NAME], Modifier.at(ShopManageField.NAME),
                            trailing = "${f.name.trim().length}/${ShopManageRules.NAME_MAX}") {
                            Box(Modifier.padding(horizontal = 20.dp)) {
                                FormTextField(f.name, vm::setName, stringResource(R.string.shop_manage_name_hint), max = ShopManageRules.NAME_MAX + 20, tag = "shop.manage.name")
                            }
                        }
                        Section(stringResource(R.string.shop_manage_field_price), required = true, s.errors[ShopManageField.PRICE], Modifier.at(ShopManageField.PRICE)) {
                            Box(Modifier.padding(horizontal = 20.dp)) {
                                FormTextField(f.price, vm::setPrice, "0", max = 20, tag = "shop.manage.price", keyboardType = KeyboardType.Number,
                                    visualTransformation = ThousandsCommaTransformation, suffix = stringResource(R.string.shop_manage_won))
                            }
                        }
                        Section(stringResource(R.string.shop_manage_field_sale_price), required = false, s.errors[ShopManageField.SALE_PRICE], Modifier.at(ShopManageField.SALE_PRICE),
                            trailing = ShopManageRules.discount(f).takeIf { it > 0 }?.let { stringResource(R.string.shop_manage_discount, it) }, trailingColor = AppColors.Danger) {
                            Box(Modifier.padding(horizontal = 20.dp)) {
                                FormTextField(f.salePrice, vm::setSalePrice, stringResource(R.string.shop_manage_sale_hint), max = 20, tag = "shop.manage.salePrice", keyboardType = KeyboardType.Number,
                                    visualTransformation = ThousandsCommaTransformation, suffix = stringResource(R.string.shop_manage_won))
                            }
                        }
                        Section(stringResource(R.string.shop_manage_field_gender), required = false, s.errors[ShopManageField.GENDER], Modifier.at(ShopManageField.GENDER)) {
                            FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("F" to R.string.shop_gender_f, "M" to R.string.shop_gender_m, "K" to R.string.shop_gender_k).forEach { (code, res) ->
                                    Chip(stringResource(res), code in f.gender, "shop.manage.gender.$code") { vm.toggleGender(code) }
                                }
                            }
                        }
                        Section(stringResource(R.string.shop_manage_field_colors), required = false, s.errors[ShopManageField.COLORS], Modifier.at(ShopManageField.COLORS)) {
                            ColorGrid(f.colors, vm::toggleColor)
                        }
                        Section(stringResource(R.string.shop_manage_field_sizes), required = false, s.errors[ShopManageField.SIZES], Modifier.at(ShopManageField.SIZES),
                            trailing = "${f.sizes.size}/${ShopManageRules.SIZES_MAX}") {
                            SizesEditor(f, onAdd = { raw ->
                                when (vm.addSize(raw)) {
                                    is ShopManageRules.SizeAdd.Added -> true
                                    ShopManageRules.SizeAdd.Duplicate -> { Toast.makeText(context, R.string.shop_manage_size_dup, Toast.LENGTH_SHORT).show(); false }
                                    ShopManageRules.SizeAdd.Full -> { Toast.makeText(context, R.string.shop_manage_size_full, Toast.LENGTH_SHORT).show(); false }
                                    ShopManageRules.SizeAdd.Blank -> false
                                }
                            }, onToggle = vm::toggleSizeSoldOut, onRemove = vm::removeSize)
                        }
                        Section(stringResource(R.string.shop_manage_field_url), required = true, s.errors[ShopManageField.URL], Modifier.at(ShopManageField.URL)) {
                            Box(Modifier.padding(horizontal = 20.dp)) {
                                FormTextField(f.url, vm::setUrl, stringResource(R.string.shop_manage_url_hint), max = ShopManageRules.URL_MAX + 20, tag = "shop.manage.url", keyboardType = KeyboardType.Uri, last = true)
                            }
                        }
                        Section(stringResource(R.string.shop_manage_field_status), required = false, s.errors[ShopManageField.STATUS], Modifier.at(ShopManageField.STATUS)) {
                            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ShopManageStatus.entries.forEach { st -> Chip(statusName(st), st == f.status, "shop.manage.formStatus.${st.code}") { vm.setStatus(st) } }
                            }
                        }
                    }
                    MuyeonBottomButton(
                        stringResource(R.string.shop_manage_save), "shop.manage.save",
                        enabled = s.canSave, loading = s.saving,
                    ) { focus.clearFocus(); vm.submit() }
                }
            }
        }
        // 저장 중 — 폼은 그대로 두고 누름만 막는다(두 번 보내기 막기는 ViewModel 도 한다).
        if (s.saving) {
            Box(
                Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.4f))
                    .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() } }
                    .testTag("shop.manage.saving"),
            )
        }
    }

    if (categoryOpen) CategorySheet(s.categories, s.form.categoryId, onPick = { sub, top -> vm.setCategory(sub, top) }, onDismiss = { categoryOpen = false })
    photoMenu?.let { key ->
        val idx = s.form.photos.indexOfFirst { it.key == key }
        if (idx < 0) photoMenu = null
        else PhotoMenuSheet(
            index = idx, count = s.form.photos.size, failed = s.form.photos[idx].state == ShopManagePhoto.State.FAILED,
            onCover = { vm.movePhoto(idx, 0) }, onLeft = { vm.movePhoto(idx, idx - 1) }, onRight = { vm.movePhoto(idx, idx + 1) },
            onRetry = { vm.retryPhoto(key) }, onRemove = { vm.removePhoto(key) }, onDismiss = { photoMenu = null },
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

/** 칸 머리(제목 · 필수 점 · 오른쪽 작은 글) + 내용 + 오류(빨강). */
@Composable
private fun Section(
    title: String, required: Boolean, error: ShopManageFieldError?, modifier: Modifier = Modifier,
    trailing: String? = null, trailingColor: Color = AppColors.TextHint,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth().padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = AppTypography.Body15.copy(fontWeight = FontWeight.SemiBold), color = if (error != null) AppColors.Danger else AppColors.TextHead)
            if (required) Text(" *", style = AppTypography.Body15.copy(fontWeight = FontWeight.SemiBold), color = AppColors.Primary)
            Spacer(Modifier.weight(1f))
            trailing?.let { Text(it, style = AppTypography.Caption12, color = trailingColor) }
        }
        content()
        error?.let { Text(errorText(it), style = AppTypography.Caption12.copy(fontWeight = FontWeight.Normal), color = AppColors.Danger, modifier = Modifier.padding(horizontal = 20.dp).testTag("shop.manage.error")) }
    }
}

@Composable
private fun errorText(e: ShopManageFieldError): String = e.serverMessage ?: stringResource(
    when (e.kind) {
        ShopManageError.IMAGES_EMPTY -> R.string.shop_manage_err_photos
        ShopManageError.IMAGES_UPLOADING -> R.string.shop_manage_err_uploading
        ShopManageError.CATEGORY_EMPTY -> R.string.shop_manage_err_category
        ShopManageError.NAME_EMPTY -> R.string.shop_manage_err_name
        ShopManageError.NAME_LONG -> R.string.shop_manage_err_name_long
        ShopManageError.PRICE_EMPTY -> R.string.shop_manage_err_price
        ShopManageError.SALE_NOT_LOWER -> R.string.shop_manage_err_sale
        ShopManageError.URL_EMPTY -> R.string.shop_manage_err_url
        ShopManageError.URL_SCHEME -> R.string.shop_manage_err_url_scheme
        ShopManageError.URL_LONG -> R.string.shop_manage_err_url_long
        ShopManageError.SERVER -> R.string.shop_manage_err_name
    },
)

@Composable
private fun Chip(text: String, on: Boolean, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.height(36.dp).clip(CircleShape)
            .background(if (on) AppColors.ChipSelectedBg else AppColors.Surface)
            .border(1.dp, if (on) AppColors.ChipSelectedBg else AppColors.ChipBorder, CircleShape)
            .clickable(onClick = onClick)
            .semantics { selected = on; role = Role.Checkbox }
            .testTag(tag)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = if (on) AppTypography.Chip14Selected else AppTypography.Chip14, color = if (on) AppColors.Surface else AppColors.ChipText, maxLines = 1)
    }
}

/** 사진 줄 — [+ 추가] 칸, 사진(첫 장 = 대표). 사진을 누르면 순서 바꾸기·빼기 시트. */
@Composable
private fun PhotoRow(f: ShopManageForm, onAdd: () -> Unit, onTap: (String) -> Unit, onRemove: (String) -> Unit, onRetry: (String) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("shop.manage.photos")) {
        if (f.photos.size < ShopManageRules.IMAGES_MAX) item(key = "add") {
            Column(
                Modifier.size(84.dp).clip(RoundedCornerShape(8.dp)).border(1.dp, AppColors.ChipBorder, RoundedCornerShape(8.dp)).clickable(onClick = onAdd)
                    .testTag("shop.manage.photoAdd"),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Icon(painterResource(R.drawable.ic_menu_camera), stringResource(R.string.shop_manage_photo_add), tint = AppColors.TextSub, modifier = Modifier.size(24.dp))
                Text(stringResource(R.string.shop_manage_photo_count, f.photos.size, ShopManageRules.IMAGES_MAX), style = AppTypography.Caption12, color = AppColors.TextSub, modifier = Modifier.padding(top = 4.dp))
            }
        }
        itemsIndexed(f.photos, key = { _, p -> p.key }) { i, p ->
            Box(Modifier.animateItem().size(84.dp).testTag("shop.manage.photo.$i")) {
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)).background(AppColors.ImagePlaceholder).clickable { onTap(p.key) }) {
                    PhotoImage(p.url ?: p.localUri)
                    when (p.state) {
                        ShopManagePhoto.State.UPLOADING -> Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)), Alignment.Center) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        }
                        ShopManagePhoto.State.FAILED -> Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable { onRetry(p.key) }, Alignment.Center) {
                            Icon(Icons.Rounded.Refresh, stringResource(R.string.shop_manage_photo_retry), tint = Color.White, modifier = Modifier.size(24.dp))
                        }
                        ShopManagePhoto.State.DONE -> Unit
                    }
                    if (i == 0) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(AppColors.TextHead.copy(alpha = 0.7f)).padding(vertical = 3.dp), Alignment.Center) {
                        Text(stringResource(R.string.shop_manage_photo_cover), style = AppTypography.Pill11, color = Color.White)
                    }
                }
                Box(
                    Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f))
                        .clickable { onRemove(p.key) }.testTag("shop.manage.photoRemove.$i"),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Close, stringResource(R.string.shop_manage_photo_remove), tint = Color.White, modifier = Modifier.size(14.dp)) }
            }
        }
    }
}

/** 올린 사진(서버 주소)은 RemoteImage, 아직 기기 사진(content://)이면 그 주소 그대로 읽는다(서버 주소로 바꾸지 않게). */
@Composable
private fun PhotoImage(src: String?) {
    if (src != null && (src.startsWith("content:") || src.startsWith("file:"))) {
        coil3.compose.AsyncImage(model = src, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
    } else RemoteImage(src, Modifier.fillMaxSize(), thumbnail = true)
}

/** 색 18개 — 원 + 이름, 고르면 바깥 고리 + 체크(필터 시트 색 칸과 같은 모양). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorGrid(selected: List<String>, onToggle: (String) -> Unit) {
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp), maxItemsInEachRow = 6) {
        ShopColors.ALL.forEach { sw ->
            val on = sw.code in selected
            val name = colorName(sw.code)
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable { onToggle(sw.code) }
                    .semantics { this.selected = on; role = Role.Checkbox; contentDescription = name }
                    .testTag("shop.manage.color.${sw.code}").padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(Modifier.size(36.dp).clip(CircleShape).border(if (on) 2.dp else 0.dp, if (on) AppColors.TextHead else AppColors.Surface, CircleShape).padding(3.dp), Alignment.Center) {
                    ShopColorDot(sw.code, 30.dp)
                    if (on) Icon(Icons.Rounded.Check, null, tint = if (sw.code in setOf("white", "ivory", "yellow", "beige", "mint", "skyblue", "pink")) AppColors.TextHead else Color.White, modifier = Modifier.size(16.dp))
                }
                Text(name, style = AppTypography.Caption12.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Normal), color = AppColors.TextBody, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** 사이즈 — 자주 쓰는 칩(누르면 넣기) · 넣은 사이즈(누르면 품절 표시, X 빼기) · 직접 입력. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SizesEditor(f: ShopManageForm, onAdd: (String) -> Boolean, onToggle: (String) -> Unit, onRemove: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ShopManageRules.COMMON_SIZES.forEach { c ->
                val added = f.sizes.any { it.label.equals(c, ignoreCase = true) }
                Box(
                    Modifier.height(30.dp).clip(RoundedCornerShape(6.dp)).background(if (added) AppColors.SurfaceMuted else AppColors.Surface)
                        .border(1.dp, AppColors.ChipBorder, RoundedCornerShape(6.dp))
                        .clickable(enabled = !added) { onAdd(c) }.testTag("shop.manage.sizeQuick.$c").padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("+ $c", style = AppTypography.Sub13, color = if (added) AppColors.TextDisabled else AppColors.TextBody) }
            }
        }
        if (f.sizes.isNotEmpty()) {
            Text(stringResource(R.string.shop_manage_sizes_hint), style = AppTypography.Caption12.copy(fontWeight = FontWeight.Normal), color = AppColors.TextHint, modifier = Modifier.padding(horizontal = 20.dp))
            FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                f.sizes.forEach { sz ->
                    Row(
                        Modifier.height(36.dp).clip(CircleShape).background(if (sz.soldOut) AppColors.SurfaceMuted else AppColors.ChipSelectedBg)
                            .clickable { onToggle(sz.label) }.semantics { selected = sz.soldOut }.testTag("shop.manage.size.${sz.label}")
                            .padding(start = 14.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(sz.label, style = AppTypography.Chip14Selected, color = if (sz.soldOut) AppColors.TextDisabled else AppColors.Surface, maxLines = 1)
                        if (sz.soldOut) Text(" " + stringResource(R.string.shop_manage_status_sold_out), style = AppTypography.Caption12, color = AppColors.Danger)
                        Box(Modifier.size(28.dp).clip(CircleShape).clickable { onRemove(sz.label) }, Alignment.Center) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.shop_manage_photo_remove), tint = if (sz.soldOut) AppColors.TextSub else AppColors.Surface, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
        val submit = { if (onAdd(text)) text = "" }
        Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(10.dp)).background(AppColors.SurfaceMuted).padding(horizontal = 12.dp), Alignment.CenterStart) {
                if (text.isEmpty()) Text(stringResource(R.string.shop_manage_size_input), style = AppTypography.Body14, color = AppColors.TextHint)
                BasicTextField(
                    text, { text = it.take(20) }, singleLine = true, textStyle = AppTypography.Body14.copy(color = AppColors.TextHead), cursorBrush = SolidColor(AppColors.Primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier.fillMaxWidth().testTag("shop.manage.sizeInput"),
                )
            }
            Box(
                Modifier.height(44.dp).clip(RoundedCornerShape(10.dp)).background(if (text.isBlank()) AppColors.Placeholder else AppColors.TextHead)
                    .clickable(enabled = text.isNotBlank()) { submit() }.testTag("shop.manage.sizeAdd").padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.shop_manage_size_add), style = AppTypography.Body14SemiBold, color = if (text.isBlank()) AppColors.TextDisabled else AppColors.Surface) }
        }
    }
}

/** 카테고리 고르기 — 1단 제목 아래 2단 칩(2단만 고를 수 있다). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategorySheet(categories: List<ShopCategory>, selected: Long?, onPick: (ShopCategory, ShopCategory) -> Unit, onDismiss: () -> Unit) {
    val state = rememberShopSheetMotionState()
    ShopSheet(state, onDismiss = onDismiss, open = ShopSheetMotion.FILTER_OPEN, scrimMs = ShopSheetMotion.FILTER_SCRIM_MS) {
        Text(stringResource(R.string.shop_manage_category_pick), style = AppTypography.Section16, color = AppColors.TextHead, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
        Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()).padding(bottom = 20.dp).testTag("shop.manage.categorySheet")) {
            if (categories.isEmpty()) Box(Modifier.fillMaxWidth().height(160.dp), Alignment.Center) { CircularProgressIndicator(color = AppColors.Primary, modifier = Modifier.size(24.dp)) }
            categories.forEach { top ->
                if (top.children.isEmpty()) return@forEach
                Text(top.name, style = AppTypography.Sub13SemiBold, color = AppColors.TextSub, modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 8.dp))
                FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    top.children.forEach { sub ->
                        Chip(sub.name, sub.id == selected, "shop.manage.cat.${sub.id}") { state.hide { onPick(sub, top); onDismiss() } }
                    }
                }
            }
        }
    }
}

/** 사진 하나 — 대표로 · 앞으로 · 뒤로 · 다시 올리기 · 빼기. */
@Composable
private fun PhotoMenuSheet(index: Int, count: Int, failed: Boolean, onCover: () -> Unit, onLeft: () -> Unit, onRight: () -> Unit, onRetry: () -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit) {
    val state = rememberShopSheetMotionState()
    ShopSheet(state, onDismiss = onDismiss, open = ShopSheetMotion.SORT_OPEN, scrimMs = ShopSheetMotion.SORT_SCRIM_MS) {
        Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).testTag("shop.manage.photoMenu")) {
            @Composable
            fun item(res: Int, tag: String, enabled: Boolean = true, danger: Boolean = false, go: () -> Unit) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(enabled = enabled) { state.hide { go(); onDismiss() } }.testTag(tag).padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(res), style = AppTypography.Body15, color = when { !enabled -> AppColors.TextDisabled; danger -> AppColors.Danger; else -> AppColors.TextHead })
                }
            }
            item(R.string.shop_manage_photo_first, "shop.manage.pm.cover", enabled = index > 0, go = onCover)
            item(R.string.shop_manage_photo_left, "shop.manage.pm.left", enabled = index > 0, go = onLeft)
            item(R.string.shop_manage_photo_right, "shop.manage.pm.right", enabled = index < count - 1, go = onRight)
            if (failed) item(R.string.shop_manage_photo_retry, "shop.manage.pm.retry", go = onRetry)
            item(R.string.shop_manage_photo_remove, "shop.manage.pm.remove", danger = true, go = onRemove)
        }
    }
}
