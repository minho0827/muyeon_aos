package com.muyeon.app.chat.socket

import com.muyeon.app.util.optTextOrNull

import android.content.Context
import android.util.Log
import com.muyeon.app.BuildConfig
import com.muyeon.app.ui.chat.ChatMessage
import com.muyeon.app.ui.chat.ChatRoomSummary
import com.muyeon.app.ui.chat.ChatRoomUpdate
import io.socket.client.AckWithTimeout
import com.muyeon.app.utils.TokenManager
import io.socket.client.IO
import io.socket.client.Socket
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.OkHttpClient
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * 채팅 소켓 — PaceERA `chat/socket/SocketIOManager.kt` 구조를 무용연 계약에 맞춰 이식.
 *
 *  **구조는 PaceERA, 이벤트는 muyeon-backend `chat.gateway.ts`.**
 *   iOS(Muyeon)는 방용/목록용 SocketManager 를 각각 따로 연결하지만, Android 는 PaceERA 처럼
 *   앱 전체 단일 소켓 + room join ref-count 로 간다. 서버는 접속 시 자동으로 `user:{id}` 에
 *   join 시키므로 방에 join 하지 않아도 목록 갱신(chat-room-added/room-updated)은 받는다.
 *
 *  PaceERA 에서 가져온 함정 회피 3가지(모두 실기기 사고 이력):
 *   1. **인터셉터 없는 bare OkHttp** — 앱 공용 OkHttp 를 재사용하면 연결성 인터셉터가 재연결마다
 *      예외를 던져 'xhr poll error' 를 유발한다. 소켓은 자체 reconnection 으로 연결성을 관리한다.
 *      기본 readTimeout(10s)도 서버 pingInterval(25s)보다 짧아 idle long-poll 이 timeout 되므로
 *      readTimeout=0(무제한, ping/pong 으로 liveness 판단).
 *   2. **새 소켓 만들기 전 기존 소켓 off()+disconnect()** — forceNew 라 정리하지 않으면 이전 Manager
 *      가 누수돼 무한 재연결 루프가 된다.
 *   3. **room join ref-count** — Navigation Compose 가 race 로 화면(VM)을 두 번 만들면 두 번째의
 *      정리 콜백이 leave-room 을 쏴서 서버 room set 에서 빠지고 본인 메시지가 안 온다.
 *      join 마다 ref++, leave 마다 ref--, ref==0 일 때만 실제 leave emit.
 */
object ChatSocketManager {

    private const val TAG = "ChatSocket"

    /** 서버 → 클라 (chat.gateway.ts 가 emit 하는 것만). */
    private const val EV_NEW_MESSAGE = "new-message"
    private const val EV_MESSAGE_UPDATED = "message-updated"
    private const val EV_MESSAGE_DELETED = "message-deleted"
    private const val EV_MESSAGES_READ = "messages-read"
    private const val EV_MESSAGE_REACTION = "message-reaction"
    private const val EV_USER_TYPING = "user-typing"
    private const val EV_ROOM_UPDATED = "room-updated"
    private const val EV_CHAT_ROOM_ADDED = "chat-room-added"
    private const val EV_CHAT_ROOM_REMOVED = "chat-room-removed"
    private const val EV_ROOM_REFRESH = "room-refresh"

    // ★ 2026-12-04 무용 커뮤니티 오픈채팅(community-chat.service · chat.gateway · chat-fanout).
    private const val EV_ROOM_NOTICE = "room-notice"
    private const val EV_COMMUNITY_MEMBERS_CHANGED = "community-members-changed"
    private const val EV_COMMUNITY_ROOM_INFO = "community-room-info"
    private const val EV_COMMUNITY_ROOM_REMOVED = "community-room-removed"
    private const val EV_COMMUNITY_ROOM_UPDATED = "community-room-updated"
    // ★ 2026-12-05 커뮤니티 읽음 숫자 · 투표 집계.
    private const val EV_COMMUNITY_READ = "community-read"
    private const val EV_POLL_UPDATED = "poll-updated"

    /** 클라 → 서버 (@SubscribeMessage). */
    /** 한 번이라도 연결된 적이 있는지 — 최초 연결과 재연결을 구분한다. */
    @Volatile
    private var everConnected = false

    private const val CHAT_NAMESPACE = "/chat"
    private const val EV_JOIN_ROOM = "join-room"
    private const val EV_LEAVE_ROOM = "leave-room"
    private const val EV_SEND_MESSAGE = "send-message"
    private const val EV_MARK_READ = "mark-read"
    private const val EV_TYPING = "typing"
    private const val EV_EDIT_MESSAGE = "edit-message"
    private const val EV_DELETE_MESSAGE = "delete-message"

