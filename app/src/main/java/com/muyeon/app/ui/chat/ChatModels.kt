package com.muyeon.app.ui.chat

import com.muyeon.app.ui.quote.boolOrNull
import com.muyeon.app.ui.quote.intOrNull
import com.muyeon.app.ui.quote.map
import com.muyeon.app.ui.quote.stringOrNull
import org.json.JSONObject

/**
 * 채팅 모델 — iOS `ChatModels.swift` 1:1 (muyeon-backend chat 응답 매칭).
 *  파싱은 기존 ui/quote 와 같은 org.json 수동 방식(필드 누락에도 크래시 없음).
 */

/** 채팅 상대(견적 상대·공간 소유자 등). */
data class ChatOpponent(val id: Int, val name: String?, val nickname: String?, val image: String?) {
    companion object {
        fun from(o: JSONObject?): ChatOpponent? = o?.let {
            ChatOpponent(it.optInt("id"), it.stringOrNull("name"), it.stringOrNull("nickname"), it.stringOrNull("image"))
        }
    }
}

/**
 * ★ 2026-12-06 브랜드 간판 — 스타일 문의가 브랜드 공식 계정으로 간 방이면 손님 쪽에 상대를 브랜드로 보인다.
 *  서버 counterpartBrand(방 목록·상세)·senderBrand(메시지) = { id, name, logo|null }. 없거나 이름이 비면 null(종전 그대로).
 *  logo 는 업로드 경로(/api/uploads/view?key=...)라 기존 이미지 경로 규칙(ImageUrls.resolve)으로 풀 주소로 바꿔 둔다.
 */
data class ChatBrand(val id: Int, val name: String, val logo: String?) {
    companion object {
        fun from(o: JSONObject?): ChatBrand? {
            val name = o?.stringOrNull("name")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            return ChatBrand(o.optInt("id"), name, com.muyeon.app.ui.format.ImageUrls.resolve(o.stringOrNull("logo")))
        }
    }
}

/** 채팅방 목록 한 칸 (GET /chat/rooms · 소켓 chat-room-added payload 와 동일 shape). */
data class ChatRoomSummary(
    val roomId: Int,
    val type: String?,
    val spaceId: Int?,
    val lastMessage: String?,
    val lastMessageAt: String?,
    val unreadCount: Int,
    val muted: Boolean?,
    val quoteStatus: String?,     // 견적방이면 요청 상태(EXPIRED → '견적 마감')
    val kind: String?,            // quote | space | direct — 세그먼트 필터 기준
    val myQuoteRole: String?,     // 견적방에서 내 역할: customer | pro | null
    val opponent: ChatOpponent?,
    val lastSeq: Int? = null,     // 방의 마지막 메시지 순번(2026-10-09 서버부터). 구버전 서버는 null
    val locked: Boolean = false,  // 대화 종료(요청 취소·다른 강사 채택·만료) — 구버전 서버는 false
    val lockReason: String? = null,   // CANCELED | MATCHED_OTHER | EXPIRED
    val locksAt: String? = null,      // 이대로면 대화가 끝나는 시각(ISO UTC, 2026-11 서버부터). null = 예정 없음
    // ★ 2026-11-16 대타 방 — 서버 contextKind 'sub' + 공고 제목 한 줄(예전 서버는 null).
    val contextKind: String? = null,
    val contextTitle: String? = null,
    val pair: String? = null,         // 서버 room-pair(목록에도 실리면). RECRUIT 면 채용·대타 칩
    val requestState: String = com.muyeon.app.ui.shopdm.ChatRequestStates.NONE, // ★ 12-05 내 요청 상태(옛 서버 NONE)
    val counterpartBrand: ChatBrand? = null,  // ★ 12-06 상대가 브랜드 쪽이면 간판(손님 쪽만, 옛 서버 null)
) {
    /** 대타 건이 걸린 방(원장님은 지원자 수만큼 방이 생겨 배지·공고 제목으로 구분한다). */
    val isSub: Boolean get() = contextKind == "sub"

    /** 채용·대타 칩 대상 — 웹 ChatList 의 recruit 필터와 같은 규칙(contextKind=sub 또는 pair=RECRUIT). */
    val isRecruit: Boolean get() = isSub || pair == "RECRUIT"

    /** 목록 셀 두 번째 줄 앞 공고 제목 — 대타 방만. */
    val contextLine: String? get() = contextTitle?.takeIf { isSub && it.isNotBlank() }

    val displayTitle: String get() = counterpartBrand?.name ?: opponent?.nickname ?: opponent?.name ?: "채팅"

    /** 목록 사진 — 브랜드 간판이면 브랜드 로고(없으면 null = 이름 첫 글자), 아니면 상대 사진. 개인 사진은 간판 뒤로 숨긴다. */
    val displayImage: String? get() = if (counterpartBrand != null) counterpartBrand.logo else opponent?.image
    val isQuoteExpired: Boolean get() = quoteStatus == "EXPIRED"

    /** 목록 상태 pill. 대화 종료가 견적 마감보다 우선. null = pill 없음. */
    val statusPill: String?
        get() = when {
            locked -> "대화 종료"
            isQuoteExpired -> "견적 마감"
            else -> null
        }

    /** 열린 방의 대화 종료까지 남은 KST 달력 일수. 잠긴 방·예정 없음은 null. */
    fun lockDaysLeft(nowMillis: Long = System.currentTimeMillis()): Int? =
        if (locked) null else ChatLockCountdown.daysLeft(locksAt, nowMillis)

    /** 목록 경고 pill "D-N" — 열린 방이고 7일 이내일 때만. */
    fun lockWarnPill(nowMillis: Long = System.currentTimeMillis()): String? =
        lockDaysLeft(nowMillis)?.takeIf { ChatLockCountdown.isWarn(it) }?.let { ChatLockCountdown.pill(it) }

    /** 리스트 셀 역할 배지. null = 배지 없음. */
    val roleBadge: String?
        get() = when {
            kind == "quote" && myQuoteRole == "customer" -> "내 요청"
            kind == "quote" && myQuoteRole == "pro" -> "보낸 제안"
            kind == "space" -> "공간 문의"
            isSub -> "대타"
            else -> null
        }

    companion object {
        fun from(o: JSONObject) = ChatRoomSummary(
            roomId = o.optInt("roomId"),
            type = o.stringOrNull("type"),
            spaceId = o.intOrNull("spaceId"),
            lastMessage = o.stringOrNull("lastMessage"),
            lastMessageAt = o.stringOrNull("lastMessageAt"),
            unreadCount = o.optInt("unreadCount", 0),
            muted = o.boolOrNull("muted"),
            quoteStatus = o.stringOrNull("quoteStatus"),
            kind = o.stringOrNull("kind"),
            myQuoteRole = o.stringOrNull("myQuoteRole"),
            opponent = ChatOpponent.from(o.optJSONObject("opponent")),
            lastSeq = o.intOrNull("lastSeq"),
            locked = o.optBoolean("locked", false),
            lockReason = o.stringOrNull("lockReason"),
            locksAt = o.stringOrNull("locksAt"),
            contextKind = o.stringOrNull("contextKind"),
            contextTitle = o.stringOrNull("contextTitle"),
            pair = o.stringOrNull("pair"),
            requestState = com.muyeon.app.ui.shopdm.ChatRequestStates.of(o.stringOrNull("requestState")),
            counterpartBrand = ChatBrand.from(o.optJSONObject("counterpartBrand")),
        )
    }
}

