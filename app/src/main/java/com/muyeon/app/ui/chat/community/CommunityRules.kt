package com.muyeon.app.ui.chat.community

import org.json.JSONObject

/**
 * ★ 2026-12-04 커뮤니티 오픈채팅 — 화면과 떼어 둔 순수 규칙(단위 테스트 대상).
 *  닉네임 검사 · 입력 한도 · 만들기 임시 저장본 · 내 방 목록 고치기 · 보내는 중 말풍선 합치기 · 커서 페이징 · 연타 막기.
 */

/** 서버 community-chat.rules.ts 와 같은 한도. */
object CommunityLimits {
    const val NAME_MAX = 30
    const val INTRO_MAX = 200
    const val MEMBERS_MIN = 2
    const val MEMBERS_MAX = 100
}

/** 익명 닉네임 — 서버 cleanAnonName 과 같은 규칙(20자, 링크·전화번호 금지). 비우면 서버가 랜덤으로 채운다. */
object CommunityAnonName {
    const val MAX = 20

    /** 서버 cleanAnonName 정규식 그대로. */
    private val FORBIDDEN = Regex("""(https?:|www\.|\d{3,4}[-\s.]?\d{4})""", RegexOption.IGNORE_CASE)

    enum class Problem { TOO_LONG, INVALID }

    /** 문제가 있으면 그 종류, 괜찮으면 null. 서버처럼 앞뒤 공백을 빼고 연속 공백은 하나로 본다. 글자 수는 코드 포인트 기준. */
    fun problem(s: String): Problem? {
        val t = s.trim().replace(Regex("\\s+"), " ")
        if (t.codePointCount(0, t.length) > MAX) return Problem.TOO_LONG
        if (FORBIDDEN.containsMatchIn(t)) return Problem.INVALID
        return null
    }

    /** 입력 중 길이 자르기(코드 포인트 기준, 이모지가 반쪽 나지 않게). */
    fun clip(s: String, max: Int = MAX): String =
        if (s.codePointCount(0, s.length) <= max) s else s.substring(0, s.offsetByCodePoints(0, max))

    /** "턴 도는 발레리나" — 형용사·명사 목록은 문자열 리소스(쉼표 구분)에서 받는다. */
    fun random(adjectives: String, nouns: String): String {
        val a = adjectives.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val n = nouns.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        return listOfNotNull(a.randomOrNull(), n.randomOrNull()).joinToString(" ").trim()
    }
}

/** 만들기 임시 저장본 — 앱을 꺼도 남는다(SharedPreferences JSON). 고치기 모드는 쓰지 않는다. */
data class CommunityCreateDraft(
    val name: String = "",
    val intro: String = "",
    val topic: String = CommunityTopic.FREE.name,
    val maxMembers: Int = CommunityLimits.MEMBERS_MAX,
    val entryMode: String = CommunityEntryMode.BOTH.name,
    val display: String = CommunityDisplayMode.ANON.name,
    val anonName: String = "",
    val avatar: String = "c1",
) {
    /** 이름이나 소개를 쓴 적이 있으면 '쓰던 내용'(나가기 팝업·저장 대상). */
    val hasContent: Boolean get() = name.isNotBlank() || intro.isNotBlank()

    fun toJson(): String = JSONObject()
        .put("name", name).put("intro", intro).put("topic", topic).put("maxMembers", maxMembers)
        .put("entryMode", entryMode).put("display", display).put("anonName", anonName).put("avatar", avatar)
        .toString()

    companion object {
        fun fromJson(s: String?): CommunityCreateDraft? = runCatching {
            if (s.isNullOrBlank()) return null
            val o = JSONObject(s)
            CommunityCreateDraft(
                name = o.lenientStr("name").orEmpty(),
                intro = o.lenientStr("intro").orEmpty(),
                topic = CommunityTopic.from(o.lenientStr("topic")).name,
                maxMembers = (o.lenientInt("maxMembers") ?: CommunityLimits.MEMBERS_MAX)
                    .coerceIn(CommunityLimits.MEMBERS_MIN, CommunityLimits.MEMBERS_MAX),
                entryMode = CommunityEntryMode.from(o.lenientStr("entryMode")).name,
                display = if (o.lenientStr("display") == CommunityDisplayMode.PROFILE.name) CommunityDisplayMode.PROFILE.name else CommunityDisplayMode.ANON.name,
                anonName = o.lenientStr("anonName").orEmpty(),
                avatar = CommunityAvatarKey.normalized(o.lenientStr("avatar")),
            )
        }.getOrNull()
    }
}

