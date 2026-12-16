package com.muyeon.app.ui.recruit.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.components.HeartButton
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.recruit.JobListLayout
import com.muyeon.app.ui.recruit.RecruitLabels
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.recruit.JobCard
import com.muyeon.app.ui.jobposting.bump.BumpedChip
import com.muyeon.app.ui.jobposting.bump.bumpedBorder

/** 목록 모양에 맞는 카드 — 모양마다 다른 컴포넌트. */
@Composable
fun JobCell(layout: JobListLayout, card: JobCard, status: String?, liked: Boolean, onClick: () -> Unit, onLike: () -> Unit) = when (layout) {
    JobListLayout.GRID -> JobCardView(card, true, status, liked, onClick, onLike)
    JobListLayout.LIST -> JobCardView(card, false, status, liked, onClick, onLike)
    JobListLayout.ROW -> JobRowCard(card, status, liked, onClick, onLike)
}

/** 메뉴를 열었을 때의 한 줄 카드 — 사진 84 · 마감/상태 · 제목 2줄 · 지역 · 찜. */
@Composable
private fun JobRowCard(card: JobCard, status: String?, liked: Boolean, onClick: () -> Unit, onLike: () -> Unit) {
    val shape = RoundedCornerShape(Dimensions.cardRadius)
    Row(
        Modifier.fillMaxWidth().clip(shape).bumpedBorder(card.highlighted, shape) { border(1.dp, AppColors.Divider, shape) }.clickable(onClick = onClick).padding(Dimensions.spacingS),
        horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
    ) {
        RemoteImage(
            card.image?.takeIf { it.isNotBlank() }, Modifier.size(THUMB).clip(RoundedCornerShape(Dimensions.imageRadius)),
            fallbackRes = RecruitLabels.jobThumb(card.genre), thumbnail = true,
        )
        Column(Modifier.weight(1f).align(Alignment.CenterVertically), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS)) {
            if (card.highlighted) BumpedChip()
            RowBadges(card, status)
            Text(card.title, style = AppTypography.Body14SemiBold, color = AppColors.TextHead, maxLines = 2, overflow = TextOverflow.Ellipsis)
            card.region?.let { Text(it, style = AppTypography.Sub13, color = AppColors.TextSub, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        HeartButton(liked, onLike, size = Dimensions.iconM)
    }
}

/** 마감 · 지원함/열람함 — 없으면 줄도 없다. */
@Composable
private fun RowBadges(card: JobCard, status: String?) {
    val due = RecruitLabels.deadline(card.deadline)
    val dueText = due?.let { if (it.days > 0) stringResource(it.res, it.days) else stringResource(it.res) }
    val text = listOfNotNull(dueText, status).joinToString(" · ")
    if (text.isNotEmpty()) Text(text, style = AppTypography.Caption12, color = if (due?.urgent == true) AppColors.Danger else AppColors.Primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

private val THUMB = 84.dp
