package com.muyeon.app.ui.benefits.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/** ★ 2026-12-08 오른쪽 글자 + 화살표(참여하기 > · 보러가기 >) — 화살표는 목록 줄과 같은 ic_web_arrow. */
@Composable
fun BenefitsTextAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Row(
        modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(Dimensions.spacingS))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(start = Dimensions.spacingS, end = Dimensions.spacingXS),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = AppTypography.Body14SemiBold, color = AppColors.Primary, maxLines = 1)
        Icon(
            painterResource(R.drawable.ic_web_arrow), contentDescription = null, tint = AppColors.Primary,
            modifier = Modifier.padding(start = Dimensions.spacingXXS).size(Dimensions.iconS).rotate(-90f),
        )
    }
}
