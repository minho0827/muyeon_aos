package com.muyeon.app.ui.resume

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.jobposting.power.rememberReduceMotion
import com.muyeon.app.ui.quote.QuoteUi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val CcEase = CubicBezierEasing(.2f, .8f, .2f, 1f)
private val CcInk = Color(0xFF161210)
private val CcGray = Color(0xFF9C8E84)

/**
 * ★ 2026-12-19 함께 출연한 무용연 회원 — 시안 A(흐린 포스터 + 출연자 카드).
 *   오른쪽에서 밀려 들어오는 전체 화면. 뒤로 가면 펼친 줄 그대로인 프로필로 돌아간다.
 *   카드 누르면 그 회원 공개 프로필(기존 함께 출연 누름과 같은 길).
 */
@Composable
fun CoCastScreen(work: CareerWork, onOpenProfile: (Int) -> Unit, onClose: () -> Unit) {
    val reduce = rememberReduceMotion()
    val scope = rememberCoroutineScope()
    val widthPx = with(LocalDensity.current) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
    val slide = remember { Animatable(if (reduce) 0f else 1f) }
    LaunchedEffect(Unit) { if (!reduce) slide.animateTo(0f, tween(300, easing = CcEase)) }
    val close: () -> Unit = {
        scope.launch {
            if (!reduce) slide.animateTo(1f, tween(240, easing = CcEase))
            onClose()
        }
    }

    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            Modifier.fillMaxSize().graphicsLayer { translationX = slide.value * widthPx }.background(CcInk).testTag("cocast.screen"),
        ) {
            CoCastBackground(work.posterUrl)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()) {
                // 위 막대 — 둥근 흰 ‹ + 제목
                Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(32.dp).clip(CircleShape).background(Color.White).clickable(onClick = close)
                            .semantics { contentDescription = "뒤로"; role = Role.Button }.testTag("cocast.back"),
                        contentAlignment = Alignment.Center,
                    ) { Text("‹", fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = CcInk) }
                    Text(
                        "함께 출연한 무용연 회원", fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                        color = Color.White, maxLines = 1, modifier = Modifier.padding(start = 10.dp),
                    )
                }
                CoCastHeader(work, reduce)
                Text(
                    "함께 출연한 무용연 회원 ${work.fellows.size}명",
                    fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White.copy(alpha = .85f),
                    modifier = Modifier.padding(start = 16.dp, top = 22.dp, bottom = 10.dp),
                )
                FellowGrid(work.fellows, reduce, onOpenProfile)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** 뒤 배경 — 포스터 흐리게 + 어둡게. 포스터 없으면 주황 톤온톤 그라데이션 + 같은 어둠. */
@Composable
private fun CoCastBackground(posterUrl: String?) {
    // ★ 12-19 컴포넌트 분리 — 포스터 배경 · 그라데이션 배경은 따로 만든 컴포넌트, 여기서는 고르기만.
    Box(Modifier.fillMaxSize()) {
        if (posterUrl != null) BlurredPosterBackdrop(posterUrl) else GradientBackdrop()
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .45f)))
    }
}

@Composable
private fun BlurredPosterBackdrop(posterUrl: String) {
    AsyncImage(
        QuoteUi.imageUrl(posterUrl), null, contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.15f; scaleY = 1.15f }.blur(18.dp),
    )
}

@Composable
private fun GradientBackdrop() {
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(MuyeonTone.OR100, MuyeonTone.OR300, MuyeonTone.OR500))))
}

/** 가운데 또렷한 포스터(150×200) + 작품명 · 연도 · 공연장. 0.45초 떠오름. */
@Composable
private fun CoCastHeader(work: CareerWork, reduce: Boolean) {
    val a = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduce) a.animateTo(1f, tween(450, easing = CcEase)) }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)
            .graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 24.dp.toPx() },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (work.posterUrl != null) {
            AsyncImage(
                QuoteUi.imageUrl(work.posterUrl), null, contentScale = ContentScale.Crop,
                modifier = Modifier.padding(top = 8.dp, bottom = 14.dp).size(150.dp, 200.dp)
                    .shadow(16.dp, RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp)).background(Color(0xFF3A2A22))
                    .testTag("cocast.poster"),
            )
        }
        Text(
            work.title, fontFamily = customFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, lineHeight = 22.sp,
            color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
        listOfNotNull(work.year, work.venue).joinToString(" · ").takeIf { it.isNotEmpty() }?.let {
            Text(
                it, fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = Color.White.copy(alpha = .7f),
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** 2칸 격자 · 사이 10 · 양옆 16. 1명이면 반 너비 카드 하나 가운데. 카드는 0.1초 간격으로 0.4초 떠오름. */
@Composable
private fun FellowGrid(fellows: List<WorkFellow>, reduce: Boolean, onOpenProfile: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        val cardW = (maxWidth - 10.dp) / 2
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            fellows.chunked(2).forEachIndexed { r, row ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = if (fellows.size == 1) Arrangement.Center else Arrangement.spacedBy(10.dp),
                ) {
                    row.forEachIndexed { c, f -> FellowCard(f, cardW, r * 2 + c, reduce) { onOpenProfile(f.userId) } }
                }
            }
        }
    }
}

@Composable
private fun FellowCard(f: WorkFellow, w: Dp, index: Int, reduce: Boolean, onClick: () -> Unit) {
    val a = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (reduce) return@LaunchedEffect
        delay(150L + index * 100L)
        a.animateTo(1f, tween(400, easing = CcEase))
    }
    Column(
        Modifier.width(w)
            .graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 20.dp.toPx(); transformOrigin = TransformOrigin.Center }
            .clip(RoundedCornerShape(14.dp)).background(Color.White).clickable(onClick = onClick)
            .semantics { contentDescription = "${f.name} 프로필"; role = Role.Button }
            .testTag("cocast.fellow.${f.userId}"),
    ) {
        val url = QuoteUi.imageUrl(f.image)
        Box(Modifier.fillMaxWidth().height(w).background(MuyeonTone.OR100), contentAlignment = Alignment.Center) {
            if (url != null) FellowPhoto(url) else FellowInitial(f.name)
        }
        // ★ 12-19 장르 · 역 칸은 없어도 자리를 지킨다(투명) — 옆 카드와 높이가 같게, 칸을 넣고 빼지 않는다.
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(f.name, fontFamily = customFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = CcInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                f.genres.joinToString(" · ").ifEmpty { " " }, fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = CcGray,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fadeAlpha(if (f.genres.isNotEmpty()) 1f else 0f),
            )
            Text(
                f.role ?: " ", fontFamily = customFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = MuyeonTone.OR700,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp).fadeAlpha(if (f.role != null) 1f else 0f)
                    .clip(RoundedCornerShape(4.dp)).background(MuyeonTone.OR100).padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun FellowPhoto(url: String) {
    AsyncImage(url, null, contentScale = ContentScale.Crop, alignment = TopFocus, modifier = Modifier.fillMaxSize())
}

@Composable
private fun FellowInitial(name: String) {
    Text(name.take(1), fontFamily = customFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, color = MuyeonTone.OR700)
}

/** 사진 위 20% 지점을 기준으로 자른다(얼굴이 잘리지 않게). */
private val TopFocus = androidx.compose.ui.BiasAlignment(0f, -0.6f)
