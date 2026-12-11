package com.muyeon.app.ui.recruit.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.ViewModeToggle
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/** 조건 줄 — [카테고리](누르면 왼쪽 메뉴) · [지역] · [필터] · 그리드/목록(메뉴가 닫혔을 때만). */
@Composable
fun RecruitConditionBar(
    category: String?,
    region: String?,
    filterOn: Boolean,
    railOpen: Boolean,
    grid: Boolean,
    onRail: () -> Unit,
    onRegion: () -> Unit,
    onFilter: () -> Unit,
    onGrid: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Dimensions.spacingL, vertical = Dimensions.spacingM),
        horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS), verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
            ConditionButton(
                category ?: stringResource(R.string.recruit_category_all), active = category != null,
                arrow = if (railOpen) ARROW_LEFT else ARROW_RIGHT, onClick = onRail, modifier = Modifier.widthIn(max = CATEGORY_MAX).testTag("recruit.category"),
                desc = stringResource(if (railOpen) R.string.recruit_category_close else R.string.recruit_category_open),
            )
            ConditionButton(
                region ?: stringResource(R.string.recruit_region_all), active = region != null,
                arrow = ARROW_DOWN, onClick = onRegion, modifier = Modifier.weight(1f, fill = false).testTag("recruit.region"),
                desc = stringResource(R.string.recruit_region_pick),
            )
            ConditionButton(
                stringResource(R.string.recruit_filter), active = filterOn, arrow = null,
                onClick = onFilter, modifier = Modifier.testTag("recruit.filter"),
                desc = stringResource(if (filterOn) R.string.recruit_filter_on else R.string.recruit_filter),
            )
        }
        if (!railOpen) ViewModeToggle(grid, onGrid)
    }
}

@Composable
private fun ConditionButton(
    text: String, active: Boolean, desc: String, onClick: () -> Unit, modifier: Modifier,
    /** 화살표 각도 — null 이면 화살표 없음. */
    arrow: Float? = ARROW_DOWN,
) {
    val color = if (active) AppColors.Primary else AppColors.TextBody
    Row(
        modifier.heightIn(min = Dimensions.chipHeight).clip(CircleShape)
            .border(1.dp, if (active) AppColors.Primary else AppColors.ChipBorder, CircleShape)
            .clickable(onClickLabel = desc, onClick = onClick)
            .padding(start = Dimensions.spacingM, end = if (arrow == null) Dimensions.spacingM else Dimensions.spacingS, top = Dimensions.spacingXS, bottom = Dimensions.spacingXS),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingXXS),
    ) {
        Text(text, style = AppTypography.Chip14, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        if (arrow != null) Icon(painterResource(R.drawable.ic_web_arrow), null, tint = color, modifier = Modifier.size(Dimensions.iconS).rotate(arrow))
    }
}

/** 카테고리 이름이 길어도 지역·필터 칸을 밀어내지 않게. */
private val CATEGORY_MAX = 128.dp
private const val ARROW_DOWN = 0f
private const val ARROW_LEFT = 90f
private const val ARROW_RIGHT = -90f