    /** 함정 1 — 인터셉터 없는 bare 클라이언트. */
    private val socketOkHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var socket: Socket? = null

    /**
     * 백그라운드 pause/resume 용 "연결 의도" 플래그.
     *  connect() 에서 true, 명시적 disconnect()(로그아웃 등)에서 false.
     *  [pauseForBackground] 는 소켓만 끊고 이 플래그는 보존한다.
     */
    @Volatile
    private var desired = false

    @Volatile
    private var token: String? = null

    /** 이 소켓이 force-logout 이벤트를 받았는지 — 받았으면 뒤따르는 서버 끊김에서 세션 확인을 또 하지 않는다. */
    @Volatile
    private var forceLogoutEventSeen = false

    /** 함정 3 — room:{id} → 활성 화면 refcount. */
    private val roomJoinRefs = ConcurrentHashMap<Int, Int>()

    /**
     * ★ 2026-12-04 지금 화면이 들어가 있는 커뮤니티 방 — 이 방의 new-message 등은 [ChatEvent.CommunityMessageEvent] 로 흘린다
     *  (보낸 사람 모양이 달라 1:1 ChatMessage 로 읽히지 않는다). join-room 도 ack 를 받아 비회원 거절을 알린다.
     */
    private val communityRoomIds: MutableSet<Int> = ConcurrentHashMap.newKeySet()

    // ============================================================
    // 연결 / 해제
    // ============================================================

