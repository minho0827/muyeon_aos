package com.muyeon.app.ui.style.components

import androidx.compose.ui.layout.ContentScale
import com.muyeon.domain.model.style.StylePhoto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

/**
 * ★ 12-06 사진 비율(1:1·3:4·4:3) × 화면 폭(360·412·480dp) × 틀(편집기·상세 페이저·피드 카드)에서
 *   같은 태그가 원본 사진의 같은 픽셀을 가리키는지, 말풍선이 사진이 보이는 사각형 안에만 있는지 본다.
 *   화면과 같은 함수(imageRect·toImageRatio·StyleFrame·styleTagPlacement)를 그대로 쓴다.
 */
class StyleTagRatioLayoutTest {

    private data class Ratio(val name: String, val w: Int, val h: Int)

    private val ratios = listOf(Ratio("1:1", 1080, 1080), Ratio("3:4", 1080, 1440), Ratio("4:3", 1440, 1080))
    private val widthsDp = listOf(360f, 412f, 480f)
    private val density = 2.625f
    private val points = listOf(0.05f to 0.05f, 0.95f to 0.05f, 0.5f to 0.5f, 0.05f to 0.95f, 0.95f to 0.95f)

    /** 화면과 같은 틀 계산 — 편집기: 정사각 자리 안에 맞춤(styleStageFraction), 상세: StyleFrame.pager, 카드: StyleFrame.card(2열 격자 한 칸). */
    private fun containers(photo: StylePhoto, widthDp: Float): List<Triple<String, Float, Float>> {
        val w = widthDp * density
        val stage = com.muyeon.app.ui.style.write.styleStageFraction(photo.aspect)
        val cardW = (widthDp - 16f * 2 - 8f) / 2f * density
        return listOf(
            Triple("editor", w * stage.first, w * stage.second),
            Triple("pager", w, w / StyleFrame.pager(photo)),
            Triple("card", cardW, cardW / StyleFrame.card(photo)),
        )
    }

    private fun assertInside(msg: String, outer: ImageRect, x: Float, y: Float, w: Float, h: Float) {
        val eps = 0.5f
        assertTrue("$msg: left ${x} < ${outer.left}", x >= outer.left - eps)
        assertTrue("$msg: top ${y} < ${outer.top}", y >= outer.top - eps)
        assertTrue("$msg: right ${x + w} > ${outer.left + outer.width}", x + w <= outer.left + outer.width + eps)
        assertTrue("$msg: bottom ${y + h} > ${outer.top + outer.height}", y + h <= outer.top + outer.height + eps)
    }

    @Test
    fun `같은 태그는 모든 틀에서 원본의 같은 픽셀을 가리키고 말풍선은 사진 안에 있다`() {
        for (r in ratios) {
            val photo = StylePhoto("x", r.w, r.h)
            for (wdp in widthsDp) for ((name, boxW, boxH) in containers(photo, wdp)) {
                val rect = imageRect(boxW, boxH, photo.aspect, ContentScale.Crop)
                // 이 세 비율은 어느 틀에서도 잘리지도, 띠가 생기지도 않아야 한다
                assertEquals("${r.name} $name ${wdp}dp 폭", boxW, rect.width, 1f)
                assertEquals("${r.name} $name ${wdp}dp 높이", boxH, rect.height, 1f)
                for ((tx, ty) in points) {
                    val msg = "${r.name} $name ${wdp}dp ($tx,$ty)"
                    val pl = styleTagPlacement(boxW, boxH, rect, tx, ty, tx < 0.5f, density)
                    val back = toImageRatio(rect, pl.dotX, pl.dotY, boxW, boxH)
                    assertNotNull(msg, back); back!!
                    assertEquals("$msg 픽셀 x", (tx * r.w).roundToInt(), (back.first * r.w).roundToInt())
                    assertEquals("$msg 픽셀 y", (ty * r.h).roundToInt(), (back.second * r.h).roundToInt())
                    assertInside(msg, rect, pl.bubbleX, pl.bubbleY, pl.bubbleW, pl.bubbleH)
                    assertInside("$msg 틀", ImageRect(0f, 0f, boxW, boxH), pl.bubbleX, pl.bubbleY, pl.bubbleW, pl.bubbleH)
                    assertTrue("$msg 말풍선 크기", pl.bubbleW > 0f && pl.bubbleH > 0f)
                }
            }
        }
    }

