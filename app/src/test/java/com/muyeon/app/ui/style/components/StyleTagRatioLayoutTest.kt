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

    /** 화면과 같은 틀 계산 — 편집기: 첫 사진 비율 그대로, 상세: StyleFrame.pager, 카드: StyleFrame.card(2열 격자 한 칸). */
    private fun containers(photo: StylePhoto, widthDp: Float): List<Triple<String, Float, Float>> {
        val w = widthDp * density
        val cardW = (widthDp - 16f * 2 - 8f) / 2f * density
        return listOf(
            Triple("editor", w, w / photo.aspect),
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
