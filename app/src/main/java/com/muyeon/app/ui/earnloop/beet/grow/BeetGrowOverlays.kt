package com.muyeon.app.ui.earnloop.beet.grow

import androidx.compose.runtime.Composable
import com.muyeon.app.ui.earnloop.beet.grow.scene.BeetEvolveScene
import com.muyeon.app.ui.earnloop.beet.grow.scene.BeetLearnScene
import com.muyeon.app.ui.earnloop.beet.grow.sheet.BeetDexSheet
import com.muyeon.app.ui.earnloop.beet.grow.sheet.BeetFeedSheet
import com.muyeon.app.ui.earnloop.beet.grow.sheet.BeetPathSheet
import com.muyeon.domain.model.points.BeetGrowth

/** 카드 위에 뜨는 것 — 고르기 · 간식 고르기 · 도감 · 장면. */
@Composable
fun BeetGrowOverlays(ui: BeetGrowUi, growth: BeetGrowth?, on: BeetGrowHandler) {
    val choices = BeetLook.usable(growth?.choices.orEmpty())
    choices.firstOrNull { it.to == ui.picking }?.let { BeetPathSheet(choices, it, ui.busy, on::pick, on::evolve, on::closePick) }
    growth?.snacks?.takeIf { ui.feeding }?.let { BeetFeedSheet(it.items, on::give, on::closeFeed) }
    ui.dex?.let { BeetDexSheet(it, on::closeDex, on::retryDex) }
    when (val s = ui.scene) {
        is BeetSceneUi.Evolve -> BeetEvolveScene(s, on::typeName, on::closeScene)
        is BeetSceneUi.Learn -> BeetLearnScene(s, on::closeScene)
        null -> Unit
    }
}