/**
 * 대화 종료 예정(locksAt) 카운트다운 — 서버와 같은 KST 달력 일수(QuoteUi.kstDaysBetween).
 *  N = 오늘(KST) ~ locksAt 시각의 KST 날짜. 이미 지났는데 아직 잠기지 않았으면(서버 스케줄 전) 0 = 오늘.
 */
object ChatLockCountdown {
    /** 이 일수 이하면 경고색(포인트색)·목록 pill. */
    const val WARN_DAYS = 7

    const val SUBTEXT = "레슨 요청 마감(요청 후 30일) 전에 채택하면 대화가 계속돼요."

    /** locksAt(ISO) → epoch ms. 없거나 해석 불가면 null. */
    fun parse(iso: String?): Long? = com.muyeon.app.ui.quote.QuoteUi.parseDate(iso)

    /** 남은 KST 달력 일수(0 이상). locksAt 이 없거나 해석 불가면 null. */
    fun daysLeft(locksAtISO: String?, nowMillis: Long = System.currentTimeMillis()): Int? {
        val at = parse(locksAtISO) ?: return null
        return com.muyeon.app.ui.quote.QuoteUi.kstDaysBetween(nowMillis, at).coerceAtLeast(0)
    }

    fun isWarn(days: Int): Boolean = days <= WARN_DAYS

    /** 채팅방 상단 한 줄 — "D-N 후 대화 종료" / "오늘 대화 종료". */
    fun roomLabel(days: Int): String = if (days <= 0) "오늘 대화 종료" else "D-$days 후 대화 종료"

    /** 목록 pill — "D-N"(당일은 D-0). */
    fun pill(days: Int): String = "D-$days"
}

/**
 * 소켓 room-updated payload(2026-10-09 서버).
 *  { roomId, lastMessage, lastMessageAt, lastSeq, lastMessageType, senderId, senderNickname, unreadDelta, unreadCount }
 *  구버전 서버는 roomId 만 보내므로 나머지는 전부 nullable 이다. [canPatch] 가 false 이면 목록을 다시 조회한다.
 */
