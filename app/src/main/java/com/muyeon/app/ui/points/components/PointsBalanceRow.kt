package com.muyeon.app.ui.points.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.common.FormField
import com.muyeon.app.ui.common.FormReadOnlyBox
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.Dimensions

/**
 * ★ 2026-12-08 개인정보 수정의 '포인트' 줄 — [포인트] 칸 이름 · 잔액(읽기 칸) · 오른쪽 화살표(ic_web_arrow, 목록 줄과 같은 그림).
 *   회원유형 줄과 같은 모양. [enabled] = false 면 누르지 않는다(화면 이동 중 두 번 누름 막기).
 *   [balance] = null(받기 전·실패)이면 잔액 칸만 비우고 줄은 그대로 — 누르면 포인트 화면이 다시 받는다.
 */
@Composable
fun PointsBalanceRow(balance: Long?, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    FormField(stringResource(R.string.points_title)) {
        Row(
            modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).testTag("account.points"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) { FormReadOnlyBox(balance?.let { stringResource(R.string.points_amount, PointsFormat.number(it)) }.orEmpty()) }
            Icon(
                painterResource(R.drawable.ic_web_arrow), contentDescription = null, tint = AppColors.TextSub,
                modifier = Modifier.padding(start = Dimensions.spacingS).size(Dimensions.iconS).rotate(-90f),
            )
        }
    }
}
