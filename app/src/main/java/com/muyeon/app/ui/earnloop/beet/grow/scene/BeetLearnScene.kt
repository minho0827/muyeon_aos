package com.muyeon.app.ui.earnloop.beet.grow.scene

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.earnloop.beet.grow.BeetLook
import com.muyeon.app.ui.earnloop.beet.grow.BeetPet
import com.muyeon.app.ui.earnloop.beet.grow.BeetSceneUi
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetAct
import com.muyeon.app.ui.earnloop.beet.grow.rememberBeetPetState
import com.muyeon.app.ui.earnloop.beet.grow.rememberBeetSheet
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppFonts
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import kotlinx.coroutines.delay

/** 새 감정 — 가까이 다가와 그 감정을 보여 준 다음 말한다. 말은 서버가 준 글 그대로. */
@Composable
internal fun BeetLearnScene(scene: BeetSceneUi.Learn, onDone: () -> Unit) {
    val look = remember(scene.form) { BeetLook.of(scene.form) }
    val pet = rememberBeetPetState(); val ready = rememberBeetSheet(look) != null
    var said by remember(scene) { mutableStateOf(pet.still) }
    LaunchedEffect(scene, ready) {
        if (!ready || said) return@LaunchedEffect
        delay(600); BeetAct.ofEmotion(scene.emotion.code)?.let { pet.play(look, it) }
        delay(1100); said = true
    }
    BeetSceneFrame(look.soft, "beet.learn", onBack = { if (said) onDone() }, button = { if (said) BeetSceneButton(stringResource(R.string.beet_grow_ok), onDone) }) {
        BeetPet(look, pet, Modifier.width(270.dp))
        BeetWordsBox { if (said) BeetFeelLine(scene) }
    }
}

@Composable
private fun BeetFeelLine(scene: BeetSceneUi.Learn) {
    BeetSmallHead(stringResource(R.string.beet_grow_new_feel))
    Text(scene.emotion.name, style = AppTypography.Title18.copy(fontFamily = AppFonts.Jua, fontWeight = null), color = AppColors.TextHead, modifier = Modifier.padding(bottom = Dimensions.spacingXS).testTag("beet.scene.feel"))
    BeetLineText(scene.line, "beet.scene.line")
}
