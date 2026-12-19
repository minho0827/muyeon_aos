package com.muyeon.app.chat.socket

import com.muyeon.app.ui.chat.ChatMessage
import com.muyeon.app.ui.chat.ChatRoomSummary
import com.muyeon.app.ui.chat.ChatRoomUpdate
import com.muyeon.app.ui.chat.community.CommunityMessage
import com.muyeon.app.ui.chat.community.CommunityRoomUpdate

/**
 * muyeon-backend `chat.gateway.ts` 가 실제로 emit 하는 이벤트만 sealed class 로.
 *
 *  ⚠️ PaceERA 의 ChatEvent 를 그대로 베끼면 안 된다 — 무용연 게이트웨이에는
 *   force-logout · user-online/offline · participant-left 가 **없다**.
 *   (서버에 없는 이벤트를 구독하면 영원히 안 오는 코드가 남는다.)
 *
 *  ⚠️ 단 chat-room-removed 는 **있다**. 게이트웨이가 아니라 chat.controller 의
 *   방 나가기(DELETE /rooms/:id/leave)에서 emitToUser 로 보낸다. 종전 주석이
 *   '없다'고 단정하는 바람에 구독이 빠져, 웹이나 다른 기기에서 방을 나가도
 *   앱 목록에는 그 방이 계속 남아 있었다.
 *
 *  서버 → 클라 9종:
 *   new-message · message-updated · message-deleted · messages-read
 *   · message-reaction · user-typing · room-updated · chat-room-added · chat-room-removed
 *   · room-refresh(2026-11 서버부터)
 */
sealed class ChatEvent {

    /** 새 메시지 도착(room:{id} 브로드캐스트). 방 화면이 리스트 끝에 append. */
    data class NewMessage(val roomId: Int, val message: ChatMessage) : ChatEvent()

    /** 메시지 수정됨(작성자 edit-message). 같은 id 를 교체. */
    data class MessageUpdated(val roomId: Int, val message: ChatMessage) : ChatEvent()

    /** 메시지 삭제됨(soft). 같은 id 를 교체 → '삭제된 메시지'로 렌더. */
    data class MessageDeleted(val roomId: Int, val message: ChatMessage) : ChatEvent()

    /** 상대가 읽음 처리. 내 말풍선의 안읽음(1) 제거 기준 시각. */
    data class MessagesRead(val roomId: Int, val userId: Int, val readAt: String) : ChatEvent()

    /**
     * 이모지 반응 토글 — payload 에 집계가 없다(뷰어별 mine 이 달라서).
     *  서버 규약대로 **해당 메시지를 재조회**해야 정확하다.
     */
    data class MessageReaction(val roomId: Int, val messageId: Int) : ChatEvent()

    /** 상대 입력중 표시. 서버가 sender 를 제외하고 relay 하므로 내 것은 안 온다. */
    data class Typing(val roomId: Int, val userId: Int, val isTyping: Boolean) : ChatEvent()

    /**
     * 방 미리보기 변경(user:{id} 로 옴, 2026-10-09 서버부터 방마다 1초 묶음).
     *  신서버는 미리보기·순번·안읽음을 실어 보내 목록의 해당 행만 갱신할 수 있다([ChatRoomUpdate.canPatch]).
     *  구서버는 roomId 만 보내므로 목록 재조회로 처리한다. 그 방을 보고 있는 소켓에는 보내지 않는다.
     */
    data class RoomUpdated(val update: ChatRoomUpdate) : ChatEvent() {
        val roomId: Int get() = update.roomId
    }

    /**
     * 방 요약을 통째로 실은 증분 갱신(user:{id}). 목록에 upsert 하면 재조회가 필요 없다.
     *  이름은 'added' 지만 서버는 **신규/갱신 양쪽에 같은 이벤트**를 쓴다
     *  (send-message·mark-read·join-room 모두 이걸 쏜다).
     */
    data class ChatRoomAdded(val room: ChatRoomSummary) : ChatEvent()

    /**
     * 방 상태 변경(대화 종료·일정 확정으로 번호 공개 등, room-refresh {roomId}).
     *  보고 있는 방은 상세·메시지를 다시 읽고, 목록은 다시 맞춘다.
     */
    data class RoomRefresh(val roomId: Int) : ChatEvent()

    /** 방에서 나감(다른 기기·웹 포함) — 목록에서 제거. chat.controller 의 leave 에서 온다. */
    data class ChatRoomRemoved(val roomId: Int) : ChatEvent()

    /**
     * 소켓이 (재)연결됨. 끊겨 있던 동안 온 이벤트는 replay=0 이라 통째로 유실되므로
     *  목록·뱃지를 서버 기준으로 다시 맞추라는 신호다.
     *  ⚠️ 서버가 보내는 이벤트가 아니라 **클라이언트가 스스로 만드는** 이벤트다.
     */
    data object Reconnected : ChatEvent()

    /**
     * 서버 알림(인증 승인 등) — 플로팅 책갈피/뱃지가 즉시 재조회하도록 흘린다.
     *  iOS FloatingSocketManager 의 'notification' 핸들러 대응. payload 는 쓰지 않는다.
     */
    data object ServerNotification : ChatEvent()