data class ChatRoomUpdate(
    val roomId: Int,
    val lastMessage: String?,
    val lastMessageAt: String?,
    val lastSeq: Int?,
    val lastMessageType: String?,
    val senderId: Int?,
    val senderNickname: String?,
    val unreadDelta: Int?,
    val unreadCount: Int?,
) {
    /**
     * 목록의 해당 행만 갱신할 수 있는 payload 인지.
     *  새 메시지 신호는 미리보기 시각, 읽음 신호({roomId, unreadCount:0, lastSeq})는 안읽음 수를 싣는다.
     *  roomId 만 온 신호(구버전 서버, 메시지 수정·삭제)는 갱신할 값이 없어 재조회 대상이다.
     */
    val canPatch: Boolean get() = lastMessageAt != null || unreadCount != null || unreadDelta != null

    companion object {
        fun from(o: JSONObject) = ChatRoomUpdate(
            roomId = o.optInt("roomId"),
            lastMessage = o.stringOrNull("lastMessage"),
            lastMessageAt = o.stringOrNull("lastMessageAt"),
            lastSeq = o.intOrNull("lastSeq"),
            lastMessageType = o.stringOrNull("lastMessageType"),
            senderId = o.intOrNull("senderId"),
            senderNickname = o.stringOrNull("senderNickname"),
            unreadDelta = o.intOrNull("unreadDelta"),
            unreadCount = o.intOrNull("unreadCount"),
        )
    }
}

/** 채팅 리스트 세그먼트 필터 — iOS ChatRoomFilter. */
enum class ChatRoomFilter(val title: String) {
    ALL("전체"),

    /**
     * ★ 2026-12-04 '커뮤니티' — 무용 커뮤니티 오픈채팅(1:1 목록과 따로 받는다, ui/chat/community). '전체' 바로 옆.
     *  화면 제목은 문자열 리소스(community_chip) — 이 title 은 테스트 태그용.
     */
    COMMUNITY("커뮤니티"),
    REQUESTED("내 레슨 요청"),
    RESPONDED("보낸 제안"),
    INQUIRY("일반·문의"),

    /** ★ 2026-11-16 채용·대타 방(contextKind=sub 또는 pair=RECRUIT, 웹 필터 키 recruit). 위 세 칩에서 빼고 여기로 모은다. */
    RECRUIT("채용·대타"),

    /** ★ 2026-11-07 '상담'(무용연 고객센터) — 채팅 방이 아니라 support-chat 방. 보일 때만 칩에 넣는다(ChatListScreen). */
    SUPPORT("상담");

    /**
     * 다이렉트 문의방(kind=direct)은 견적방이 아니라 기본 세그먼트에서 사라지던 문제 →
     *  양쪽(고객/강사) 기본 탭에 함께 노출(놓침 방지). iOS matches() 와 동일.
     */
    fun matches(room: ChatRoomSummary): Boolean = when (this) {
        ALL -> true
        REQUESTED -> (room.kind == "quote" && room.myQuoteRole == "customer") || (room.kind == "direct" && !room.isRecruit)
        RESPONDED -> (room.kind == "quote" && room.myQuoteRole == "pro") || (room.kind == "direct" && !room.isRecruit)
        INQUIRY -> room.kind != "quote" && !room.isRecruit
        RECRUIT -> room.isRecruit
        SUPPORT, COMMUNITY -> false
    }

    companion object {
        /** 웹 브릿지(openChatList filter) 문자열 → 기본 세그먼트. */
        fun from(s: String?): ChatRoomFilter = when (s) {
            "requested" -> REQUESTED
            "responded" -> RESPONDED
            "inquiry" -> INQUIRY
            "recruit" -> RECRUIT
            "community" -> COMMUNITY
            else -> ALL
        }
    }
}

/** 레슨 진행 타임라인 — 견적요청→견적도착→채택→일정확정→완료(서버 산출). */
data class ChatLessonProgress(
    val step: String,              // RESPONDED | ACCEPTED | SCHEDULED | DONE
    val requestedAt: String?,
    val firstResponseAt: String?,
    val responseCount: Int?,
    val acceptedAt: String?,
    val scheduledAt: String?,
    val scheduleStartAt: String?,
    val completedAt: String?,
    val lessonId: Int?,            // 강사 [일정 정하기]/상세 진입용
) {
    /** 스테퍼 채움 단계(0=요청,1=견적,2=채택,3=확정,4=완료). */
    val stepIndex: Int
        get() = when (step) {
            "DONE" -> 4
            "SCHEDULED" -> 3
            "ACCEPTED" -> 2
            else -> 1
        }

    companion object {
        fun from(o: JSONObject) = ChatLessonProgress(
            step = o.optString("step"),
            requestedAt = o.stringOrNull("requestedAt"),
            firstResponseAt = o.stringOrNull("firstResponseAt"),
            responseCount = o.intOrNull("responseCount"),
            acceptedAt = o.stringOrNull("acceptedAt"),
            scheduledAt = o.stringOrNull("scheduledAt"),
            scheduleStartAt = o.stringOrNull("scheduleStartAt"),
            completedAt = o.stringOrNull("completedAt"),
            lessonId = o.intOrNull("lessonId"),
        )
    }
}

/** 채팅방에 연결된 확정 레슨 일정 — 상단 배너. */
data class ChatLessonSchedule(
    val lessonId: Int,
    val startAt: String?,
    val place: String?,
    val categoryId: String?,
    val title: String?,
    val confirmed: Boolean,
    val source: String?,     // QUOTE | BOOKING | PROPOSAL
) {
    companion object {
        fun from(o: JSONObject?): ChatLessonSchedule? = o?.let {
            ChatLessonSchedule(
                it.optInt("lessonId"), it.stringOrNull("startAt"), it.stringOrNull("place"),
                it.stringOrNull("categoryId"), it.stringOrNull("title"),
                it.optBoolean("confirmed", false), it.stringOrNull("source"),
            )
        }
    }
}

