package com.muyeon.app.ui.resume

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.jobposting.power.rememberReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PeekEase = CubicBezierEasing(.2f, .8f, .2f, 1f)

/**
 * ★ 2026-12-19 프로필 옆으로 넘기기 · 전체 화면(A) — 화면 한 장 = 강사 한 명, 들어온 목록 순서대로.
 *   - 처음 한 번만(profile_peek_count) 1.2초 뒤 왼쪽으로만 36dp 밀어 다음 강사 끝을 보였다가(280ms) 160ms 머물고 스프링(400 · .75)으로 제자리.
 *     오른쪽(이전 강사 쪽)으로는 움직이지 않음. 한 번이라도 직접 넘기면(profile_swiped) 다시 안 함. 움직이는 중 손이 닿으면 바로 멈춤.
 *   - 애니메이션 끔이면 움직임 없이 이름 알약(‹ 이전 · 다음 ›)만 2초 뒤 0.2초 흐려짐(겹쳐 뜨는 층).
 *   - 번호(3 / 24) 없음 · 넘긴 장은 뒤로 가기 기록에 쌓이지 않음 · 옆 ±1명은 미리 그림.
 */
@Composable
fun ProfilePager(
    pages: List<ProfilePage>,
    startUserId: Int,
    onCurrent: (Int) -> Unit,
    page: @Composable (Int) -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val start = pages.indexOfFirst { it.userId == startUserId }.coerceAtLeast(0)
    val pager = rememberPagerState(start) { pages.size }
    val reduce = rememberReduceMotion()
    val current by rememberUpdatedState(onCurrent)
    val pillAlpha = remember { Animatable(0f) }
    var userTouched by remember { mutableStateOf(false) }

    // 지금 장 알리기 · 직접 넘긴 기록.
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { p ->
            pages.getOrNull(p)?.let { current(it.userId) }
            if (p != start && userTouched) ProfilePeekRules.setSwiped(context)
        }
    }
    LaunchedEffect(pager) {
        pager.interactionSource.interactions.collect { if (it is DragInteraction.Start) userTouched = true }
    }
    // 처음 들어올 때 살짝 보여 주기(왼쪽만).
    LaunchedEffect(Unit) {
        if (!ProfilePeekRules.shouldPeek(ProfilePeekRules.count(context), ProfilePeekRules.swiped(context), pages.size, start)) return@LaunchedEffect
        ProfilePeekRules.addCount(context)
        // 화면이 다 그려지고(사진 · 글을 받는 시간) 나서 — 도는 표시 위에서 움직이지 않게.
        delay(1200)
        if (userTouched) return@LaunchedEffect
        if (reduce) {
            // 애니메이션 끔 — 움직임 없이 이름 알약만 2초.
            pillAlpha.animateTo(1f, tween(200)); delay(2000); pillAlpha.animateTo(0f, tween(200))
            return@LaunchedEffect
        }
        val px = with(density) { 36.dp.toPx() }
        runCatching {
            pager.animateScrollBy(px, tween(280, easing = PeekEase))
            delay(160)
            pager.animateScrollBy(-px, spring(dampingRatio = .75f, stiffness = 400f))
        }
        // 손이 닿아 끊겼으면 손짓이 이어받는다(페이저가 알아서 가까운 장으로 맞춤).
    }

    val prev = pages.getOrNull(pager.currentPage - 1)?.name
    val next = pages.getOrNull(pager.currentPage + 1)?.name
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Box(
        Modifier.fillMaxSize().semantics {
            customActions = listOfNotNull(
                next?.let { CustomAccessibilityAction("다음 강사") { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }; true } },
                prev?.let { CustomAccessibilityAction("이전 강사") { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }; true } },
            )
        },
    ) {
        HorizontalPager(pager, Modifier.fillMaxSize().testTag("profile.pager"), beyondViewportPageCount = 1, key = { pages[it].userId }) { i ->
            page(pages[i].userId)
        }
        // ★ 12-19 이름 알약은 늘 그 자리에 두고 투명도만(넣고 빼지 않는다).
        PagerNamePill(prev, next, pillAlpha.value, Modifier.align(Alignment.BottomCenter))
    }
}

/** 이름 알약(‹ 이전 · 다음 ›) — 겹쳐 뜨는 층. 안 보일 때는 투명 · 읽기 화면에서도 숨김. */
@Composable
private fun PagerNamePill(prev: String?, next: String?, alpha: Float, modifier: Modifier) {
    Text(
        listOfNotNull(prev?.let { "‹ $it" }, next?.let { "$it ›" }).joinToString(" · "),
        fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White,
        modifier = modifier.navigationBarsPadding().padding(bottom = 96.dp)
            .then(if (alpha > 0f) Modifier else Modifier.clearAndSetSemantics { })
            .fadeAlpha(alpha).clip(RoundedCornerShape(18.dp)).background(Color(0xCC1F1A17))
            .padding(horizontal = 14.dp, vertical = 8.dp).testTag("profile.pager.pill"),
    )
}
