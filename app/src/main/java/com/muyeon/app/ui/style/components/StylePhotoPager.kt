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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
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
    /** ★ 12-06 올리기 비율 알약 4:3(가로). */
    const val FOUR_THREE = 4f / 3f
    val ALL = listOf(SQUARE, FOUR_FIVE, THREE_FOUR)

    fun nearest(aspect: Float): Float = ALL.minBy { kotlin.math.abs(it - aspect) }
    /** ★ 12-06 4:3 가로 글도 그대로 보이게 위 한도를 4:3 으로. */
    fun pager(photo: StylePhoto?): Float = (photo?.aspect ?: FOUR_FIVE).coerceIn(THREE_FOUR, FOUR_THREE)
    fun card(photo: StylePhoto?): Float = (photo?.aspect ?: FOUR_FIVE).coerceAtLeast(THREE_FOUR)
}

/** ★ 12-05 3차 태그 나타나기·사라지기 시간(iOS 와 같은 값). */
private const val TAG_ARRIVE_MS = 150
private const val TAG_TOGGLE_MS = 200
private const val TAG_HIDE_SCROLL_MS = 100

/**
 * 상세 사진 넘기기 — PACERA FeedImagePager 를 줄여 옮겼다. 가로 페이지 · 위 오른쪽 "n/전체" · 아래 점.
 *   ★ 12-05 3차 태그는 사진마다 기본으로 보인다([showTags] 기본 켜짐 — 부르는 쪽이 쥔다). 한 번 누르면 0.2초 흐려지며 0.9배로 사라지고,
 *   다시 누르면 거꾸로. 왼쪽 아래 태그 버튼도 같은 토글.
 */
@Composable
fun StylePhotoPager(
    images: List<StyleImage>,
    showTags: Boolean,
    onToggleTags: () -> Unit,
    onTagClick: (StyleTag) -> Unit,
    modifier: Modifier = Modifier,
    /** ★ 12-06 사진 왼쪽 위 이름표 "172cm/78kg"(없으면 null). */
    badge: String? = null,
) {
    if (images.isEmpty()) return
    val frame = StyleFrame.pager(images.first().photo)
    val pager = rememberPagerState { images.size }
    // ★ 12-05 3차 누르기 토글이면 0.2초, 사진에 닿아 나타나면 0.15초, 넘기는 중 숨김은 0.1초.
    var byToggle by remember { mutableStateOf(false) }
    val toggle = { byToggle = true; onToggleTags() }
    val scrolling = pager.isScrollInProgress
    LaunchedEffect(scrolling) { if (scrolling) byToggle = false }
    Box(modifier.fillMaxWidth().aspectRatio(frame).background(AppColors.ImagePlaceholder)) {
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { it }) { page ->
            val img = images[page]
            // 사진마다 태그 기본 보이기 — 넘기는 동안엔 숨기고, 그 사진에 닿자마자 나타난다.
            // ★ 12-05 갤럭시 실기기: 멈춤 애니메이션이 다 끝날 때(isScrollInProgress=false)까지 기다리면 0.4~0.5초 늦었다.
            //  영상처럼 사진이 제자리 10% 안으로 들어오면 바로 나타나게 한다(손가락을 대고 막 끌기 시작할 때도 10% 넘게 움직여야 숨는다).
            val onThis = pager.currentPage == page && kotlin.math.abs(pager.currentPageOffsetFraction) < 0.1f
            val anim = when {
                !onThis -> TAG_HIDE_SCROLL_MS
                byToggle -> TAG_TOGGLE_MS
                else -> TAG_ARRIVE_MS
            }
            Box(
                Modifier.fillMaxSize().clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = toggle,
                ),
                contentAlignment = Alignment.Center,
            ) {
                // ★ 12-06 iOS 와 같게 — 틀 높이는 첫 사진이 정하고, 비율이 다른 사진은 틀 안에 맞춰(양옆·위아래 여백) 통째로 보인다.
                //   이름표(첫 장)·태그·태그 버튼은 틀이 아니라 그 사진 위에 놓는다(잘린 곳에 태그가 숨지 않게).
                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.aspectRatio(img.photo.aspect)) {
                    val density = androidx.compose.ui.platform.LocalDensity.current.density
                    val bw = constraints.maxWidth.toFloat()
                    val bh = constraints.maxHeight.toFloat()
                    RemoteImage(img.photo.url, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    if (page == 0 && badge != null) {
                        // 이름표·태그 버튼이 이 사진의 점·말풍선과 겹치면 35% 로 흐리게(자리·누르기 그대로)
                        var badgeSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
                        val badgeRect = ImageRect(12f * density, 12f * density, badgeSize.width.toFloat(), badgeSize.height.toFloat())
                        val dimBadge = showTags && onThis && badgeSize.width > 0 &&
                            tagsHitControl(badgeRect, bw, bh, img.photo.aspect, img.tags, density)
                        val badgeAlpha by androidx.compose.animation.core.animateFloatAsState(
                            if (dimBadge) CONTROL_DIM_ALPHA else 1f, androidx.compose.animation.core.tween(CONTROL_DIM_MS), label = "badgeDim",
                        )
                        StyleBodyBadge(
                            badge,
                            Modifier.align(Alignment.TopStart).padding(12.dp)
                                .onSizeChanged { sz -> badgeSize = sz }.graphicsLayer { alpha = badgeAlpha },
                        )
                    }
                    StyleTagOverlay(
                        img.tags, visible = showTags && onThis, imageAspect = img.photo.aspect, contentScale = ContentScale.Crop,
                        onTagClick = onTagClick, animMillis = anim,
                    )
                    val dimIndicator = showTags && tagsHitControl(tagIndicatorRect(bh, density), bw, bh, img.photo.aspect, img.tags, density)
                    if (img.tags.isNotEmpty()) StyleTagIndicator(showTags, Modifier.align(Alignment.BottomStart), dimmed = dimIndicator, onClick = toggle)
                }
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

/** ★ 12-06 체형 이름표 — 어두운 반투명 작은 알약 "172cm/78kg"(상세 사진 왼쪽 위 · 카드 표지). */
@Composable
fun StyleBodyBadge(text: String, modifier: Modifier = Modifier) {
    Text(
        text, style = AppTypography.Pill11, color = Color.White, maxLines = 1,
        modifier = modifier.clip(RoundedCornerShape(4.dp)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 6.dp, vertical = 3.dp)
            .then(Modifier.testTag("style.bodyBadge")),
    )
}
