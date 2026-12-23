package com.muyeon.app.ui.portfolio

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.MuyeonDialog
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind
import com.muyeon.app.ui.common.fadeAlpha
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.domain.model.video.PortfolioVideo
import com.muyeon.domain.model.video.PortfolioVideoLimits
import kotlinx.coroutines.launch

/** 화면 위에 뜬 것 하나. */
private sealed interface VideoSheet {
    data class Menu(val id: String) : VideoSheet
    data class AskDelete(val id: String) : VideoSheet
    data class Play(val id: String) : VideoSheet
    data class Preview(val id: String) : VideoSheet
    data class Edit(val input: EditorInput) : VideoSheet
    data class PickError(val title: String, val message: String) : VideoSheet
}

/** ★ 2026-12-23 이력서 편집의 "영상 n/3" 칸 — 고르기 · 편집 · 미리보기 · 올리기 · 메뉴가 모두 여기서 이어진다. */
@Composable
fun PortfolioVideoEditSection(slots: PortfolioVideoSlots, processor: PortfolioVideoProcessor, owner: PreviewOwner, ownerImage: String?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sheet by remember { mutableStateOf<VideoSheet?>(null) }
    var reading by remember { mutableStateOf(false) }
    fun toast(t: String) = Toast.makeText(context, t, Toast.LENGTH_SHORT).show()

    LaunchedEffect(Unit) { PortfolioVideoCache.prune(context) }
    slots.notice?.let { n -> LaunchedEffect(n) { toast(n); slots.notice = null } }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        reading = true
        scope.launch {
            val info = processor.info(uri.toString())
            reading = false
            sheet = when {
                info == null -> VideoSheet.PickError("재생할 수 없는 영상이에요.", "다른 영상을 선택해 주세요.")
                info.seconds < PortfolioVideoLimits.MIN_SECONDS -> VideoSheet.PickError("영상이 너무 짧아요.", "3초 이상인 영상을 선택해 주세요.")
                else -> VideoSheet.Edit(EditorInput(uri.toString(), info))
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("영상", fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 19.sp, color = MuyeonColors.textHead)
            Text(
                "${slots.slots.size}/${PortfolioVideoLimits.MAX_COUNT}",
                fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 14.sp, color = MuyeonColors.hint,
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            slots.slots.forEach { s ->
                SlotTile(
                    s, Modifier.weight(1f), onMenu = { sheet = VideoSheet.Menu(s.video.id) },
                    onCancel = { slots.cancel(s.video.id) }, onRetry = { slots.retry(s.video.id) },
                )
            }
            if (slots.room) AddTile(reading, Modifier.weight(1f)) {
                if (!reading) picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
            }
            repeat((PortfolioVideoLimits.MAX_COUNT - slots.slots.size - 1).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
        }
    }

    /** 이 영상을 넣은 뒤 공개 목록 — 숨긴 다른 영상은 뺀다. */
    fun listWith(v: PortfolioVideo): List<PortfolioVideo> {
        val now = slots.slots.map { it.video }
        val all = if (now.any { it.id == v.id }) now.map { if (it.id == v.id) v else it } else now + v
        return all.filter { !it.hidden || it.id == v.id }
    }
    fun posters(): Map<String, String> = slots.slots.associate { it.video.id to it.poster }

    when (val s = sheet) {
        null -> Unit
        is VideoSheet.PickError -> MuyeonDialog(s.title, s.message, listOf(MuyeonDialogAction("확인")), onDismiss = { sheet = null })
        is VideoSheet.AskDelete -> MuyeonDialog(
            "영상을 삭제할까요?", "삭제한 영상은 되돌릴 수 없어요.",
            listOf(
                MuyeonDialogAction("삭제", onClick = { slots.remove(s.id); toast("영상을 삭제했어요.") }),
                MuyeonDialogAction("취소", MuyeonDialogKind.CANCEL),
            ),
            onDismiss = { sheet = null },
        )
        is VideoSheet.Menu -> slots.get(s.id)?.takeIf { it.state == SlotState.OK }?.let { slot ->
            val v = slot.video
            VideoMenu(
                title = v.title.ifEmpty { "영상" }, first = slots.slots.firstOrNull()?.video?.id == v.id, hidden = v.hidden, onDismiss = { sheet = null },
                onPlay = { sheet = VideoSheet.Play(v.id) }, onPreview = { sheet = VideoSheet.Preview(v.id) },
                onEdit = { sheet = VideoSheet.Edit(EditorInput(playSource(v), SourceVideoInfo(v.duration, v.width, v.height), v)) },
                onFirst = { slots.moveFirst(v.id); sheet = null },
                onHide = { slots.setHidden(v.id, !v.hidden); toast(if (v.hidden) "프로필에 다시 보여요." else "나만 볼 수 있어요."); sheet = null },
                onDelete = { sheet = VideoSheet.AskDelete(v.id) },
            )
        }
        is VideoSheet.Play -> {
            val items = remember(s) { slots.slots.filter { it.state == SlotState.OK }.map { PlayItem(0, owner.name, ownerImage, owner.sub, it.video, it.poster) } }
            VideoPlayerScreen(items, items.indexOfFirst { it.video.id == s.id }, onClose = { sheet = null }, own = true)
        }
        is VideoSheet.Preview -> slots.get(s.id)?.let { slot ->
            VideoPreviewScreen(slot.video, slot.poster, playSource(slot.video), listWith(slot.video), posters(), owner, null, onBack = { sheet = null }, onAction = {})
        }
        is VideoSheet.Edit -> VideoEditorScreen(s.input, processor, onClose = { sheet = null }) { d, back ->
            val poster = d.poster?.let { "file://" + it.absolutePath } ?: slots.get(d.video.id)?.poster.orEmpty()
            VideoPreviewScreen(
                d.video, poster, s.input.source, listWith(d.video), posters() + (d.video.id to poster), owner,
                if (d.source != null) "올리기" else "적용", onBack = back,
                onAction = {
                    if (d.source != null) slots.add(d) else slots.apply(d)
                    sheet = null
                },
            )
        }
    }
}

private val Brown = Color(0xFF9A4510)

@Composable
private fun AddTile(reading: Boolean, modifier: Modifier, onClick: () -> Unit) = Column(
    modifier.aspectRatio(3f / 4f).clip(RoundedCornerShape(10.dp)).background(Color(0xFFFFF6EF)).drawBehind {
        val w = 1.4.dp.toPx()
        drawRoundRect(
            Color(0xFFD9B79E), topLeft = androidx.compose.ui.geometry.Offset(w / 2, w / 2), size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
            cornerRadius = CornerRadius(10.dp.toPx()), style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))),
        )
    }.clickable(onClick = onClick).testTag("resume.video.add"),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
) {
    Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
        if (reading) CircularProgressIndicator(color = Brown, strokeWidth = 2.dp, modifier = Modifier.size(18.dp)) else PvIcon(R.drawable.ic_pv_plus, null, 22, Brown)
    }
    Text("영상", fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Brown, maxLines = 1)
}

