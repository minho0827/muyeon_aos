package com.muyeon.app.ui.earnloop.beet.grow

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.rememberMuyeonSheetState
import com.muyeon.app.ui.components.MdButton
import com.muyeon.app.ui.earnloop.BeetDex
import com.muyeon.app.ui.earnloop.BeetDexItem
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.points.BeetChoice
import com.muyeon.domain.model.points.BeetForm

/** 카드 위에 뜨는 것 — 길 고르기 · 도감 · 자라는 장면. */
@Composable
fun BeetGrowOverlays(
    ui: BeetGrowUi, choices: List<BeetChoice>, onPick: (String) -> Unit, onConfirm: (String) -> Unit, onPickClose: () -> Unit,
    onDexClose: () -> Unit, onDexRetry: () -> Unit, onSceneDone: () -> Unit,
) {
    val open = BeetGrowRules.usable(choices)
    open.firstOrNull { it.to == ui.picking }?.let { BeetPathSheet(open, it, ui.busy, onPick, onConfirm, onPickClose) }
    ui.dex?.let { BeetDexSheet(it, onDexClose, onDexRetry) }
    ui.scene?.let { BeetEvolveScene(it, onSceneDone) }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun BeetSheet(tag: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberMuyeonSheetState(skipPartiallyExpanded = true), containerColor = AppColors.Surface) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = (LocalConfiguration.current.screenHeightDp * SHEET_MAX).dp).navigationBarsPadding().padding(horizontal = Dimensions.gutter).padding(bottom = Dimensions.spacingM)
                .semantics { testTagsAsResourceId = true }.testTag(tag),
            content = content,
        )
    }
}

/** 어떤 비트로 키울까요? — 위에서 고르면 아래에서 그 비트가 움직인다. 정령 · 수호신은 미리 보여 주지 않는다(12-25 사용자 결정). */
@Composable
private fun BeetPathSheet(choices: List<BeetChoice>, picked: BeetChoice, busy: Boolean, onPick: (String) -> Unit, onConfirm: (String) -> Unit, onClose: () -> Unit) {
    BeetSheet("beet.path.sheet", onClose) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            Text(stringResource(R.string.beet_grow_btn_drop), style = AppTypography.Title20, color = AppColors.TextHead)
            Text(stringResource(R.string.beet_grow_pick_lead), style = AppTypography.Body14, color = AppColors.TextSub, modifier = Modifier.padding(top = Dimensions.spacingXS))
            Row(Modifier.fillMaxWidth().padding(top = Dimensions.spacingL), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                choices.forEach { c -> BeetPathTile(c, c.to == picked.to, Modifier.weight(1f)) { onPick(c.to) } }
            }
            BeetPathPreview(picked, Modifier.padding(vertical = Dimensions.spacingM))
        }
        MdButton(stringResource(R.string.beet_grow_pick_confirm, picked.name), { onConfirm(picked.to) }, enabled = !busy, loading = busy, tag = "beet.path.confirm")
        Box(Modifier.fillMaxWidth().height(44.dp).clickable(role = Role.Button, onClick = onClose).testTag("beet.path.later"), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.beet_grow_pick_later), style = AppTypography.Body14, color = AppColors.TextSub)
        }
    }
}

@Composable
private fun BeetPathTile(c: BeetChoice, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val form = c.form
    val art = BeetGrowRules.art(form)
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier.clip(shape).background(art.soft).border(2.dp, if (on) art.strong else Color.Transparent, shape)
            .clickable(role = Role.RadioButton, onClick = onClick).semantics { selected = on }.testTag("beet.path.${form.path}").padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BeetPicture(form, Modifier.fillMaxWidth())
        Text(c.name, style = AppTypography.Sub13.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium), color = AppColors.TextHead, maxLines = 1, modifier = Modifier.padding(bottom = 4.dp))
    }
}

@Composable
private fun BeetPathPreview(c: BeetChoice, modifier: Modifier) {
    val soft = BeetGrowRules.art(c.form).soft
    Column(modifier.fillMaxWidth().background(soft, RoundedCornerShape(18.dp)).padding(Dimensions.spacingM), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.beet_grow_pick_name, c.name), style = AppTypography.Section16, color = AppColors.TextHead, modifier = Modifier.testTag("beet.path.name"))
        Text(c.description.orEmpty(), style = AppTypography.Body14, color = AppColors.TextSub)
        BeetPet(c.form, rememberBeetPetState(), Modifier.padding(top = Dimensions.spacingS).width(PREVIEW_W))
    }
}

