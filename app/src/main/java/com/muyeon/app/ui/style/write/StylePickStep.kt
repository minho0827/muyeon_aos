package com.muyeon.app.ui.style.write

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.style.StyleWriteUiState
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography

/**
 * ★ 2026-12-06 사진 고르기 화면(참고 영상 4~20초) — 위 바(✕ · "최근 항목 ▾" · [다음]) · 큰 사진([StyleCropPreview], 보이는 그대로 잘림) ·
 *   [여러 항목 선택] · 4열 격자([StylePickGrid]) · 떠 있는 비율 캡슐([StyleRatioCapsule]).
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
    onCrop: (String, StyleCropState) -> Unit,
    /** 비율 캡슐을 지금 한 번 강조해도 되나(한 번만 true). */
    claimRatioPop: () -> Boolean,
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
        StylePhotoStage(AppColors.SurfaceMuted) {
            s.previewPick?.let { p -> StyleCropPreview(p, s.ratio, s.cropOf(p.id), onCrop) }
            MultiToggle(s.selection.multi, Modifier.align(Alignment.BottomEnd).padding(10.dp)) { onMulti(!s.selection.multi) }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            StylePickGrid(
                s.picks, s.selection, s.importing, bottomPadding = StyleRatioCapsuleDefaults.GridClearance,
                onAdd = onAddPhotos, onTap = onTap, modifier = Modifier.fillMaxSize(),
            )
            StyleRatioCapsule(
                s.ratio, ready = s.picks.isNotEmpty(), claimPop = claimRatioPop, onPick = onRatio,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = StyleRatioCapsuleDefaults.BottomMargin),
            )
        }
    }
}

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