@Composable
private fun SlotTile(s: VideoSlot, modifier: Modifier, onMenu: () -> Unit, onCancel: () -> Unit, onRetry: () -> Unit) {
    val ok = s.state == SlotState.OK
    Box(
        modifier.aspectRatio(3f / 4f).clip(RoundedCornerShape(10.dp)).background(MuyeonColors.tileIdle)
            .then(if (ok) Modifier.clickable(onClickLabel = "${s.video.title.ifEmpty { "영상" }} 관리", onClick = onMenu) else Modifier)
            .testTag("resume.video.${s.video.id}"),
    ) {
        PortfolioThumbImage(s.video, s.poster, Modifier.fillMaxSize().fadeAlpha(if (s.video.hidden && ok) 0.35f else 1f))
        ThumbMarks(s.video.playSeconds, play = false)
        if (s.video.hidden && ok) VideoBadge("숨김")
        if (ok) Box(Modifier.align(Alignment.TopEnd).size(36.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(24.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.53f)), contentAlignment = Alignment.Center) { PvIcon(R.drawable.ic_pv_more, null, 14, Color.White) }
        } else UploadCover(s, onCancel, onRetry)
    }
}

/** 왼쪽 위 "숨김"·"비공개" 배지. */
@Composable
internal fun BoxScope.VideoBadge(text: String, color: Color = Color(0xFF7A3A0C)) = Text(
    text, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 14.sp, color = Color.White, maxLines = 1,
    modifier = Modifier.align(Alignment.TopStart).padding(7.dp).clip(RoundedCornerShape(5.dp)).background(color).padding(horizontal = 6.dp, vertical = 3.dp),
)

@Composable
private fun UploadCover(s: VideoSlot, onCancel: () -> Unit, onRetry: () -> Unit) = Column(
    Modifier.fillMaxSize().background(Color(0xB00F0B09)).padding(6.dp),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
) {
    val failed = s.state == SlotState.FAILED
    Text(
        when (s.state) { SlotState.ENCODING -> "변환 중"; SlotState.FAILED -> "업로드 실패"; else -> "${s.progress}%" },
        fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 17.sp, color = Color.White, maxLines = 1,
    )
    if (failed) {
        CoverButton("다시 올리기", onRetry)
        CoverButton(if (s.before != null) "취소" else "삭제", onCancel)
    } else {
        Box(Modifier.size(width = 64.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.33f))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(s.progress / 100f).background(MuyeonColors.primary))
        }
        CoverButton("취소", onCancel)
    }
}

@Composable
private fun CoverButton(text: String, onClick: () -> Unit) = Box(
    Modifier.size(width = 84.dp, height = 32.dp).clip(RoundedCornerShape(8.dp)).border(1.2.dp, Color.White, RoundedCornerShape(8.dp)).clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
) { Text(text, fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = Color.White, maxLines = 1, softWrap = false) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VideoMenu(
    title: String, first: Boolean, hidden: Boolean, onDismiss: () -> Unit,
    onPlay: () -> Unit, onPreview: () -> Unit, onEdit: () -> Unit, onFirst: () -> Unit, onHide: () -> Unit, onDelete: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true), containerColor = MuyeonColors.surface) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp).testTag("resume.video.menu")) {
            Text(
                title, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = MuyeonColors.textHead, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 8.dp),
            )
            MenuRow(R.drawable.ic_pv_eye, "재생", onPlay)
            MenuRow(R.drawable.ic_pv_preview, "미리보기", onPreview)
            MenuRow(R.drawable.ic_pv_cut, "구간 · 비율 · 썸네일 수정", onEdit)
            if (!first) MenuRow(R.drawable.ic_pv_up, "맨 앞으로", onFirst)
            MenuRow(if (hidden) R.drawable.ic_pv_eye else R.drawable.ic_pv_eye_off, if (hidden) "프로필에 다시 보이기" else "프로필에서 숨기기", onHide)
            MenuRow(R.drawable.ic_pv_trash, "삭제", onDelete, Brown)
        }
    }
}

@Composable
private fun MenuRow(@DrawableRes icon: Int, text: String, onClick: () -> Unit, tint: Color = MuyeonColors.textHead) = Row(
    Modifier.fillMaxWidth().clickable(onClick = onClick).height(52.dp).padding(horizontal = 20.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
) {
    PvIcon(icon, null, 22, tint)
    Text(text, fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 16.sp, color = tint, maxLines = 1)
}
