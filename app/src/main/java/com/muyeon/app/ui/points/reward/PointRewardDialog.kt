package com.muyeon.app.ui.points.reward

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonDialog
import com.muyeon.app.ui.common.MuyeonDialogAction
import com.muyeon.app.ui.common.MuyeonDialogKind
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * ★ 2026-12-16 프로필 저장 적립 팝업(시안 profile) — 큰 동전이 튀어 오르고(0.6 → 1.3 → 1) 작은 동전 4개가 위로 흩어지며
 *   숫자가 0 → +500P 로 굴러간다. [확인] 하나(바깥·뒤로도 확인과 같다 — 적립은 이미 끝났다).
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun PointRewardDialog(reward: PointReward, label: String, onOk: () -> Unit) {
    val pop = remember { Animatable(0.6f) }
    val count = remember { Animatable(0f) }
    val spread = remember { Animatable(0f) }
    LaunchedEffect(reward) {
        // 적립 예정(waitingUntil) — 아직 안 들어왔으니 동전이 튀지 않는다. 숫자만 바로.
        if (reward.waiting) { pop.snapTo(1f); count.snapTo(reward.points.toFloat()); spread.snapTo(1f); return@LaunchedEffect }
        coroutineScope {
            launch { pop.animateTo(1f, keyframes { durationMillis = 450; 1.3f at 270 }) }
            launch { count.animateTo(reward.points.toFloat(), tween(600, delayMillis = 150, easing = LinearEasing)) }
            launch { spread.animateTo(1f, tween(700, delayMillis = 100)) }
        }
    }
    MuyeonDialog(
        title = "",
        // 버튼은 팝업을 닫기만 한다(닫기 = onOk 한 번 — 두 번 부르지 않게).
        actions = listOf(MuyeonDialogAction(stringResource(R.string.points_reward_ok), MuyeonDialogKind.PRIMARY)),
        header = {
            Box(Modifier.fillMaxWidth().padding(top = Dimensions.spacingXXL), contentAlignment = Alignment.Center) {
                // 흩어지는 작은 동전 4개 — 위로 퍼지며 사라진다.
                listOf(-56 to -34, -24 to -52, 26 to -50, 58 to -30).forEach { (dx, dy) ->
                    val p = spread.value
                    Image(
                        painterResource(R.drawable.ic_point_coin), contentDescription = null,
                        modifier = Modifier.offset { IntOffset((dx * p * density).roundToInt(), (dy * p * density).roundToInt()) }
                            .size(18.dp).fadeAlpha(1f - p),
                    )
                }
                Image(painterResource(R.drawable.ic_point_coin), contentDescription = null, modifier = Modifier.size(64.dp).scale(pop.value))
            }
        },
        content = {
            Column(Modifier.fillMaxWidth().semantics { testTagsAsResourceId = true }.testTag("points.rewardDialog"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXS)) {
                Text(
                    stringResource(
                        if (reward.waiting) R.string.points_reward_waiting_title else R.string.points_reward_title,
                        PointsFormat.number(count.value.roundToLong()),
                    ),
                    style = AppTypography.Title22, color = AppColors.Primary, modifier = Modifier.testTag("points.rewardAmount"),
                )
                Text(label, style = AppTypography.Body14, color = AppColors.TextSub)
                if (reward.waiting) {
                    val day = waitingDay(reward.waitingUntil)
                    Text(
                        if (day != null) stringResource(R.string.points_reward_waiting_date, day) else stringResource(R.string.points_reward_waiting_days),
                        style = AppTypography.Body14, color = AppColors.TextSub, modifier = Modifier.testTag("points.rewardWaiting"),
                    )
                }
            }
        },
        onDismiss = onOk,
    )
}

/** "2026-12-23T…Z" → "12월 23일"(기기 시간대). 못 읽으면 null. */
internal fun waitingDay(iso: String?): String? = runCatching {
    val t = java.time.Instant.parse(iso).atZone(java.time.ZoneId.systemDefault())
    "${t.monthValue}월 ${t.dayOfMonth}일"
}.getOrNull()