    @Synchronized
    fun connect(context: Context) {
        val t = TokenManager.getAccessToken(context)?.takeIf { it.isNotBlank() }
        if (t == null) {
            Log.w(TAG, "connect skip — no token")
            return
        }
        token = t
        if (socket?.connected() == true) return

        // 함정 2 — 기존 소켓 정리 후 생성. roomJoinRefs 는 유지(재연결 시 재join).
        socket?.also { it.off(); it.disconnect() }
        socket = null
        desired = true
        forceLogoutEventSeen = false

        // 네임스페이스는 URI 경로로 정해진다. 서버 게이트웨이는 /chat 이므로 경로를 붙여야 한다.
        //  경로가 없으면 기본 네임스페이스(/)에 연결되어 연결은 성공하지만 채팅 이벤트를 아무도 처리하지 않는다.
        val s = IO.socket(URI.create(BuildConfig.API_BASE_URL.trimEnd('/') + CHAT_NAMESPACE), buildOptions(t))
        socket = s

        s.on(Socket.EVENT_CONNECT) {
            val active = roomJoinRefs.entries.filter { it.value > 0 }.map { it.key }
            Log.i(TAG, "/chat connected — re-joining ${active.size} room(s)")
            // 재연결 시 자동 재진입 — ref>0 인 방만.
            active.forEach { emitJoinRoom(it) }
            // 첫 연결이 아니라면(네트워크 복구·백그라운드 복귀) 끊긴 동안의 이벤트가 유실됐다.
            //  화면들이 서버 기준으로 다시 맞추도록 알린다. 최초 연결은 화면이 알아서 로드한다.
            if (everConnected) ChatEventBus.emit(ChatEvent.Reconnected)
            everConnected = true
        }
        val ctxApp = context.applicationContext
        s.on(Socket.EVENT_DISCONNECT) { args ->
            val reason = args.firstOrNull()?.toString()
            Log.i(TAG, "/chat disconnected reason=$reason")
            // ★ 2026-11-04 서버가 끊음 — 옛 토큰(다른 기기 로그인·정지)이면 서버는 말없이 끊기만 한다(handleConnection).
            //  자동 재연결도 없으니 세션을 한 번 확인한다. force-logout 이벤트로 끊긴 경우는 그 처리(1.5초 확인)에 맡긴다.
            if (reason == "io server disconnect" && desired && !forceLogoutEventSeen) ForceLogout.verifySession(ctxApp)
        }
        s.on(Socket.EVENT_CONNECT_ERROR) { args ->
            Log.w(TAG, "/chat connect_error — ${describeError(args)}")
            if (desired) ForceLogout.verifySession(ctxApp)
        }

        // === 서버 이벤트 8종 ===

        s.on(EV_NEW_MESSAGE) { args ->
            if (!onCommunityMessage(args, changed = false)) onMessageEvent(args) { r, m -> ChatEvent.NewMessage(r, m) }
        }
        s.on(EV_MESSAGE_UPDATED) { args ->
            if (!onCommunityMessage(args, changed = true)) onMessageEvent(args) { r, m -> ChatEvent.MessageUpdated(r, m) }
        }
        s.on(EV_MESSAGE_DELETED) { args ->
            if (!onCommunityMessage(args, changed = true)) onMessageEvent(args) { r, m -> ChatEvent.MessageDeleted(r, m) }
        }

        s.on(EV_MESSAGES_READ) { args ->
            val json = asJson(args.firstOrNull()) ?: return@on
            val roomId = json.optInt("roomId", 0).takeIf { it > 0 } ?: return@on
            val userId = json.optInt("userId", 0).takeIf { it > 0 } ?: return@on
            ChatEventBus.emit(ChatEvent.MessagesRead(roomId, userId, json.optString("readAt")))
        }
        s.on(EV_MESSAGE_REACTION) { args ->
            val json = asJson(args.firstOrNull()) ?: return@on
            val roomId = json.optInt("roomId", 0).takeIf { it > 0 } ?: return@on
            val messageId = json.optInt("messageId", 0).takeIf { it > 0 } ?: return@on
            ChatEventBus.emit(ChatEvent.MessageReaction(roomId, messageId))
        }
        s.on(EV_USER_TYPING) { args ->
            val json = asJson(args.firstOrNull()) ?: return@on
            val roomId = json.optInt("roomId", 0).takeIf { it > 0 } ?: return@on
            val userId = json.optInt("userId", 0).takeIf { it > 0 } ?: return@on
            ChatEventBus.emit(ChatEvent.Typing(roomId, userId, json.optBoolean("isTyping", false)))
        }
        s.on(EV_ROOM_UPDATED) { args ->
            val json = asJson(args.firstOrNull()) ?: return@on
            val update = ChatRoomUpdate.from(json)
            if (update.roomId <= 0) return@on
            ChatEventBus.emit(ChatEvent.RoomUpdated(update))
        }
        s.on(EV_CHAT_ROOM_ADDED) { args ->
            val json = asJson(args.firstOrNull()) ?: return@on
            // 서버가 getRoomSummary() 결과를 통째로 실어 보낸다(리스트 upsert 용).
            runCatching { ChatRoomSummary.from(json) }
                .onSuccess { ChatEventBus.emit(ChatEvent.ChatRoomAdded(it)) }
                .onFailure { Log.w(TAG, "chat-room-added 파싱 실패: ${json.toString().take(200)}") }
        }

        // 알림(인증 승인 등) — 채팅과 무관하지만 같은 /chat 네임스페이스로 온다(iOS 와 동일).
        s.on(EV_CHAT_ROOM_REMOVED) { args ->
            val json = asJson(args.firstOrNull()) ?: return@on
            ChatEventBus.emit(ChatEvent.ChatRoomRemoved(json.optInt("roomId")))
        }
        // 방 상태가 바뀜(대화 종료·일정 확정으로 번호 공개 등) — 상세·메시지를 다시 읽으라는 신호.
        s.on(EV_ROOM_REFRESH) { args ->
            val json = asJson(args.firstOrNull()) ?: return@on
            val roomId = json.optInt("roomId", 0).takeIf { it > 0 } ?: return@on
            ChatEventBus.emit(ChatEvent.RoomRefresh(roomId))
        }
        s.on("notification") { ChatEventBus.emit(ChatEvent.ServerNotification) }
        // ★ 2026-12-19 채팅 추천 칩 — 서버가 글 저장 때 받는 사람 쪽 칩을 계산해 밀어 준다.
        s.on("chat:hints") { args ->
            val json = asJson(args.firstOrNull()) ?: return@on
            val roomId = json.optInt("roomId", 0).takeIf { it > 0 } ?: return@on
            val hints = com.muyeon.app.ui.chat.chips.ChatHints.from(json.optJSONObject("hints") ?: json) ?: return@on
            ChatEventBus.emit(ChatEvent.RoomHints(roomId, hints))
        }
        // ★ 2026-12-05 메시지 요청 · 나만 삭제(STYLE_DM_BRIEF 6).
        s.on("chat-request") { args ->
            val json = asJson(args.firstOrNull()) ?: return@on
            ChatEventBus.emit(ChatEvent.ChatRequest(json.optInt("roomId", 0), json.optInt("requestCount", 0)))
        }
        s.on("message-hidden") { args ->
            val json = asJson(args.firstOrNull()) ?: return@on
            val roomId = json.optInt("roomId", 0).takeIf { it > 0 } ?: return@on
            val messageId = json.optInt("messageId", 0).takeIf { it > 0 } ?: return@on
            ChatEventBus.emit(ChatEvent.MessageHidden(roomId, messageId))
        }

        // ★ 2026-12-04 커뮤니티 오픈채팅 — 방 이벤트({roomId, ...})와 나에게만 오는 목록·퇴장 신호.
        s.on(EV_ROOM_NOTICE) { args ->
            val json = asJson(args.firstOrNull()) ?: return@on
            val roomId = json.optInt("roomId", 0).takeIf { it > 0 } ?: return@on
            val notice = json.optJSONObject("notice")?.let { com.muyeon.app.ui.chat.community.CommunityMessage.from(it) }
            ChatEventBus.emit(ChatEvent.CommunityNotice(roomId, notice))
        }
        s.on(EV_COMMUNITY_MEMBERS_CHANGED) { args ->
            val roomId = asJson(args.firstOrNull())?.optInt("roomId", 0)?.takeIf { it > 0 } ?: return@on
            ChatEventBus.emit(ChatEvent.CommunityMembersChanged(roomId))
        }
        s.on(EV_COMMUNITY_ROOM_INFO) { args ->
            val roomId = asJson(args.firstOrNull())?.optInt("roomId", 0)?.takeIf { it > 0 } ?: return@on
            ChatEventBus.emit(ChatEvent.CommunityRoomInfo(roomId))
        }
        s.on(EV_COMMUNITY_ROOM_REMOVED) { args ->
            val json = asJson(args.firstOrNull()) ?: return@on
            val roomId = json.optInt("roomId", 0).takeIf { it > 0 } ?: return@on
            ChatEventBus.emit(ChatEvent.CommunityRoomRemoved(roomId, json.optTextOrNull("reason") ?: "LEFT"))
        }
        s.on(EV_COMMUNITY_ROOM_UPDATED) { args ->
            val json = asJson(args.firstOrNull()) ?: return@on
            val update = com.muyeon.app.ui.chat.community.CommunityRoomUpdate.from(json) ?: return@on
            ChatEventBus.emit(ChatEvent.CommunityRoomUpdated(update))
        }
        s.on(EV_COMMUNITY_READ) { args ->
            val json = asJson(args.firstOrNull()) ?: return@on
            val roomId = json.optInt("roomId", 0).takeIf { it > 0 } ?: return@on
            val memberId = json.optInt("memberId", 0).takeIf { it > 0 } ?: return@on
            ChatEventBus.emit(ChatEvent.CommunityRead(roomId, memberId, json.optInt("seq", 0)))
        }
        s.on(EV_POLL_UPDATED) { args ->
            val json = asJson(args.firstOrNull()) ?: return@on
            val roomId = json.optInt("roomId", 0).takeIf { it > 0 } ?: return@on
            val poll = json.optJSONObject("poll")?.let { runCatching { com.muyeon.app.ui.chat.community.poll.CommunityPoll.from(it) }.getOrNull() } ?: return@on
            ChatEventBus.emit(ChatEvent.CommunityPollUpdated(roomId, poll))
        }
        // ★ 2026-10-30 강제 로그아웃 — 서버는 ack 를 받고 소켓을 끊는다(최대 2초). newSessionId 가 내 세션이면
        //  방금 이 기기에서 로그인하며 보낸 신호라 무시한다(iOS FloatingSocketManager·PACERA 와 같은 규칙).
        //  ⚠️ 서버는 로그인 응답 '전에' 보낸다 — 이 기기의 옛 소켓(만료 토큰)이 받으면 새 토큰이 아직 저장 전이다.
        //   1.5초 기다려 저장된 토큰으로 다시 비교하고, 토큰이 없으면(이미 로그아웃) 할 일이 없다.
        val appContext = context.applicationContext
        s.on("force-logout") { args ->
            forceLogoutEventSeen = true
            (args.lastOrNull() as? io.socket.client.Ack)?.call(true)
            val json = asJson(args.firstOrNull()) ?: JSONObject()
            val newSid = json.optString("newSessionId").takeIf { it.isNotBlank() && it != "null" }
            // ★ 2026-11-04 신호가 온 순간의 토큰 — 1.5초 뒤 토큰이 바뀌어 있으면(이 기기에서 방금 다시 로그인) 옛 세션 신호라 무시.
            //  서버의 '옛 토큰 재연결' 강제 로그아웃은 newSessionId 가 null 이라 sid 비교만으로는 못 거른다.
            val tokenAtEvent = TokenManager.getAccessToken(appContext)?.takeIf { it.isNotBlank() }
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                val current = TokenManager.getAccessToken(appContext)?.takeIf { it.isNotBlank() } ?: return@postDelayed
                if (current != tokenAtEvent) return@postDelayed
                if (newSid != null && newSid == sessionIdOf(current)) return@postDelayed
                // ★ 2026-11-04 본문 구독자에 기대지 않고 한 곳에서(토큰 정리·소켓 끊기·본문 앞으로·웹 알림).
                ForceLogout.trigger(appContext, json.optString("code").ifEmpty { ForceLogout.SESSION_REPLACED }, json.optString("message"))
            }, 1500)
        }
        // 받은 견적 도착·읽음 — AI 도우미 뱃지용(iOS FloatingSocketManager 와 같음).
        s.on("quote-received") { ChatEventBus.emit(ChatEvent.QuoteBadge) }
        s.on("quote-unread-changed") { ChatEventBus.emit(ChatEvent.QuoteBadge) }
        s.on("badges") { args ->
            val json = asJson(args.firstOrNull()) ?: return@on
            fun n(k: String) = json.optInt(k).coerceAtLeast(0)
            ChatEventBus.emit(
                ChatEvent.Badges(mapOf("notifications" to n("notifications"), "chat" to n("chat"), "quotes" to n("quotes")), n("total")),
            )
        }

        s.connect()
    }

    /** new-message / message-updated / message-deleted 는 payload 모양이 같다({roomId, message}). */
    private inline fun onMessageEvent(args: Array<Any?>, build: (Int, ChatMessage) -> ChatEvent) {
        val json = asJson(args.firstOrNull()) ?: return
        val roomId = json.optInt("roomId", 0).takeIf { it > 0 } ?: return
        val msgJson = json.optJSONObject("message") ?: return
        val msg = runCatching { ChatMessage.from(msgJson) }.getOrNull() ?: return
        ChatEventBus.emit(build(roomId, msg))
    }

    /** ★ 2026-12-04 커뮤니티 방이면 커뮤니티 이벤트로 흘리고 true(1:1 경로로 보내지 않는다). */
    private fun onCommunityMessage(args: Array<Any?>, changed: Boolean): Boolean {
        val json = asJson(args.firstOrNull()) ?: return false
        val roomId = json.optInt("roomId", 0).takeIf { it > 0 } ?: return false
        if (roomId !in communityRoomIds) return false
        val msg = json.optJSONObject("message")?.let { com.muyeon.app.ui.chat.community.CommunityMessage.from(it) } ?: return true
        ChatEventBus.emit(ChatEvent.CommunityMessageEvent(roomId, msg, changed))
        return true
    }

    /** 토큰(JWT) 본문의 세션 id(sid) — 서명 검증 없이 읽는다(내 신호인지 가리는 용도). */
    private fun sessionIdOf(jwt: String?): String? = runCatching {
        val part = jwt?.split(".")?.getOrNull(1) ?: return null
        val body = String(android.util.Base64.decode(part, android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING or android.util.Base64.NO_WRAP))
        JSONObject(body).optTextOrNull("sid")
    }.getOrNull()

    @Synchronized
    fun disconnect() {
        desired = false
        socket?.also { it.off(); it.disconnect() }
        socket = null
        roomJoinRefs.clear()
        communityRoomIds.clear()
        Log.i(TAG, "/chat disconnect 완료")
    }

    /**
     * 백그라운드 진입(ProcessLifecycleOwner ON_STOP) — 소켓만 끊고 의도 플래그·ref 는 보존.
     *  끊지 않으면 reconnectionAttempts=MAX 라 화면이 꺼져도 재연결 로그가 폭주하고 배터리를 먹는다.
     *  백그라운드 알림은 FCM 이 담당하므로 단절해도 안전(chat.gateway 가 방 미접속자에게 푸시 발송).
     */
    @Synchronized
    fun pauseForBackground() {
        if (!desired) return
        Log.i(TAG, "pauseForBackground (의도 플래그·room ref 보존)")
        socket?.also { it.off(); it.disconnect() }
        socket = null
    }

    /** 포그라운드 복귀(ON_START) — 직전에 연결돼 있던 경우에만 재연결. connect() 는 idempotent. */
    @Synchronized
    fun resumeFromBackground(context: Context) {
        if (!desired) return
        Log.i(TAG, "resumeFromBackground")
        connect(context)
    }

    // ============================================================
    // 방 join / leave (ref-count)
    // ============================================================

    /** ref+1. ref==1(첫 진입)일 때만 실제 join-room emit. */
    fun joinRoom(roomId: Int) {
        val ref = roomJoinRefs.merge(roomId, 1) { old, _ -> old + 1 } ?: 1
        if (ref == 1) emitJoinRoom(roomId) else Log.i(TAG, "join-room ref=$ref → emit skip room=$roomId")
    }

    private fun emitJoinRoom(roomId: Int) {
        if (roomId in communityRoomIds) {
            emitCommunityJoin(roomId)
            return
        }
        socket?.emit(EV_JOIN_ROOM, JSONObject().put("roomId", roomId))
        Log.i(TAG, "join-room emit room=$roomId")
    }

    /**
     * ★ 2026-12-04 커뮤니티 방 입장 — ack 를 받아 결과를 [ChatEvent.CommunityJoinResult] 로 알린다.
     *  서버는 나갔거나 내보내진 사람에게 {ok:false, code:'COMMUNITY_NOT_MEMBER'} 를 준다.
     *  재연결마다 다시 불려(EVENT_CONNECT 재join) 방 화면이 끊긴 동안 온 글을 채우는 신호도 된다.
     */
    private fun emitCommunityJoin(roomId: Int) {
        val s = socket ?: return
        val ack = object : AckWithTimeout(JOIN_ACK_TIMEOUT_MS) {
            override fun onSuccess(vararg args: Any?) {
                val json = asJson(args.firstOrNull())
                val ok = json?.optBoolean("ok", true) ?: true
                ChatEventBus.emit(ChatEvent.CommunityJoinResult(roomId, ok, json?.optTextOrNull("code")))
            }

            override fun onTimeout() {
                Log.w(TAG, "community join-room ack timeout room=$roomId")
            }
        }
        s.emit(EV_JOIN_ROOM, arrayOf<Any>(JSONObject().put("roomId", roomId)), ack)
        Log.i(TAG, "community join-room emit room=$roomId")
    }

    /** ★ 2026-12-04 커뮤니티 방 화면 입장(ref+1). 메시지는 [ChatEvent.CommunityMessageEvent] 로 온다. */
    fun joinCommunityRoom(roomId: Int) {
        communityRoomIds.add(roomId)
        joinRoom(roomId)
    }

    /** ★ 2026-12-04 커뮤니티 방 화면 떠남(ref-1). 마지막 화면이 떠나면 커뮤니티 방 표시도 지운다. */
    fun leaveCommunityRoom(roomId: Int) {
        leaveRoom(roomId)
        if (roomJoinRefs[roomId] == null) communityRoomIds.remove(roomId)
    }

    /** ref-1. ref==0 일 때만 실제 leave-room emit. */
    fun leaveRoom(roomId: Int) {
        val ref = roomJoinRefs.compute(roomId) { _, old ->
            val v = (old ?: 0) - 1
            if (v <= 0) null else v
        } ?: 0
        if (ref == 0) {
            socket?.emit(EV_LEAVE_ROOM, JSONObject().put("roomId", roomId))
            Log.i(TAG, "leave-room ref=0 → emit room=$roomId")
        } else {
            Log.i(TAG, "leave-room ref=$ref → emit skip room=$roomId")
        }
    }

    // ============================================================
    // emit
    // ============================================================

    /** 전송 응답(ack) 대기 한도. 서버 응답 p95 는 수백 ms 이며, 넘기면 실패로 표시하고 같은 id 로 재시도한다. */
    private const val SEND_ACK_TIMEOUT_MS = 15_000L

    /** ★ 2026-12-04 커뮤니티 방 join-room 응답 대기 한도. */
    private const val JOIN_ACK_TIMEOUT_MS = 10_000L

    /** send-message 결과. */
    sealed class SendResult {
        /** 저장됨. duplicate=true 는 같은 clientMsgId 재전송이라 서버가 처음 메시지를 돌려준 경우. */
        data class Sent(val message: ChatMessage?, val duplicate: Boolean) : SendResult()

        /**
         * 서버 거절 — INVALID_ROOM|INVALID_TYPE|TOO_LONG|EMPTY|RATE_LIMITED|ACCOUNT_RESTRICTED|FORBIDDEN|SEND_FAILED
         *  |ROOM_LOCKED(대화 종료된 방)|RECRUIT_CHAT_LIMIT(채팅 인원 한도 — message·data{tier,limit,used} 동봉).
         *  message·data 는 서버가 줄 때만 채운다(기본값 null — 종전 Rejected(code) 호출 그대로 동작).
         */
        data class Rejected(
            val code: String,
            val message: String? = null,
            val data: JSONObject? = null,
            val raw: JSONObject? = null,
        ) : SendResult()

        /** 응답 대기 한도 초과 — 저장됐을 수도 있다(에코가 오면 clientMsgId 로 정리된다). */
        data object TimedOut : SendResult()

        /** 소켓 미연결 — emit 하지 않았다. */
        data object NotConnected : SendResult()
    }

    /**
     * 메시지 전송 후 서버 응답(ack)을 기다린다.
     *  payload: {roomId, type, content, imageUrl?, replyToId?, clientMsgId}
     *  clientMsgId 는 메시지마다 만든 UUID 이며 재시도해도 같은 값을 보낸다 — 서버가 (senderId, clientMsgId)
     *  UNIQUE 로 중복 저장을 막고 처음 메시지를 돌려준다. 소켓으로 보낼 수 있는 type 은 TEXT·IMAGE·VIDEO 뿐이다.
     *  ack 콜백은 소켓 스레드에서 오므로 호출부 코루틴 디스패처로 재개된다.
     */
    suspend fun sendMessage(
        roomId: Int,
        type: String,
        content: String,
        imageUrl: String? = null,
        replyToId: Int? = null,
        clientMsgId: String,
    ): SendResult {
        val s = socket
        if (s?.connected() != true) {
            Log.w(TAG, "send-message skip — not connected")
            return SendResult.NotConnected
        }
        val payload = JSONObject()
            .put("roomId", roomId)
            .put("type", type)
            .put("content", content)
            .put("clientMsgId", clientMsgId)
        if (!imageUrl.isNullOrBlank()) payload.put("imageUrl", imageUrl)
        if (replyToId != null) payload.put("replyToId", replyToId)
        return suspendCancellableCoroutine { cont ->
            val ack = object : AckWithTimeout(SEND_ACK_TIMEOUT_MS) {
                override fun onSuccess(vararg args: Any?) {
                    if (cont.isActive) cont.resume(parseSendAck(args))
                }

                override fun onTimeout() {
                    Log.w(TAG, "send-message ack timeout clientMsgId=$clientMsgId")
                    if (cont.isActive) cont.resume(SendResult.TimedOut)
                }
            }
            cont.invokeOnCancellation { ack.cancelTimer() }
            s.emit(EV_SEND_MESSAGE, arrayOf<Any>(payload), ack)
        }
    }

    private fun parseSendAck(args: Array<out Any?>): SendResult {
        val json = asJson(args.firstOrNull()) ?: return SendResult.Sent(null, false)
        if (!json.optBoolean("ok", false)) {
            return SendResult.Rejected(
                code = json.optString("code").ifEmpty { "SEND_FAILED" },
                message = json.optString("message").takeIf { json.has("message") && !json.isNull("message") && it.isNotBlank() },
                data = json.optJSONObject("data"),
                raw = json,
            )
        }
        val msg = json.optJSONObject("message")?.let { runCatching { ChatMessage.from(it) }.getOrNull() }
        return SendResult.Sent(msg, json.optBoolean("duplicate", false))
    }

    /** ★ 2026-12-04 커뮤니티 방 보내기 결과 — 저장된 글은 방 안 모습(CommunityMessage)으로 읽는다. */
    sealed class CommunitySendResult {
        data class Sent(val message: com.muyeon.app.ui.chat.community.CommunityMessage?) : CommunitySendResult()
        data class Rejected(val code: String) : CommunitySendResult()
        data object TimedOut : CommunitySendResult()
        data object NotConnected : CommunitySendResult()
    }

    /**
     * ★ 2026-12-04 커뮤니티 방 글 보내기 — 같은 send-message {roomId, type:'TEXT', content, clientMsgId} + ack.
     *  clientMsgId 는 다시 보내도 같은 값(서버가 중복 저장을 막는다).
     *  ★ 2026-12-05 사진(type IMAGE, content "", imageUrl 쉼표 주소 최대 10) · 답장(replyToId).
     */
    suspend fun sendCommunityMessage(
        roomId: Int,
        content: String,
        clientMsgId: String,
        type: String = "TEXT",
        imageUrl: String? = null,
        replyToId: Int? = null,
    ): CommunitySendResult {
        val s = socket
        if (s?.connected() != true) return CommunitySendResult.NotConnected
        val payload = JSONObject()
            .put("roomId", roomId)
            .put("type", type)
            .put("content", content)
            .put("clientMsgId", clientMsgId)
        imageUrl?.takeIf { it.isNotBlank() }?.let { payload.put("imageUrl", it) }
        replyToId?.takeIf { it > 0 }?.let { payload.put("replyToId", it) }
        return suspendCancellableCoroutine { cont ->
            val ack = object : AckWithTimeout(SEND_ACK_TIMEOUT_MS) {
                override fun onSuccess(vararg args: Any?) {
                    val json = asJson(args.firstOrNull())
                    val result = when {
                        json == null -> CommunitySendResult.Sent(null)
                        json.optBoolean("ok", false) ->
                            CommunitySendResult.Sent(json.optJSONObject("message")?.let { com.muyeon.app.ui.chat.community.CommunityMessage.from(it) })
                        else -> CommunitySendResult.Rejected(json.optTextOrNull("code") ?: "SEND_FAILED")
                    }
                    if (cont.isActive) cont.resume(result)
                }

                override fun onTimeout() {
                    if (cont.isActive) cont.resume(CommunitySendResult.TimedOut)
                }
            }
            cont.invokeOnCancellation { ack.cancelTimer() }
            s.emit(EV_SEND_MESSAGE, arrayOf<Any>(payload), ack)
        }
    }

    fun markRead(roomId: Int) {
        socket?.emit(EV_MARK_READ, JSONObject().put("roomId", roomId))
    }

    fun sendTyping(roomId: Int, isTyping: Boolean) {
        socket?.emit(EV_TYPING, JSONObject().put("roomId", roomId).put("isTyping", isTyping))
    }

    /** 메시지 수정 — 서버 ack({ok, code}) 로 결과를 돌려준다(잠긴 방이면 Rejected(ROOM_LOCKED)). */
    suspend fun editMessage(roomId: Int, messageId: Int, content: String): SendResult {
        val s = socket
        if (s?.connected() != true) return SendResult.NotConnected
        val payload = JSONObject().put("roomId", roomId).put("messageId", messageId).put("content", content)
        return suspendCancellableCoroutine { cont ->
            val ack = object : AckWithTimeout(SEND_ACK_TIMEOUT_MS) {
                override fun onSuccess(vararg args: Any?) {
                    if (cont.isActive) cont.resume(parseSendAck(args))
                }

                override fun onTimeout() {
                    if (cont.isActive) cont.resume(SendResult.TimedOut)
                }
            }
            cont.invokeOnCancellation { ack.cancelTimer() }
            s.emit(EV_EDIT_MESSAGE, arrayOf<Any>(payload), ack)
        }
    }

    fun deleteMessage(roomId: Int, messageId: Int) {
        socket?.emit(EV_DELETE_MESSAGE, JSONObject().put("roomId", roomId).put("messageId", messageId))
    }

    // ============================================================
    // 헬퍼
    // ============================================================

    private fun buildOptions(token: String): IO.Options {
        val opts = IO.Options.builder()
            .setPath("/socket.io/")
            // 게이트웨이는 auth.token → query.token → Authorization 순으로 본다. auth 가 표준.
            .setAuth(mapOf("token" to token))
            .setForceNew(true)
            .setReconnection(true)
            .setReconnectionDelay(2_000L)
            .setReconnectionAttempts(Int.MAX_VALUE)
            .build()
        // 2.x 는 builder setter 가 없어 public 필드 직접 할당. polling·websocket 양쪽 모두 적용.
        opts.callFactory = socketOkHttp
        opts.webSocketFactory = socketOkHttp
        return opts
    }

    /** connect_error 의 표면 메시지("xhr poll error") 뒤에 숨은 실제 원인까지 펼친다. */
    private fun describeError(args: Array<Any?>): String {
        val first = args.firstOrNull()
        if (first !is Throwable) return first?.toString() ?: "?"
        return buildString {
            append(first.javaClass.simpleName).append(": ").append(first.message ?: "?")
            var cause = first.cause
            var depth = 0
            while (cause != null && depth < 3) {
                append(" | cause=").append(cause.javaClass.name).append(": ").append(cause.message ?: "?")
                cause = cause.cause
                depth++
            }
        }
    }

    private fun asJson(raw: Any?): JSONObject? = when (raw) {
        is JSONObject -> raw
        is String -> runCatching { JSONObject(raw) }.getOrNull()
        else -> null
    }
}