/** 채팅방의 견적 컨텍스트 — 견적요청↔응답 연결 + 채택 상태. */
data class ChatQuoteContext(
    val quoteId: Int,
    val responseId: Int,
    val quoteStatus: String,     // OPEN | MATCHED
    val responseStatus: String,  // SENT | ACCEPTED | REJECTED
    val isTeacher: Boolean,      // 열람자가 이 방의 강사인지
    val matched: Boolean,
    val categoryId: String?,
    val priceAmount: Int?,
    val priceUnit: String?,
    val price: String?,
    val paymentMode: String? = null,    // DEPOSIT | FULL 등(예약금 방식) — 회원 약속 제안 작성의 예약금 안내용
    val depositAmount: Int? = null,
    val quoteCount: Int?,
    // ★ 11-10 신청자 유형 — 학원 요청은 afterAccept=HIRE(채택 = 채용 확정, 일정·예약금·후기 없음). 구서버는 null.
    val requesterType: String? = null,     // ACADEMY | GENERAL | null
    val requesterBadge: String? = null,    // "학원 요청" 등
    val afterAccept: String? = null,       // HIRE | LESSON
    // ★ 2026-11-27 견적에 적힌 수업 길이·장소(약속잡기 미리 채움·고정). 구서버·예전 견적은 null.
    val lessonTerms: com.muyeon.app.ui.chat.proposal.LessonTerms? = null,
    /** ★ 2026-12-09 홀비(INCLUDED|SEPARATE|NONE|null) — 예전 견적 카드 JSON 에 없을 때 대신 쓴다. */
    val hallFee: String? = null,
) {
    /** ★ 11-10 학원 채용(채택 = 채용 확정) — 일정 잡기·약속 제안·후기가 없다. */
    val isHire: Boolean get() = afterAccept == "HIRE"

    /** "회당 60,000원" 등 금액 요약(구조화 금액 우선, 없으면 자유 메모). */
    val priceText: String?
        get() {
            // ★ 12-09 견적 카드와 같은 규칙(QuoteUi.priceParts — 전체는 '총').
            com.muyeon.app.ui.quote.QuoteUi.priceParts(priceAmount, priceUnit)?.let { (prefix, won) -> return "$prefix $won" }
            return price?.ifEmpty { null }
        }

    companion object {
        fun from(o: JSONObject?): ChatQuoteContext? = o?.let {
            ChatQuoteContext(
                quoteId = it.optInt("quoteId"), responseId = it.optInt("responseId"),
                quoteStatus = it.optString("quoteStatus"), responseStatus = it.optString("responseStatus"),
                isTeacher = it.optBoolean("isTeacher", false), matched = it.optBoolean("matched", false),
                categoryId = it.stringOrNull("categoryId"), priceAmount = it.intOrNull("priceAmount"),
                priceUnit = it.stringOrNull("priceUnit"), price = it.stringOrNull("price"),
                paymentMode = it.stringOrNull("paymentMode"), depositAmount = it.intOrNull("depositAmount"),
                quoteCount = it.intOrNull("quoteCount"),
                requesterType = it.stringOrNull("requesterType"),
                requesterBadge = it.stringOrNull("requesterBadge"),
                afterAccept = it.stringOrNull("afterAccept"),
                lessonTerms = com.muyeon.app.ui.chat.proposal.LessonTerms.from(it.optJSONObject("lessonTerms")),
                hallFee = it.stringOrNull("hallFee"),
            )
        }
    }
}

/**
 * 레슨 사이클 — 한 방(양방향 가능)의 개별 레슨(견적 방향)별 역할·진행상태.
 *  둘 다 강사인 두 사람이 서로에게 요청하면 사이클이 여러 개(반대 방향) 생긴다.
 */
