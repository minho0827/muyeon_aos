package com.muyeon.app.ui.earnloop.beet.grow.store

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.earnloop.BeetGood
import com.muyeon.app.ui.earnloop.BeetPack
import com.muyeon.app.ui.earnloop.BeetStore
import com.muyeon.app.ui.earnloop.beet.grow.card.BeetSmallButton
import com.muyeon.app.ui.earnloop.beet.grow.card.beetPop
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.BeetSnack
import com.muyeon.domain.model.points.BeetSnacks

@Composable
internal fun BeetStoreContent(store: BeetStore, onBuy: (BeetPack) -> Unit, onJoin: (BeetGood) -> Unit) = Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("beet.store.content")) {
    BeetBag(store.snacks)
    if (store.packs.isNotEmpty()) BeetStoreList(stringResource(R.string.beet_store_packs), store.packs, "beet.packs") { BeetPackRow(it, power = store.goods.firstOrNull { g -> g.code == it.snack }?.power) { onBuy(it) } }
    BeetStoreList(stringResource(R.string.beet_store_goods), store.goods, "beet.goods") { BeetGoodRow(it) { onJoin(it) } }
    if (store.goods.isEmpty()) Text(stringResource(R.string.beet_store_empty), style = AppTypography.Body14, color = AppColors.TextSub, modifier = Modifier.padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingS).testTag("beet.store.empty"))
    Spacer(Modifier.height(Dimensions.spacingXL))
}

/** 제목과 흰 판 하나 — 줄 사이에 선. */
@Composable
private fun <T> BeetStoreList(title: String, items: List<T>, tag: String, row: @Composable (T) -> Unit) {
    Text(title, style = AppTypography.Section16, color = AppColors.TextHead, modifier = Modifier.padding(start = Dimensions.gutter, end = Dimensions.gutter, top = 18.dp, bottom = Dimensions.spacingS))
    Column(Modifier.fillMaxWidth().padding(horizontal = Dimensions.spacingM).background(AppColors.Surface, RoundedCornerShape(18.dp)).testTag(tag)) {
        items.forEachIndexed { i, item ->
            if (i > 0) HorizontalDivider(thickness = 1.dp, color = AppColors.Divider)
            row(item)
        }
    }
}

/** 포인트로 사는 묶음 한 줄. */
@Composable
private fun BeetPackRow(p: BeetPack, power: Int?, onBuy: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(Dimensions.spacingM).testTag("beet.pack.${p.id}"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
) {
    Image(painterResource(BeetSnackArt.of(p.snack)), null, Modifier.size(44.dp))
    Column(Modifier.weight(1f)) {
        Text(stringResource(R.string.beet_store_good, p.name, p.count), style = AppTypography.Body15.copy(fontWeight = FontWeight.Bold), color = AppColors.TextHead)
        BeetPower(power ?: 1)
    }
    BeetSmallButton(stringResource(R.string.beet_store_price, PointsFormat.number(p.price)), onBuy, "beet.pack.${p.id}.buy")
}

/** 하나로 차는 하트 — 한 칸짜리는 말하지 않는다. */
@Composable
private fun BeetPower(power: Int) { if (power > 1) Text(stringResource(R.string.beet_store_power, power), style = AppTypography.Sub13SemiBold, color = MuyeonTone.OR700, modifier = Modifier.testTag("beet.power")) }

/** 내 간식 — 새로 받은 것은 톡 튀어나온다. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BeetBag(bag: BeetSnacks) = Column(Modifier.fillMaxWidth().background(AppColors.Surface).padding(horizontal = Dimensions.gutter, vertical = 14.dp).testTag("beet.bag")) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(R.string.beet_store_mine), style = AppTypography.Section16, color = AppColors.TextHead)
        Text(stringResource(R.string.beet_grow_snack_n, bag.total), style = AppTypography.Body15, color = AppColors.TextHead, modifier = Modifier.testTag("beet.bag.total"))
    }
    if (bag.items.isEmpty()) Text(stringResource(R.string.beet_store_none), style = AppTypography.Body14, color = AppColors.TextSub, modifier = Modifier.padding(top = Dimensions.spacingXS))
    else FlowRow(Modifier.padding(top = Dimensions.spacingS), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) { bag.items.forEach { BeetBagItem(it) } }
}

@Composable
private fun BeetBagItem(s: BeetSnack) {
    val say = stringResource(R.string.beet_store_good, s.name, s.count)
    Row(Modifier.semantics(mergeDescendants = true) { contentDescription = say }.testTag("beet.bag.${s.code}"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Image(painterResource(BeetSnackArt.of(s.code)), null, Modifier.beetPop(s.count, 120).size(32.dp))
        Text(stringResource(R.string.beet_grow_snack_n, s.count), style = AppTypography.Body14, color = AppColors.TextHead)
    }
}

@Composable
private fun BeetGoodRow(g: BeetGood, onJoin: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(Dimensions.spacingM).testTag("beet.good.${g.code}"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
) {
    Image(painterResource(BeetSnackArt.of(g.code)), null, Modifier.size(44.dp))
    Column(Modifier.weight(1f)) {
        Text(stringResource(R.string.beet_store_good, g.name, g.amount), style = AppTypography.Body15.copy(fontWeight = FontWeight.Bold), color = AppColors.TextHead)
        Text(g.event, style = AppTypography.Sub13, color = AppColors.TextSub)
        BeetPower(g.power)
        if (g.state == BeetGood.State.REJECTED) Text(stringResource(R.string.beet_store_rejected), style = AppTypography.Sub13SemiBold, color = MuyeonTone.OR800) else Text(g.often, style = AppTypography.Sub13, color = AppColors.TextSub)
    }
    BeetGoodAction(g, onJoin)
}

/** 참여 전 · 확인 중 · 받음 · 확인하지 못함. */
@Composable
private fun BeetGoodAction(g: BeetGood, onJoin: () -> Unit) = when (g.state) {
    BeetGood.State.OPEN -> BeetSmallButton(g.action, onJoin, "beet.join.${g.code}")
    BeetGood.State.REJECTED -> BeetSmallButton(stringResource(R.string.beet_store_resend), onJoin, "beet.join.${g.code}")
    BeetGood.State.WAITING -> BeetGoodNote(stringResource(R.string.beet_store_waiting), g.code)
    BeetGood.State.DONE -> BeetGoodNote(stringResource(R.string.beet_store_done), g.code)
}

@Composable
private fun BeetGoodNote(text: String, code: String) = Text(text, style = AppTypography.Body14, color = AppColors.TextSub, maxLines = 1, modifier = Modifier.padding(horizontal = 4.dp).testTag("beet.good.$code.state"))
