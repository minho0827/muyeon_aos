package com.muyeon.app.ui.deposit.settlement.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.deposit.PayoutAccount

/** ★ 2026-12-14 정산 계좌 줄 — MY 메뉴 줄과 같은 모양(제목 + 설명 + 끝 화살표, 직접 만든 화살표 아이콘). */
@Composable
fun PayoutAccountRow(account: PayoutAccount?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val desc = if (account?.registered == true) {
        listOfNotNull(account.bankName, account.accountNumberMasked, account.holderName).joinToString(" · ")
    } else stringResource(R.string.deposit_settle_account_none)
    Column(modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = 1.dp, color = AppColors.Divider)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 58.dp).clickable(onClick = onClick)
                .padding(horizontal = Dimensions.gutter, vertical = 11.dp).testTag("deposit.settlements.account"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingM),
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.deposit_settle_account), style = AppTypography.CardTitle16, color = AppColors.TextHead)
                Text(desc, style = AppTypography.Caption12, color = if (account?.registered == true) AppColors.TextSub else com.muyeon.app.ui.common.MuyeonTone.OR800)
            }
            Icon(painterResource(R.drawable.ic_web_arrow_right_bold), contentDescription = null, tint = AppColors.TextHint, modifier = Modifier.size(Dimensions.iconL))
        }
        HorizontalDivider(thickness = 8.dp, color = AppColors.SurfaceMuted)
    }
}
