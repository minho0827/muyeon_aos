package com.muyeon.app.ui.portfolio

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.ScaleFactor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.quote.QuoteUi
import com.muyeon.app.ui.resume.ProfileSection
import com.muyeon.domain.model.video.PortfolioVideo
import com.muyeon.domain.model.video.ThumbFit
import kotlin.math.max
import kotlin.math.roundToInt

/** 초 → "0:42". */
fun videoTime(seconds: Double): String {
    val t = seconds.roundToInt().coerceAtLeast(0)
    return "${t / 60}:${(t % 60).toString().padStart(2, '0')}"
}

/** 표지 주소 — 방금 만든 파일(file://)은 그대로, 서버 주소는 앱 규칙대로 앞에 서버를 붙인다. */
internal fun posterUrl(path: String?): String? = if (path?.startsWith("file:") == true) path else QuoteUi.imageUrl(path)

/** 칸을 채운 뒤 [zoom] 배 — VideoGeometry.cover 와 같은 크기. */
private data class ZoomCrop(val zoom: Float) : ContentScale {
    override fun computeScaleFactor(srcSize: Size, dstSize: Size): ScaleFactor {
        val s = max(dstSize.width / srcSize.width, dstSize.height / srcSize.height) * zoom
        return ScaleFactor(s, s)
    }
}

/** 넘친 만큼을 x·y(0~1) 비율로 왼쪽·위로 민다 — VideoGeometry.cover 와 같은 자리. */
private data class FocusAlignment(val x: Float, val y: Float) : Alignment {
    override fun align(size: IntSize, space: IntSize, layoutDirection: LayoutDirection) =
        IntOffset(((space.width - size.width) * x).roundToInt(), ((space.height - size.height) * y).roundToInt())
}

/** 3:4 칸에 그릴 표지 — 자리·확대 또는 전체 보기(흐린 바탕). 어느 화면이든 이것만 쓴다. */
@Composable
fun PortfolioThumbImage(video: PortfolioVideo, poster: String = video.posterUrl, modifier: Modifier = Modifier) {
    val url = posterUrl(poster)
    Box(modifier.clipToBounds().background(MuyeonColors.placeholder)) {
        if (video.thumbFit == ThumbFit.FIT) {
            AsyncImage(url, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().scale(1.3f).blur(14.dp))
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)))
            AsyncImage(url, null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        } else {
            val context = LocalContext.current
            val zoomed = video.thumbZoom > 1.2
            // 확대한 썸네일은 칸 크기로 줄여 읽으면 흐려진다 — 원래 크기로 읽는다.
            val model = remember(url, zoomed) {
                ImageRequest.Builder(context).data(url).apply { if (zoomed) size(coil3.size.Size.ORIGINAL) }.build()
            }
            AsyncImage(
                model, null, modifier = Modifier.fillMaxSize(),
                contentScale = remember(video.thumbZoom) { ZoomCrop(video.thumbZoom.toFloat()) },
                alignment = remember(video.thumbX, video.thumbY) { FocusAlignment(video.thumbX.toFloat(), video.thumbY.toFloat()) },
            )
        }
    }
}

/** 아래 어두운 띠 + 길이, 재생 표시. */
@Composable
internal fun BoxScope.ThumbMarks(seconds: Double, play: Boolean = true, playAlign: Alignment = Alignment.TopEnd, playSize: Int = 16) {
    Box(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.44f)
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f)))),
    )
    // 밝은 그림 위에서도 보이게 재생 표시 아래 옅은 그림자.
    if (play) Box(Modifier.align(playAlign).padding(7.dp)) {
        PvIcon(R.drawable.ic_pv_play, null, playSize, Color.Black.copy(alpha = 0.45f), Modifier.offset(y = 1.dp).blur(2.dp, BlurredEdgeTreatment.Unbounded))
        PvIcon(R.drawable.ic_pv_play, null, playSize, Color.White)
    }
    Text(
        videoTime(seconds),
        fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 15.sp,
        color = Color.White, maxLines = 1, modifier = Modifier.align(Alignment.BottomStart).padding(start = 8.dp, bottom = 6.dp),
    )
}

@Composable
internal fun PvIcon(@DrawableRes id: Int, label: String?, size: Int, tint: Color, modifier: Modifier = Modifier) =
    Icon(painterResource(id), label, tint = tint, modifier = modifier.size(size.dp))

@Composable
private fun VideoTile(video: PortfolioVideo, poster: String, playSize: Int, modifier: Modifier, onClick: (() -> Unit)?) {
    val label = "${video.title.ifEmpty { "영상" }} 재생"
    Box(
        modifier.aspectRatio(3f / 4f).clip(RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .semantics { contentDescription = label }.testTag("profile.video.${video.id}"),
    ) {
        PortfolioThumbImage(video, poster, Modifier.fillMaxSize())
        ThumbMarks(video.playSeconds, playSize = playSize)
    }
}

/**
 * 공개 프로필 "영상" 칸(소개글 위) — 1개: 150 폭 옆에 제목·길이, 2개: 2열, 3개: 3열.
 *  [posters] 미리보기에서 아직 올리지 않은 표지(영상 id → 주소).
 */
@Composable
fun ProfilePortfolioVideos(videos: List<PortfolioVideo>, posters: Map<String, String> = emptyMap(), onOpen: ((Int) -> Unit)?) {
    if (videos.isNotEmpty()) ProfileSection("영상") { PortfolioVideoTiles(videos, posters, onOpen) }
}

/** 칸 제목 없이 영상만 — 편집 화면의 이력서 미리보기도 쓴다. */
@Composable
fun PortfolioVideoTiles(videos: List<PortfolioVideo>, posters: Map<String, String> = emptyMap(), onOpen: ((Int) -> Unit)?) {
    fun poster(v: PortfolioVideo) = posters[v.id] ?: v.posterUrl
    Box(Modifier.fillMaxWidth()) {
        if (videos.size == 1) {
            val v = videos[0]
            Row(
                Modifier.fillMaxWidth().then(if (onOpen != null) Modifier.clickable { onOpen(0) } else Modifier),
                horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                VideoTile(v, poster(v), 22, Modifier.width(150.dp), onOpen?.let { { it(0) } })
                Column(Modifier.weight(1f)) {
                    Text(
                        v.title.ifEmpty { "영상" },
                        fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 21.sp,
                        color = MuyeonColors.textHead, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        videoTime(v.playSeconds),
                        fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 19.sp,
                        color = MuyeonColors.textSub,
                    )
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                videos.forEachIndexed { i, v -> VideoTile(v, poster(v), 16, Modifier.weight(1f), onOpen?.let { { it(i) } }) }
            }
        }
    }
}
