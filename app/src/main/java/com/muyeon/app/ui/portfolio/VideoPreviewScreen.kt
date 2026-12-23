package com.muyeon.app.ui.portfolio

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.likes.components.LikedVideoCard
import com.muyeon.app.ui.quote.QuoteUi
import com.muyeon.app.ui.resume.CtaButton
import com.muyeon.app.ui.resume.GrayChip
import com.muyeon.app.ui.resume.ProfileCtaBar
import com.muyeon.app.ui.resume.ProfileHeroImage
import com.muyeon.app.ui.resume.ProfileSection
import com.muyeon.domain.model.video.PortfolioVideo
import kotlin.math.min
import kotlin.math.roundToInt

/** 미리보기에 그릴 프로필 재료(편집 중인 값). */
data class PreviewOwner(val name: String, val image: String?, val genre: String?, val region: String?, val oneLiner: String, val intro: String, val dancer: Boolean) {
    val sub: String get() = listOfNotNull(genre, region).filter { it.isNotBlank() }.joinToString(" · ")
}

/**
 * ★ 2026-12-23 영상 미리보기 — [프로필][재생 화면][찜] 세 자리에서 실제로 어떻게 보이는지. 화면 부품은 실제 것을 그대로 쓴다.
 *  [videos] 이 영상을 넣은 뒤의 공개 목록, [posters] 아직 서버에 없는 표지. [actionLabel] 이 null 이면 보기만.
 */
@Composable
fun VideoPreviewScreen(
    video: PortfolioVideo, poster: String, source: String, videos: List<PortfolioVideo>, posters: Map<String, String>,
    owner: PreviewOwner, actionLabel: String?, onBack: () -> Unit, onAction: () -> Unit,
) {
    var tab by remember { mutableStateOf(0) }
    FullScreenDialog(dark = false, onDismiss = onBack) {
        Column(Modifier.fillMaxSize().background(MuyeonColors.surface).statusBarsPadding().testTag("video.preview")) {
            Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clickable(onClick = onBack), contentAlignment = Alignment.Center) { PvIcon(R.drawable.ic_pv_back, "뒤로", 24, MuyeonColors.textHead) }
                Text("미리보기", fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MuyeonColors.textHead, maxLines = 1, modifier = Modifier.weight(1f))
                if (actionLabel != null) Box(Modifier.size(width = 72.dp, height = 44.dp).clickable(onClick = onAction).testTag("video.preview.action"), contentAlignment = Alignment.Center) {
                    Text(actionLabel, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MuyeonColors.primary, maxLines = 1, softWrap = false)
                }
            }
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("프로필", "재생 화면", "찜").forEachIndexed { i, t ->
                    val on = i == tab
                    Box(
                        Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(10.dp)).background(if (on) MuyeonColors.textHead else MuyeonColors.tileIdle)
                            .clickable { tab = i }.testTag("video.preview.tab.$i"),
                        contentAlignment = Alignment.Center,
                    ) { Text(t, fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = if (on) Color.White else MuyeonColors.textSub, maxLines = 1, softWrap = false) }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth().background(Color(0xFFF1EFED)).navigationBarsPadding().padding(20.dp)) {
                PhoneFrame {
                    when (tab) {
                        0 -> PreviewProfile(videos, posters, owner)
                        1 -> PreviewPlayer(video, poster, source, owner)
                        else -> PreviewLikes(video, poster, owner)
                    }
                }
            }
        }
    }
}

/** 실제 화면 크기로 그린 뒤 통째로 줄인다 — 글자·간격 비율이 진짜와 같다. */
@Composable
private fun PhoneFrame(content: @Composable () -> Unit) {
    val screenW = LocalConfiguration.current.screenWidthDp
    Box(
        Modifier.layout { m, c ->
            val w = (screenW * density).roundToInt()
            val h = (w * 2.1f).roundToInt()
            val k = min(c.maxWidth.toFloat() / w, c.maxHeight.toFloat() / h)
            val p = m.measure(Constraints.fixed(w, h))
            layout(c.maxWidth, c.maxHeight) {
                p.placeWithLayer((c.maxWidth - w) / 2, (c.maxHeight - h) / 2) { scaleX = k; scaleY = k }
            }
        }.clip(RoundedCornerShape(40.dp)).background(MuyeonColors.surface),
    ) { content() }
}

