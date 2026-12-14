package com.muyeon.app.ui.chat.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.ui.chat.rememberChatOverlayInset
import com.muyeon.app.ui.common.MuyeonColors

/**
 * ★ 2026-12-14 디버그 전용 — 채팅방 목록 + 입력창 위 판(AI 추천 칩) 재현. ChatRoomScreen 과 같은 [rememberChatOverlayInset] 를 쓴다.
 *   adb shell am start -S -n com.muyeon.app/.ui.chat.debug.ChatOverlayDebugActivity
 *   위 [AI 추천 칩 켜기/끄기] 로 판을 붙였다 뗀다. 마지막 말풍선은 "마지막 메시지".
 */
class ChatOverlayDebugActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val listState = rememberLazyListState()
            val inset = rememberChatOverlayInset(listState)
            var chips by rememberSaveable { mutableStateOf(false) }
            val msgs = (1..30).map { if (it == 30) "마지막 메시지" else "메시지 $it" }
            LaunchedEffect(Unit) { listState.scrollToItem(msgs.size - 1) }
            Column(Modifier.fillMaxSize().background(Color.White).systemBarsPadding()) {
                Text(
                    if (chips) "AI 추천 칩 끄기" else "AI 추천 칩 켜기",
                    modifier = Modifier.fillMaxWidth().clickable { chips = !chips }.padding(16.dp).testTag("toggle"),
                )
                Box(Modifier.weight(1f).fillMaxWidth().background(Color(0xFFF7F7F8))) {
                    LazyColumn(
                        state = listState, modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 12.dp, end = 12.dp, top = 12.dp,
                            bottom = 12.dp + with(LocalDensity.current) { inset.heightPx.toDp() },
                        ),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(msgs) { m ->
                            Text(
                                m, fontSize = 15.sp,
                                modifier = Modifier.widthIn(max = 260.dp).clip(RoundedCornerShape(14.dp)).background(Color.White)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }
                    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged { inset.onOverlaySize(it.height) }) {
                        if (chips) {
                            Row(
                                Modifier.fillMaxWidth().background(Color(0xFFF7F7F8).copy(alpha = 0.94f))
                                    .horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("AI 추천", fontSize = 12.sp, color = MuyeonColors.textSub)
                                listOf("네, 가능해요", "시간 알려 주세요", "감사합니다").forEach {
                                    Text(
                                        it, fontSize = 13.sp, maxLines = 1,
                                        modifier = Modifier.clip(RoundedCornerShape(50)).border(1.dp, MuyeonColors.border, RoundedCornerShape(50))
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(56.dp).background(Color.White).padding(16.dp)) { Text("입력창 자리", color = MuyeonColors.textSub) }
            }
        }
    }
}
