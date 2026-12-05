package com.muyeon.app.ui.style

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.muyeon.app.R
import com.muyeon.app.ui.components.Avatar
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.style.StyleAuthor
import kotlin.math.roundToInt

/*
 * ★ 2026-12-05 [태그 상품] 길게 눌러 미리보기 — 인스타그램 영상 값.
 *   열기: 눌린 칸 자리·크기에서 카드가 커진다(스프링 약 0.2초, 넘침 거의 없음) + 뒤 화면 어두워지며 흐려짐(API 31 이상만 흐림).
 *   메뉴 판은 0.1초 늦게 흐렸다 선명해진다. 손을 떼도 열린 채, 바깥 누르기·뒤로 = 칸 자리로 줄어들며(0.18초) 닫힘.
 */

/** 뒤 화면 흐림 최대(열림 1 일 때). */
val PreviewBlurMax = 24.dp
/** 뒤 화면 어둡게 — 흐림이 있으면 옅게, 없으면(API 30 이하) 조금 더 진하게. */
private val ScrimAlpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.35f else 0.55f
private val CardSide = 20.dp
private val CardHead = 52.dp
private val CardGap = 12.dp
private val MenuRow = 42.dp
private val MenuPad = 6.dp
private const val MENU_ROWS = 3
private const val MAX_IMAGE_RATIO = 0.6f
/** 크기를 모를 때 사진 비율(높이/폭) — 스타일 기본 4:5. */
private const val DEFAULT_ASPECT = 1.25f
private const val CLOSE_MS = 180
private const val MENU_DELAY_MS = 100L
private const val MENU_IN_MS = 150
private val MenuGlass = Color(0xFF2A2A2C).copy(alpha = 0.86f)

/** 열림 정도(0 = 칸 자리, 1 = 다 열림) — 화면이 뒤 흐림에도 같이 쓴다. */
class StyleProductPreviewAnim {
    val progress = Animatable(0f)
    var closing by mutableStateOf(false)
}

/** 뒤 화면(목록) 흐림·어둡게 — API 31 이상만 RenderEffect 흐림. */
fun Modifier.previewBackdrop(anim: StyleProductPreviewAnim, active: Boolean): Modifier =
    if (!active || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) this
    else graphicsLayer {
        val p = anim.progress.value.coerceIn(0f, 1f)
        val r = PreviewBlurMax.toPx() * p
        renderEffect = if (r > 0.5f) BlurEffect(r, r, TileMode.Decal) else null
    }