data class ChatLessonCycle(
    val quoteId: Int,
    val responseId: Int,
    val categoryId: String?,
    val title: String?,
    val role: String,            // 열람자의 역할: TEACHER | MEMBER
    val teacherId: Int,
    val memberId: Int,
    val teacherName: String?,
    val memberName: String?,
    val matched: Boolean,
    val priceAmount: Int?,
    val priceUnit: String?,
    val price: String?,
    val paymentMode: String? = null,
    val depositAmount: Int? = null,
    val progress: ChatLessonProgress,
    val lessonSchedule: ChatLessonSchedule?,
    val kind: String?,           // "PROPOSAL"=약속잡기 레슨(견적 없음)
    // ★ 11-10 신청자 유형(사이클별) — HIRE 사이클의 step 은 RESPONDED/ACCEPTED 뿐이다.
    val requesterType: String? = null,
    val requesterBadge: String? = null,
    val afterAccept: String? = null,
) {
    val isTeacher: Boolean get() = role == "TEACHER"
    val isProposal: Boolean get() = kind == "PROPOSAL"
    val isHire: Boolean get() = afterAccept == "HIRE"

    /** 방향 배지 — "누가 가르치고 누가 배우나"를 명확히. */
    val directionLabel: String
        get() {
            val opponent = (if (isTeacher) memberName else teacherName) ?: "상대"
            return if (isTeacher) "내가 가르쳐요 · 수강생 ${opponent}님" else "내가 배워요 · 강사 ${opponent}님"
        }

    /** 내 액션(강사로서 일정 확정)이 필요한 사이클인지 — 요약바 '할 일' 표시용. */
    val needsMyAction: Boolean get() = isTeacher && !isHire && progress.step == "ACCEPTED"

    /** 내가 채택할 수 있는 새 견적(채택 전 RESPONDED, 회원 방향) — 요약바 '새 견적' 표시용(2026-10-29 서버부터). */
    val awaitsMyAccept: Boolean get() = !isTeacher && !isProposal && progress.step == "RESPONDED"

    val opponentName: String get() = (if (isTeacher) memberName else teacherName) ?: "상대"
    val opponentRoleLabel: String get() = if (isTeacher) "수강생" else "강사"

    /** 진행 카드가 기대하는 ChatQuoteContext 로 어댑트(카드 로직 재사용). */
    val asContext: ChatQuoteContext
        get() = ChatQuoteContext(
            quoteId = quoteId, responseId = responseId,
            quoteStatus = if (matched) "MATCHED" else "OPEN",
            responseStatus = if (matched) "ACCEPTED" else "SENT",
            isTeacher = isTeacher, matched = matched,
            categoryId = categoryId, priceAmount = priceAmount,
            priceUnit = priceUnit, price = price, paymentMode = paymentMode,
            depositAmount = depositAmount, quoteCount = progress.responseCount,
            requesterType = requesterType, requesterBadge = requesterBadge,
            afterAccept = afterAccept ?: "LESSON",
        )

    companion object {
        fun from(o: JSONObject) = ChatLessonCycle(
            quoteId = o.optInt("quoteId"), responseId = o.optInt("responseId"),
            categoryId = o.stringOrNull("categoryId"), title = o.stringOrNull("title"),
            role = o.optString("role"), teacherId = o.optInt("teacherId"), memberId = o.optInt("memberId"),
            teacherName = o.stringOrNull("teacherName"), memberName = o.stringOrNull("memberName"),
            matched = o.optBoolean("matched", false),
            priceAmount = o.intOrNull("priceAmount"), priceUnit = o.stringOrNull("priceUnit"),
            price = o.stringOrNull("price"),
            paymentMode = o.stringOrNull("paymentMode"), depositAmount = o.intOrNull("depositAmount"),
            progress = ChatLessonProgress.from(o.optJSONObject("progress") ?: JSONObject()),
            lessonSchedule = ChatLessonSchedule.from(o.optJSONObject("lessonSchedule")),
            kind = o.stringOrNull("kind"),
            requesterType = o.stringOrNull("requesterType"),
            requesterBadge = o.stringOrNull("requesterBadge"),
            afterAccept = o.stringOrNull("afterAccept"),
        )
    }
}

