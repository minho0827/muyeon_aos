package com.muyeon.app.ui.blocks

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.ailesson.components.AiInk
import com.muyeon.app.ui.ailesson.components.aiText

/**
 * ★ 2026-12-17 상세 화면(레슨 · 채용) — 쓴 순서 그대로 글 · 사진(전체 폭). 빈 글 칸은 건너뛴다.
 *   사진은 불러오는 동안 4:5 자리, 불러오면 제 비율, 실패하면 사진 아이콘(깨진 칸 없음).
 */
@Composable
fun ContentBlocksView(
    blocks: List<ContentBlock>,
    modifier: Modifier = Modifier,
    textStyle: TextStyle = aiText(15, line = 1.6f),
    textColor: Color = AiInk.body,
    onImage: (index: Int, urls: List<String>) -> Unit = { _, _ -> },
) {
    val urls = blocks.filterIsInstance<ContentBlock.Image>().map { it.source }
    Column(modifier.fillMaxWidth().testTag("detail.blocks"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        var no = 0
        blocks.forEachIndexed { i, b ->
            when (b) {
                is ContentBlock.Text -> if (b.value.isNotBlank()) {
                    Text(b.value.trim(), style = textStyle, color = textColor, modifier = Modifier.fillMaxWidth().testTag("detail.block.$i.text"))
                }
                is ContentBlock.Image -> {
                    val idx = no++
                    DetailBlockImage(b.source, Modifier.testTag("detail.block.$i.image").clickable { onImage(idx, urls) })
                }
            }
        }
    }
}

@Composable
private fun DetailBlockImage(src: String, modifier: Modifier) {
    var ratio by remember(src) { mutableStateOf(4f / 5f) }
    BlockImageRatio(src, modifier.fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(8.dp))) { r -> ratio = r }
}

@Composable
private fun BlockImageRatio(src: String, modifier: Modifier, onRatio: (Float) -> Unit) {
    var failed by remember(src) { mutableStateOf(false) }
    androidx.compose.foundation.layout.Box(modifier.then(Modifier.background(AiInk.or50)), contentAlignment = androidx.compose.ui.Alignment.Center) {
        coil3.compose.AsyncImage(
            model = if (ContentBlocks.isLocal(src)) android.net.Uri.parse(src) else com.muyeon.app.ui.quote.QuoteUi.imageUrl(src),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            placeholder = com.muyeon.app.ui.components.imageLoadingPainter(),
            onSuccess = { s ->
                failed = false
                val size = s.painter.intrinsicSize
                if (size.width > 0 && size.height > 0) onRatio(size.width / size.height)
            },
            onError = { failed = true },
            modifier = Modifier.matchParentSize(),
        )
        if (failed) androidx.compose.material3.Icon(
            androidx.compose.ui.res.painterResource(com.muyeon.app.R.drawable.ic_chat_photos), null, tint = AiInk.or300,
            modifier = Modifier.fillMaxWidth(0.2f).aspectRatio(1f),
        )
    }
}
