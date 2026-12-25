package com.muyeon.app.ui.bit.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.bit.BitColors
import com.muyeon.app.ui.bit.BitDimens
import com.muyeon.app.ui.bit.BitMotion
import com.muyeon.app.ui.bit.character.BitCharacter
import com.muyeon.app.ui.bit.character.BitMood
import com.muyeon.app.ui.bit.BitType
import kotlinx.coroutines.launch

/*
 * ★ 2026-12-15 비트 말풍선 · ••• · 처음 등장 움직임 — PACERA ConciergeBubbles.kt / ConciergeProgress.kt 그대로 이식.
 *   글자는 줄 수 제한 없이 끝까지(10줄 이상·긴 단어도 잘리지 않게 줄바꿈).
 */

/** 비트 얼굴 — 지난 줄은 가만히, 지금 답을 기다리는 줄만 움직인다([animated]). */
@Composable
fun BitAvatar(size: Dp, modifier: Modifier = Modifier, animated: Boolean = false) {
    BitCharacter(BitMood.IDLE, size, modifier, animated = animated)
}

/** 비트 말풍선 — 왼쪽, 최대 348, 안쪽 16/12, 반경 20. */
@Composable
fun BitBubble(text: String, maxWidth: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .widthIn(max = maxWidth)
            .clip(RoundedCornerShape(BitDimens.bubbleRadius))
            .background(BitColors.surface1)
            .padding(horizontal = BitDimens.bubblePadH, vertical = BitDimens.bubblePadV)
            .testTag(BitTags.BIT_BUBBLE),
    ) {
        Text(text, style = BitType.body, color = BitColors.textPrimary)
    }
}

/** 사용자 말풍선 — 오른쪽, 최대 282, 주황 바탕. */
@Composable
fun UserBubble(text: String, maxWidth: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .widthIn(max = maxWidth)
            .clip(RoundedCornerShape(BitDimens.bubbleRadius))
            .background(BitColors.userBubble)
            .padding(horizontal = BitDimens.bubblePadH, vertical = BitDimens.bubblePadV)
            .testTag(BitTags.USER_BUBBLE),
    ) {
        Text(text, style = BitType.body, color = BitColors.onUserBubble)
    }
}

enum class BitEntrance { NONE, TYPED, AGENT }

/**
 * 처음 그려질 때의 움직임(페이서 §4). [played] 에 한 번 넣은 키는 다시 움직이지 않는다(스크롤로 다시 그려질 때·복원 뒤).
 *   TYPED: +60 에서 솟음 · 흐림 10 → 0 · 투명 0 → 1(0.2초). AGENT: +80 에서 올라옴.
 */
@Composable
fun BitEntranceBox(
    key: String,
    entrance: BitEntrance,
    played: MutableSet<String>,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val animate = remember(key) { entrance != BitEntrance.NONE && played.add(key) }
    if (!animate) {
        Box(modifier) { content() }
        return
    }
    val density = LocalDensity.current
    val rise = if (entrance == BitEntrance.TYPED) BitMotion.sendRise else BitMotion.arriveRise
    val progress = remember(key) { Animatable(0f) }
    val fade = remember(key) { Animatable(if (entrance == BitEntrance.TYPED) 0f else 1f) }
    LaunchedEffect(key) {
        val spec = if (entrance == BitEntrance.AGENT) BitMotion.arriveSpring<Float>() else BitMotion.sendSpring()
        launch { progress.animateTo(1f, spec) }
        launch { fade.animateTo(1f, tween(BitMotion.SEND_FADE_MS)) }
    }
    val risePx = with(density) { rise.toPx() }
    val blurDp = if (entrance == BitEntrance.TYPED) 10.dp * (1f - fade.value) else 0.dp
    Box(
        modifier
            .graphicsLayer {
                translationY = (1f - progress.value) * risePx
                alpha = fade.value
            }
            .then(if (blurDp > 0.dp && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(blurDp, BlurredEdgeTreatment.Unbounded) else Modifier),
    ) { content() }
}

/** ••• — 48×32 캡슐, 점 6, 0.2초씩 늦게 5dp 오르내리며 진해짐, 한 주기 1.2초. */
@Composable
fun BitTypingIndicator(modifier: Modifier = Modifier) {
    val a11y = stringResource(R.string.bit_a11y_typing)
    val t = rememberInfiniteTransition(label = "typing")
    val bouncePx = with(LocalDensity.current) { BitDimens.typingBounce.toPx() }
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(BitMotion.TYPING_IN_MS)) }
    Row(
        modifier
            .graphicsLayer {
                alpha = appear.value
                val s = 0.8f + 0.2f * appear.value
                scaleX = s; scaleY = s
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
            }
            .size(BitDimens.typingWidth, BitDimens.typingHeight)
            .clip(CircleShape)
            .background(BitColors.surface1)
            .semantics { contentDescription = a11y }
            .testTag(BitTags.TYPING),
        horizontalArrangement = Arrangement.spacedBy(BitDimens.typingDotGap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { i ->
            val y by t.animateFloat(
                initialValue = 0f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = BitMotion.TYPING_PERIOD_MS
                        0f at 0 using BitMotion.EaseInOut
                        -1f at BitMotion.TYPING_BOUNCE_MS / 2 using BitMotion.EaseInOut
                        0f at BitMotion.TYPING_BOUNCE_MS
                    },
                    initialStartOffset = StartOffset(i * BitMotion.TYPING_STAGGER_MS),
                ),
                label = "dot$i",
            )
            Box(
                Modifier
                    .offset { IntOffset(0, (y * bouncePx).toInt()) }
                    .graphicsLayer { alpha = 0.4f + 0.6f * -y }
                    .size(BitDimens.typingDot)
                    .clip(CircleShape)
                    .background(BitColors.main),
            )
        }
    }
}

/** 스켈레톤 맥박(로딩) — 페이서 Skeleton. */
@Composable
fun BitSkeleton(modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "skeleton")
    val a by t.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(BitMotion.SKELETON_PERIOD_MS / 2, easing = LinearEasing), RepeatMode.Reverse),
        label = "a",
    )
    Box(modifier.graphicsLayer { alpha = a }.background(BitColors.skeleton))
}

/** UI 시험용 표시. */
object BitTags {
    const val SCREEN = "bit_screen"
    const val BACK = "bit_back"
    const val MESSAGE_LIST = "bit_messages"
    const val BIT_BUBBLE = "bit_bubble"
    const val USER_BUBBLE = "bit_user_bubble"
    const val TYPING = "bit_typing"
    const val CHOICE_ROW = "bit_choice_row"
    const val INPUT = "bit_input"
    const val SEND = "bit_send"
    const val SAVE_AS_IS = "bit_save_as_is"
    const val FILL = "bit_fill"
    const val RETRY = "bit_retry"
    const val SCROLL_BOTTOM = "bit_scroll_bottom"
    const val CTA = "bit_cta"
    const val HINT_CHIP = "bit_hint_chip"
    const val POSE = "bit.pose."
    const val HINT_REFRESH = "bit_hint_refresh"
    const val INQUIRY_FREE = "inquiry_free"
}