/** 채팅방 상세 (GET /chat/rooms/:id). */
data class ChatRoomDetail(
    val roomId: Int,
    val type: String?,
    val spaceId: Int?,
    val opponent: ChatOpponent?,
    val opponentLastReadAt: String?,   // 상대 마지막 읽음시각(읽음표시 초기상태)
    val muted: Boolean?,
    val quoteContext: ChatQuoteContext?,
    val lessonSchedule: ChatLessonSchedule?,
    val progress: ChatLessonProgress?,
    val lessonCycles: List<ChatLessonCycle>?,   // 있으면 이걸 우선 렌더(양방향)
    val lastSeq: Int?,                          // 방의 마지막 메시지 순번(구버전 서버는 null)
    val pendingProposal: ChatPendingProposal? = null,   // 재입장으로 카드가 숨겨진 대기 중 약속 제안(상단 고정용)
    val hasPendingProposal: Boolean? = null,   // 방에 응답 대기 중인 약속 제안이 있는지(2026-10-29 서버부터)
    val locked: Boolean = false,               // 대화 종료 — 입력창 대신 안내 띠
    val lockReason: String? = null,            // CANCELED | MATCHED_OTHER | EXPIRED | PEER_WITHDRAWN(★ 2026-11-19)
    val reRequest: ChatReRequest? = null,      // 잠긴 방 + 내가 끝난 요청의 요청자일 때만(강사 탈퇴면 null) — '다시 레슨 요청하기'
    val locksAt: String? = null,               // 이대로면 대화가 끝나는 시각(ISO UTC) — 상단 'D-N 후 대화 종료'
    // ★ 2026-11-14 상단 고정 바·첫 안내(서버 room-pair) — 예전 서버는 null.
    val pair: String? = null,                  // MEMBER_TEACHER | ACADEMY_TEACHER | PROPOSAL | RECRUIT | SPACE | TRANSFER | DIRECT
    val myRole: String? = null,                // customer | pro | null
    val contact: ChatContact = ChatContact.HIDDEN,
    // ★ 2026-11-16 이 방에 걸린 대타 건(지원 번호 단위). 예전 서버는 빈 목록.
    val subContexts: List<ChatSubContext> = emptyList(),
    // ★ 2026-11-26 상대 평소 응답 시간(머리글 부제). 예전 서버·표본 부족이면 null — 표시하지 않는다.
    val opponentResponse: ChatOpponentResponse? = null,
    // ★ 2026-12-05 메시지 요청(NONE|PENDING|ACCEPTED|DECLINED)·방 출처(스타일 글). 옛 서버는 NONE·null.
    val myRequestState: String = com.muyeon.app.ui.shopdm.ChatRequestStates.NONE,
    val origin: com.muyeon.app.ui.shopdm.ChatRoomOrigin? = null,
    // ★ 2026-12-06 상대가 브랜드 쪽이면 간판(손님 쪽만). 옛 서버·브랜드 아닌 방은 null.
    val counterpartBrand: ChatBrand? = null,
    // ★ 2026-12-14 채팅 예약금 — 서버 스위치가 꺼져 있거나 옛 서버면 null(새 UI 전부 숨김).
    val deposit: com.muyeon.domain.model.deposit.RoomDeposit? = null,
    // ★ 2026-12-19 서버가 미리 만들어 둔 채팅 추천 칩. [hintsSupported] = 응답에 hints 칸이 있었나(옛 서버는 false → 예전 방식으로 묻는다).
    val hints: com.muyeon.app.ui.chat.chips.ChatHints? = null,
    val hintsSupported: Boolean = false,
) {
    companion object {
        /**
         * 잠긴 방 안내 띠 문구. 대타만 걸린 방([subRoom])은 같은 사유도 대타 말로 바꾼다(서버가 사유 코드를 같이 쓸 수 있다).
         */
        fun lockNotice(reason: String?, subRoom: Boolean = false): String = when {
            // ★ 2026-11-19 상대가 탈퇴했다 — 레슨·대타 방 모두 같은 문구.
            reason == "PEER_WITHDRAWN" -> "탈퇴한 회원이에요. 메시지를 보낼 수 없어요."
            subRoom -> subLockNotice(reason)
            else -> lessonLockNotice(reason)
        }

        private fun subLockNotice(reason: String?): String = when (reason) {
            "SUB_MATCHED_OTHER", "MATCHED_OTHER" -> "다른 강사님으로 대타가 확정돼 대화가 끝났어요."
            "SUB_CLOSED", "SUB_DELETED", "CLOSED", "EXPIRED" -> "공고가 마감돼 대화가 끝났어요."
            "SUB_WITHDRAWN", "WITHDRAWN" -> "지원을 취소해 대화가 끝났어요."
            "SUB_CANCELED", "CANCELED" -> "대타 확정이 취소돼 대화가 끝났어요."
            else -> "대화가 종료된 채팅방이에요."
        }

        private fun lessonLockNotice(reason: String?): String = when (reason) {
            "CANCELED" -> "레슨 요청이 취소되어 대화가 종료됐어요."
            "MATCHED_OTHER" -> "다른 강사님으로 레슨이 정해져 대화가 종료됐어요."
            "EXPIRED" -> "레슨 요청 기간이 끝나 대화가 종료됐어요."
            else -> "대화가 종료된 채팅방이에요."
        }

        fun from(o: JSONObject) = ChatRoomDetail(
            roomId = o.optInt("roomId"),
            type = o.stringOrNull("type"),
            spaceId = o.intOrNull("spaceId"),
            opponent = ChatOpponent.from(o.optJSONObject("opponent")),
            opponentLastReadAt = o.stringOrNull("opponentLastReadAt"),
            muted = o.boolOrNull("muted"),
            quoteContext = ChatQuoteContext.from(o.optJSONObject("quoteContext")),
            lessonSchedule = ChatLessonSchedule.from(o.optJSONObject("lessonSchedule")),
            progress = o.optJSONObject("progress")?.let { ChatLessonProgress.from(it) },
            lessonCycles = o.optJSONArray("lessonCycles")?.map { ChatLessonCycle.from(it) },
            lastSeq = o.intOrNull("lastSeq"),
            pendingProposal = o.optJSONObject("pendingProposal")?.let { ChatPendingProposal.from(it) },
            hasPendingProposal = o.boolOrNull("hasPendingProposal"),
            locked = o.optBoolean("locked", false),
            lockReason = o.stringOrNull("lockReason"),
            reRequest = ChatReRequest.from(o.optJSONObject("reRequest")),
            locksAt = o.stringOrNull("locksAt"),
            pair = o.stringOrNull("pair"),
            myRole = o.stringOrNull("myRole"),
            contact = ChatContact.from(o.optJSONObject("contact")),
            subContexts = ChatSubContext.listFrom(o),
            opponentResponse = ChatOpponentResponse.from(o.optJSONObject("opponentResponse")),
            myRequestState = com.muyeon.app.ui.shopdm.ChatRequestStates.of(o.stringOrNull("myRequestState")),
            origin = com.muyeon.app.ui.shopdm.ChatRoomOrigin.from(o.optJSONObject("origin")),
            counterpartBrand = ChatBrand.from(o.optJSONObject("counterpartBrand")),
            deposit = com.muyeon.app.ui.chat.deposit.DepositJson.room(o.optJSONObject("deposit")),
            hints = com.muyeon.app.ui.chat.chips.ChatHints.from(o.optJSONObject("hints")),
            hintsSupported = o.has("hints"),
        )
    }
}