/** 임시 저장 자리 — 앱은 SharedPreferences, 테스트는 메모리. */
interface CommunityDraftStore {
    fun read(): String?
    fun write(value: String?)
}

/** 저장본 읽기·쓰기 규칙 — 쓴 내용이 없으면 지운다. */
class CommunityDraftRepo(private val store: CommunityDraftStore) {
    fun load(): CommunityCreateDraft? = CommunityCreateDraft.fromJson(store.read())

    fun save(d: CommunityCreateDraft) = store.write(if (d.hasContent) d.toJson() else null)

    fun clear() = store.write(null)
}

class PrefsCommunityDraftStore(context: android.content.Context) : CommunityDraftStore {
    private val prefs = context.applicationContext.getSharedPreferences("community_chat", android.content.Context.MODE_PRIVATE)
    override fun read(): String? = prefs.getString(KEY, null)
    override fun write(value: String?) {
        prefs.edit().apply { if (value == null) remove(KEY) else putString(KEY, value) }.apply()
    }

    private companion object {
        const val KEY = "createDraft"
    }
}

/**
 * [내 방] 목록 고치기 — 방에서 돌아오거나 소켓 신호가 오면 바뀐 줄만 고친다(재조회 없이).
 *  결과 needsReload = 목록에 없는 방 신호(다른 기기에서 막 들어감 등) → 서버 기준으로 다시 읽어야 함.
 */
object CommunityMineReducer {
    data class Result(val rooms: List<CommunityRoomCard>, val needsReload: Boolean = false)

    /** community-room-updated — 미리보기·안 읽은 수. unreadCount 가 오면 절대값(읽음), 아니면 +delta(보고 있는 방 제외). */
    fun apply(rooms: List<CommunityRoomCard>, u: CommunityRoomUpdate, activeRoomId: Int?): Result {
        val i = rooms.indexOfFirst { it.roomId == u.roomId }
        if (i < 0) return Result(rooms, needsReload = u.unreadCount == null)
        var r = rooms[i]
        u.lastMessage?.let { r = r.copy(lastMessage = it) }
        u.lastMessageAt?.let { r = r.copy(lastMessageAt = it) }
        u.lastSeq?.takeIf { it > r.lastSeq }?.let { r = r.copy(lastSeq = it) }
        r = when {
            u.unreadCount != null -> r.copy(unreadCount = u.unreadCount.coerceAtLeast(0))
            u.roomId == activeRoomId -> r.copy(unreadCount = 0)
            u.unreadDelta != null -> r.copy(unreadCount = r.unreadCount + u.unreadDelta.coerceAtLeast(0))
            else -> r
        }
        val list = rooms.toMutableList()
        if (u.lastMessageAt != null) {
            // 새 글이 온 방은 맨 위로.
            list.removeAt(i)
            list.add(0, r)
        } else {
            list[i] = r
        }
        return Result(list)
    }

    /** 방에 들어감·만듦 — 맨 위에(안 읽음 0). */
    fun upsert(rooms: List<CommunityRoomCard>, s: CommunityRoomState): List<CommunityRoomCard> {
        val base = rooms.firstOrNull { it.roomId == s.roomId }
            ?: CommunityRoomCard(roomId = s.roomId, name = s.name, joined = true)
        val card = base.copy(
            name = s.name, intro = s.intro, topic = s.topic, coverUrl = s.coverUrl,
            memberCount = s.memberCount, maxMembers = s.maxMembers, entryMode = s.entryMode,
            joined = true, unreadCount = 0,
        )
        return listOf(card) + rooms.filterNot { it.roomId == s.roomId }
    }

