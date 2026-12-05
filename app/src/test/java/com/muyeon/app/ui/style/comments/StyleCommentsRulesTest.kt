package com.muyeon.app.ui.style.comments

import androidx.compose.ui.graphics.Color
import com.muyeon.app.navigation.NativeRoutes
import com.muyeon.domain.model.community.CommentMention
import com.muyeon.domain.model.community.CommentMentions
import com.muyeon.domain.model.community.CommunityAuthor
import com.muyeon.network.dto.style.StyleCommentDto
import com.muyeon.network.dto.style.StyleMentionDto
import com.muyeon.network.dto.style.StyleMentionSearchDto
import com.muyeon.network.dto.style.StyleMentionUserDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** ★ 12-05 스타일 댓글 시트 — iOS StyleSheetDragRules·멘션 규칙·?commentId= 주소와 같은지. */
class StyleCommentsRulesTest {
    private val R = StyleSheetDragRules

    @Test fun handleZoneIsAlwaysSheet() {
        assertEquals(StyleSheetDragOwner.SHEET, R.owner(10f, 56f, listAtTop = false, dx = 50f, dy = -5f))
    }

    @Test fun bodyDragOnlyWhenListAtTopAndDown() {
        assertEquals(StyleSheetDragOwner.SHEET, R.owner(-1f, 0f, listAtTop = true, dx = 2f, dy = 12f))
        assertEquals(StyleSheetDragOwner.CONTENT, R.owner(-1f, 0f, listAtTop = false, dx = 2f, dy = 12f))
        assertEquals(StyleSheetDragOwner.CONTENT, R.owner(-1f, 0f, listAtTop = true, dx = 2f, dy = -12f))
        assertEquals(StyleSheetDragOwner.CONTENT, R.owner(-1f, 0f, listAtTop = true, dx = 12f, dy = 12f))
    }

    @Test fun finishUsesProjectedThresholds() {
        val f = { p: Float, exp: Boolean -> R.finish(p, exp, base = if (exp) 900f else 600f, medium = 600f, expandAt = -80f, closeAt = 120f) }
        assertEquals(StyleSheetDragRules.Finish.EXPAND, f(-81f, false))
        assertEquals(StyleSheetDragRules.Finish.STAY, f(-80f, false))
        assertEquals(StyleSheetDragRules.Finish.STAY, f(120f, false))
        assertEquals(StyleSheetDragRules.Finish.CLOSE, f(121f, false))
        // 전체에서 내리면 — 남는 높이(900−p)가 반쯤×0.5(300) 보다 크면 반쯤으로, 아니면 닫기
        assertEquals(StyleSheetDragRules.Finish.COLLAPSE, f(500f, true))
        assertEquals(StyleSheetDragRules.Finish.CLOSE, f(700f, true))
    }

    @Test fun mentionQueryAtEndOnly() {
        assertEquals("ki", mentionQuery("hi @ki", true))
        assertEquals("", mentionQuery("@", true))
        assertNull(mentionQuery("hi @ki ", true))
        assertNull(mentionQuery("mail@ki", true))
        assertNull(mentionQuery("hi @ki", false))
    }

    @Test fun pickAndColorMentions() {
        val a = CommunityAuthor(1, "김무용", null, false)
        assertEquals("hi @김무용 ", pickMention("hi @김", a))
        assertEquals(listOf(a), mentionCandidates(listOf(a, CommunityAuthor(2, "박", null, false)), "무용"))
        val s = mentionColored("@김무용 @김 안녕", listOf("김", "김무용"), Color.Red)
        assertEquals(listOf(0 to 4, 5 to 7), s.spanStyles.map { it.start to it.end })
    }

    @Test fun commentIdRoute() {
        assertEquals(NativeRoutes.Target.Route("style/post/7?commentId=42"), NativeRoutes.resolve("/style/post/7?commentId=42"))
        assertEquals(NativeRoutes.Target.Route("style/post/7"), NativeRoutes.resolve("/style/post/7"))
    }

    // ── ★ 12-05 태그(@) ──

    @Test fun keepOnlyMentionsLeftInBody() {
        val kim = CommentMention(1, "김무용"); val k = CommentMention(2, "김"); val park = CommentMention(3, "박")
        // 지운 이름(박)은 빠지고, 같은 id 는 하나, 긴 이름부터
        assertEquals(listOf(kim, k), CommentMentions.keep("@김무용 @김 안녕", listOf(k, kim, park, kim)))
        assertEquals(emptyList<CommentMention>(), CommentMentions.keep("안녕", listOf(kim)))
        // 최대 10
        val many = (1L..12L).map { CommentMention(it, "n$it") }
        assertEquals(10, CommentMentions.keep(many.joinToString(" ") { "@${it.name}" }, many).size)
    }

    @Test fun onlySavedMentionsAreLinks() {
        val s = mentionColored("@김무용 @김 @박 안녕", listOf("김", "김무용", "박"), Color.Red, links = listOf(CommentMention(7, "김무용"), CommentMention(8, "김")))
        assertEquals(7L, mentionLinkAt(s, 0))
        assertEquals(7L, mentionLinkAt(s, 3))
        assertEquals(8L, mentionLinkAt(s, 5))
        assertNull(mentionLinkAt(s, 4))   // 사이 빈칸
        assertNull(mentionLinkAt(s, 8))   // @박 — 색만(mentions 에 없음)
        assertEquals(3, s.spanStyles.size)
        // 옛 댓글(mentions 없음) — 색만, 눌리는 곳 없음
        val old = mentionColored("@김무용 안녕", listOf("김무용"), Color.Red)
        assertNull(mentionLinkAt(old, 1))
        assertEquals(1, old.spanStyles.size)
    }

    @Test fun mergeRemoteBelowLocalWithoutDuplicates() {
        val a = CommunityAuthor(1, "김무용", null, false)
        val b = CommunityAuthor(2, "박", null, false)
        val me = CommunityAuthor(9, "나", null, false)
        val c = CommunityAuthor(3, "최", null, false)
        assertEquals(listOf(a, b, c), mergeMentionCandidates(listOf(a, b), listOf(b, me, c, c, CommunityAuthor(null, "x", null, false)), me = 9))
        assertEquals(listOf(a), mergeMentionCandidates(listOf(a), emptyList(), me = null))
    }

    @Test fun mentionDtos() {
        val d = StyleCommentDto(id = 5, body = "@김 hi", mentions = listOf(StyleMentionDto(1, "김"), StyleMentionDto(0, "x"), StyleMentionDto(2, " ")))
        assertEquals(listOf(CommentMention(1, "김")), d.toDomain()!!.mentions)
        assertEquals(emptyList<CommentMention>(), StyleCommentDto(id = 6).toDomain()!!.mentions)
        assertNull(StyleMentionDto.of(emptyList()))
        val found = StyleMentionSearchDto(listOf(StyleMentionUserDto(1, "김", ""), StyleMentionUserDto(null, "x", null))).toDomain()
        assertEquals(listOf(CommunityAuthor(1, "김", null, false)), found)
    }
}