/** ★ 2026-11-26 상대 평소 응답 시간(GET /chat/rooms/:id 의 opponentResponse). label 이 비면 null. */
data class ChatOpponentResponse(val label: String, val minutes: Int) {
    companion object {
        fun from(o: JSONObject?): ChatOpponentResponse? {
            val label = o?.stringOrNull("label")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            return ChatOpponentResponse(label, o.optInt("minutes", 0))
        }
    }
}

/** ★ 2026-11-14 상대 연락처 공개(채택하면 서로 공개, 서버 common/contact-disclosure). 공개가 아니면 phone=null. */
data class ChatContact(val revealed: Boolean, val phone: String?, val reason: String?) {
    companion object {
        val HIDDEN = ChatContact(false, null, null)
        fun from(o: JSONObject?): ChatContact {
            if (o == null) return HIDDEN
            val phone = o.stringOrNull("phone")?.takeIf { it.isNotBlank() }
            return if (o.optBoolean("revealed", false) && phone != null) ChatContact(true, phone, o.stringOrNull("reason")) else HIDDEN
        }
    }
}

/**
 * 잠긴 방에서 같은 강사에게 다시 레슨 요청(GET /chat/rooms/:id 의 reRequest, 2026-11-07 서버부터).
 *  teacherId 가 없거나 0 이면 버튼을 띄울 수 없어 null 로 본다.
 */
data class ChatReRequest(val teacherId: Int, val categoryId: String?, val quoteId: Int) {
    companion object {
        fun from(o: JSONObject?): ChatReRequest? {
            val t = o?.intOrNull("teacherId") ?: return null
            if (t <= 0) return null
            return ChatReRequest(t, o.stringOrNull("categoryId"), o.optInt("quoteId"))
        }
    }
}

/**
 * 대기 중 레슨 약속 제안(GET /chat/rooms/:id 의 pendingProposal) — iOS ChatRoomDetail.pendingProposal.
 *  본문은 LESSON_PROPOSAL 메시지 content 와 같은 형식이라 [LessonProposalBubble] 에 JSON 원문 그대로 넘긴다.
 *  [isProposer] 는 서버가 판정한 "열람자가 제안자인지" 값이다(견적 없는 방에서 역할 오판 방지).
 */
data class ChatPendingProposal(val json: String, val proposalId: Int, val isProposer: Boolean) {
    companion object {
        fun from(o: JSONObject) = ChatPendingProposal(
            json = o.toString(),
            proposalId = o.optInt("proposalId"),
            isProposer = o.optBoolean("isProposer", false),
        )
    }
}

/** 메시지 발신자(소켓 new-message 에 포함. REST 메시지엔 senderId 만). */
data class ChatSender(val id: Int, val name: String?, val nickname: String?) {
    val displayName: String get() = nickname ?: name ?: "상대"

    companion object {
        fun from(o: JSONObject?): ChatSender? = o?.let {
            ChatSender(it.optInt("id"), it.stringOrNull("name"), it.stringOrNull("nickname"))
        }
    }
}

/** 이모지 반응 집계(emoji별 개수 + 내가 눌렀는지). */
data class ChatReaction(val emoji: String, val count: Int, val mine: Boolean) {
    companion object {
        fun from(o: JSONObject) = ChatReaction(o.optString("emoji"), o.optInt("count"), o.optBoolean("mine", false))
    }
}

/** 답장 미리보기(인용 버블). */
data class ChatReplyPreview(val id: Int, val content: String?, val senderName: String?) {
    companion object {
        fun from(o: JSONObject?): ChatReplyPreview? = o?.let {
            ChatReplyPreview(it.optInt("id"), it.stringOrNull("content"), it.stringOrNull("senderName"))
        }
    }
}