    /** 방 정보가 바뀜(이름·인원 등) — 그 줄만, 자리는 그대로. 목록에 없으면 그대로. */
    fun update(rooms: List<CommunityRoomCard>, s: CommunityRoomState): List<CommunityRoomCard> = rooms.map {
        if (it.roomId != s.roomId) it
        else it.copy(name = s.name, intro = s.intro, topic = s.topic, coverUrl = s.coverUrl, memberCount = s.memberCount, maxMembers = s.maxMembers, entryMode = s.entryMode)
    }

    fun remove(rooms: List<CommunityRoomCard>, roomId: Int): List<CommunityRoomCard> = rooms.filterNot { it.roomId == roomId }

    /** 읽음 — 이미 0 이면 같은 목록(화면 다시 그리지 않음). */
    fun markRead(rooms: List<CommunityRoomCard>, roomId: Int): List<CommunityRoomCard> {
        val i = rooms.indexOfFirst { it.roomId == roomId }
        if (i < 0 || rooms[i].unreadCount == 0) return rooms
        return rooms.toMutableList().also { it[i] = it[i].copy(unreadCount = 0) }
    }

    fun setMuted(rooms: List<CommunityRoomCard>, roomId: Int, muted: Boolean): List<CommunityRoomCard> =
        rooms.map { if (it.roomId == roomId && it.muted != muted) it.copy(muted = muted) else it }

    /** 칩 배지 — 알림 끈 방은 세지 않는다. */
    fun unreadTotal(rooms: List<CommunityRoomCard>): Int = rooms.filter { !it.muted }.sumOf { it.unreadCount }
}

/** [둘러보기] 목록 고치기 — 방에서 돌아오면 그 줄만. */
object CommunityBrowseReducer {
    fun markJoined(rooms: List<CommunityRoomCard>, s: CommunityRoomState) =
        rooms.map { if (it.roomId == s.roomId) it.copy(joined = true, memberCount = s.memberCount) else it }

    fun markLeft(rooms: List<CommunityRoomCard>, roomId: Int) =
        rooms.map { if (it.roomId == roomId) it.copy(joined = false, memberCount = (it.memberCount - 1).coerceAtLeast(0)) else it }

    fun update(rooms: List<CommunityRoomCard>, s: CommunityRoomState) = rooms.map {
        if (it.roomId != s.roomId) it
        else it.copy(name = s.name, intro = s.intro, topic = s.topic, memberCount = s.memberCount, maxMembers = s.maxMembers, entryMode = s.entryMode)
    }

    /** 다음 쪽 붙이기 — 이미 있는 방은 빼고. */
    fun append(rooms: List<CommunityRoomCard>, more: List<CommunityRoomCard>): List<CommunityRoomCard> {
        val have = rooms.mapTo(HashSet()) { it.roomId }
        return rooms + more.filter { have.add(it.roomId) }
    }
}

/** 방 메시지 합치기 — 같은 글(id) 또는 내가 보낸 말풍선(clientMsgId)은 하나로. */
object CommunityMessageMerge {
    data class Result(val messages: List<CommunityMessage>, val resolvedPendingIds: Set<Int>)

    fun merge(current: List<CommunityMessage>, incoming: List<CommunityMessage>): Result {
        if (incoming.isEmpty()) return Result(current, emptySet())
        val list = current.toMutableList()
        val resolved = mutableSetOf<Int>()
        for (m in incoming) {
            val same = list.indexOfFirst { it.id == m.id }
            if (same >= 0) { list[same] = m; continue }
            val cid = m.clientMsgId
            if (cid != null) {
                val p = list.indexOfFirst { it.isPending && it.clientMsgId == cid }
                if (p >= 0) {
                    resolved += list[p].id
                    list[p] = m
                    continue
                }
            }
            list += m
        }
        return Result(list.sortedWith(CommunityMessage.displayOrder), resolved)
    }