    @Test
    fun `편집기에서 누른 자리는 상세·카드에서 같은 픽셀로 돌아온다`() {
        for (r in ratios) {
            val photo = StylePhoto("x", r.w, r.h)
            for (wdp in widthsDp) {
                val (_, ew, eh) = containers(photo, wdp)[0]
                val er = imageRect(ew, eh, photo.aspect, ContentScale.Crop)
                for ((tx, ty) in points) {
                    // 편집기에서 사용자가 누른 화면 좌표 → 저장되는 비율
                    val saved = toImageRatio(er, er.left + tx * er.width, er.top + ty * er.height, ew, eh)!!
                    for ((name, bw, bh) in containers(photo, wdp).drop(1)) {
                        val rr = imageRect(bw, bh, photo.aspect, ContentScale.Crop)
                        val pl = styleTagPlacement(bw, bh, rr, saved.first, saved.second, saved.first < 0.5f, density)
                        val back = toImageRatio(rr, pl.dotX, pl.dotY, bw, bh)!!
                        assertEquals("${r.name} $name ${wdp}dp x", (tx * r.w).roundToInt(), (back.first * r.w).roundToInt())
                        assertEquals("${r.name} $name ${wdp}dp y", (ty * r.h).roundToInt(), (back.second * r.h).roundToInt())
                    }
                }
            }
        }
    }

    @Test
    fun `틀 위 한도 - 4대3 은 상세에서 그대로, 더 넓은 사진만 4대3 으로 자른다`() {
        assertEquals(4f / 3f, StyleFrame.pager(StylePhoto("x", 1440, 1080)), 0.001f)
        assertEquals(0.75f, StyleFrame.pager(StylePhoto("x", 1080, 1440)), 0.001f)
        assertEquals(1f, StyleFrame.pager(StylePhoto("x", 1080, 1080)), 0.001f)
        assertEquals(4f / 3f, StyleFrame.pager(StylePhoto("x", 1920, 1080)), 0.001f)
        assertEquals(4f / 3f, StyleFrame.card(StylePhoto("x", 1440, 1080)), 0.001f)
    }

    @Test
    fun `레터박스(Fit)여도 말풍선은 위아래 띠가 아니라 사진 안에 있다`() {
        // 4:3 사진을 3:4 틀에 Fit — 위·아래에 띠가 생긴다
        for (wdp in widthsDp) {
            val boxW = wdp * density
            val boxH = boxW / 0.75f
            val rect = imageRect(boxW, boxH, 4f / 3f, ContentScale.Fit)
            assertTrue(rect.top > 0f)
            for ((tx, ty) in points) {
                val pl = styleTagPlacement(boxW, boxH, rect, tx, ty, tx < 0.5f, density)
                assertInside("Fit ${wdp}dp ($tx,$ty)", rect, pl.bubbleX, pl.bubbleY, pl.bubbleW, pl.bubbleH)
                val back = toImageRatio(rect, pl.dotX, pl.dotY, boxW, boxH)!!
                assertEquals(tx, back.first, 0.0005f)
                assertEquals(ty, back.second, 0.0005f)
            }
        }
    }

    @Test
    fun `틀보다 큰 예전 사진(9대16)은 잘린 곳 말풍선도 보이는 영역 안`() {
        val photo = StylePhoto("x", 1080, 1920)
        for (wdp in widthsDp) {
            val boxW = wdp * density
            val boxH = boxW / StyleFrame.pager(photo)
            val rect = imageRect(boxW, boxH, photo.aspect, ContentScale.Crop)
            val vis = visiblePhotoRect(boxW, boxH, rect)
            for ((tx, ty) in points + listOf(0.5f to 0.2f, 0.5f to 0.8f)) {
                val pl = styleTagPlacement(boxW, boxH, rect, tx, ty, tx < 0.5f, density)
                if (pl.dotY !in 0f..boxH) continue // 화면에선 안 그린다
                assertInside("9:16 ${wdp}dp ($tx,$ty)", vis, pl.bubbleX, pl.bubbleY, pl.bubbleW, pl.bubbleH)
            }
        }
    }

