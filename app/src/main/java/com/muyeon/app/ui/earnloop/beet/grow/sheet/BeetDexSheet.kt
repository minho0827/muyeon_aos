package com.muyeon.app.ui.earnloop.beet.grow.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.earnloop.BeetDex
import com.muyeon.app.ui.earnloop.BeetDexItem
import com.muyeon.app.ui.earnloop.beet.grow.BeetDexUi
import com.muyeon.app.ui.earnloop.beet.grow.BeetLook
import com.muyeon.app.ui.earnloop.beet.grow.BeetStill
import com.muyeon.app.ui.earnloop.beet.grow.card.BeetButton
import com.muyeon.app.ui.earnloop.beet.grow.card.BeetColors
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.BeetForm

/** 비트 도감 — 내 비트의 다섯 단계. 못 만난 칸은 무엇인지 알려 주지 않는다. */
@Composable
internal fun BeetDexSheet(ui: BeetDexUi, onClose: () -> Unit, onRetry: () -> Unit) = BeetSheetFrame("beet.dex.sheet", onClose) {
    when (ui) {
        BeetDexUi.Loading -> BeetDexWait { CircularProgressIndicator(color = AppColors.Primary) }
        BeetDexUi.Error -> BeetDexWait { BeetDexError(onRetry) }
        is BeetDexUi.Content -> BeetDexContent(ui.dex)
    }
    BeetButton(stringResource(R.string.beet_grow_close), onClose, tag = "beet.dex.close")
}

@Composable
private fun BeetDexWait(content: @Composable () -> Unit) = Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) { content() }

@Composable
private fun BeetDexError(onRetry: () -> Unit) = Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Dimensions.spacingM)) {
    Text(stringResource(R.string.beet_grow_dex_error), style = AppTypography.Body15, color = AppColors.TextSub)
    BeetButton(stringResource(R.string.beet_grow_retry_button), onRetry, Modifier.widthIn(max = 200.dp), tag = "beet.dex.retry")
}

@Composable
private fun ColumnScope.BeetDexContent(dex: BeetDex) = Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
    BeetSheetTitle(stringResource(R.string.beet_grow_dex_title, dex.have, dex.total), "beet.dex.title")
    Column(Modifier.padding(top = 10.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
        BeetDexRow(dex.items.take(2)); BeetDexRow(dex.items.drop(2))
    }
}

@Composable
private fun BeetDexRow(items: List<BeetDexItem>) = Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
    items.forEach { i -> i.form?.let { BeetDexMet(it) } ?: BeetDexUnmet(i.stage) }
}

@Composable
private fun RowScope.BeetDexMet(form: BeetForm) = Column(
    Modifier.weight(1f).fillMaxHeight().background(AppColors.SurfaceMuted, TILE).padding(vertical = Dimensions.spacingS, horizontal = 4.dp).testTag("beet.dex.${form.stage}"), horizontalAlignment = Alignment.CenterHorizontally,
) {
    BeetStill(remember(form) { BeetLook.first(form) }, Modifier.height(84.dp))
    Text(form.name, style = AppTypography.Caption12, color = AppColors.TextHead, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun RowScope.BeetDexUnmet(stage: Int) {
    val say = stringResource(R.string.beet_grow_dex_unknown)
    Box(
        Modifier.weight(1f).fillMaxHeight().heightIn(min = 110.dp).background(AppColors.SurfaceMuted, TILE).clearAndSetSemantics { contentDescription = say; testTag = "beet.dex.unknown.$stage" }, contentAlignment = Alignment.Center,
    ) { Text(stringResource(R.string.beet_grow_unknown_mark), style = AppTypography.Title22, color = BeetColors.Idle) }
}

private val TILE = RoundedCornerShape(14.dp)
