package com.muyeon.app.ui.style.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.muyeon.app.R
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.style.StyleImage
import com.muyeon.domain.model.style.StyleLimits

/**
 * ★ 2026-12-05 상품 태그 편집 화면(전체 화면) — PACERA ShoeTagEditorDialog 를 줄였다.
 *   사진을 누른 자리 → [onTapAt](시트) · 점·말풍선 끌기 → [onDrag] · 누르기 → [onEditTag].
 *   틀은 글 전체 틀(첫 사진 비율)과 같고 사진은 Crop — 보이는 곳에만 붙일 수 있다. 아래 줄에서 다른 사진으로 넘어간다.
 */
@Composable
fun StyleTagEditor(
    images: List<StyleImage>,
    index: Int,
    frame: Float,
    onSelect: (Int) -> Unit,
    onTapAt: (Int, Float, Float) -> Unit,
    onDrag: (Int, Int, Float, Float) -> Unit,
    onEditTag: (Int, Int) -> Unit,
    onLift: (Int, Int, Boolean) -> Unit,
    onClose: () -> Unit,
    sheet: @Composable () -> Unit,
) {
    val img = images.getOrNull(index) ?: return
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Close, stringResource(R.string.common_close), tint = Color.White,
                    modifier = Modifier.size(40.dp).clickable(onClick = onClose).padding(8.dp),
                )
                Text(
                    stringResource(R.string.style_tag_editor_title), style = AppTypography.Title18, color = Color.White,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                )
                Text(
                    stringResource(R.string.common_done), style = AppTypography.Body15Medium, color = AppColors.Primary,
                    modifier = Modifier.clickable(onClick = onClose).padding(8.dp),
                )
            }
            Text(
                stringResource(if (img.tags.isEmpty()) R.string.style_tag_cta else R.string.style_tag_move_hint),
                style = AppTypography.Sub13, color = Color.White.copy(alpha = 0.8f), textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            )
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(frame)) {
                    val w = constraints.maxWidth.toFloat()
                    val h = constraints.maxHeight.toFloat()
                    val latestImg by rememberUpdatedState(img)
                    val latestIndex by rememberUpdatedState(index)
                    Box(
                        Modifier.fillMaxSize().pointerInput(w, h) {
                            detectTapGestures { o ->
                                val rect = imageRect(w, h, latestImg.photo.aspect, ContentScale.Crop)
                                toImageRatio(rect, o.x, o.y, w, h)?.let { (x, y) -> onTapAt(latestIndex, x, y) }
                            }
                        },
                    ) {
                        RemoteImage(img.photo.url, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        StyleTagOverlay(
                            img.tags, visible = true, imageAspect = img.photo.aspect, contentScale = ContentScale.Crop,
                            edit = StyleTagEditHooks(
                                onDrag = { ti, x, y -> onDrag(latestIndex, ti, x, y) },
                                onTap = { ti -> onEditTag(latestIndex, ti) },
                                onLift = { ti, right -> onLift(latestIndex, ti, right) },
                            ),
                        )
                    }
                }
            }
            Text(
                "${img.tags.size}/${StyleLimits.TAGS_PER_PHOTO}", style = AppTypography.Caption12, color = Color.White.copy(alpha = 0.7f),
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            if (images.size > 1) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    images.forEachIndexed { i, im ->
                        Box(
                            Modifier.size(56.dp).clip(RoundedCornerShape(6.dp))
                                .then(if (i == index) Modifier.border(2.dp, AppColors.Primary, RoundedCornerShape(6.dp)) else Modifier)
                                .clickable { onSelect(i) },
                        ) {
                            RemoteImage(im.photo.url, Modifier.fillMaxSize(), thumbnail = true)
                            if (im.tags.isNotEmpty()) Text(
                                "${im.tags.size}", style = AppTypography.Pill11, color = Color.White,
                                modifier = Modifier.align(Alignment.BottomEnd).padding(3.dp).clip(RoundedCornerShape(4.dp))
                                    .background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 4.dp),
                            )
                        }
                    }
                }
            } else Spacer(Modifier.height(12.dp))
        }
        sheet()
    }
}
