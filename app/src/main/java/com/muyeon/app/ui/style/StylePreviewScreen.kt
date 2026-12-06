package com.muyeon.app.ui.style

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.style.components.StyleCardView
import com.muyeon.app.ui.style.components.StylePhotoPager
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.style.StyleImage
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 12-06 글쓰기 미리보기(전체 화면, 서버 저장 없음) — 위 바 ← · "미리보기", 탭 [목록][상세] + 좌우로 미는 페이지.
 *   시스템 뒤로가기는 이 화면만 닫는다(글쓰기 화면의 나가기 확인창은 뜨지 않는다 — 창이 따로라 뒤로가기를 여기서 먼저 받는다).
 *   [목록] 스타일 탭과 같은 2열 격자(첫 칸 = 내 글 카드, 나머지 = 회색 빈 카드).
 *   [상세] 실제 상세 화면 부품 그대로, 같은 순서. 칩 켜고 끄기만 되고 나머지는 누르기 없음.
 */
@Composable
fun StylePreviewScreen(
    body: String,
    images: List<StyleImage>,
    onClose: () -> Unit,
    vm: StylePreviewViewModel = koinViewModel(),
) {
    val user by vm.me.collectAsStateWithLifecycle()
    val me = StylePreviewMapper.me(user, stringResource(R.string.style_preview_me))
    // 작성 시각은 연 때 한 번(상세 작성자 줄 "방금 전")
    val createdAt = remember { java.time.Instant.now().toString() }
    val post = remember(body, images, me) { StylePreviewMapper.post(body, images, me, createdAt) }
    val card = remember(post) { post.toCard() }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // 흰 바탕이라 상태바 아이콘을 검정으로(창이 따로라 글쓰기 화면 설정이 이어지지 않는다).
        val view = LocalView.current
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let { w ->
                WindowCompat.getInsetsController(w, view).isAppearanceLightStatusBars = true
            }
        }
        Column(Modifier.fillMaxSize().background(AppColors.Surface).navigationBarsPadding().testTag("style.preview.screen")) {
            MainTopBar(stringResource(R.string.style_preview), primary = false, onBack = onClose)
            val pager = rememberPagerState { 2 }
            val scope = rememberCoroutineScope()
            PreviewTabs(
                labels = listOf(stringResource(R.string.style_preview_tab_list), stringResource(R.string.style_preview_tab_detail)),
                selected = pager.currentPage,
                position = pager.currentPage + pager.currentPageOffsetFraction,
                onSelect = { i -> scope.launch { pager.animateScrollToPage(i) } },
            )
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
                if (page == 0) PreviewList(card) else PreviewDetail(post)
            }
        }
    }
}

/** 탭 두 칸 — 아래 밑줄은 페이지 위치를 따라 미끄러진다(누르기·밀기 둘 다 같은 자리). */
@Composable
private fun PreviewTabs(labels: List<String>, selected: Int, position: Float, onSelect: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(44.dp)) {
        val tabW = maxWidth / labels.size
        Row(Modifier.fillMaxSize()) {
            labels.forEachIndexed { i, label ->
                Box(
                    Modifier.width(tabW).fillMaxSize().clickable { onSelect(i) }
                        .testTag(if (i == 0) "style.preview.tab.list" else "style.preview.tab.detail"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = AppTypography.Body15.copy(fontWeight = if (i == selected) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (i == selected) AppColors.TextHead else AppColors.TextHint,
                    )
                }
            }
        }
        HorizontalDivider(Modifier.align(Alignment.BottomStart), thickness = 1.dp, color = AppColors.Divider)
        Box(
            Modifier.align(Alignment.BottomStart).offset(x = tabW * position.coerceIn(0f, (labels.size - 1).toFloat()))
                .width(tabW).height(2.dp).background(AppColors.TextHead),
        )
    }
}

/** [목록] — 스타일 탭 격자와 같은 간격. 첫 칸 내 글, 나머지는 다른 사람 글 자리(회색, 높이를 섞어 메이슨리처럼). */
@Composable
private fun PreviewList(card: com.muyeon.domain.model.style.StyleCard) {
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = Dimensions.spacing3XL),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalItemSpacing = 18.dp,
        userScrollEnabled = false,
    ) {
        item(key = "mine") { StyleCardView(card, onClick = {}) }
        PlaceholderHeights.forEachIndexed { i, h ->
            item(key = "ph$i") {
                Box(Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(14.dp)).background(AppColors.ImagePlaceholder))
            }
        }
    }
}

/** 빈 카드 높이 — 오른쪽 위부터 채워진다. */
private val PlaceholderHeights = listOf(200.dp, 240.dp, 180.dp)

/** [상세] — 실제 상세와 같은 순서: 사진(칩 토글) · 상품 줄 · 버튼 줄 · 작성자 · 본문 · 댓글 한 줄. */
@Composable
private fun PreviewDetail(post: com.muyeon.domain.model.style.StylePost) {
    var showTags by rememberSaveable { mutableStateOf(true) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        StylePhotoPager(post.images, showTags = showTags, onToggleTags = { showTags = !showTags }, onTagClick = {})
        val tags = post.productTags
        if (tags.isNotEmpty()) StyleProductStrip(tags) {}
        ActionRow(post = post, busy = false, onLike = {}, onComment = {}, onScrap = {}, onShare = {}, enabled = false)
        AuthorRow(post, onAuthor = null)
        if (post.body.isNotBlank()) {
            Text(
                post.body, style = AppTypography.Body15, color = AppColors.TextBody,
                modifier = Modifier.padding(horizontal = Dimensions.gutter).padding(bottom = Dimensions.spacingL),
            )
        }
        CommentsSummaryRow(post.commentCount, onTap = null)
        Spacer(Modifier.height(Dimensions.spacing3XL))
    }
}
