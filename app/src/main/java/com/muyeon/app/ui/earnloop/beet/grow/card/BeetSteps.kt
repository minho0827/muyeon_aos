package com.muyeon.app.ui.earnloop.beet.grow.card

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography

/** 알 · 방울 · 비트 · 메이트 · 마스터 가운데 지금 어디인지. */
@Composable
internal fun BeetSteps(now: Int, strong: Color) {
    val names = stringArrayResource(R.array.beet_grow_steps)
    val say = stringResource(R.string.beet_grow_steps_now, now, names.getOrElse(now - 1) { "" })
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = say; testTag = "beet.steps" }) { names.forEachIndexed { i, name -> BeetStep(i + 1, name, now, names.size, strong) } }
}

@Composable
private fun RowScope.BeetStep(n: Int, name: String, now: Int, last: Int, strong: Color) = Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
    val line = { reached: Boolean, shown: Boolean -> if (!shown) Color.Transparent else if (reached) strong else AppColors.Divider }
    Row(Modifier.fillMaxWidth().height(18.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(2.dp).background(line(n <= now, n > 1)))
        Box(Modifier.size(18.dp).background(if (n == now) BeetColors.tint(strong, .28f) else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
            Box(Modifier.size(10.dp).background(if (n <= now) strong else BeetColors.Idle, CircleShape))
        }
        Box(Modifier.weight(1f).height(2.dp).background(line(n < now, n < last)))
    }
    Text(
        name, style = AppTypography.Sub13.copy(fontWeight = if (n == now) FontWeight.Bold else FontWeight.Normal), color = if (n == now) AppColors.TextHead else AppColors.TextSub,
        maxLines = 1, modifier = Modifier.padding(top = 2.dp),
    )
}