    /** 같은 id 를 바꿔 끼운다(수정·삭제 신호). 목록에 없으면 null. */
    fun replace(current: List<CommunityMessage>, m: CommunityMessage): List<CommunityMessage>? {
        val i = current.indexOfFirst { it.id == m.id }
        if (i < 0) return null
        return current.toMutableList().also { it[i] = m }
    }

    /** 가장 큰 순번(빈 곳 채우기 기준). */
    fun lastSeq(messages: List<CommunityMessage>): Int = messages.mapNotNull { it.seq }.maxOrNull() ?: 0

    fun firstSeq(messages: List<CommunityMessage>): Int? = messages.mapNotNull { it.seq }.minOrNull()

    /** 연속 묶음의 첫 줄인가(얼굴·이름을 보일 줄) — 바로 앞 글이 없거나 시스템이거나 보낸 사람이 다르면. */
    fun showsHead(prev: CommunityMessage?, m: CommunityMessage): Boolean =
        prev == null || prev.isSystem || prev.sender?.memberId != m.sender?.memberId
}

/**
 * 커서 페이징 상태 — 같은 커서는 한 번만, 읽는 중이면 무시, 마지막 쪽에서 멈춤, 실패하면 다시 시도 가능, 새로고침은 1쪽부터.
 *  화면(ViewModel)은 [begin] 이 돌려준 커서로만 요청한다.
 */
class CommunityCursorPager {
    var cursor: String? = null
        private set
    var hasMore: Boolean = false
        private set
    var loading: Boolean = false
        private set
    var failed: Boolean = false
        private set
    private val requested = mutableSetOf<String>()

    /** 1쪽 결과 — 처음부터. */
    fun reset(firstPageCursor: String?, more: Boolean) {
        requested.clear()
        cursor = firstPageCursor
        hasMore = more && firstPageCursor != null
        loading = false
        failed = false
    }

    /** 다음 쪽을 요청해도 되면 그 커서, 아니면 null. */
    fun begin(): String? {
        val c = cursor ?: return null
        if (!hasMore || loading || c in requested) return null
        requested += c
        loading = true
        failed = false
        return c
    }

    fun succeed(nextCursor: String?, more: Boolean) {
        loading = false
        cursor = nextCursor
        hasMore = more && nextCursor != null && nextCursor !in requested
    }

    /** 실패 — 같은 커서를 다시 요청할 수 있게. */
    fun fail(c: String) {
        loading = false
        failed = true
        requested -= c
    }
}

/** 연타·중복 이동 막기 — 마지막 통과 뒤 [intervalMs] 안의 누름은 버린다. */
class CommunityTapGuard(private val intervalMs: Long = 600L, private val now: () -> Long = { android.os.SystemClock.elapsedRealtime() }) {
    private var last = Long.MIN_VALUE / 2

    fun pass(): Boolean {
        val t = now()
        if (t - last < intervalMs) return false
        last = t
        return true
    }
}

/**
 * ★ 2026-12-04 말풍선 자리 규칙 — 카톡 오픈채팅 녹화 분석(docs/community-chat-ux-spec 2-3·5절).
 *  간격: 같은 사람 이어짐 5 · 사람 바뀜(시스템 포함) 14. 시각: 묶음(같은 사람 · 같은 분)의 마지막 말풍선에만.
 *  시각 칸은 말풍선 옆 고정 자리라 보이든 말든 줄 높이·말풍선 폭이 바뀌지 않는다(화면은 투명도만 바꾼다).
 */
object CommunityBubbleLayout {
    const val GAP_SAME_DP = 5
    const val GAP_CHANGE_DP = 14

