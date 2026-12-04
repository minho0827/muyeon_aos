package com.muyeon.app.ui.style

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.format.timeAgo
import com.muyeon.app.ui.style.components.StyleDailyBars
import com.muyeon.app.ui.style.components.StyleStatCell
import com.muyeon.app.ui.style.components.StyleStatGrid
import com.muyeon.app.ui.style.components.styleThumb
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.style.StyleMyInsights
import com.muyeon.domain.model.style.StylePostInsights
import com.muyeon.domain.model.style.StyleTotals
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * ★ 2026-12-05 스타일 통계(작성자) — 글 하나: 합계 칸 · "최근 14일" 막대 · "상품별 클릭" 목록.
 *   전체([postId] null): 합계 칸 · 글별 목록(누르면 그 글 통계 [onOpenPost]).
 */
@Composable
fun StyleInsightsScreen(
    postId: Long?,
    onBack: () -> Unit,
    onOpenPost: (Long) -> Unit,
    vm: StyleInsightsViewModel = koinViewModel(key = "styleInsights:$postId") { parametersOf(postId) },
) {
    val s by vm.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(AppColors.Surface)) {
        MainTopBar(stringResource(if (postId == null) R.string.style_stats_all else R.string.style_stats_title), primary = false, onBack = onBack)
        when {
            s.loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = AppColors.Primary) }
            s.error != null -> EmptyView(title = s.error!!, buttonText = stringResource(R.string.common_retry), onButton = vm::load)
            else -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(Dimensions.gutter),
                verticalArrangement = Arrangement.spacedBy(Dimensions.spacingL),
            ) {
                s.post?.let { PostInsights(it) }
                s.mine?.let { MyInsights(it, onOpenPost) }
                Spacer(Modifier.height(Dimensions.spacing3XL))
            }
        }
    }
}

@Composable
fun styleTotalCells(t: StyleTotals, withPosts: Boolean): List<StyleStatCell> = listOfNotNull(
    if (withPosts) StyleStatCell(stringResource(R.string.style_stat_posts), t.postCount) else null,
    StyleStatCell(stringResource(R.string.style_stat_view), t.viewCount),
    StyleStatCell(stringResource(R.string.style_stat_click), t.clickCount),
    StyleStatCell(stringResource(R.string.style_stat_like), t.likeCount),
    StyleStatCell(stringResource(R.string.style_stat_comment), t.commentCount),
    StyleStatCell(stringResource(R.string.style_stat_scrap), t.scrapCount),
)

@Composable
private fun PostInsights(p: StylePostInsights) {
    StyleStatGrid(styleTotalCells(p.totals, withPosts = false))
    Title(stringResource(R.string.style_stats_daily))
    StyleDailyBars(p.daily)
    Title(stringResource(R.string.style_stats_tags))
    if (p.tags.isEmpty()) Text(stringResource(R.string.style_stats_tags_empty), style = AppTypography.Body14, color = AppColors.TextHint)
    p.tags.sortedByDescending { it.clickCount }.forEach { t ->
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    listOfNotNull(t.brand, t.name).joinToString(" ").ifBlank { t.url.orEmpty() },
                    style = AppTypography.Body14, color = if (t.removed) AppColors.TextHint else AppColors.TextHead,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (t.removed) Text(stringResource(R.string.style_stats_tag_removed), style = AppTypography.Caption12, color = AppColors.TextHint)
            }
            Text(stringResource(R.string.style_stats_clicks_n, t.clickCount), style = AppTypography.Body14SemiBold, color = AppColors.TextHead)
        }
        HorizontalDivider(color = AppColors.Divider)
    }
}

@Composable
private fun MyInsights(m: StyleMyInsights, onOpenPost: (Long) -> Unit) {
    StyleStatGrid(styleTotalCells(m.totals, withPosts = true))
    Title(stringResource(R.string.style_stats_posts))
    if (m.posts.isEmpty()) Text(stringResource(R.string.style_stats_posts_empty), style = AppTypography.Body14, color = AppColors.TextHint)
    m.posts.forEach { p ->
        Row(
            Modifier.fillMaxWidth().clickable { onOpenPost(p.id) }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RemoteImage(styleThumb(p.cover?.url), Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(R.string.style_my_stats_line, p.viewCount, p.clickCount),
                    style = AppTypography.Body14SemiBold, color = AppColors.TextHead,
                )
                Text(
                    "${stringResource(R.string.style_stat_like)} ${p.likeCount} · ${stringResource(R.string.style_stat_comment)} ${p.commentCount} · ${stringResource(R.string.style_stat_scrap)} ${p.scrapCount}",
                    style = AppTypography.Caption12, color = AppColors.TextSub,
                )
                Text(
                    timeAgo(p.createdAt) + if (p.status == "HIDDEN") " · " + stringResource(R.string.style_hidden_badge) else "",
                    style = AppTypography.Caption12, color = AppColors.TextHint,
                )
            }
        }
        HorizontalDivider(color = AppColors.Divider)
    }
}

@Composable
private fun Title(text: String) = Text(text, style = AppTypography.Section16, color = AppColors.TextHead, modifier = Modifier.padding(top = Dimensions.spacingS))