    @Test
    fun `말풍선 방향 - 왼쪽 점은 오른쪽으로, 오른쪽 점은 왼쪽으로 펼친다`() {
        val boxW = 360f * density
        val rect = imageRect(boxW, boxW, 1f, ContentScale.Crop)
        val l = styleTagPlacement(boxW, boxW, rect, 0.05f, 0.5f, true, density)
        val r = styleTagPlacement(boxW, boxW, rect, 0.95f, 0.5f, false, density)
        assertTrue(l.right && l.bubbleX > l.dotX)
        assertTrue(!r.right && r.bubbleX + r.bubbleW < r.dotX)
    }
}

/** ★ 12-06 말풍선끼리 겹침 피하기 · 이름표/태그 버튼 흐리기 판단. */
class StyleTagCollisionAndDimTest {

    private val density = 2.625f
    private val ratios = listOf(1f, 0.75f, 4f / 3f)
    private val widthsDp = listOf(360f, 412f, 480f)
    private val corners = listOf(0.05f to 0.05f, 0.95f to 0.05f, 0.5f to 0.5f, 0.05f to 0.95f, 0.95f to 0.95f)
    /** iOS StyleTagGeometry 와 같은 값 — 간격 0, 한 칸 = 말풍선 높이 56. */
    private val gap = 0f
    private val cap = 56f * density

    private fun tag(x: Float, y: Float) = com.muyeon.domain.model.style.StyleTag(null, "n", "b", "https://x", x, y)

    private fun box(aspect: Float, wdp: Float): Pair<Float, Float> {
        val w = wdp * density
        return w to w / StyleFrame.pager(StylePhoto("x", (aspect * 1000).toInt(), 1000))
    }

    private fun overlaps(list: List<StyleTagPlacement?>): Int {
        val ps = list.filterNotNull()
        var n = 0
        for (i in ps.indices) for (j in 0 until i) if (ps[i].bubbleRect.intersects(ps[j].bubbleRect)) n++
        return n
    }

    @Test
    fun `같은 줄 두 태그 - 뒤 말풍선을 아래로 말풍선 높이만큼만 민다`() {
        for (a in ratios) for (wdp in widthsDp) {
            val (w, h) = box(a, wdp)
            val rect = imageRect(w, h, a, ContentScale.Crop)
            val out = styleTagLayout(w, h, rect, listOf(tag(0.05f, 0.05f), tag(0.95f, 0.05f)), density)
            val first = out[0]!!
            val second = out[1]!!
            val raw = styleTagPlacement(w, h, rect, 0.95f, 0.05f, false, density)
            if (!raw.bubbleRect.intersects(first.bubbleRect)) { assertEquals(raw, second); continue } // 넓은 화면은 안 겹친다
            assertEquals("$a ${wdp}dp", first.bubbleY + first.bubbleH + gap, second.bubbleY, 0.01f)
            assertEquals(raw.dotX, second.dotX, 0f); assertEquals(raw.dotY, second.dotY, 0f)
            assertTrue(!second.bubbleRect.intersects(first.bubbleRect))
            // 옮겨진 말풍선은 점과 선으로 잇는다
            assertTrue(second.shifted && second.drawsStem && !first.shifted)
            assertEquals(second.bubbleX + second.bubbleW, second.stemToX, 0.01f) // 왼쪽으로 펼친 말풍선 → 오른쪽 가장자리
            assertEquals(second.bubbleY + second.bubbleH / 2f, second.stemToY, 0.01f)
        }
    }