    /** 같은 분(분 단위)에 쓴 글인가 — 시각을 모르면 다른 분으로 본다. */
    fun sameMinute(a: String?, b: String?): Boolean {
        val ta = com.muyeon.app.ui.quote.QuoteUi.parseDate(a) ?: return false
        val tb = com.muyeon.app.ui.quote.QuoteUi.parseDate(b) ?: return false
        return Math.floorDiv(ta, 60_000L) == Math.floorDiv(tb, 60_000L)
    }

    /** 시각을 보일 말풍선인가 — 다음 글이 없거나 · 시스템이거나 · 다른 사람이거나 · 다른 분이면 묶음의 마지막. */
    fun showsTime(m: CommunityMessage, next: CommunityMessage?): Boolean {
        if (m.isSystem) return false
        if (next == null || next.isSystem) return true
        if (next.sender?.memberId != m.sender?.memberId) return true
        return !sameMinute(m.createdAt, next.createdAt)
    }

    /** 말풍선 위 간격(dp) — 맨 위 0, 같은 사람 이어짐 5, 그 밖 14. */
    fun gapAbove(prev: CommunityMessage?, m: CommunityMessage): Int = when {
        prev == null -> 0
        prev.isSystem || m.isSystem -> GAP_CHANGE_DP
        CommunityMessageMerge.showsHead(prev, m) -> GAP_CHANGE_DP
        else -> GAP_SAME_DP
    }

    /**
     * 목록 key — 보내는 중 말풍선이 저장본으로 바뀌어도(id 가 바뀜) 같은 자리로 남게 clientMsgId 를 먼저 쓴다.
     *  같은 clientMsgId 가 둘 이상이면(서버 중복 저장) 두 번째부터 id 로 — LazyColumn key 중복은 앱을 죽인다.
     */
    fun itemKeys(messages: List<CommunityMessage>): List<String> {
        val used = HashSet<String>()
        return messages.map { m ->
            val byCid = m.clientMsgId?.takeIf { it.isNotBlank() }?.let { "c:$it" }
            if (byCid != null && used.add(byCid)) byCid else "i:${m.id}".also { used.add(it) }
        }
    }
}

/**
 * ★ 2026-12-04 방 목록 스크롤 규칙(아래에서 위로 쌓는 목록 — 0번이 맨 아래).
 *  맨 아래로 버튼은 바닥에서 한 화면 이상 올라갔을 때만 보인다. 새 글은 내 글이거나 바닥 근처면 따라 내려가고,
 *  위를 읽는 중이면 같은 자리에 새 메시지 알림만 띄운다(목록을 움직이지 않는다).
 */
object CommunityScrollRules {
    /**
     * 바닥에서 떨어진 거리(px) 추정 — 0번이 보이면 그 칸이 바닥에서 밀려난 만큼, 아니면 보이는 칸의 평균 높이로 앞 칸들을 어림한다.
     * @param firstIndex 맨 아래 보이는 칸 번호(reverseLayout 의 firstVisibleItemIndex)
     * @param firstOffset 그 칸이 아래로 가려진 px
     */
    fun distanceFromBottom(firstIndex: Int, firstOffset: Int, visibleSizes: List<Int>): Float {
        if (firstIndex <= 0) return firstOffset.toFloat().coerceAtLeast(0f)
        val avg = visibleSizes.filter { it > 0 }.takeIf { it.isNotEmpty() }?.average()?.toFloat() ?: 0f
        return firstIndex * avg + firstOffset
    }

    fun showsJumpDown(firstIndex: Int, firstOffset: Int, visibleSizes: List<Int>, viewportPx: Int): Boolean =
        viewportPx > 0 && distanceFromBottom(firstIndex, firstOffset, visibleSizes) >= viewportPx

    /** 새 글이 붙었을 때 바닥으로 따라갈지 — 내 글이면 늘, 남의 글은 한 화면 안쪽(맨 아래로 버튼이 안 보일 때)만. */
    fun followsNew(mine: Boolean, awayFromBottom: Boolean): Boolean = mine || !awayFromBottom
}
