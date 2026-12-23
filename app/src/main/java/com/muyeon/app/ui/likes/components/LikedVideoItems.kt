package com.muyeon.app.ui.likes.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.common.fadeAlpha
import com.muyeon.app.ui.components.HeartButton
import com.muyeon.app.ui.components.SlotText
import com.muyeon.app.ui.portfolio.PortfolioThumbImage
import com.muyeon.app.ui.portfolio.ThumbMarks
import com.muyeon.app.ui.portfolio.VideoBadge
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.video.PortfolioVideo

/** 찜한 영상 카드(그리드) — [LikedCard] 와 같은 줄 순서: 지역 · 제목 · 이름과 장르(시제품). 숨긴 영상이면 흐리게 + "비공개". */
@Composable
fun LikedVideoCard(
    video: PortfolioVideo?, poster: String, name: String, genre: String?, region: String?, hidden: Boolean,
    onClick: (() -> Unit)?, onUnlike: (() -> Unit)?, modifier: Modifier = Modifier,
) {
    Column(modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).testTag("likes.video")) {
        Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(RoundedCornerShape(10.dp))) {
            VideoPicture(video, poster, hidden)
            HeartButton(true, onUnlike ?: {}, size = 22.dp, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
        Column(Modifier.fadeAlpha(if (hidden) 0.5f else 1f)) {
            SlotText(region, AppTypography.Caption12, AppColors.TextHint, Modifier.padding(top = 10.dp))
            SlotText(video?.title?.ifEmpty { null } ?: "영상", AppTypography.Body15, AppColors.TextHead, Modifier.padding(top = 2.dp))
            SlotText(listOfNotNull(name, genre).joinToString(" · "), AppTypography.Sub13, AppColors.TextSub, Modifier.padding(top = 2.dp))
        }
    }
}

/** 찜한 영상 한 줄(목록 보기) — 썸네일 63×84. */
@Composable
fun LikedVideoRow(video: PortfolioVideo?, name: String, genre: String?, region: String?, hidden: Boolean, onClick: () -> Unit, onUnlike: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Dimensions.gutter, vertical = 10.dp).testTag("likes.video"),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(width = 63.dp, height = 84.dp).clip(RoundedCornerShape(8.dp))) { VideoPicture(video, video?.posterUrl.orEmpty(), hidden, marks = false) }
        Column(Modifier.weight(1f).fadeAlpha(if (hidden) 0.5f else 1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(video?.title?.ifEmpty { null } ?: "영상", style = AppTypography.Body15, color = AppColors.TextHead, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(name, genre).joinToString(" · "), style = AppTypography.Sub13, color = AppColors.TextSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(region.orEmpty(), style = AppTypography.Caption12, color = AppColors.TextHint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        HeartButton(true, onUnlike)
    }
}

@Composable
private fun VideoPicture(video: PortfolioVideo?, poster: String, hidden: Boolean, marks: Boolean = true) {
    Box(Modifier.fillMaxSize().background(AppColors.ChipBorder)) {
        if (video != null) {
            PortfolioThumbImage(video, poster, Modifier.fillMaxSize().fadeAlpha(if (hidden) 0.5f else 1f))
            if (marks) ThumbMarks(video.playSeconds, play = !hidden, playAlign = Alignment.TopStart)
        }
        if (hidden) VideoBadge("비공개", Color.Black.copy(alpha = 0.6f))
    }
}
