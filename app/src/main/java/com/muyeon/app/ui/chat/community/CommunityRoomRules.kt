package com.muyeon.app.ui.chat.community

import com.muyeon.app.ui.chat.community.poll.CommunityPoll
import com.muyeon.app.ui.chat.community.poll.CommunityPollRules

/**
 * ★ 2026-12-05 커뮤니티 방 PACERA 옮기기 — 화면과 떼어 둔 순수 규칙(단위 테스트 대상).
 *  사진 격자 줄 · 한 장 칸 크기 · 읽음 숫자 · 투표 방송 합치기 · 답장 한 줄.
 */

/** 사진 말풍선(PACERA imageGrid) — 폭 240, 간격 1, 줄 높이 = 가장 많은 칸 기준 정사각. */
object CommunityImageGrid {
    const val GRID_WIDTH_DP = 240f
    const val GAP_DP = 1f
    const val SINGLE_MAX_W = 220f
    const val SINGLE_MAX_H = 280f

    /** 줄 구성: 2[2] 3[3] 4[2,2] 5[3,2] 6[3,3] 7[3,2,2] 8[3,3,2] 9[3,3,3] 10[4,3,3]. 0 이하는 빈 목록. */
    fun rows(n: Int): List<Int> = when {
        n <= 0 -> emptyList()
        n == 1 -> listOf(1)
        n == 2 -> listOf(2)
        n == 3 -> listOf(3)
        n == 4 -> listOf(2, 2)
        n == 5 -> listOf(3, 2)
        n == 6 -> listOf(3, 3)
        n == 7 -> listOf(3, 2, 2)
        n == 8 -> listOf(3, 3, 2)
        n == 9 -> listOf(3, 3, 3)
        else -> listOf(4, 3, 3)
    }

    /** 줄 높이 — 가장 많은 칸 수 기준 정사각(칸이 적은 줄은 가로로 넓다). */
    fun cellHeight(n: Int): Float {
        val maxCols = rows(n).maxOrNull() ?: 1
        return (GRID_WIDTH_DP - GAP_DP * (maxCols - 1)) / maxCols
    }

    /**
     * 한 장 칸(PACERA singleImageBox) — 220×280 안에 원래 비율. 너무 긴 세로(3:4 보다)·넓은 가로(2:1 보다)는 그 비율까지만.
     *  비율을 모르면(아직 못 읽음) 220×220.
     * @param aspect 가로/세로
     */
    fun singleBox(aspect: Float?): Pair<Float, Float> {
        if (aspect == null || aspect <= 0f || aspect.isNaN()) return SINGLE_MAX_W to SINGLE_MAX_W
        val a = aspect.coerceIn(0.75f, 2.0f)
        val h = SINGLE_MAX_W / a
        return if (h <= SINGLE_MAX_H) SINGLE_MAX_W to Math.round(h).toFloat()
        else Math.round(SINGLE_MAX_H * a).toFloat() to SINGLE_MAX_H
    }
}

/**
 * 읽음 숫자(계약 "Read counts") — 순번 S·보낸 사람 sender 인 글에 대해
 *  reads 안에서 보낸 사람을 빼고 읽은 순번이 S 보다 작은 사람 수. 0 이면 숨김, SYSTEM 은 없음.
 *  누가 읽었는지는 화면에 보이지 않는다(숫자만).
 */
object CommunityReadRules {
    fun unread(reads: Map<Int, Int>, m: CommunityMessage): Int {
        if (m.isSystem || m.isPending) return 0
        val seq = m.seq ?: return 0
        val sender = m.sender?.memberId
        return reads.count { (mid, read) -> mid != sender && read < seq }
    }

    /** community-read { memberId, seq } — 올라갈 때만 바꾼다(늦게 온 신호가 숫자를 되살리지 않게). 바뀌지 않으면 같은 맵. */
    fun apply(reads: Map<Int, Int>, memberId: Int, seq: Int): Map<Int, Int> {
        if (memberId <= 0) return reads
        val cur = reads[memberId]
        if (cur != null && cur >= seq) return reads
        return reads + (memberId to seq)
    }

    /** 참여자가 나감·내보내짐 — 방 상태를 다시 받으면 그 reads 로 바꾼다(여기선 합치지 않는다). */
    fun replace(fresh: Map<Int, Int>): Map<Int, Int> = fresh
}

