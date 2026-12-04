package com.muyeon.app.ui.style.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.style.StyleImage
import com.muyeon.domain.model.style.StylePhoto
import com.muyeon.domain.model.style.StyleTag

/**
 * ★ 2026-12-05 사진 비율(폭/높이) 규칙 — iOS 와 같은 값.
 *   올리기: 첫 사진에 가장 가까운 1:1·4:5·3:4([nearest])로 모든 사진을 가운데 자른다.
 *   상세 페이저: 첫 사진 비율을 0.75~1 로 가둔 값([pager]). 격자 표지: 3:4 보다 길면 3:4 로 자른다([card]).
 *   사진은 틀에 Crop. 태그 좌표는 올린 사진 기준이라 틀이 달라도 같은 자리를 가리킨다.
 */
object StyleFrame {
    const val SQUARE = 1f
    const val FOUR_FIVE = 0.8f
    const val THREE_FOUR = 0.75f
    val ALL = listOf(SQUARE, FOUR_FIVE, THREE_FOUR)

    fun nearest(aspect: Float): Float = ALL.minBy { kotlin.math.abs(it - aspect) }
    fun pager(photo: StylePhoto?): Float = (photo?.aspect ?: FOUR_FIVE).coerceIn(THREE_FOUR, SQUARE)
    fun card(photo: StylePhoto?): Float = (photo?.aspect ?: FOUR_FIVE).coerceAtLeast(THREE_FOUR)
}

/**
 * 상세 사진 넘기기 — PACERA FeedImagePager 를 줄여 옮겼다. 가로 페이지 · 위 오른쪽 "n/전체" · 아래 점.
 *   사진을 한 번 누르면 칩이 보였다 사라진다([showTags] 기본 꺼짐 — 부르는 쪽이 쥔다). 칩 있는 사진이면 왼쪽 아래 태그 표시.
 */
@Composable
fun StylePhotoPager(
    images: List<StyleImage>,
    showTags: Boolean,
    onToggleTags: () -> Unit,
    onTagClick: (StyleTag) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (images.isEmpty()) return
    val frame = StyleFrame.pager(images.first().photo)
    val pager = rememberPagerState { images.size }
    Box(modifier.fillMaxWidth().aspectRatio(frame).background(AppColors.ImagePlaceholder)) {
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { it }) { page ->
            val img = images[page]
            Box(
                Modifier.fillMaxSize().clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onToggleTags,
                ),
            ) {
                RemoteImage(img.photo.url, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                StyleTagOverlay(img.tags, visible = showTags, imageAspect = img.photo.aspect, contentScale = ContentScale.Crop, onTagClick = onTagClick)
                if (img.tags.isNotEmpty()) StyleTagIndicator(showTags, Modifier.align(Alignment.BottomStart))
            }
        }
        if (images.size > 1) {
            Text(
                "${pager.currentPage + 1}/${images.size}",
                style = AppTypography.Caption12, color = Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 8.dp, vertical = 3.dp),
            )
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                repeat(images.size) { i ->
                    Box(Modifier.size(6.dp).clip(CircleShape).background(if (i == pager.currentPage) Color.White else Color.White.copy(alpha = 0.45f)))
                }
            }
        }
    }
}
