package com.muyeon.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/**
 * ★ 2026-12-06 앱 공용 아래 알림(토스트) — 검정 알약 한 줄 + 오른쪽 [보러가기] 같은 버튼.
 *   - 아래에서 0.2초 동안 올라오고, 2.5초 머문 뒤 0.2초 동안 내려가며 사라진다(쇼핑 영상 기준).
 *   - 같은 알림을 다시 띄우면([seq] 가 바뀜) 머무는 시간을 처음부터 다시 센다.
 *   - 화면을 스크롤해도 자리를 지킨다(목록 위에 겹쳐 그린다). 탭바가 있는 화면은 [bottomPadding] 에 탭바 높이를 넘긴다.
 *   시스템 Toast·Snackbar 와 달리 무용연 모양이고 버튼을 붙일 수 있다. 쓰는 곳: 쇼핑(관심 저장).
 */
data class MuyeonToastData(
    /** 띄울 때마다 새 값 — 같은 문구라도 시간을 다시 센다. */
    val seq: Long,
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
    /** 왼쪽 작은 사진(28dp) — 없으면 글자만. [imageRound] 면 동그랗게(브랜드 로고), 아니면 둥근 네모(상품). */
    val imageUrl: String? = null,
    val imageRound: Boolean = false,
    /** 머무는 시간 — 되돌리기 알림은 4초(AI 레슨 만들기). 기본은 [MuyeonToastTimings.STAY_MS]. */
    val stayMs: Int = MuyeonToastTimings.STAY_MS,
)

object MuyeonToastTimings {
    const val IN_MS = 200
    const val STAY_MS = 2_500
    const val OUT_MS = 200
}

@Composable
fun MuyeonToastHost(
    toast: MuyeonToastData?,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 16.dp,
) {
    var visible by remember { mutableStateOf(false) }
    // 사라지는 0.2초 동안에도 글자를 그리도록 마지막 알림을 쥐고 있는다.
    var shown by remember { mutableStateOf<MuyeonToastData?>(null) }
    val timer = remember { Animatable(0f) }
    LaunchedEffect(toast?.seq) {
        if (toast == null) return@LaunchedEffect
        shown = toast
        visible = true
        // 머무는 시간 — 진행 값 애니메이션으로 센다(새 알림이 오면 이 효과가 취소되고 처음부터).
        timer.snapTo(0f)
        timer.animateTo(1f, tween(MuyeonToastTimings.IN_MS + toast.stayMs, easing = LinearEasing))
        visible = false
    }
    Box(modifier.fillMaxWidth().padding(start = Dimensions.gutter, end = Dimensions.gutter, bottom = bottomPadding), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(tween(MuyeonToastTimings.IN_MS)) { it } + fadeIn(tween(MuyeonToastTimings.IN_MS)),
            exit = slideOutVertically(tween(MuyeonToastTimings.OUT_MS)) { it } + fadeOut(tween(MuyeonToastTimings.OUT_MS)),
        ) {
            val t = shown ?: return@AnimatedVisibility
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .shadow(6.dp, RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppColors.TextHead.copy(alpha = 0.94f))
                    .padding(start = if (t.imageUrl != null) 10.dp else 16.dp, end = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag("muyeon.toast"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (t.imageUrl != null) {
                    val shape = if (t.imageRound) androidx.compose.foundation.shape.CircleShape else RoundedCornerShape(4.dp)
                    RemoteImage(
                        t.imageUrl,
                        Modifier.size(28.dp).clip(shape).background(AppColors.Surface).testTag("muyeon.toast.image"),
                        thumbnail = true,
                    )
                }
                Text(t.message, style = AppTypography.Body14, color = AppColors.Surface, modifier = Modifier.weight(1f).padding(vertical = 12.dp))
                if (t.actionLabel != null && t.onAction != null) {
                    Text(
                        t.actionLabel,
                        style = AppTypography.Body14.copy(fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline),
                        color = AppColors.Surface,
                        maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp))
                            .clickable { visible = false; t.onAction.invoke() }
                            .padding(horizontal = 8.dp, vertical = 12.dp)
                            .testTag("muyeon.toast.action"),
                    )
                }
            }
        }
    }
}
