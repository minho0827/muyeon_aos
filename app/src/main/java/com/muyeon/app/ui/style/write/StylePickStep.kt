package com.muyeon.app.ui.style.write

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.style.StyleWriteUiState
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography

/**
 * ★ 2026-12-06 사진 고르기 화면(참고 영상 4~20초) — 위 바(✕ · "최근 항목 ▾" · [다음]) · 위 절반 큰 사진(고른 비율 틀) ·
 *   [여러 항목 선택] · 아래 4열 격자(오른쪽 위 번호 동그라미, 크게 보는 사진은 흰 막) · 떠 있는 비율 알약 [1:1][3:4][4:3].
 *
 *   ⚠️ 매니페스트가 READ_MEDIA_IMAGES 를 일부러 빼 두었다(Google Play 사진 권한 정책) — 기기 전체 사진첩을 읽지 않는다.
 *   격자는 시스템 사진 고르기(권한 없음)로 받은 사진만 보여 준다. "최근 항목 ▾"·첫 칸 [+] 는 시스템 사진 고르기를 다시 연다(앨범 고르기는 거기서).
 */
@Composable
fun StylePickStep(
    s: StyleWriteUiState,
    onClose: () -> Unit,
    onAddPhotos: () -> Unit,
    onTap: (String) -> Unit,
    onMulti: (Boolean) -> Unit,
    onRatio: (StyleRatio) -> Unit,
    onNext: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(AppColors.Surface).navigationBarsPadding()) {
        StyleFlowTopBar(
            leftIcon = R.drawable.ic_web_close, leftLabel = stringResource(R.string.common_close), onLeft = onClose,
            center = {
                Row(
                    Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAddPhotos).padding(horizontal = 8.dp, vertical = 6.dp).testTag("style.pick.album"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.style_pick_recent), style = AppTypography.Section16, color = AppColors.TextHead)
                    Icon(Icons.Filled.KeyboardArrowDown, null, tint = AppColors.TextHead, modifier = Modifier.size(20.dp))
                }
            },
            right = {
                StyleFlowPill(
                    stringResource(R.string.style_next), dark = false, enabled = s.selection.selected.isNotEmpty() && s.importing == 0,
                    loading = s.cropping, tag = "style.pick.next", onClick = onNext,
                )
            },
        )
        // 위 절반 — 큰 사진(틀 = 고른 비율). 틀이 바뀌면 그 비율로 다시 자른 모습.
        Box(Modifier.fillMaxWidth().aspectRatio(1f).background(AppColors.SurfaceMuted), contentAlignment = Alignment.Center) {
            val p = s.previewPick
            val frameW by animateFloatAsState(if (s.ratio.aspect >= 1f) 1f else s.ratio.aspect, tween(200), label = "frameW")
            val frameH by animateFloatAsState(if (s.ratio.aspect >= 1f) 1f / s.ratio.aspect else 1f, tween(200), label = "frameH")
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(Modifier.width(maxWidth * frameW).height(maxHeight * frameH).clip(RoundedCornerShape(0.dp))) {
                    if (p != null) RemoteImage(p.uri, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
            MultiToggle(s.selection.multi, Modifier.align(Alignment.BottomEnd).padding(10.dp)) { onMulti(!s.selection.multi) }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyVerticalGrid(
                GridCells.Fixed(GRID_COLUMNS), Modifier.fillMaxSize().testTag("style.pick.grid"),
                contentPadding = PaddingValues(bottom = 72.dp),
                horizontalArrangement = Arrangement.spacedBy(1.dp), verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                item(key = "add") { AddCell(onAddPhotos) }
                items(s.picks, key = { it.id }) { p ->
                    PickCell(p, number = s.selection.numberOf(p.id), multi = s.selection.multi, previewing = p.id == s.selection.preview) { onTap(p.id) }
                }
                items(s.importing, key = { "importing$it" }) {
                    Box(Modifier.aspectRatio(1f).background(AppColors.SurfaceMuted), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = AppColors.Primary, strokeWidth = 2.dp)
                    }
                }
            }
            RatioPills(s.ratio, onRatio, Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp))
        }
    }
}

private const val GRID_COLUMNS = 4

/** [여러 항목 선택] — 체크 칸 + 글(어두운 반투명 알약). */
@Composable
private fun MultiToggle(on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.55f)).clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp).testTag("style.pick.multi").semantics { selected = on },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            Modifier.size(14.dp).clip(RoundedCornerShape(3.dp)).background(if (on) Color.White else Color.Transparent)
                .border(1.dp, Color.White, RoundedCornerShape(3.dp)),
            contentAlignment = Alignment.Center,
        ) { if (on) Icon(Icons.Filled.Check, null, tint = Color.Black, modifier = Modifier.size(12.dp)) }
        Text(stringResource(R.string.style_pick_multi), style = AppTypography.Caption12, color = Color.White)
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

/** 떠 있는 비율 알약 — 고른 비율은 검정 바탕. */
@Composable
private fun RatioPills(current: StyleRatio, onPick: (StyleRatio) -> Unit, modifier: Modifier) {
    // ★ 12-09 사진 위에서도 잘 보이게 — 진한 반투명 캡슐 + 큰 글자(고른 비율 = 흰 바탕·검은 글자).
    Row(
        modifier.shadow(8.dp, RoundedCornerShape(50)).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.72f)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        StyleRatio.entries.forEach { r ->
            val on = r == current
            val a11y = stringResource(R.string.style_pick_ratio, r.label)
            Box(
                Modifier.width(52.dp).height(32.dp).clip(RoundedCornerShape(50))
                    .background(if (on) Color.White else Color.Transparent)
                    .clickable { onPick(r) }.testTag("style.pick.ratio.${r.name}")
                    .semantics { selected = on; contentDescription = a11y },
                contentAlignment = Alignment.Center,
            ) { Text(r.label, style = AppTypography.Sub13.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = if (on) Color.Black else Color.White) }
        }
    }
}
