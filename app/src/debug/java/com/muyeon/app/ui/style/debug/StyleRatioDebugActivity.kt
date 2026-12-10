package com.muyeon.app.ui.style.debug

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.theme.MuyeonTheme
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.style.components.StyleCardView
import com.muyeon.app.ui.style.components.StylePhotoPager
import com.muyeon.app.ui.style.components.StyleTagEditHooks
import com.muyeon.app.ui.style.components.StyleTagOverlay
import com.muyeon.app.ui.style.write.StylePhotoStage
import com.muyeon.app.ui.style.write.styleStageFrame
import com.muyeon.domain.model.style.StyleAuthor
import com.muyeon.domain.model.style.StyleCard
import com.muyeon.domain.model.style.StyleImage
import com.muyeon.domain.model.style.StylePhoto
import com.muyeon.domain.model.style.StyleTag
import java.io.File
import kotlin.math.roundToInt

/**
 * ★ 12-06 디버그 빌드 전용 — 사진 비율(1:1·3:4·4:3)별로 같은 태그 5개가 편집기·피드 카드·상세 페이저에서
 *   같은 자리에 붙는지 눈으로 보는 화면. 앱 안에서는 못 열고 adb 로만 연다.
 *
 *   adb shell am start -n com.muyeon.app/.ui.style.debug.StyleRatioDebugActivity
 *     --es ratio 4:3      한 비율만(없으면 세 비율 모두 한 화면에 축소)
 *     --ei width 360      흉내 낼 화면 폭 dp(없으면 이 기기 폭)
 *     --ez mixed true     상세 페이저에 비율이 다른 두 장(첫 장 4:3, 둘째 3:4) — 옆으로 넘겨 둘째 장 확인
 *
 *   사진은 코드로 만든다: 10% 격자 + 태그 자리 십자표(빨강). 말풍선 점이 십자표 한가운데 있으면 맞다.
 */
class StyleRatioDebugActivity : ComponentActivity() {

    private data class Sample(val label: String, val w: Int, val h: Int)

    private val samples = listOf(Sample("1:1", 1080, 1080), Sample("3:4", 1080, 1440), Sample("4:3", 1440, 1080))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val only = intent.getStringExtra("ratio")
        val widthDp = intent.getIntExtra("width", 0).takeIf { it > 0 }
        val photos = samples.filter { only == null || it.label == only }.map { it to StylePhoto(sampleFile(it).toURI().toString(), it.w, it.h) }
        if (intent.getBooleanExtra("mixed", false)) {
            val wide = samples.first { it.label == "4:3" }.let { StylePhoto(sampleFile(it).toURI().toString(), it.w, it.h) }
            val tall = samples.first { it.label == "3:4" }.let { StylePhoto(sampleFile(it).toURI().toString(), it.w, it.h) }
            setContent {
                MuyeonTheme {
                    Column(Modifier.fillMaxSize().background(Color(0xFFEDEDED)).statusBarsPadding().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("섞인 비율 상세: 첫 장 4:3 · 둘째 장 3:4 (옆으로 넘기기)", fontSize = 14.sp, color = Color.Black)
                        StylePhotoPager(
                            listOf(StyleImage(wide, tags()), StyleImage(tall, tags())),
                            showTags = true, onToggleTags = {}, onTagClick = {}, badge = "165cm/50kg",
                        )
                    }
                }
            }
            return
        }
        setContent {
            MuyeonTheme {
                Column(
                    Modifier.fillMaxSize().background(Color(0xFFEDEDED)).statusBarsPadding().verticalScroll(rememberScrollState()).padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    photos.forEach { (s, photo) -> RatioBlock(s.label, photo, widthDp, single = only != null) }
                }
            }
        }
    }

    /** 코드로 만든 시험 사진 — 격자·테두리·태그 자리 십자표. */
    private fun sampleFile(s: Sample): File {
        val dir = File(cacheDir, "style_ratio_debug").apply { mkdirs() }
        val f = File(dir, "sample_${s.w}x${s.h}_v2.png")
        if (f.exists()) return f
        val bmp = Bitmap.createBitmap(s.w, s.h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(android.graphics.Color.rgb(250, 246, 232))
        val grid = Paint().apply { color = android.graphics.Color.rgb(120, 140, 200); strokeWidth = 3f }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(60, 80, 160); textSize = s.w / 36f }
        for (i in 0..10) {
            val x = s.w * i / 10f
            val y = s.h * i / 10f
            grid.strokeWidth = if (i % 5 == 0) 6f else 3f
            c.drawLine(x, 0f, x, s.h.toFloat(), grid)
            c.drawLine(0f, y, s.w.toFloat(), y, grid)
            if (i in 1..9) {
                c.drawText("${i * 10}", x + 6f, text.textSize + 6f, text)
                c.drawText("${i * 10}", 6f, y - 6f, text)
            }
        }
        val border = Paint().apply { color = android.graphics.Color.rgb(0, 160, 80); style = Paint.Style.STROKE; strokeWidth = 16f }
        c.drawRect(8f, 8f, s.w - 8f, s.h - 8f, border)
        val cross = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.RED; strokeWidth = 6f; style = Paint.Style.STROKE }
        val arm = s.w / 18f
        TAG_POINTS.forEach { (tx, ty) ->
            val x = tx * s.w
            val y = ty * s.h
            c.drawLine(x - arm, y, x + arm, y, cross)
            c.drawLine(x, y - arm, x, y + arm, cross)
            c.drawCircle(x, y, arm / 2f, cross)
        }
        val big = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(40, 40, 40); textSize = s.w / 9f; isFakeBoldText = true }
        c.drawText(s.label, s.w * 0.36f, s.h * 0.36f, big)
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        return f
    }

    companion object {
        val TAG_POINTS = listOf(0.05f to 0.05f, 0.95f to 0.05f, 0.5f to 0.5f, 0.05f to 0.95f, 0.95f to 0.95f)
        private val NAMES = listOf("왼쪽 위", "오른쪽 위", "가운데", "왼쪽 아래", "오른쪽 아래")

        fun tags(): List<StyleTag> = TAG_POINTS.mapIndexed { i, (x, y) ->
            StyleTag(id = i.toLong(), name = NAMES[i], brand = "TEST", url = "https://muyeon.co.kr", x = x, y = y, price = 10000 * (i + 1))
        }
    }
}

