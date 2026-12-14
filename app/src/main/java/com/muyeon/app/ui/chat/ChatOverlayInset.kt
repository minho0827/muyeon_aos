package com.muyeon.app.ui.chat

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * ★ 2026-12-14 입력창 위 판(AI 추천 칩 · 빠른 답변 칩 · 설문 안내 · 사진 보내는 중) 높이 → 채팅 목록 아래 여백.
 *   판은 목록 위에 떠 있어서(목록 높이는 그대로) 여백이 없으면 마지막 말풍선을 가린다(iOS 운영에서 나온 버그와 같다).
 *   판 높이가 바뀌기 직전에 맨 아래를 보고 있었으면, 새 여백이 적용된 뒤 맨 아래로 다시 맞춘다. 지연·타이머 없음.
 */
@Stable
class ChatOverlayInset internal constructor(private val listState: LazyListState) {
    /** 판 높이(px) — 목록 contentPadding bottom 에 더한다. */
    var heightPx by mutableIntStateOf(0)
        private set

    /** 높이가 바뀔 때 맨 아래를 보고 있었나 — 다음 [settle] 에서 한 번 쓰고 지운다. */
    private var stickToBottom = false

    /** 판의 onSizeChanged 에서 부른다. 이 시점의 목록 배치는 아직 예전 여백 기준이라 '맨 아래였나'를 바르게 잰다. */
    fun onOverlaySize(height: Int) {
        if (height == heightPx) return
        stickToBottom = !listState.canScrollForward
        heightPx = height
    }

    internal suspend fun settle() {
        if (!stickToBottom) return
        stickToBottom = false
        val total = listState.layoutInfo.totalItemsCount
        if (total == 0) return
        listState.scrollToItem(total - 1)
        // 마지막 항목이 화면보다 길어도 끝(여백 포함)까지. scrollBy 는 끝에서 멈춘다.
        listState.scrollBy(Float.MAX_VALUE / 2)
    }
}

@Composable
fun rememberChatOverlayInset(listState: LazyListState): ChatOverlayInset {
    val inset = remember(listState) { ChatOverlayInset(listState) }
    LaunchedEffect(inset, inset.heightPx) { inset.settle() }
    return inset
}
