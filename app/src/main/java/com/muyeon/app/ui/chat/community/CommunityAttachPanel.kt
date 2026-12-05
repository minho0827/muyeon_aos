package com.muyeon.app.ui.chat.community

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors

/**
 * ★ 2026-12-05 입력창 왼쪽 [+] (PACERA ChatAttachToggleButton) — 열리면 + 하나를 45도 돌려 ✕(주색 연한 바탕), 닫히면 회색 바탕.
 */
@Composable
fun CommunityAttachToggle(open: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val angle by animateFloatAsState(if (open) 45f else 0f, tween(200), label = "attachRotate")
    Box(
        Modifier.size(36.dp).clip(CircleShape)
            .background(if (open) MuyeonColors.primary.copy(alpha = 0.15f) else MuyeonColors.groupedBg)
            .clickable(enabled = enabled, onClick = onClick).testTag("community.attach.toggle"),
        Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_add), stringResource(R.string.community_attach_open),
            tint = if (open) MuyeonColors.primary else MuyeonColors.textSub, modifier = Modifier.size(20.dp).rotate(angle),
        )
    }
}

/**
 * 입력줄 위 첨부 카드(PACERA ChatAttachPanel) — 바깥 16·8, 모서리 20 + 그림자 8, 안쪽 가로 8·세로 16, 4칸 고정 격자,
 *  칸 = 56 원(흰 바탕) 안 26 아이콘(브랜드색) + 6 + 이름 12.
 *  항목: 사진(시스템 Photo Picker, 최대 10장 — 권한 필요 없음) · 카메라(CAMERA 권한) · 투표.
 */
@Composable
fun CommunityAttachPanel(
    onPickImages: (List<android.net.Uri>) -> Unit,
    onPoll: () -> Unit,
    onCameraDenied: () -> Unit,
) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxItems = CommunityAttach.MAX_IMAGES)) { uris ->
        if (uris.isNotEmpty()) onPickImages(uris.take(CommunityAttach.MAX_IMAGES))
    }
    // 찍은 파일 주소는 화면 돌림·프로세스 재생성에도 남게 글자로 둔다.
    var captureUri by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = captureUri?.let(android.net.Uri::parse)
        captureUri = null
        if (ok && uri != null) onPickImages(listOf(uri))
    }
    fun launchCamera() {
        val uri = communityCaptureUri(context) ?: return
        captureUri = uri.toString()
        runCatching { camera.launch(uri) }.onFailure { captureUri = null }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCamera() else onCameraDenied()
    }

    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            .shadow(8.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp)).background(MuyeonColors.groupedBg)
            .padding(horizontal = 8.dp, vertical = 16.dp).testTag("community.attach.panel"),
    ) {
        AttachItem(R.drawable.ic_chat_photos, stringResource(R.string.community_attach_photo), "community.attach.photo") {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        AttachItem(R.drawable.ic_menu_camera, stringResource(R.string.community_attach_camera), "community.attach.camera") {
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
            if (granted) launchCamera() else permission.launch(android.Manifest.permission.CAMERA)
        }
        AttachItem(R.drawable.ic_chat_poll, stringResource(R.string.community_attach_poll), "community.attach.poll", onPoll)
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.AttachItem(@DrawableRes icon: Int, title: String, tag: String, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(4.dp).testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(56.dp).clip(CircleShape).background(MuyeonColors.surface), Alignment.Center) {
            Icon(painterResource(icon), null, tint = MuyeonColors.primary, modifier = Modifier.size(26.dp))
        }
        Text(title, fontFamily = customFontFamily, fontSize = 12.sp, color = MuyeonColors.textSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** 찍을 파일 — cacheDir/camera(1:1 채팅과 같은 FileProvider 자리). 10분 지난 파일은 지운다. */
private fun communityCaptureUri(context: android.content.Context): android.net.Uri? = runCatching {
    val dir = java.io.File(context.cacheDir, "camera").apply { mkdirs() }
    val expired = System.currentTimeMillis() - 10 * 60 * 1000L
    dir.listFiles()?.filter { it.lastModified() < expired }?.forEach { it.delete() }
    val file = java.io.File(dir, "community_${System.currentTimeMillis()}.jpg")
    androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}.getOrNull()