/** 채팅 메시지. REST/소켓 공통 — sender 는 소켓에서만 온다. */
data class ChatMessage(
    val id: Int,
    val roomId: Int,
    val senderId: Int,
    val type: String,
    val content: String,
    val imageUrl: String?,
    val replyToId: Int?,
    val editedAt: String?,
    val deletedAt: String?,
    val replyTo: ChatReplyPreview?,
    val createdAt: String?,
    val sender: ChatSender?,
    val surveyDone: Boolean?,
    val surveySeq: Int?,
    val surveySentAt: String?,
    val surveyRevision: Int?,
    val surveyRespondedAt: String?,
    val surveyUpdatedAt: String?,
    val reactions: List<ChatReaction>?,
    val seq: Int? = null,             // 방 안 순번(1..N). 구버전 서버·백필 전 행은 null
    val clientMsgId: String? = null,  // 보낸 기기가 붙인 UUID — 전송 대기 말풍선과 짝을 맞추는 키
    val forwardedFromId: Int? = null, // ★ 12-05 전달된 메시지면 원래 메시지 id(옛 서버는 null)
    /** ★ 12-05 링크 카드 정보(JSON 글). 새 서버는 content 에 사람이 읽는 글을, 카드는 card 칸으로 따로 준다. */
    val cardJson: String? = null,
    /** ★ 12-06 보낸 사람이 이 방의 브랜드 쪽이면 간판(손님 화면만). 옛 서버는 null. */
    val senderBrand: ChatBrand? = null,
) {
    /** 말풍선 위 보낸 사람 이름 — 브랜드 간판이 있으면 브랜드 이름. */
    val senderLabel: String? get() = senderBrand?.name ?: sender?.displayName

    val isDeleted: Boolean get() = deletedAt != null
    val isEdited: Boolean get() = editedAt != null

    /** 여러 장 이미지는 콤마 joined 문자열로 온다(iOS sendImage 규약). */
    val imageUrls: List<String>
        get() = imageUrl?.split(",")?.mapNotNull { it.trim().ifEmpty { null } } ?: emptyList()

    companion object {
        fun from(o: JSONObject) = ChatMessage(
            id = o.optInt("id"),
            roomId = o.optInt("roomId"),
            senderId = o.optInt("senderId"),
            type = o.optString("type").ifEmpty { "TEXT" },
            content = o.optString("content"),
            imageUrl = o.stringOrNull("imageUrl"),
            replyToId = o.intOrNull("replyToId"),
            editedAt = o.stringOrNull("editedAt"),
            deletedAt = o.stringOrNull("deletedAt"),
            replyTo = ChatReplyPreview.from(o.optJSONObject("replyTo")),
            createdAt = o.stringOrNull("createdAt"),
            sender = ChatSender.from(o.optJSONObject("sender")),
            surveyDone = o.boolOrNull("surveyDone"),
            surveySeq = o.intOrNull("surveySeq"),
            surveySentAt = o.stringOrNull("surveySentAt"),
            surveyRevision = o.intOrNull("surveyRevision"),
            surveyRespondedAt = o.stringOrNull("surveyRespondedAt"),
            surveyUpdatedAt = o.stringOrNull("surveyUpdatedAt"),
            reactions = o.optJSONArray("reactions")?.map { ChatReaction.from(it) },
            seq = o.intOrNull("seq")?.takeIf { it > 0 },
            clientMsgId = o.stringOrNull("clientMsgId"),
            forwardedFromId = o.intOrNull("forwardedFromId")?.takeIf { it > 0 },
            cardJson = o.optJSONObject("card")?.toString(),
            senderBrand = ChatBrand.from(o.optJSONObject("senderBrand")),
        )

        /** 화면 정렬 기준 — 둘 다 순번이 있으면 순번, 아니면 id(서버 auto_increment). */
        val displayOrder: Comparator<ChatMessage> = Comparator { a, b ->
            val sa = a.seq
            val sb = b.seq
            if (sa != null && sb != null && sa != sb) sa.compareTo(sb) else a.id.compareTo(b.id)
        }
    }
}

/**
 * GET /chat/rooms/:id/messages — 두 가지 응답 형식을 함께 받는다.
 *  - page 방식(구버전 호환): { total, page, limit, messages }
 *  - 순번 방식(afterSeq·beforeSeq·cursor=seq): { messages, hasMore, lastSeq } — 항상 오래된 순
 *  순번 파라미터를 보냈는데 [lastSeq] 가 null 이면 서버가 순번 조회를 지원하지 않는 구버전이다.
 */
data class ChatMessagesResponse(
    val total: Int,
    val page: Int,
    val limit: Int,
    val messages: List<ChatMessage>,
    val hasMore: Boolean? = null,
    val lastSeq: Int? = null,
) {
    val isSeqMode: Boolean get() = lastSeq != null

    companion object {
        fun from(o: JSONObject) = ChatMessagesResponse(
            total = o.optInt("total"), page = o.optInt("page"), limit = o.optInt("limit"),
            messages = o.optJSONArray("messages")?.map { ChatMessage.from(it) } ?: emptyList(),
            hasMore = o.boolOrNull("hasMore"),
            lastSeq = o.intOrNull("lastSeq"),
        )
    }
}

/** 빠른 답변 칩(백엔드 chat_quick_replies). */
data class ChatQuickReply(val id: Int, val text: String, val icon: String?) {
    companion object {
        fun from(o: JSONObject) = ChatQuickReply(o.optInt("id"), o.optString("text"), o.stringOrNull("icon"))
    }
}

/** 내가 차단한 사용자 — GET /me/blocks. 채팅 목록 우측 상단에서 해제한다. */
data class BlockedUser(
    val userId: Int,
    val name: String,
    val image: String?,
    val blockedAt: String?,
) {
    companion object {
        fun from(o: JSONObject) = BlockedUser(
            o.optInt("userId"),
            o.stringOrNull("name") ?: "회원",
            o.stringOrNull("image"),
            o.stringOrNull("blockedAt"),
        )
    }
}