@Composable
fun StyleProductPreviewLayer(
    preview: StyleProductPreview,
    anim: StyleProductPreviewAnim,
    author: StyleAuthor?,
    onClose: () -> Unit,
    onOpenPost: () -> Unit,
    onOpenProduct: () -> Unit,
    onShare: () -> Unit,
) {
    val item = preview.item
    val menu = remember { Animatable(0f) }
    LaunchedEffect(preview) {
        menu.snapTo(0f)
        kotlinx.coroutines.delay(MENU_DELAY_MS)
        menu.animateTo(1f, androidx.compose.animation.core.tween(MENU_IN_MS))
    }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val latestClose by rememberUpdatedState(onClose)
    val density = LocalDensity.current
    val statusTop = WindowInsets.statusBars.getTop(density)
    val navBottom = WindowInsets.navigationBars.getBottom(density)

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .onGloballyPositioned { origin = it.positionInWindow() }
            // 바깥 누르기 = 닫기(층 전체가 눌림을 먹어 뒤 목록은 눌리지 않는다)
            .pointerInput(Unit) { detectTapGestures { if (!anim.closing) latestClose() } },
    ) {
        val p = anim.progress.value
        val pc = p.coerceIn(0f, 1f)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = ScrimAlpha * pc)))

        with(density) {
            val w = constraints.maxWidth.toFloat()
            val h = constraints.maxHeight.toFloat()
            // 다 열린 카드 자리 — 폭 = 화면 − 좌우 20, 사진은 비율 그대로·최대 높이 화면 60%(넘치면 폭을 줄인다)
            val aspect = item.previewAspect ?: DEFAULT_ASPECT
            var cardW = w - CardSide.toPx() * 2
            var imgH = cardW * aspect
            val maxImg = h * MAX_IMAGE_RATIO
            if (imgH > maxImg) { imgH = maxImg; cardW = imgH / aspect }
            val headH = CardHead.toPx()
            val cardH = headH + imgH
            val menuH = MenuRow.toPx() * MENU_ROWS + MenuPad.toPx() * 2
            val groupH = cardH + CardGap.toPx() + menuH
            val minTop = statusTop + 12.dp.toPx()
            val maxTop = (h - navBottom - 12.dp.toPx() - groupH).coerceAtLeast(minTop)
            // 가운데보다 조금 위
            val top = ((h - groupH) / 2f - 24.dp.toPx()).coerceIn(minTop, maxTop)
            val left = (w - cardW) / 2f

            // 눌린 칸(창 기준) → 이 층 기준
            val from = preview.from.translate(-origin.x, -origin.y)
            val x = lerp(from.left, left, p)
            val y = lerp(from.top, top, p)
            val cw = lerp(from.width, cardW, p).coerceAtLeast(1f)
            val headNow = headH * pc
            val ch = lerp(from.height, cardH, p).coerceAtLeast(headNow + 1f)
            val corner = lerp(12f, 16f, pc).dp
            val cardAlpha = if (anim.closing) (p / 0.3f).coerceIn(0f, 1f) else 1f

            Column(
                Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                    .size(cw.toDp(), ch.toDp())
                    .graphicsLayer { alpha = cardAlpha; shadowElevation = 12.dp.toPx() * pc; shape = RoundedCornerShape(corner); clip = true }
                    .background(AppColors.Surface)
                    .clickable(enabled = !anim.closing, onClick = onOpenPost),
            ) {
                // 머리줄 — 이 페이지 주인 사진 28 + 이름
                Row(
                    Modifier.fillMaxWidth().height(headNow.toDp()).graphicsLayer { alpha = pc }.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(author?.image, 28.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        author?.name.orEmpty(), style = AppTypography.Body14SemiBold, color = AppColors.TextHead,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).background(AppColors.ImagePlaceholder)) {
                    RemoteImage(item.previewImage, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    // 그 태그 위치 점 — 상세 태그 점과 같은 모양(흰 10 동그라미 + 그림자). 다 열린 뒤에만.
                    val dot = item.previewDot
                    val dotAlpha = ((pc - 0.7f) / 0.3f).coerceIn(0f, 1f)
                    if (dot != null && dotAlpha > 0f) {
                        val half = 5.dp
                        Box(
                            Modifier.offset(maxWidth * dot.first - half, maxHeight * dot.second - half)
                                .graphicsLayer { alpha = dotAlpha }
                                .size(10.dp).shadow(2.dp, CircleShape).clip(CircleShape).background(Color.White),
                        )
                    }
                }
            }

            // 메뉴 판 — 카드 아래 왼쪽 정렬, 폭은 카드의 약 55%(글자가 들어가게 최소 200)
            val m = menu.value
            val menuW = maxOf(cardW * 0.55f, 200.dp.toPx()).coerceAtMost(cardW)
            val menuAlpha = if (anim.closing) pc * m else m
            if (menuAlpha > 0.01f) {
                Column(
                    Modifier.offset { IntOffset(left.roundToInt(), (top + cardH + CardGap.toPx()).roundToInt()) }
                        .width(menuW.toDp())
                        .graphicsLayer {
                            alpha = menuAlpha
                            // 흐렸다 선명해짐(API 31 이상)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                val r = 8.dp.toPx() * (1f - m)
                                renderEffect = if (r > 0.5f) BlurEffect(r, r, TileMode.Decal) else null
                            }
                            shape = RoundedCornerShape(14.dp); clip = true
                        }
                        .background(MenuGlass)
                        .padding(vertical = MenuPad),
                ) {
                    MenuLine(Icons.Outlined.Visibility, stringResource(R.string.style_preview_open_post), !anim.closing, onOpenPost)
                    MenuLine(Icons.Filled.LocalOffer, stringResource(R.string.style_preview_open_product), !anim.closing, onOpenProduct)
                    MenuLine(Icons.Outlined.Share, stringResource(R.string.style_share), !anim.closing, onShare)
                }
            }
        }
    }
}


@Composable
private fun MenuLine(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(MenuRow).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = AppTypography.Body15.copy(fontWeight = FontWeight.Medium), color = Color.White, maxLines = 1)
    }
}
