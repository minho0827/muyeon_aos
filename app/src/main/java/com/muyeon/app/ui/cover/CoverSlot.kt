package com.muyeon.app.ui.cover

import com.muyeon.app.ui.common.fadeAlpha

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.format.ImageUrls
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-17 대표 사진 칸(3:4 둥근 카드 · 오른쪽 아래 카메라 배지).
 *   직접 올린 사진 > 고른 비트 이미지 > 빈 칸. 이미지가 바뀔 때 겹쳐 흐려지지 않는다(crossfade 없음 · 분야 이미지 미리 받아 둠).
 */
@Composable
fun CoverSlotCard(userUrl: String?, ui: CoverSlotUi, uploading: Boolean, onTap: () -> Unit, modifier: Modifier = Modifier, width: Dp = 132.dp) {
    val ctx = LocalContext.current
    // 분야 이미지를 미리 받아 둔다 — [다른 비트 이미지] 때 바로 바뀌게.
    LaunchedEffect(ui.ready, ui.genre) {
        ui.ready?.pool(ui.genre)?.forEach { img ->
            ImageUrls.resolve(img.url)?.let { coil3.SingletonImageLoader.get(ctx).enqueue(ImageRequest.Builder(ctx).data(it).build()) }
        }
    }
    val shown = userUrl?.takeIf { it.isNotBlank() } ?: ui.picked?.url
    val desc = when {
        !userUrl.isNullOrBlank() -> "cover.user"
        ui.picked != null -> "cover.default.${ui.picked!!.id}"
        else -> "cover.empty"
    }
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier.width(width).aspectRatio(3f / 4f)
            .clickable(enabled = !uploading, role = Role.Button, onClick = onTap)
            .semantics(mergeDescendants = true) { testTag = "cover.slot"; contentDescription = desc },
    ) {
        Box(
            Modifier.fillMaxSize().clip(shape).background(AppColors.SurfaceMuted).border(1.dp, AppColors.Divider, shape),
            contentAlignment = Alignment.Center,
        ) {
            if (shown != null) {
                val url = ImageUrls.resolve(shown)
                val req = remember(url) { ImageRequest.Builder(ctx).data(url).crossfade(false).build() }
                AsyncImage(req, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().testTag("cover.image"))
            }
            if (uploading) CircularProgressIndicator(color = MuyeonTone.OR500, modifier = Modifier.size(24.dp))
        }
        Box(
            Modifier.align(Alignment.BottomEnd).padding(6.dp).size(30.dp).clip(CircleShape).background(AppColors.Surface)
                .border(1.dp, MuyeonTone.OR200, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painterResource(R.drawable.ic_menu_camera), null, modifier = Modifier.size(16.dp),
                colorFilter = ColorFilter.tint(MuyeonTone.OR800),
            )
        }
    }
}

/**
 * 사진 시트(가운데 카드) — 안내 한 줄 · [앨범에서 선택] [사진 촬영] [다른 비트 이미지] [삭제] [취소](모두 같은 높이 · 같은 너비).
 *   뜰 때 0.2초 흐려짐. 고르면 0.2초에 사라지고 그 다음 동작(이미지는 바로 바뀜). 한 번 고르면 다른 버튼은 안 먹는다(연타 막기).
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun CoverPhotoSheet(
    canNext: Boolean,
    canDelete: Boolean,
    onAlbum: () -> Unit,
    onCamera: () -> Unit,
    onNext: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val a = remember { Animatable(0f) }
    var acting by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(ANIM_MS)) }
    fun pick(action: () -> Unit) {
        if (acting) return
        acting = true
        scope.launch {
            a.animateTo(0f, tween(ANIM_MS))
            onDismiss()
            action()
        }
    }
    Dialog(onDismissRequest = { pick {} }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        (LocalView.current.parent as? DialogWindowProvider)?.window?.setDimAmount(0f)
        Box(
            Modifier.fillMaxSize().background(AppColors.Scrim.copy(alpha = 0.5f * a.value))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { pick {} }
                .semantics { testTagsAsResourceId = true },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier.padding(horizontal = 32.dp).widthIn(max = 320.dp).fillMaxWidth().fadeAlpha(a.value)
                    .clip(RoundedCornerShape(20.dp)).background(AppColors.Surface)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .testTag("cover.sheet"),
            ) {
                Text(
                    stringResource(R.string.cover_notice), style = AppTypography.Caption12, color = AppColors.TextSub, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                )
                SheetRow(stringResource(R.string.cover_album), "cover.album") { pick(onAlbum) }
                // 12-17 카메라 없는 기기는 [사진 촬영]을 숨긴다.
                val hasCamera = LocalContext.current.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_ANY)
                if (hasCamera) SheetRow(stringResource(R.string.cover_camera), "cover.camera") { pick(onCamera) }
                if (canNext) SheetRow(stringResource(R.string.cover_next), "cover.next") { pick(onNext) }
                if (canDelete) SheetRow(stringResource(R.string.cover_delete), "cover.delete") { pick(onDelete) }
                SheetRow(stringResource(R.string.cover_cancel), "cover.cancel", muted = true) { pick {} }
            }
        }
    }
}

@Composable
private fun SheetRow(text: String, tag: String, muted: Boolean = false, onClick: () -> Unit) {
    HorizontalDivider(thickness = 1.dp, color = AppColors.Divider)
    Text(
        text, style = AppTypography.Body15Medium, color = if (muted) AppColors.TextSub else AppColors.TextHead, maxLines = 1, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag(tag).semantics { role = Role.Button }.clickable(onClick = onClick).wrapContentHeight(),
    )
}

/** 사진 촬영 — 카메라 권한(없으면 묻고) → cacheDir/camera 파일 → [onShot]. 찍은 파일 경로는 회전 뒤에도 남는다. */
@Composable
fun rememberCoverCamera(onShot: (Uri) -> Unit, onDenied: () -> Unit): () -> Unit {
    val ctx = LocalContext.current
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    val take = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = pending?.let(Uri::parse)
        pending = null
        if (ok && u != null) onShot(u)
    }
    fun launch() {
        val u = runCatching {
            val dir = java.io.File(ctx.cacheDir, "camera").apply { mkdirs() }
            val file = java.io.File(dir, "cover_${System.currentTimeMillis()}.jpg")
            androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        }.getOrNull() ?: return
        pending = u.toString()
        take.launch(u)
    }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) launch() else onDenied() }
    return {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) launch()
        else perm.launch(Manifest.permission.CAMERA)
    }
}

private const val ANIM_MS = 200


