package com.muyeon.app.ui.earnloop.beet.grow.store

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.earnloop.BeetGood
import com.muyeon.app.ui.earnloop.BeetStore
import com.muyeon.app.ui.earnloop.beet.grow.card.BeetSmallButton
import com.muyeon.app.ui.earnloop.beet.grow.card.beetPop
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.BeetSnack
import com.muyeon.domain.model.points.BeetSnacks

@Composable
internal fun BeetStoreContent(store: BeetStore, onJoin: (BeetGood) -> Unit) = Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("beet.store.content")) {
    BeetBag(store.snacks)
    Text(stringResource(R.string.beet_store_goods), style = AppTypography.Section16, color = AppColors.TextHead, modifier = Modifier.padding(start = Dimensions.gutter, end = Dimensions.gutter, top = 18.dp, bottom = Dimensions.spacingS))
    Column(Modifier.fillMaxWidth().padding(horizontal = Dimensions.spacingM).background(AppColors.Surface, RoundedCornerShape(18.dp))) {
        store.goods.forEachIndexed { i, g ->
            if (i > 0) HorizontalDivider(thickness = 1.dp, color = AppColors.Divider)
            BeetGoodRow(g) { onJoin(g) }
        }
        if (store.goods.isEmpty()) Text(stringResource(R.string.beet_store_empty), style = AppTypography.Body14, color = AppColors.TextSub, modifier = Modifier.padding(Dimensions.spacingL).testTag("beet.store.empty"))
    }
}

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
        Text(stringResource(R.string.beet_store_good, g.name, g.amount), style = AppTypography.Body15.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = AppColors.TextHead)
        Text(g.event, style = AppTypography.Sub13, color = AppColors.TextSub)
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
