package com.muyeon.domain.model.community

/**
 * 커뮤니티 — muyeon-backend community.service.ts(listPage·findOne·commentsPage).
 *   익명 글은 폐지됐지만 옛 글은 authorName "익명" · authorId 없음으로 온다.
 */
data class CommunityAuthor(
    val id: Long?,
    val name: String?,
    val image: String?,
    /** 강사면 아바타 누름 → 강사 프로필(웹 openTeacherProfile). */
    val isTeacher: Boolean,
)

/** 목록 한 줄. */
data class CommunityPostSummary(
    val id: Long,
    val category: String?,
    val title: String,
    val image: String?,
    val author: CommunityAuthor,
    val likeCount: Int,
    val commentCount: Int,
    val createdAt: String?,
)

/** 글 상세(댓글 제외 — 댓글은 따로 커서로 받는다). */
data class CommunityPost(
    val summary: CommunityPostSummary,
    val body: String,
    val images: List<String>,
    val viewCount: Int,
    val likedByMe: Boolean,
    val scrappedByMe: Boolean,
    val isAnonymous: Boolean,
    /** 내 글(작성자 id = 내 id). */
    val isMine: Boolean,
)

/** 댓글·답글. [deleted] 면 본문은 서버 문구("삭제된 댓글입니다.")이고 작성자는 비어 있다. */
data class CommunityComment(
    val id: Long,
    val parentId: Long?,
    val author: CommunityAuthor,
    val body: String,
    val likeCount: Int,
    val likedByMe: Boolean,
    val deleted: Boolean,
    val createdAt: String?,
    /** 최상위 댓글만 — 보이는 답글 수. */
    val replyCount: Int,
    val isAnonymous: Boolean,
    val isMine: Boolean,
    /** ★ 12-05 스타일 댓글 태그 — 서버가 저장한 태그된 사람(본문에 "@이름" 이 남은 것만). 옛 댓글·커뮤니티 댓글은 빈 목록. */
    val mentions: List<CommentMention> = emptyList(),
)

/** ★ 12-05 댓글 태그 한 사람 — 서버 mentions: [{ id, name }]. */
data class CommentMention(val id: Long, val name: String)

/** 좋아요 토글 결과(서버 { liked, likeCount }). */
data class LikeResult(val liked: Boolean, val likeCount: Int)

/** 카테고리 코드 — 웹 constants/communityCategories.js 와 같은 순서(이름은 앱 strings.xml). */
object CommunityCategory {
    val ALL_CODES = listOf("QUESTION", "CHAT", "ACADEMY_REVIEW", "SHOW_REVIEW", "MEETING", "MARKET")
}

/**
 * ★ 12-05 스타일 댓글 태그 규칙 — 서버 normalizeMentions(PACERA mentions.ts)와 같은 규칙을 앱에서도 먼저 적용한다.
 *   보낼 때: 같은 사람은 하나만, 본문에 "@이름" 이 남은 것만(골랐다가 글자를 지운 사람에게 알림이 가지 않게), 최대 [MAX].
 *   그릴 때: 긴 이름부터 자리를 잡는다(짧은 이름이 긴 이름 일부를 먼저 차지하지 않게).
 */
object CommentMentions {
    /** 한 댓글에 담는 태그 수(서버 API 약속 최대 10). */
    const val MAX = 10

    fun keep(body: String, picked: List<CommentMention>): List<CommentMention> =
        picked.filter { it.id > 0 && it.name.isNotBlank() }
            .distinctBy { it.id }
            .sortedByDescending { it.name.length }
            .filter { body.contains("@${it.name}") }
            .take(MAX)

    /** 본문 안 "@이름" 자리와 그 사람 id — 겹치지 않게, 긴 이름부터. 앞에서부터 순서로 돌려준다. */
    fun spans(body: String, mentions: List<CommentMention>): List<Pair<IntRange, Long>> {
        if (mentions.isEmpty() || body.isEmpty()) return emptyList()
        val taken = BooleanArray(body.length)
        val out = mutableListOf<Pair<IntRange, Long>>()
        for (m in mentions.filter { it.name.isNotEmpty() }.distinctBy { it.id }.sortedByDescending { it.name.length }) {
            val token = "@${m.name}"
            var from = 0
            while (true) {
                val at = body.indexOf(token, from)
                if (at < 0) break
                val end = at + token.length
                if ((at until end).none { taken[it] }) {
                    for (k in at until end) taken[k] = true
                    out += (at until end) to m.id
                }
                from = at + 1
            }
        }
        return out.sortedBy { it.first.first }
    }
}