    @Test
    fun `아래 끝 두 태그 - 아래로 못 가면 위로 민다`() {
        for (a in ratios) for (wdp in widthsDp) {
            val (w, h) = box(a, wdp)
            val rect = imageRect(w, h, a, ContentScale.Crop)
            val out = styleTagLayout(w, h, rect, listOf(tag(0.05f, 0.95f), tag(0.95f, 0.95f)), density)
            val first = out[0]!!
            val second = out[1]!!
            if (!styleTagPlacement(w, h, rect, 0.95f, 0.95f, false, density).bubbleRect.intersects(first.bubbleRect)) continue
            assertEquals("$a ${wdp}dp", first.bubbleY - gap - second.bubbleH, second.bubbleY, 0.01f)
            assertTrue(!second.bubbleRect.intersects(first.bubbleRect))
        }
    }

    @Test
    fun `세 개 같은 줄 - 아래 한 칸, 위 한 칸으로 비켜서 안 겹친다 · 네 번째는 한 칸 안에서만`() {
        for (a in ratios) for (wdp in widthsDp) {
            val (w, h) = box(a, wdp)
            val rect = imageRect(w, h, a, ContentScale.Crop)
            val three = listOf(tag(0.1f, 0.5f), tag(0.5f, 0.5f), tag(0.9f, 0.5f))
            val out = styleTagLayout(w, h, rect, three, density)
            assertEquals("$a ${wdp}dp", 0, overlaps(out))
            val vis = visiblePhotoRect(w, h, rect)
            out.filterNotNull().forEach { p ->
                assertTrue(p.bubbleY >= vis.top - 0.5f && p.bubbleY + p.bubbleH <= vis.top + vis.height + 0.5f)
            }
            // 네 번째 — 한 칸 안엔 빈자리가 없다 → 원래 자리에서 한 칸 넘게 가지 않는다
            val raw4 = styleTagPlacement(w, h, rect, 0.3f, 0.5f, true, density)
            val four = styleTagLayout(w, h, rect, three + tag(0.3f, 0.5f), density)
            assertTrue(kotlin.math.abs(four[3]!!.bubbleY - raw4.bubbleY) <= cap + 0.01f)
        }
    }

    @Test
    fun `모서리 4개 + 가운데 - 점은 그대로, 말풍선은 사진 안, 겹침은 늘지 않는다`() {
        for (a in ratios) for (wdp in widthsDp) {
            val (w, h) = box(a, wdp)
            val rect = imageRect(w, h, a, ContentScale.Crop)
            val vis = visiblePhotoRect(w, h, rect)
            val tags = corners.map { (x, y) -> tag(x, y) }
            val raw = tags.map { styleTagPlacement(w, h, rect, it.x, it.y, it.bubbleOnRight, density) }
            val out = styleTagLayout(w, h, rect, tags, density)
            out.forEachIndexed { i, p ->
                p!!
                assertEquals(raw[i].dotX, p.dotX, 0f); assertEquals(raw[i].dotY, p.dotY, 0f)
                assertEquals(raw[i].bubbleX, p.bubbleX, 0f)
                assertTrue("$a ${wdp}dp #$i 한 칸 넘게 옮김", kotlin.math.abs(p.bubbleY - raw[i].bubbleY) <= cap + 0.01f)
                assertTrue("$a ${wdp}dp #$i", p.bubbleY >= vis.top - 0.5f && p.bubbleY + p.bubbleH <= vis.top + vis.height + 0.5f)
            }
            assertTrue("$a ${wdp}dp ${overlaps(out)} vs ${overlaps(raw)}", overlaps(out) <= overlaps(raw))
            // 세로가 넉넉한 1:1·3:4 는 다 풀린다
            if (a <= 1f) assertEquals("$a ${wdp}dp", 0, overlaps(out))
        }
    }

