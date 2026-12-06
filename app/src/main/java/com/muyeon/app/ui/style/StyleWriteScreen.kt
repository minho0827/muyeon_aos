package com.muyeon.app.ui.style

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.common.FormFieldHeader
import com.muyeon.app.ui.common.FormTextField
import com.muyeon.app.ui.common.MuyeonBottomButton
import com.muyeon.app.ui.common.UploadImagePreparer
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.style.components.StyleFrame
import com.muyeon.app.ui.style.components.StyleTagEditor
import com.muyeon.app.ui.style.components.StyleTagSheet
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.app.utils.TokenManager
import com.muyeon.domain.model.style.StyleLimits
import com.muyeon.domain.model.style.StylePhoto
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * ★ 2026-12-05 스타일 올리기·고치기 — 사진 줄(틀 = 첫 사진 비율, 사진마다 [상품 태그 n]) · 본문 · [올리기].
 *   사진은 커뮤니티 글쓰기와 같은 길(UploadImagePreparer → POST /uploads/image)로 하나씩 올리고, 줄인 사진의 폭·높이를 함께 보낸다.
 */
@Composable
fun StyleWriteScreen(
    editId: Long?,
    onBack: () -> Unit,
    onDone: (Long) -> Unit,
    vm: StyleWriteViewModel = koinViewModel { parametersOf(editId) },
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // 쓰던 내용이 있으면 나가기 전에 묻는다(iOS style_leave_q 와 같다).
    var askLeave by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    // ★ 12-06 미리보기 — 열려 있는 동안은 다시 열지 않는다(연타 방지). 사진이 0장이 되면 닫는다.
    var showPreview by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val tryBack = { if (vm.isEdit || s.images.isNotEmpty() || s.body.isNotBlank()) askLeave = true else onBack() }
    BackHandler(onBack = tryBack)
    LaunchedEffect(vm) {
        vm.events.collect { e ->
            when (e) {
                is StyleWriteEvent.ToastRes -> Toast.makeText(context, e.res, Toast.LENGTH_SHORT).show()
                is StyleWriteEvent.Done -> onDone(e.postId)
            }
        }
    }
    // ★ 12-05 여러 장 한 번에 고르기 — 고를 수 있는 수는 "남은 자리"(10 - 이미 넣은 수). 1장 남으면 한 장 고르기 화면.
    val handlePicked: (List<android.net.Uri>) -> Unit = handle@{ uris ->
        if (uris.isEmpty()) return@handle
        vm.onUploading(true)
        scope.launch {
            val api = com.muyeon.app.ui.jobposting.JobPostingApi(TokenManager.getAccessToken(context))
            // 자를 비율 — 이미 올린 첫 사진이 있으면 그 비율, 없으면 이번 첫 사진에 가장 가까운 1:1·4:5·3:4.
            var target: Float? = vm.state.value.images.firstOrNull()?.photo?.aspect?.let(StyleFrame::nearest)
            uris.take(vm.room.coerceAtLeast(0)).forEach { u ->
                val prepared = UploadImagePreparer.prepare(context, u)
                if (prepared == null) { vm.uploadFailed(null); return@forEach }
                val aspect = target ?: sizeOf(prepared).let { (w, h) -> StyleFrame.nearest(w.toFloat() / h) }.also { target = it }
                val bytes = centerCrop(prepared, aspect) ?: prepared
                val (w, h) = sizeOf(bytes)
                api.uploadImage(bytes).onSuccess { url -> vm.addPhoto(StylePhoto(url, w, h)) }.onFailure { vm.uploadFailed(it.message) }
            }
            vm.onUploading(false)
        }
    }
    val room = (StyleLimits.PHOTOS_MAX - s.images.size).coerceAtLeast(1)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxItems = room.coerceAtLeast(2))) { handlePicked(it) }
    val singlePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> handlePicked(listOfNotNull(u)) }
    // ★ 12-05 브랜드 로고 1장 — 자르지 않고 바로 올린다(긴 변은 UploadImagePreparer 가 맞춘다).
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        vm.onLogoUploading(true)
        scope.launch {
            val api = com.muyeon.app.ui.jobposting.JobPostingApi(TokenManager.getAccessToken(context))
            val bytes = UploadImagePreparer.prepare(context, uri)
            if (bytes == null) { vm.onLogoUploading(false); Toast.makeText(context, R.string.style_upload_failed, Toast.LENGTH_SHORT).show(); return@launch }
            api.uploadImage(bytes)
                .onSuccess { url -> vm.setLogo(url) }
                .onFailure { vm.onLogoUploading(false); Toast.makeText(context, it.message ?: context.getString(R.string.style_upload_failed), Toast.LENGTH_SHORT).show() }
        }
    }
    // ★ 12-05 상품 사진 1장 — 로고와 같이 자르지 않고 바로 올린다.
    val productPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        vm.onProductUploading(true)
        scope.launch {
            val api = com.muyeon.app.ui.jobposting.JobPostingApi(TokenManager.getAccessToken(context))
            val bytes = UploadImagePreparer.prepare(context, uri)
            if (bytes == null) { vm.onProductUploading(false); Toast.makeText(context, R.string.style_upload_failed, Toast.LENGTH_SHORT).show(); return@launch }
            api.uploadImage(bytes)
                .onSuccess { url -> vm.setProductImage(url) }
                .onFailure { vm.onProductUploading(false); Toast.makeText(context, it.message ?: context.getString(R.string.style_upload_failed), Toast.LENGTH_SHORT).show() }
        }
    }
    val frame = StyleFrame.pager(s.images.firstOrNull()?.photo)

    Column(Modifier.fillMaxSize().background(AppColors.Surface).imePadding()) {
        MainTopBar(stringResource(if (vm.isEdit) R.string.style_edit_title else R.string.style_write_title), primary = false, onBack = tryBack)
        if (s.loading) {
            Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { CircularProgressIndicator(color = AppColors.Primary) }
            return@Column
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Dimensions.gutter).padding(bottom = Dimensions.spacingXXL),
            verticalArrangement = Arrangement.spacedBy(Dimensions.spacingL),
        ) {
            FormFieldHeader(stringResource(R.string.style_photos_label), required = true, hint = stringResource(R.string.style_photo_count, s.images.size, StyleLimits.PHOTOS_MAX))
            PhotoRow(
                s = s, frame = frame,
                onAdd = {
                    val req = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    if (room <= 1) singlePicker.launch(req) else picker.launch(req)
                },
                onRemove = vm::removePhoto, onTags = vm::openEditor,
            )
            Text(stringResource(R.string.style_photos_note), style = AppTypography.Caption12, color = AppColors.TextSub)
            FormTextField(s.body, vm::onBody, stringResource(R.string.style_body_hint), max = StyleLimits.BODY_MAX, tag = "style.body", minLines = 8)
            Text(
                stringResource(R.string.b3_cwrite_count, s.body.length, StyleLimits.BODY_MAX), style = AppTypography.Caption12, color = AppColors.TextHint,
                textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth(),
            )
            // ★ 12-06 [미리보기] — 글자 수 줄 바로 밑, 전체 폭 테두리 버튼. 사진이 없으면 비활성.
            OutlinedButton(
                onClick = { if (!showPreview) showPreview = true },
                enabled = s.images.isNotEmpty(),
                shape = RoundedCornerShape(Dimensions.spacingS),
                border = BorderStroke(1.dp, AppColors.ChipBorder),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("style.preview"),
            ) {
                Text(
                    stringResource(R.string.style_preview), style = AppTypography.Body15Medium,
                    color = if (s.images.isNotEmpty()) AppColors.TextBody else AppColors.TextHint,
                )
            }
            (s.error ?: s.errorRes?.let { stringResource(it) })?.let { Text(it, style = AppTypography.Body14, color = AppColors.Danger) }
        }
        MuyeonBottomButton(
            stringResource(if (s.uploading) R.string.style_uploading else R.string.style_submit),
            "style.submit", enabled = !s.uploading && s.images.isNotEmpty(), loading = s.submitting,
        ) { vm.submit() }
    }

    com.muyeon.app.common_components.dialog.CustomDialog(
        title = stringResource(R.string.style_leave_q), content = null,
        leftButtonText = stringResource(R.string.common_cancel), rightButtonText = stringResource(R.string.style_leave_ok),
        buttonCount = 2, alignment = com.muyeon.app.common_components.dialog.ContentAlignment.Middle,
        onDismiss = { askLeave = false }, onLeftButtonClick = { askLeave = false },
        onRightButtonClick = { askLeave = false; onBack() }, showPopup = askLeave,
    )
    if (showPreview && s.images.isNotEmpty()) {
        StylePreviewScreen(body = s.body, images = s.images, onClose = { showPreview = false })
    }
    s.editorIndex?.let { idx ->
        StyleTagEditor(
            images = s.images, index = idx, frame = frame,
            onSelect = vm::openEditor,
            onTapAt = vm::tapAt,
            onDrag = vm::dragTag,
            onEditTag = vm::editTag,
            onLift = vm::lockSide,
            onClose = vm::closeEditor,
            sheet = {
                s.sheet?.let { sh ->
                    StyleTagSheet(
                        state = sh,
                        brands = s.brands, logo = vm.logoSlot(sh),
                        onPickBrand = vm::pickBrand, onNewBrand = vm::newBrand, onClearBrand = vm::clearBrand,
                        searchBrands = vm::searchBrands,
                        onPickLogo = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        onRemoveLogo = { vm.setLogo(null) },
                        onPickProduct = { productPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        onRemoveProduct = { vm.setProductImage(null) }, onPrice = vm::onPrice,
                        onBrand = { vm.onSheet(brand = it) }, onName = { vm.onSheet(name = it) }, onUrl = { vm.onSheet(url = it) }, onUrlBlur = vm::onUrlBlur,
                        onSave = vm::saveSheet, onDelete = vm::deleteSheetTag, onDismiss = vm::dismissSheet,
                        categories = s.categories, onPickCategory = vm::pickCategory,
                    )
                }
            },
        )
    }
}

