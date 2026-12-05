package com.muyeon.app.ui.chat.community

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.quote.QuoteUi

/**
 * ★ 2026-12-05 사진 말풍선(PACERA singleImageView·imageGrid·localImageBubble).
 *  한 장 = 220×280 안 원래 비율(모서리 14) · 여러 장 = 폭 240 격자(간격 1, 줄 구성은 [CommunityImageGrid.rows]).
 *  보내는 중 = 내 기기 사진 + 진행 링(장 수 합친 진행) · 실패 = 다시 보내기 원(누르면 [다시 보내기/삭제]).
 *  누르면 뷰어(옆으로 넘기기·확대·저장 — ImageViewerActivity), 길게 누르면 메시지 시트.
 */
@Composable
fun CommunityImageBubble(
    message: CommunityMessage,
    sending: Boolean,
    failed: Boolean,
    progress: Float?,
    onLongPress: () -> Unit,
    onFailedTap: () -> Unit,
) {
    val context = LocalContext.current
    val remote = message.imageUrls
    // 보내는 중에는 내 기기 사진(올리기가 끝나 주소가 생겨도 저장 전까지는 내 사진으로 — 깜빡이지 않게).
    val local = message.localUris.takeIf { message.isPending && it.isNotEmpty() }
    val sources: List<Any> = local ?: remote.mapNotNull { QuoteUi.imageUrl(it) }
    if (sources.isEmpty()) return
    val open: (Int) -> Unit = { i -> if (local == null) openCommunityViewer(context, remote, i) else if (failed) onFailedTap() }
    Box(Modifier.clip(RoundedCornerShape(14.dp)).testTag(if (local != null) "community.image.pending" else "community.image")) {
        if (sources.size == 1) CommunitySingleImage(sources[0], { open(0) }, onLongPress)
        else CommunityImageGridView(sources, open, onLongPress)
        if (local != null) CommunityUploadOverlay(sending = sending && !failed, failed = failed, progress = progress, onRetry = onFailedTap, modifier = Modifier.matchParentSize())
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CommunitySingleImage(model: Any, onClick: () -> Unit, onLongPress: () -> Unit) {
    var aspect by remember(model) { mutableStateOf<Float?>(null) }
    val (w, h) = CommunityImageGrid.singleBox(aspect)
    AsyncImage(
        model, null, contentScale = ContentScale.Crop,
        onSuccess = { s ->
            val size = s.painter.intrinsicSize
            if (size.width > 0 && size.height > 0) aspect = size.width / size.height
        },
        modifier = Modifier.size(w.dp, h.dp).background(MuyeonColors.groupedBg)
            .combinedClickable(onClick = onClick, onLongClick = onLongPress),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CommunityImageGridView(sources: List<Any>, onOpen: (Int) -> Unit, onLongPress: () -> Unit) {
    val n = sources.size.coerceAtMost(CommunityAttach.MAX_IMAGES)
    val rows = CommunityImageGrid.rows(n)
    val gap: Dp = CommunityImageGrid.GAP_DP.dp
    val width: Dp = CommunityImageGrid.GRID_WIDTH_DP.dp
    val cellH: Dp = CommunityImageGrid.cellHeight(n).dp
    Column(Modifier.width(width), verticalArrangement = Arrangement.spacedBy(gap)) {
        var start = 0
        rows.forEach { cols ->
            val rowStart = start
            val cellW = (width - gap * (cols - 1)) / cols
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                for (c in 0 until cols) {
                    val i = rowStart + c
                    if (i < n) {
                        AsyncImage(
                            sources[i], null, contentScale = ContentScale.Crop,
                            modifier = Modifier.size(cellW, cellH).background(MuyeonColors.groupedBg)
                                .combinedClickable(onClick = { onOpen(i) }, onLongClick = onLongPress),
                        )
                    }
                }
            }
            start += cols
        }
    }
}

/** 올리는 중 링 · 실패하면 다시 보내기 원. */
@Composable
private fun CommunityUploadOverlay(sending: Boolean, failed: Boolean, progress: Float?, onRetry: () -> Unit, modifier: Modifier) {
    if (!sending && !failed) return
    Box(modifier.background(Color.Black.copy(alpha = 0.3f)), Alignment.Center) {
        if (failed) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f))
                    .clickable(onClick = onRetry).testTag("community.image.retry"),
                Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_chat_retry), stringResource(R.string.community_resend), tint = Color.White, modifier = Modifier.size(22.dp))
            }
        } else {
            val p = progress
            Box(Modifier.size(44.dp), Alignment.Center) {
                if (p == null || p <= 0f) CircularProgressIndicator(Modifier.fillMaxSize(), color = Color.White, strokeWidth = 3.dp)
                else CircularProgressIndicator(progress = { p.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxSize(), color = Color.White, strokeWidth = 3.dp, trackColor = Color.White.copy(alpha = 0.3f))
            }
        }
    }
}
