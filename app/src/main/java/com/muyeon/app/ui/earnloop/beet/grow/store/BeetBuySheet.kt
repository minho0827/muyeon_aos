package com.muyeon.app.ui.earnloop.beet.grow.store

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.earnloop.BeetPack
import com.muyeon.app.ui.earnloop.beet.grow.card.BeetButton
import com.muyeon.app.ui.earnloop.beet.grow.card.BeetTextButton
import com.muyeon.app.ui.earnloop.beet.grow.sheet.BeetSheetFrame
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/** ★ 2026-12-26 포인트로 간식 사기 확인 — 무엇을 몇 개, 얼마에. 보내는 동안은 닫히지 않는다. */
@Composable
internal fun BeetBuySheet(pack: BeetPack, balance: Long?, paying: Boolean, toast: MuyeonToastData?, onPay: () -> Unit, onClose: () -> Unit) = BeetSheetFrame("beet.buy.sheet", onClose, locked = paying) {
    Box(Modifier.weight(1f, fill = false)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM)) {
            Image(painterResource(BeetSnackArt.of(pack.snack)), null, Modifier.size(92.dp))
            BeetBuyBill(pack, balance)
            BeetButton(stringResource(R.string.beet_store_buy_go, PointsFormat.number(pack.price)), onPay, loading = paying, tag = "beet.buy.go")
            BeetTextButton(stringResource(R.string.beet_grow_close), onClose, "beet.buy.close", enabled = !paying)
        }
        MuyeonToastHost(toast, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun BeetBuyBill(p: BeetPack, balance: Long?) = Column(
    Modifier.fillMaxWidth().background(AppColors.SurfaceMuted, RoundedCornerShape(14.dp)).padding(Dimensions.spacingL), verticalArrangement = Arrangement.spacedBy(10.dp),
) {
    BeetBuyLine(stringResource(R.string.beet_store_buy_snack), p.name, "beet.buy.snack")
    BeetBuyLine(stringResource(R.string.beet_store_buy_count), stringResource(R.string.beet_grow_snack_n, p.count), "beet.buy.count")
    BeetBuyLine(stringResource(R.string.beet_store_buy_price), stringResource(R.string.beet_store_price, PointsFormat.number(p.price)), "beet.buy.price")
    balance?.let { BeetBuyLine(stringResource(R.string.beet_store_buy_mine), stringResource(R.string.beet_store_price, PointsFormat.number(it)), "beet.buy.mine") }
}

@Composable
private fun BeetBuyLine(label: String, value: String, tag: String) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, style = AppTypography.Body15, color = AppColors.TextSub)
    Text(value, style = AppTypography.CardTitle16, color = AppColors.TextHead, modifier = Modifier.testTag(tag))
}