@Composable
private fun RatioBlock(label: String, photo: StylePhoto, widthDp: Int?, single: Boolean) {
    val tags = remember { mutableStateListOf<StyleTag>().apply { addAll(StyleRatioDebugActivity.tags()) } }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("$label  (${photo.width}x${photo.height})  화면 폭 ${widthDp ?: "기기"}dp", fontSize = 14.sp, color = Color.Black)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val real: Dp = widthDp?.dp ?: maxWidth
            val cardReal: Dp = (real - 40.dp) / 2
            val full = maxWidth
            if (single) {
                // 한 비율만 — 세 틀을 위아래로, 화면 폭에 맞춰 줄인다
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Caption("편집기(태그 단계)")
                    Scaled(real, full) { EditorCanvas(photo, tags) }
                    Caption("피드 카드(2열 한 칸 — 카드는 태그 아이콘만, 말풍선 없음)")
                    Scaled(cardReal, full * (cardReal / real)) { FeedCard(photo) }
                    Caption("상세 페이저")
                    Scaled(real, full) { DetailPager(photo, tags) }
                }
            } else {
                val col = (maxWidth - 12.dp) / 3
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(Modifier.width(col)) { Caption("편집기"); Scaled(real, col) { EditorCanvas(photo, tags) } }
                    Column(Modifier.width(col)) { Caption("피드 카드"); Scaled(cardReal, col * (cardReal / real)) { FeedCard(photo) } }
                    Column(Modifier.width(col)) { Caption("상세"); Scaled(real, col) { DetailPager(photo, tags) } }
                }
            }
        }
    }
}

@Composable
private fun Caption(s: String) = Text(s, fontSize = 11.sp, color = Color.DarkGray)

/** 실제 폭([real])으로 재고 그린 뒤 [shown] 폭으로 줄여 보여 준다(배치는 실제 화면과 같다). */
@Composable
private fun Scaled(real: Dp, shown: Dp, content: @Composable () -> Unit) {
    Box(
        Modifier.layout { m, _ ->
            val realPx = real.roundToPx()
            val p = m.measure(Constraints(minWidth = realPx, maxWidth = realPx))
            val k = shown.toPx() / realPx
            layout((p.width * k).roundToInt(), (p.height * k).roundToInt()) {
                p.placeWithLayer(0, 0) {
                    scaleX = k; scaleY = k
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                }
            }
        },
    ) { content() }
}

/** 편집기 — StyleTagStep 과 같은 틀(정사각 자리 안에 통째로)과 같은 오버레이(끌기 가능). */
@Composable
private fun EditorCanvas(photo: StylePhoto, tags: MutableList<StyleTag>) {
    StylePhotoStage(Color.LightGray) {
        Box(Modifier.styleStageFrame(photo.aspect)) {
            RemoteImage(photo.url, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            StyleTagOverlay(
                tags, visible = true, imageAspect = photo.aspect, contentScale = ContentScale.Crop,
                edit = StyleTagEditHooks(onDrag = { i, x, y -> tags[i] = tags[i].copy(x = x, y = y) }, onTap = {}),
            )
        }
    }
}

@Composable
private fun FeedCard(photo: StylePhoto) {
    StyleCardView(
        StyleCard(
            id = 1, cover = photo, photoCount = 1, tagCount = 5, bodyPreview = "비율 점검", likeCount = 0, commentCount = 0,
            likedByMe = false, status = null, author = StyleAuthor(1, "debug", null), createdAt = null, heightCm = 165, weightKg = 50,
        ),
        onClick = {},
    )
}

@Composable
private fun DetailPager(photo: StylePhoto, tags: List<StyleTag>) {
    StylePhotoPager(listOf(StyleImage(photo, tags.toList())), showTags = true, onToggleTags = {}, onTagClick = {}, badge = "165cm/50kg")
}
