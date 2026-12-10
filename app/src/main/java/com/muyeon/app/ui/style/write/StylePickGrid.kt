package com.muyeon.app.ui.style.write

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography

/** 받은 사진 4열 격자 — 첫 칸 [+]. [bottomPadding] 은 떠 있는 비율 캡슐 자리. */
@Composable
fun StylePickGrid(
    picks: List<StylePick>, selection: StylePickSelection, importing: Int, bottomPadding: Dp,
    onAdd: () -> Unit, onTap: (String) -> Unit, modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        GridCells.Fixed(GRID_COLUMNS), modifier.testTag("style.pick.grid"),
        contentPadding = PaddingValues(bottom = bottomPadding),
        horizontalArrangement = Arrangement.spacedBy(1.dp), verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        item(key = "add") { AddCell(onAdd) }
        items(picks, key = { it.id }) { p ->
            PickCell(p, number = selection.numberOf(p.id), multi = selection.multi, previewing = p.id == selection.preview) { onTap(p.id) }
        }
        items(importing, key = { "importing$it" }) { ImportingCell() }
    }
}

private const val GRID_COLUMNS = 4

@Composable
private fun ImportingCell() {
    Box(Modifier.aspectRatio(1f).background(AppColors.SurfaceMuted), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.size(20.dp), color = AppColors.Primary, strokeWidth = 2.dp)
    }
}

@Composable
private fun AddCell(onClick: () -> Unit) {
    val label = stringResource(R.string.style_pick_add)
    Box(
        Modifier.aspectRatio(1f).background(AppColors.SurfaceMuted).clickable(onClick = onClick).testTag("style.pick.add")
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(R.drawable.ic_add), null, tint = AppColors.TextSub, modifier = Modifier.size(26.dp)) }
}

/** 격자 한 칸 — 여러 장 고르기면 오른쪽 위 빈 동그라미 / 고르면 주황 동그라미에 순서 번호. 크게 보는 사진은 흰 막. */
@Composable
private fun PickCell(p: StylePick, number: Int?, multi: Boolean, previewing: Boolean, onClick: () -> Unit) {
    val desc = number?.let { stringResource(R.string.style_pick_number, it) }
    Box(
        Modifier.aspectRatio(1f).background(AppColors.ImagePlaceholder).clickable(onClick = onClick).testTag("style.pick.cell")
            .semantics { selected = number != null; desc?.let { contentDescription = it } },
    ) {
        RemoteImage(p.uri, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (previewing) Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.45f)))
        if (multi) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(5.dp).size(20.dp).clip(CircleShape)
                    .background(if (number != null) AppColors.Primary else Color.Black.copy(alpha = 0.15f))
                    .border(1.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) { if (number != null) Text("$number", style = AppTypography.Pill11, color = Color.White) }
        }
    }
}