/**
 * 가운데 자르기 — 폭/높이를 [aspect] 로(긴 변 2048 은 UploadImagePreparer 가 이미 맞췄다). JPEG 85%. 실패면 null(원본 그대로 올린다).
 */
private suspend fun centerCrop(bytes: ByteArray, aspect: Float): ByteArray? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
    runCatching {
        val src = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
        val cur = src.width.toFloat() / src.height
        val (w, h) = if (cur > aspect) (src.height * aspect).toInt() to src.height else src.width to (src.width / aspect).toInt()
        if (kotlin.math.abs(w - src.width) <= 1 && kotlin.math.abs(h - src.height) <= 1) return@runCatching bytes
        val out = android.graphics.Bitmap.createBitmap(src, (src.width - w) / 2, (src.height - h) / 2, w.coerceAtLeast(1), h.coerceAtLeast(1))
        val buf = java.io.ByteArrayOutputStream()
        out.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, buf)
        if (out !== src) out.recycle()
        src.recycle()
        buf.toByteArray()
    }.getOrNull()
}

/** 줄인 JPEG 의 폭·높이(방향은 UploadImagePreparer 가 이미 바로 세웠다). */
private fun sizeOf(bytes: ByteArray): Pair<Int, Int> {
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
    return o.outWidth.coerceAtLeast(1) to o.outHeight.coerceAtLeast(1)
}

