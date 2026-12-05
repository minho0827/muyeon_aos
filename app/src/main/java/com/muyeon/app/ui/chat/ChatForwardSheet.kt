package com.muyeon.app.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import kotlinx.coroutines.launch

/** 전달 고르기 규칙 — 순수 함수(단위 시험). */
object ChatForwardRules {
    const val MAX = 5

    /** 누르면 넣거나 빼기 — 이미 5곳이면 더 넣지 않는다(false). */
    fun toggle(selected: List<Int>, roomId: Int): Pair<List<Int>, Boolean> = when {
        roomId in selected -> (selected - roomId) to true
        selected.size >= MAX -> selected to false
        else -> (selected + roomId) to true
    }

    /** 검색 — 이름 포함(대소문자 무시). 지금 방·잠긴 방은 뺀다. */
    fun filter(rooms: List<ChatRoomSummary>, query: String, currentRoomId: Int): List<ChatRoomSummary> =
        rooms.filter { it.roomId != currentRoomId && !it.locked }
            .filter { query.isBlank() || it.displayTitle.contains(query.trim(), ignoreCase = true) }
}

/**
 * ★ 2026-12-05 전달(ChatForwardSheet) — 최근 방 목록 · 검색 · 여러 곳(최대 5) 고르기 → POST /chat/messages/:id/forward.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatForwardSheet(
    api: ChatApi,
    messageId: Int,
    currentRoomId: Int,
    onDone: (Int) -> Unit,
    onFailed: () -> Unit,
    onDismiss: () -> Unit,
) {
    var rooms by remember { mutableStateOf<List<ChatRoomSummary>?>(null) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(listOf<Int>()) }
    var sending by remember { mutableStateOf(false) }
    var maxNotice by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { rooms = api.getRooms().getOrDefault(emptyList()).sortedByDescending { it.lastMessageAt ?: "" } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true),
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        containerColor = MuyeonColors.surface,
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().testTag("chatForwardSheet")) {
            Text(
                stringResource(R.string.shopdm_forward_title), fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                color = MuyeonColors.textHead, modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 10.dp),
            )
            val hint = stringResource(R.string.shopdm_forward_search)
            BasicTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                textStyle = TextStyle(fontFamily = customFontFamily, fontSize = 15.sp, color = MuyeonColors.textHead),
                cursorBrush = SolidColor(MuyeonColors.primary),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                decorationBox = { inner ->
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MuyeonColors.groupedBg).padding(horizontal = 14.dp, vertical = 10.dp)) {
                        if (query.isEmpty()) Text(hint, fontFamily = customFontFamily, fontSize = 15.sp, color = MuyeonColors.secondary)
                        inner()
                    }
                },
            )
            // 안내 줄 — 자리는 늘 잡아 둔다.
            Text(
                if (maxNotice) stringResource(R.string.shopdm_forward_max, ChatForwardRules.MAX) else " ",
                fontFamily = customFontFamily, fontSize = 12.sp, color = MuyeonColors.danger,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            val list = rooms
            Box(Modifier.fillMaxWidth().heightIn(min = 200.dp, max = 420.dp)) {
                when {
                    list == null -> CircularProgressIndicator(Modifier.align(Alignment.Center).size(24.dp), color = MuyeonColors.primary, strokeWidth = 2.dp)
                    else -> {
                        val shown = ChatForwardRules.filter(list, query, currentRoomId)
                        if (shown.isEmpty()) {
                            Text(stringResource(R.string.shopdm_forward_empty), fontFamily = customFontFamily, fontSize = 14.sp, color = MuyeonColors.secondary, modifier = Modifier.align(Alignment.Center))
                        } else {
                            LazyColumn(Modifier.fillMaxWidth()) {
                                items(shown, key = { it.roomId }) { r ->
                                    val on = r.roomId in selected
                                    Row(
                                        Modifier.fillMaxWidth().clickable(enabled = !sending) {
                                            val (next, ok) = ChatForwardRules.toggle(selected, r.roomId)
                                            selected = next
                                            maxNotice = !ok
                                        }.padding(horizontal = 16.dp, vertical = 8.dp).semantics { this.selected = on },
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        ChatPartyAvatar(r.displayImage, r.displayTitle, 44.dp, isBrand = r.counterpartBrand != null)
                                        Spacer(Modifier.width(12.dp))
                                        Text(r.displayTitle, fontFamily = customFontFamily, fontSize = 15.sp, color = MuyeonColors.textHead, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                        Box(
                                            Modifier.size(24.dp).clip(CircleShape)
                                                .then(if (on) Modifier.background(MuyeonColors.primary) else Modifier.border(1.5.dp, MuyeonColors.chevron, CircleShape)),
                                            contentAlignment = Alignment.Center,
                                        ) { if (on) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            val enabled = selected.isNotEmpty() && !sending
            Box(
                Modifier.fillMaxWidth().padding(16.dp).height(48.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (enabled) MuyeonColors.primary else MuyeonColors.placeholder)
                    .clickable(enabled = enabled) {
                        sending = true
                        scope.launch {
                            api.forwardMessage(messageId, selected)
                                .onSuccess { onDone(it.forwarded.size.takeIf { n -> n > 0 } ?: selected.size) }
                                .onFailure { sending = false; onFailed() }
                        }
                    }
                    .testTag("chatForwardSheet.send"),
                contentAlignment = Alignment.Center,
            ) {
                if (sending) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                else Text(if (selected.isEmpty()) stringResource(R.string.shopdm_forward_send) else stringResource(R.string.shopdm_forward_send_count, selected.size), fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Color.White)
            }
        }
    }
}