    /**
     * ★ 2026-10-30 강제 로그아웃(다른 기기 로그인 SESSION_REPLACED · 계정 정지 ACCOUNT_SUSPENDED).
     *  본문 WebViewActivity 가 받아 위에 뜬 네이티브 화면을 닫고 웹에 알린다(웹이 안내 팝업 + 토큰 삭제).
     */
    data class ForceLogout(val code: String, val message: String) : ChatEvent()

    /**
     * 받은 견적 도착·읽음(quote-received·quote-unread-changed) — AI 도우미 뱃지(받은 견적 숫자)가 다시 센다.
     *  payload 는 쓰지 않는다.
     */
    data object QuoteBadge : ChatEvent()

    /**
     * ★ 2026-10-25 서버가 보낸 빨간 점 숫자('badges' {notifications, chat, quotes, total}) — 다시 묻지 않고 바로 쓴다.
     *  종전엔 재조회가 서버 3초 캐시의 읽기 전 값을 받아 '읽고 돌아와도 빨간 점'이 남았다(iOS 와 같은 수정).
     */
    data class Badges(val counts: Map<String, Int>, val total: Int) : ChatEvent()

    // ───────── ★ 2026-12-04 무용 커뮤니티 오픈채팅 ─────────
    //  같은 /chat 소켓·같은 이벤트 이름(new-message 등)을 쓰지만 보낸 사람이 방 안 모습(memberView)이라
    //  1:1 ChatMessage 로 읽히지 않는다 → 커뮤니티 방(joinCommunityRoom 한 방)은 아래 이벤트로 따로 흘린다.

    /** 커뮤니티 방 메시지 — changed=false 새 글(new-message), true 수정·삭제(message-updated·message-deleted). */
    data class CommunityMessageEvent(val roomId: Int, val message: CommunityMessage, val changed: Boolean) : ChatEvent()

    /** 방 공지 바뀜(room-notice {roomId, notice}) — notice 가 null 이면 내려감. */
    data class CommunityNotice(val roomId: Int, val notice: CommunityMessage?) : ChatEvent()

    /** 참여자 바뀜(들어옴·나감·내보냄) — community-members-changed {roomId}. */
    data class CommunityMembersChanged(val roomId: Int) : ChatEvent()

    /** 방 정보 바뀜(이름·인원 등) — community-room-info {roomId}. */
    data class CommunityRoomInfo(val roomId: Int) : ChatEvent()

    /** 나에게만 — 내보내짐·방 없어짐·다른 기기에서 나감(community-room-removed {roomId, reason: KICKED|CLOSED|LEFT}). */
    data class CommunityRoomRemoved(val roomId: Int, val reason: String) : ChatEvent()

    /** 나에게만 — 커뮤니티 칩 목록 줄 신호(community-room-updated). 1:1 목록(room-updated)과 따로 온다. */
    data class CommunityRoomUpdated(val update: CommunityRoomUpdate) : ChatEvent()

    /**
     * 커뮤니티 방 join-room 응답 — ok=false 면 code(COMMUNITY_NOT_MEMBER 등). ok=true 는 (재)입장 완료 —
     *  방 화면이 끊긴 동안 온 글을 채운다. ⚠️ 서버 이벤트가 아니라 클라이언트가 ack 로 만든다.
     */
    data class CommunityJoinResult(val roomId: Int, val ok: Boolean, val code: String?) : ChatEvent()

    /** ★ 2026-12-05 커뮤니티 읽음(community-read {roomId, memberId, seq}) — 누군가의 읽은 순번이 올라감. 읽음 숫자를 줄인다. */
    data class CommunityRead(val roomId: Int, val memberId: Int, val seq: Int) : ChatEvent()

    /** ★ 2026-12-05 커뮤니티 투표 집계 바뀜(poll-updated {roomId, poll}) — myOptionIds 는 비어 온다(앱이 가진 값을 지킨다). */
    data class CommunityPollUpdated(val roomId: Int, val poll: com.muyeon.app.ui.chat.community.poll.CommunityPoll) : ChatEvent()

    /** ★ 2026-12-05 메시지 요청이 왔다(받는 사람에게) — 목록 맨 위 "메시지 요청 N" 갱신. */
    data class ChatRequest(val roomId: Int, val requestCount: Int) : ChatEvent()

    /** ★ 2026-12-05 내가 나만 삭제한 메시지(내 다른 기기에도) — 목록에서 뺀다. */
    data class MessageHidden(val roomId: Int, val messageId: Int) : ChatEvent()

    /**
     * ★ 2026-12-19 서버가 미리 계산한 채팅 추천 칩(chat:hints {roomId, chips, lastMessageId, stage}) — 받는 사람에게만 온다.
     *  앱은 칩을 따로 묻지 않는다.
     */
    data class RoomHints(val roomId: Int, val hints: com.muyeon.app.ui.chat.chips.ChatHints) : ChatEvent()
}
