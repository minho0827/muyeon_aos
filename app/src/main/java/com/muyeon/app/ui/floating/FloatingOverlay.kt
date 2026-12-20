package com.muyeon.app.ui.floating

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.chat.socket.ChatEvent
import com.muyeon.app.chat.socket.ChatEventBus
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 완료 상태 초록 — iOS Color(red:0.16, green:0.73, blue:0.42). */
internal val VERIFY_GREEN = Color(0xFF29BA6B)

/**
 * 웹뷰 위에 고정되는 네이티브 플로팅 — iOS `FloatingOverlay.swift` 1:1.
 *  - 채팅 플로팅 버튼(우하단, 안읽음 뱃지) → 네이티브 채팅 리스트.
 *  - 인증 상태 책갈피(오른쪽 벽, 상단 30%): 심사중(주황·시계) → 토스트,
 *    완료(초록·체크) → 완료 화면.
 *  로그인·가입 등 인증 화면에서는 둘 다 숨긴다.
 *
 * ⚠️ 웹 라우트와 무관하게 살아 있어야 하므로 웹뷰 위 ComposeView 에 붙인다.
 */
@Composable
fun FloatingOverlay(
    api: FloatingApi,
    onOpenChatList: () -> Unit,
    /** 완료 화면 '시작하기' → 웹에 __onRoleApproved(role) 통지. */
    onRoleApproved: (String) -> Unit,
) {
    var role by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("NONE") }
    var acknowledged by remember { mutableStateOf(false) }
    var unread by remember { mutableIntStateOf(0) }
    LaunchedEffect(unread) { FloatingState.updateChatUnread(unread) }
    var toast by remember { mutableStateOf<String?>(null) }
    var showComplete by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun refresh() {
        if (!api.isLoggedIn) {
            // 로그아웃 상태면 뱃지·책갈피 즉시 리셋(옛 계정 잔상 방지).
            role = null; status = "NONE"; unread = 0
            ResumeFloatingStore.update(null)
            return
        }
        api.verificationStatus()?.let {
            role = it.role
            status = it.status
            acknowledged = it.acknowledged
            // ★ 2026-11-23 '학원 인증 마무리하기' 플로팅도 같은 응답을 쓴다(따로 한 번 더 묻지 않는다).
            ResumeFloatingStore.update(it)
        }
        unread = api.unreadCount()
    }

    /** 안읽음 수만 — 채팅 이벤트에는 인증 상태를 다시 물을 이유가 없다. */
    suspend fun refreshUnread() {
        if (!api.isLoggedIn) { unread = 0; return }
        unread = api.unreadCount()
    }

    // ★ 60초 폴링은 없앴다(타이머 금지). 대신 명시적 신호로만 다시 읽는다 —
    //   ① 최초 표시 ② WebViewActivity.onResume(네이티브 화면·다른 앱에서 복귀)
    //   ③ 자식 화면 결과에 CHAT_ROOMS·NOTIFICATIONS ④ 아래 소켓 이벤트(서버 알림 = 인증 승인 포함).
    //   전부 FloatingState.requestRefresh() → 아래 refreshTick 효과로 합류한다.
    // 소켓 이벤트 즉시 반영 — iOS FloatingSocketManager.onEvent 대응.
    //  ⚠️ 모든 이벤트에 반응하면 안 된다. 종전엔 상대가 **타이핑할 때마다**
    //    verificationStatus + unreadCount 를 호출해, 한 문장 입력에 수십 번씩 왕복했다.
    //    안읽음 수를 바꿀 수 있는 이벤트만 골라 받는다.
    //  안읽음 재조회는 800ms 묶음 — 첫 신호 후 800ms 동안 온 신호는 한 번으로 합친다.
    //  (종전엔 신호마다 GET /chat/unread-count 를 불러, 대화가 몰리면 초당 수십 번 호출됐다.)
    //  조회가 시작되면 묶음이 닫히므로 조회 중 온 신호는 다음 묶음으로 넘어가 유실되지 않는다.
    LaunchedEffect(Unit) {
        var unreadJob: kotlinx.coroutines.Job? = null
        fun scheduleUnread() {
            if (unreadJob != null) return
            unreadJob = launch {
                delay(UNREAD_REFRESH_DEBOUNCE_MS)
                unreadJob = null
                refreshUnread()
            }
        }
        ChatEventBus.events.collect { e ->
            when (e) {
                // 끊긴 동안의 이벤트는 유실됐다 — 서버 기준으로 다시 맞춘다.
                is ChatEvent.Reconnected,
                // 인증 승인 등 서버 알림은 책갈피(role/status)까지 바뀔 수 있어 전체 갱신.
                is ChatEvent.ServerNotification -> FloatingState.requestRefresh()

                is ChatEvent.NewMessage,
                is ChatEvent.MessagesRead,
                is ChatEvent.RoomUpdated,
                is ChatEvent.ChatRoomAdded,
                // ★ 2026-12-07 받은 메시지 요청이 오거나 줄었다(새 요청·수락·삭제) — 서버가 요청도 채팅 점 숫자(count)에 센다.
                is ChatEvent.ChatRequest -> scheduleUnread()

                // 타이핑·반응·메시지 수정/삭제는 안읽음 수와 무관.
                else -> Unit
            }
        }
    }
    // 재조회 신호 합류점 — 최초 1회 + requestRefresh() 마다(복귀·결과·소켓·로그인 변경).
    LaunchedEffect(FloatingState.refreshTick) { refresh() }

    LaunchedEffect(toast) { if (toast != null) { delay(2000); toast = null } }

    val approved = status == "APPROVED"
    val showBookmark = api.isLoggedIn && role != null &&
        (status == "PENDING" || (approved && !acknowledged))

    Box(Modifier.fillMaxSize()) {
        // 인증 책갈피 — 오른쪽 벽, 상단 30%
        if (showBookmark && !FloatingState.floatingHidden && !FloatingState.isAuthRoute) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = maxHeight * 0.30f - 32.dp)
                        .size(52.dp, 64.dp)
                        .shadow(
                            4.dp,
                            RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp),
                            spotColor = Color.Black.copy(alpha = 0.15f),
                        )
                        .clip(RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp))
                        .background(if (approved) VERIFY_GREEN else MuyeonColors.primary)
                        .clickable {
                            if (approved) showComplete = true else toast = "지금 심사 중이에요"
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            if (approved) Icons.Filled.Verified else Icons.Filled.Schedule, null,
                            tint = Color.White, modifier = Modifier.size(18.dp),
                        )
                        Text(
                            if (approved) "완료" else "심사중",
                            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp,
                            lineHeight = 12.sp, color = Color.White,
                        )
                    }
                }
            }
        }

        // ★ 2026-11-23 학원 인증 이어하기 플로팅 — 오른쪽 위. 심사중이면 위 책갈피만 뜬다(둘이 같이 뜨지 않는다).
        ResumeVerificationFloating(api, selfRefresh = false)

        // 채팅 플로팅 — 최상위 탭에서만. 스크롤 다운/웹 모달 시 밀어서 숨김.
        if (api.isLoggedIn && FloatingState.isChatFloatRoute) {
            val hide = FloatingState.hideChatFloat || FloatingState.floatingHidden
            val offset by animateFloatAsState(if (hide) 90f else 0f, tween(220), label = "chatFloat")
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    // ★ 2026-11-07 앱 탭 셸은 화면 끝까지 그린다 — 내비게이션 바만큼 더 띄운다(웹뷰 창은 0).
                    .navigationBarsPadding()
                    .padding(end = 16.dp, bottom = 216.dp)
                    .absoluteOffset(x = offset.dp)
                    .fadeAlpha(if (hide) 0f else 1f),
            ) {
                Box(
                    Modifier.size(48.dp)
                        .shadow(6.dp, CircleShape, spotColor = Color.Black.copy(alpha = 0.2f))
                        .clip(CircleShape).background(MuyeonColors.primary)
                        .clickable(enabled = !hide) { onOpenChatList() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Forum, "채팅", tint = Color.White, modifier = Modifier.size(18.dp))
                }
                if (unread > 0) {
                    Text(
                        if (unread > 99) "99+" else "$unread",
                        fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp,
                        lineHeight = 13.sp, color = Color.White, textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.TopEnd)
                            .absoluteOffset(x = 7.dp, y = (-6).dp)
                            .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                            .clip(RoundedCornerShape(50)).background(Color.Red)
                            .border(1.5.dp, Color.White, RoundedCornerShape(50))
                            .padding(horizontal = 5.dp)
                            .wrapContentHeight(Alignment.CenterVertically),
                    )
                }
            }
        }

        // 토스트 — 하단 중앙
        toast?.let {
            Text(
                it,
                fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp,
                lineHeight = 17.sp, color = Color.White,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 90.dp)
                    .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.8f))
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            )
        }
    }

    if (showComplete) {
        val r = role.orEmpty()
        androidx.compose.ui.window.Dialog(
            onDismissRequest = {
                showComplete = false
                if (r.isNotEmpty()) {
                    acknowledged = true
                    scope.launch { api.acknowledgeVerification(r) }
                }
            },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
            VerificationCompleteScreen(role = r) {
                showComplete = false
                if (r.isNotEmpty()) {
                    acknowledged = true
                    scope.launch { api.acknowledgeVerification(r) }
                }
                // 웹뷰를 해당 유형 화면으로 전환(iOS notifyWebRoleApproved).
                scope.launch { onRoleApproved(r) }
            }
        }
    }
}

/** 채팅 신호로 안읽음 수를 다시 읽을 때의 묶음 간격. */
private const val UNREAD_REFRESH_DEBOUNCE_MS = 800L
