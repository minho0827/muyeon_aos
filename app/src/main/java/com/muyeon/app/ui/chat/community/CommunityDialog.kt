package com.muyeon.app.ui.chat.community

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind
import com.muyeon.app.ui.common.MuyeonList

/**
 * ★ 2026-12-04 커뮤니티 확인 팝업(가로 2버튼) — 카톡 오픈채팅 녹화 분석(docs/community-chat-ux-spec 2-9).
 *  공용 [com.muyeon.app.ui.common.MuyeonDialog](세로 버튼)는 다른 화면이 그대로 쓴다 — 이 변형은 커뮤니티에서만.
 *  글쓰기 나가기 팝업(WriteExitDialog — 나가기/삭제하고 나가기/취소)은 사용자 규칙이라 여기로 옮기지 않는다.
 *
 *   카드  흰 배경 / 모서리 22 / 최대 폭 310
 *   제목  17sp Bold 왼쪽 / 본문 15sp 왼쪽
 *   버튼  같은 폭 가로 1~2개(높이 44, 간격 8, 알약). 순서 = 넘긴 순서([취소][확인])
 *         주요 = 주황 채움 / 위험 = 회색 바탕 빨간 글씨 / 취소 = 주요 버튼이 없으면 주황 채움(안전한 쪽 강조), 있으면 회색
 *   등장  1.05→1 + 페이드 0.15초 / 닫힘 페이드 0.25초 — 버튼 동작은 닫힘이 끝난 뒤 onDismiss → onClick 순서(공용 팝업과 같은 순서).
 */
@Composable
fun CommunityConfirmDialog(
    title: String,
    message: String? = null,
    actions: List<MuyeonDialogAction>,
    onDismiss: () -> Unit,
) {
    val visible = remember { MutableTransitionState(false) }
    // 닫힘이 끝나면 부를 동작(바깥·뒤로 = 동작 없음).
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible.targetState = true }
    val close: (() -> Unit) -> Unit = { action ->
        if (!closing) {
            closing = true
            pending = action
            visible.targetState = false
        }
    }
    LaunchedEffect(visible.currentState, visible.isIdle, closing) {
        if (closing && visible.isIdle && !visible.currentState) {
            val a = pending
            onDismiss()
            a?.invoke()
        }
    }
    val hasPrimary = actions.any { it.kind == MuyeonDialogKind.PRIMARY }

    Dialog(
        onDismissRequest = { close {} },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        AnimatedVisibility(
            visibleState = visible,
            enter = fadeIn(tween(150)) + scaleIn(tween(150), initialScale = 1.05f),
            exit = fadeOut(tween(250)),
        ) {
            Column(
                Modifier.padding(horizontal = 24.dp).widthIn(max = 310.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp)).background(Color.White)
                    .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 16.dp)
                    .testTag("community.dialog"),
            ) {
                Text(title, fontFamily = customFontFamily, color = MuyeonColors.textHead, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Start)
                if (!message.isNullOrEmpty()) {
                    Text(
                        message, fontFamily = customFontFamily, color = MuyeonColors.textSub, fontSize = 15.sp, lineHeight = 21.sp,
                        textAlign = TextAlign.Start, modifier = Modifier.padding(top = 8.dp),
                    )
                }
                Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    actions.forEach { a ->
                        val filled = a.kind == MuyeonDialogKind.PRIMARY || (a.kind == MuyeonDialogKind.CANCEL && !hasPrimary)
                        Box(
                            Modifier.weight(1f).height(44.dp).clip(CircleShape)
                                .background(if (filled) MuyeonColors.primary else MuyeonList.ink100)
                                .clickable { close(a.onClick) }
                                .testTag("dialog.${a.title}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                a.title, fontFamily = customFontFamily, fontSize = 15.sp, maxLines = 1,
                                fontWeight = if (filled) FontWeight.Bold else FontWeight.SemiBold,
                                color = when {
                                    filled -> Color.White
                                    a.kind == MuyeonDialogKind.DESTRUCTIVE -> Color(0xFFFF3B30)
                                    else -> MuyeonColors.textSub
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