    @Test
    fun `한 칸 안에 빈자리가 없으면 멀리 가지 않고 겹침이 가장 작은 곳에 둔다`() {
        for (a in ratios) for (wdp in widthsDp) {
            val (w, h) = box(a, wdp)
            val rect = imageRect(w, h, a, ContentScale.Crop)
            // 같은 자리 태그 세 개 — 셋째는 아래 한 칸(둘째 자리)도, 위(사진 밖)도 막혀 있다
            val tags = listOf(tag(0.2f, 0.05f), tag(0.2f, 0.05f), tag(0.2f, 0.05f))
            val out = styleTagLayout(w, h, rect, tags, density).map { it!! }
            val y0 = out[0].bubbleY
            assertEquals(y0 + out[0].bubbleH + gap, out[1].bubbleY, 0.01f)
            assertTrue("$a ${wdp}dp 셋째가 한 칸 넘게 감", out[2].bubbleY - y0 <= cap + 0.01f)
            // 한 칸 안 어디든 겹침 넓이가 같으면(첫째·둘째가 붙어 있음) 아래 먼저 · 원래 자리에서 가까운 곳
            val overlap = out.take(2).sumOf { overlapArea(it.bubbleRect, out[2].bubbleRect).toDouble() }
            val atStart = out.take(2).sumOf { overlapArea(it.bubbleRect, out[2].bubbleRect.copy(top = y0)).toDouble() }
            assertTrue(overlap <= atStart + 1.0)
        }
    }

    @Test
    fun `같은 자리 네 개 - 둘째 아래 한 칸, 셋째 위 한 칸, 넷째는 한 칸 안에서 조금 겹침(iOS 와 같음)`() {
        for (a in ratios) for (wdp in widthsDp) {
            val (w, h) = box(a, wdp)
            val rect = imageRect(w, h, a, ContentScale.Crop)
            val out = styleTagLayout(w, h, rect, List(4) { tag(0.3f, 0.5f) }, density).map { it!! }
            val y0 = out[0].bubbleY
            assertEquals("$a ${wdp}dp 둘째", y0 + cap, out[1].bubbleY, 0.01f)
            assertEquals("$a ${wdp}dp 셋째", y0 - cap, out[2].bubbleY, 0.01f)
            assertTrue("$a ${wdp}dp 넷째", kotlin.math.abs(out[3].bubbleY - y0) <= cap + 0.01f)
            assertTrue(!out[1].bubbleRect.intersects(out[0].bubbleRect) && !out[2].bubbleRect.intersects(out[0].bubbleRect))
            assertTrue(out[1].shifted && out[2].shifted && out[1].drawsStem && out[2].drawsStem)
        }
    }

    @Test
    fun `안 옮긴 말풍선은 shifted 가 아니다`() {
        val (w, h) = box(1f, 412f)
        val rect = imageRect(w, h, 1f, ContentScale.Crop)
        val out = styleTagLayout(w, h, rect, listOf(tag(0.1f, 0.5f), tag(0.9f, 0.1f)), density)
        assertTrue(out.all { it != null && !it.shifted && it.drawsStem })
    }

    @Test
    fun `이름표 - 왼쪽 위 태그가 있으면 흐리고, 없으면 그대로`() {
        for (a in ratios) for (wdp in widthsDp) {
            val (w, h) = box(a, wdp)
            val badge = ImageRect(12f * density, 12f * density, 70f * density, 18f * density)
            assertTrue(tagsHitControl(badge, w, h, a, listOf(tag(0.05f, 0.05f)), density))
            assertTrue("가운데 태그만", !tagsHitControl(badge, w, h, a, listOf(tag(0.5f, 0.5f)), density))
            assertTrue("오른쪽 아래만", !tagsHitControl(badge, w, h, a, listOf(tag(0.95f, 0.95f)), density))
            assertTrue("태그 없음", !tagsHitControl(badge, w, h, a, emptyList(), density))
        }
    }

    @Test
    fun `태그 버튼 - 왼쪽 아래 태그가 있으면 흐리고, 없으면 그대로`() {
        for (a in ratios) for (wdp in widthsDp) {
            val (w, h) = box(a, wdp)
            val btn = tagIndicatorRect(h, density)
            assertTrue(tagsHitControl(btn, w, h, a, listOf(tag(0.05f, 0.95f)), density))
            assertTrue(!tagsHitControl(btn, w, h, a, listOf(tag(0.5f, 0.5f), tag(0.95f, 0.05f)), density))
            assertTrue(!tagsHitControl(btn, w, h, a, listOf(tag(0.95f, 0.95f)), density))
        }
    }
}