/** 멈춘 그림(고르는 칸 · 도감). */
@Composable
private fun BeetPicture(form: BeetForm, modifier: Modifier = Modifier) {
    val art = BeetGrowRules.art(form)
    Box(modifier.aspectRatio(380f / 420f)) {
        listOf(art.body, art.eyes).forEach { res ->
            rememberBeetBitmap(res, sample = 2)?.let { Image(it, null, Modifier.matchParentSize()) }
        }
    }
}

@Composable
private fun BeetDexSheet(ui: BeetDexUi, onClose: () -> Unit, onRetry: () -> Unit) {
    BeetSheet("beet.dex.sheet", onClose) {
        when (ui) {
            BeetDexUi.Loading -> Box(Modifier.fillMaxWidth().height(DEX_WAIT), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = AppColors.Primary) }
            BeetDexUi.Error -> BeetDexError(onRetry)
            is BeetDexUi.Content -> BeetDexContent(ui.dex, Modifier.weight(1f, fill = false))
        }
        Spacer(Modifier.height(Dimensions.spacingM))
        MdButton(stringResource(R.string.beet_grow_close), onClose, filled = false, tag = "beet.dex.close")
    }
}

@Composable
private fun BeetDexError(onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().heightIn(min = DEX_WAIT), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(stringResource(R.string.beet_grow_dex_error), style = AppTypography.Body15, color = AppColors.TextSub, modifier = Modifier.padding(bottom = Dimensions.spacingM))
        MdButton(stringResource(R.string.beet_grow_retry_button), onRetry, tag = "beet.dex.retry")
    }
}

@Composable
private fun BeetDexContent(dex: BeetDex, modifier: Modifier) {
    Column(modifier.verticalScroll(rememberScrollState())) {
        Text(stringResource(R.string.beet_grow_dex_title, dex.have, dex.total), style = AppTypography.Title20, color = AppColors.TextHead, modifier = Modifier.testTag("beet.dex.title"))
        BeetDexRow(dex.items.filter { it.form.path == null })
        dex.paths.forEach { (code, name) ->
            Text(name, style = AppTypography.Body14SemiBold, color = AppColors.TextHead, modifier = Modifier.padding(top = Dimensions.spacingM))
            BeetDexRow(dex.items.filter { it.form.path == code })
        }
    }
}

@Composable
private fun BeetDexRow(items: List<BeetDexItem>) {
    Row(Modifier.fillMaxWidth().padding(top = Dimensions.spacingS), horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
        items.forEach { i -> if (i.met) BeetDexMet(i.form) else BeetDexUnmet(i.form) }
        repeat(DEX_COLS - items.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun RowScope.BeetDexMet(form: BeetForm) = BeetDexTile(form) {
    BeetPicture(form, Modifier.fillMaxWidth(DEX_ART))
    BeetDexName(form.name, AppColors.TextHead)
}

/** 못 만난 모습 — 무엇인지 알 수 없게 물음표만. */
@Composable
private fun RowScope.BeetDexUnmet(form: BeetForm) = BeetDexTile(form) {
    Box(Modifier.fillMaxWidth(DEX_ART).aspectRatio(380f / 420f), contentAlignment = Alignment.Center) { Text("?", style = AppTypography.Title20, color = Unmet) }
    BeetDexName(stringResource(R.string.beet_grow_dex_unknown), AppColors.TextSub)
}

@Composable
private fun RowScope.BeetDexTile(form: BeetForm, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.weight(1f).background(AppColors.SurfaceMuted, RoundedCornerShape(14.dp)).padding(vertical = Dimensions.spacingS, horizontal = 4.dp).testTag("beet.dex.${form.code}"),
    horizontalAlignment = Alignment.CenterHorizontally, content = content,
)

@Composable
private fun BeetDexName(text: String, color: Color) = Text(text, style = AppTypography.Caption12, textAlign = TextAlign.Center, color = color, maxLines = 1, modifier = Modifier.padding(top = 4.dp))

private val PREVIEW_W = 150.dp
private const val DEX_ART = .72f
private val DEX_WAIT = 240.dp
private const val DEX_COLS = 3
/** 시트가 상태 표시줄까지 올라가지 않게. */
private const val SHEET_MAX = .85f
private val Unmet = Color(0xFFC9C3CD)
