package com.muyeon.app.ui.blocks

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.muyeon.app.R
import com.muyeon.app.ui.ailesson.components.AiInk
import com.muyeon.app.ui.ailesson.components.aiClick
import com.muyeon.app.ui.ailesson.components.aiText
import kotlinx.coroutines.launch

/**
 * 순서 편집(PACERA BlockReorderView) — 전체 화면 · 왼쪽 위 뒤로(취소) · 제목 · 오른쪽 [확인](적용).
 *   글은 3줄까지(빈 글 = "(빈 줄)") · 사진은 140×175 · 오른쪽 ≡ 를 잡고 끌면 다른 줄이 비켜 주고 줄을 넘을 때마다 진동.
 *   시스템 뒤로 = 취소.
 */
@Composable
fun BlockReorderScreen(blocks: List<ContentBlock>, onConfirm: (List<ContentBlock>) -> Unit, onCancel: () -> Unit) {
    val items = remember { mutableStateListOf<ContentBlock>().apply { addAll(blocks) } }
    val list = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val drag = remember(list, scope) {
        ReorderDrag(list, scope, onMove = { from, to -> items.add(to, items.removeAt(from)) }, onCross = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) })
    }
    val edge = with(LocalDensity.current) { 64.dp.toPx() }
    val step = with(LocalDensity.current) { 8.dp.toPx() }
    // 끄는 동안 위 · 아래 끝에 닿으면 저절로 굴린다.
    LaunchedEffect(drag.key) {
        if (drag.key == null) return@LaunchedEffect
        while (drag.key != null) {
            withFrameNanos { }
            val v = drag.edgeSpeed(edge, step)
            if (v != 0f) { list.scrollBy(v); drag.afterScroll() }
        }
    }
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(Color.White).systemBarsPadding().semantics { testTagsAsResourceId = true }.testTag("blocks.reorder")) {
            Box(Modifier.fillMaxWidth().height(52.dp)) {
                val back = stringResource(R.string.block_back)
                Box(
                    Modifier.align(Alignment.CenterStart).padding(start = 4.dp).size(44.dp).aiClick(onClick = onCancel)
                        .semantics { contentDescription = back }.testTag("blocks.reorder.back"),
                    Alignment.Center,
                ) { Icon(painterResource(R.drawable.icon_navigation), null, tint = AiInk.head, modifier = Modifier.size(24.dp)) }
                Text(stringResource(R.string.block_reorder), style = aiText(17, FontWeight.SemiBold), color = AiInk.head, modifier = Modifier.align(Alignment.Center))
                Text(
                    stringResource(R.string.block_confirm), style = aiText(16, FontWeight.SemiBold), color = AiInk.or500,
                    modifier = Modifier.align(Alignment.CenterEnd).aiClick { onConfirm(items.toList()) }
                        .padding(horizontal = 16.dp, vertical = 12.dp).testTag("blocks.reorder.ok"),
                )
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(AiInk.line))
            LazyColumn(Modifier.fillMaxWidth().weight(1f).testTag("blocks.reorder.list"), state = list, contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 6.dp)) {
                itemsIndexed(items, key = { _, b -> b.id }) { i, b ->
                    val dragging = drag.key == b.id
                    val rowMod = if (dragging) {
                        Modifier.zIndex(1f).graphicsLayer { translationY = drag.displacement(); scaleX = 1.02f; scaleY = 1.02f }
                            .shadow(10.dp, RoundedCornerShape(10.dp)).background(Color.White, RoundedCornerShape(10.dp))
                    } else Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = tween(200))
                    ReorderRow(b, i, rowMod, handle = Modifier.pointerInput(b.id) {
                        detectDragGestures(
                            onDragStart = { drag.start(b.id); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) },
                            onDrag = { change, amount -> change.consume(); drag.by(amount.y) },
                            onDragEnd = { drag.end() },
                            onDragCancel = { drag.end() },
                        )
                    })
                }
            }
        }
    }
}

@Composable
private fun ReorderRow(b: ContentBlock, index: Int, modifier: Modifier, handle: Modifier) {
    Row(
        modifier.fillMaxWidth().background(Color.White).padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp).testTag("blocks.reorder.row.$index"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (b) {
            is ContentBlock.Text -> {
                val t = b.value.trim()
                Text(
                    t.ifEmpty { stringResource(R.string.block_empty_line) }, style = aiText(15, line = 1.5f),
                    color = if (t.isEmpty()) AiInk.off else AiInk.body, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(vertical = 6.dp).testTag("blocks.reorder.text"),
                )
            }
            is ContentBlock.Image -> {
                BlockImage(b.source, Modifier.size(width = 140.dp, height = 175.dp).clip(RoundedCornerShape(8.dp)).testTag("blocks.reorder.thumb"))
                Spacer(Modifier.weight(1f))
            }
        }
        val label = stringResource(R.string.block_drag_handle)
        Box(handle.size(44.dp).semantics { contentDescription = label }.testTag("blocks.reorder.handle.$index"), Alignment.Center) {
            Icon(painterResource(R.drawable.ic_web_menu), null, tint = AiInk.hint, modifier = Modifier.size(24.dp))
        }
    }
}

/**
 * LazyColumn 끌어서 순서 바꾸기 — 끄는 줄 가운데가 이웃 줄 가운데를 넘으면 자리를 바꾼다(높이가 다른 글 · 사진 줄도 떨림 없음).
 */
@Stable
internal class ReorderDrag(private val list: LazyListState, private val scope: kotlinx.coroutines.CoroutineScope, private val onMove: (Int, Int) -> Unit, private val onCross: () -> Unit) {
    var key by mutableStateOf<Any?>(null)
        private set
    private var initialOffset = 0
    private var delta by mutableFloatStateOf(0f)

    private fun current() = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }

    fun start(k: Any) {
        val info = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == k } ?: return
        key = k
        initialOffset = info.offset
        delta = 0f
    }

    /** 끄는 줄의 보이는 이동(지금 놓인 자리 기준). */
    fun displacement(): Float = current()?.let { initialOffset + delta - it.offset } ?: 0f

    fun by(dy: Float) {
        delta += dy
        check()
    }

    fun afterScroll() = check()

    private fun check() {
        val cur = current() ?: return
        val top = initialOffset + delta
        val middle = top + cur.size / 2f
        val visible = list.layoutInfo.visibleItemsInfo
        val next = visible.firstOrNull { it.index == cur.index + 1 }
        val prev = visible.firstOrNull { it.index == cur.index - 1 }
        val target = when {
            next != null && middle > next.offset + next.size / 2f -> next
            prev != null && middle < prev.offset + prev.size / 2f -> prev
            else -> null
        } ?: return
        // 첫 줄과 바꿀 때 목록이 같이 밀리지 않게 자리를 붙잡는다.
        val first = list.firstVisibleItemIndex
        val firstOff = list.firstVisibleItemScrollOffset
        onMove(cur.index, target.index)
        onCross()
        if (cur.index == first || target.index == first) {
            scope.launch { list.scrollToItem(first, firstOff) }
        }
    }

    fun edgeSpeed(edge: Float, step: Float): Float {
        val cur = current() ?: return 0f
        val top = initialOffset + delta
        val bottom = top + cur.size
        val info = list.layoutInfo
        return when {
            delta < 0f && top < info.viewportStartOffset + edge && list.canScrollBackward -> -step
            delta > 0f && bottom > info.viewportEndOffset - edge && list.canScrollForward -> step
            else -> 0f
        }
    }

    fun end() {
        key = null
        delta = 0f
    }
}
