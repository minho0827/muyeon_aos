package com.muyeon.app.ui.style.comments

import androidx.compose.ui.graphics.Color
import com.muyeon.app.navigation.NativeRoutes
import com.muyeon.domain.model.community.CommunityAuthor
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
}