/** 사진 줄 — [+ 사진] 칸 · 사진(틀 비율) · 오른쪽 위 × · 아래 [상품 태그 n]. */
@Composable
private fun PhotoRow(s: StyleWriteUiState, frame: Float, onAdd: () -> Unit, onRemove: (Int) -> Unit, onTags: (Int) -> Unit) {
    val w = 112.dp
    val h = w / frame
    val shape = RoundedCornerShape(10.dp)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
        if (s.images.size < StyleLimits.PHOTOS_MAX) {
            Column(
                Modifier.width(w).height(h).clip(shape).background(AppColors.SurfaceMuted).border(1.dp, AppColors.ChipBorder, shape)
                    .clickable(enabled = !s.uploading, onClick = onAdd),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXS, Alignment.CenterVertically),
            ) {
                if (s.uploading) CircularProgressIndicator(color = AppColors.Primary, modifier = Modifier.size(20.dp))
                else {
                    Icon(Icons.Filled.AddPhotoAlternate, stringResource(R.string.style_photo_add), tint = AppColors.TextSub, modifier = Modifier.size(22.dp))
                    Text(stringResource(R.string.style_photo_count, s.images.size, StyleLimits.PHOTOS_MAX), style = AppTypography.Caption12, color = AppColors.TextSub)
                }
            }
        }
        s.images.forEachIndexed { i, img ->
            Column(Modifier.width(w), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.width(w).height(h).clip(shape).clickable { onTags(i) }) {
                    RemoteImage(img.photo.url, Modifier.fillMaxSize())
                    Icon(
                        Icons.Filled.Close, stringResource(R.string.style_photo_remove), tint = AppColors.TextOnPrimary,
                        modifier = Modifier.align(Alignment.TopEnd).padding(Dimensions.spacingXS).size(20.dp)
                            .clip(CircleShape).background(AppColors.Scrim).clickable { onRemove(i) }.padding(2.dp),
                    )
                }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).border(1.dp, AppColors.ChipBorder, RoundedCornerShape(8.dp))
                        .clickable { onTags(i) }.padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.LocalOffer, null, tint = AppColors.TextSub, modifier = Modifier.size(12.dp))
                    Text(
                        if (img.tags.isEmpty()) stringResource(R.string.style_tag_edit_add) else stringResource(R.string.style_tag_edit_button, img.tags.size),
                        style = AppTypography.Caption12, color = AppColors.TextSub, modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
        }
    }
}