/** 투표 메시지 고치기 — poll-updated 는 내 표가 비어 오니 가진 값을 지킨다. 해당 글이 없으면 같은 목록. */
object CommunityPollMerge {
    fun apply(messages: List<CommunityMessage>, poll: CommunityPoll): List<CommunityMessage> {
        var changed = false
        val out = messages.map { m ->
            val cur = m.poll
            if (cur != null && cur.id == poll.id || (cur == null && m.isPoll && m.content.trim() == poll.id.toString())) {
                changed = true
                m.copy(poll = CommunityPollRules.mergeBroadcast(cur, poll))
            } else m
        }
        return if (changed) out else messages
    }

    /** 내가 상세에서 투표함(결과로 받음) — 그 투표의 내 표만 바꾼다. */
    fun applyMine(messages: List<CommunityMessage>, pollId: Int, mine: List<Int>, fresh: CommunityPoll? = null): List<CommunityMessage> {
        var changed = false
        val out = messages.map { m ->
            val cur = m.poll
            if (cur != null && cur.id == pollId) {
                changed = true
                m.copy(poll = (fresh ?: cur).copy(myOptionIds = mine))
            } else m
        }
        return if (changed) out else messages
    }
}

/** 답장·알림 한 줄 — 사진이면 "사진", 투표면 "투표", 글이 없으면 "메시지"(문구는 화면이 넘긴다). */
object CommunityReplyRules {
    data class Labels(val photo: String, val poll: String, val message: String)

    fun snippet(type: String?, content: String?, labels: Labels): String = when (type) {
        "IMAGE" -> labels.photo
        "POLL" -> labels.poll
        else -> content?.takeIf { it.isNotBlank() }?.replace('\n', ' ') ?: labels.message
    }

    /** 답장할 수 있는 글 — 저장된(양수 id) 일반 글, 지우거나 가린 글 제외. */
    fun canReply(m: CommunityMessage): Boolean = m.id > 0 && !m.isSystem && !m.deleted && !m.blocked && !m.hidden

    /** 원문 찾기 — 받아 둔 목록에서 그 id 의 자리. 없으면 -1. */
    fun indexOf(messages: List<CommunityMessage>, id: Int): Int = messages.indexOfFirst { it.id == id }
}

/** 길게 누르기 시트에 띄울 행동(PACERA ChatMessageActionSheet.Options). */
data class CommunityMessageActions(
    val canReact: Boolean,
    val myReaction: String?,
    val canReply: Boolean,
    val canCopy: Boolean,
    val canSetNotice: Boolean,
    val canDelete: Boolean,
    val canReport: Boolean,
) {
    companion object {
        fun of(m: CommunityMessage, mine: Boolean, amOwner: Boolean): CommunityMessageActions {
            val addressable = m.id > 0 && !m.isSystem && !m.deleted && !m.blocked
            return CommunityMessageActions(
                canReact = addressable && !m.hidden,
                myReaction = m.reactions.firstOrNull { it.mine }?.emoji,
                canReply = CommunityReplyRules.canReply(m),
                canCopy = addressable && !m.hidden && m.type == "TEXT" && m.content.isNotBlank(),
                canSetNotice = addressable && amOwner && !m.hidden && m.type != "IMAGE",
                canDelete = addressable && mine,
                canReport = addressable && !mine,
            )
        }
    }
}

/** 방 주소(계약 "Room link") — 앱·웹 모두 이 주소로 그 방 커버(들어간 방이면 방)를 연다. */
object CommunityRoomLink {
    private val PATH = Regex("^/chat/community/(\\d+)/?$")

    fun of(roomId: Int): String = "https://muyeon.co.kr/chat/community/$roomId"

    /** 웹 경로 → 방 번호(없으면 null). */
    fun roomIdOf(path: String?): Int? = path?.substringBefore('?')?.let { PATH.find(it) }?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it > 0 }
}

/** 참여자 순서(PACERA 서랍) — 방장 먼저, 그다음 나, 나머지는 받은 순서. */
object CommunityMemberOrder {
    fun sort(members: List<CommunityMember>): List<CommunityMember> {
        fun rank(m: CommunityMember) = when { m.isOwner -> 0; m.isMe -> 1; else -> 2 }
        return members.withIndex().sortedWith(compareBy({ rank(it.value) }, { it.index })).map { it.value }
    }

    /** 서랍 카드에 바로 보일 수. 나머지는 [전체 보기]. */
    const val PREVIEW = 30
}