@Composable
private fun PreviewProfile(videos: List<PortfolioVideo>, posters: Map<String, String>, owner: PreviewOwner) {
    // 큰 글자·작은 화면에서도 영상 칸이 먼저 보이게 거기까지 내린다.
    val show = remember { BringIntoViewRequester() }
    LaunchedEffect(Unit) { show.bringIntoView() }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            ProfileHeroImage(owner.image, owner.genre?.takeIf { it.isNotBlank() }?.let { "$it ${if (owner.dancer) "무용수" else "강사"}" })
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 18.dp)) {
                Text(owner.name.ifBlank { "이름" }, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 26.sp, color = MuyeonColors.textHead)
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOfNotNull(owner.region, owner.genre).filter { it.isNotBlank() }.forEach { GrayChip(it) } }
                if (owner.oneLiner.isNotBlank()) Text(
                    owner.oneLiner, fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp,
                    color = MuyeonColors.textSub, modifier = Modifier.padding(top = 6.dp),
                )
            }
            Box(Modifier.bringIntoViewRequester(show)) { ProfilePortfolioVideos(videos, posters, onOpen = null) }
            if (owner.intro.isNotBlank()) ProfileSection("소개글") {
                Text(owner.intro, fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 22.sp, color = MuyeonColors.body)
            }
            Spacer(Modifier.height(20.dp))
        }
        ProfileCtaBar { CtaButton("레슨 문의", filled = true, modifier = Modifier.weight(1f)) {} }
    }
}

@Composable
private fun PreviewPlayer(video: PortfolioVideo, poster: String, source: String, owner: PreviewOwner) {
    val player = rememberVideoPlayer()
    var ready by remember { mutableStateOf(false) }
    val foreground = rememberInForeground()
    LaunchedEffect(source, video.start, video.end) { player.load(source, video.start, video.end) }
    LaunchedEffect(foreground) { player.playWhenReady = foreground }
    PlayerEvents(player, onEnded = { player.seekTo(0); player.play() }, onFirstFrame = { ready = true })
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        VideoFrame(video, poster, player, ready, Modifier.fillMaxSize())
        Shade(top = false, 300)
        Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 30.dp)) {
            IconSpot(R.drawable.ic_pv_back, "", 26, null)
            Spacer(Modifier.weight(1f))
            IconSpot(R.drawable.ic_pv_sound_off, "", 25, null)
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                PlayerInfo(video.title, videoTime(video.playSeconds), Modifier.weight(1f).padding(end = 12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SideButton(R.drawable.ic_pv_heart, "찜", Color.White, onClick = null)
                    SideButton(R.drawable.ic_pv_share, "공유", Color.White, onClick = null)
                }
            }
            PlayerOwnerRow(owner.name, owner.sub, owner.image, ask = true, onOwner = null, onAsk = null)
        }
    }
}

@Composable
private fun PreviewLikes(video: PortfolioVideo, poster: String, owner: PreviewOwner) {
    Column(Modifier.fillMaxSize().padding(top = 24.dp)) {
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { PvIcon(R.drawable.ic_pv_back, null, 24, MuyeonColors.textHead) }
            Text("찜/관심", fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MuyeonColors.textHead)
        }
        Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            com.muyeon.app.ui.components.Chip("영상", selected = true, onClick = {})
            listOf("레슨", "강사", "공연").forEach { com.muyeon.app.ui.components.Chip(it, selected = false, onClick = {}) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LikedVideoCard(video, poster, owner.name, owner.genre, owner.region, hidden = false, onClick = null, onUnlike = null, modifier = Modifier.weight(1f))
            Spacer(Modifier.weight(1f))
        }
    }
}

/** 이미 올린 영상의 재생 주소. */
internal fun playSource(video: PortfolioVideo): String = QuoteUi.imageUrl(video.url) ?: video.url
