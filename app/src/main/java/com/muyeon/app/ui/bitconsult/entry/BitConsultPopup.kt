package com.muyeon.app.ui.bitconsult.entry

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.bit.character.BitCharacter
import com.muyeon.app.ui.bit.character.BitMood
import com.muyeon.app.ui.bitconsult.common.ConsultColors
import com.muyeon.app.ui.bitconsult.common.ConsultDim
import com.muyeon.app.ui.bitconsult.common.ConsultTags
import com.muyeon.app.ui.bitconsult.common.CtaButton
import com.muyeon.app.ui.bitconsult.common.KeepText
import com.muyeon.app.ui.bitconsult.common.consultText
import com.muyeon.app.ui.bitconsult.model.EntryPopup

/** 완료 화면이 뜨고 1초 뒤 — '말 못 한 고민 있으신가요?'. 바깥은 눌러도 닫히지 않고, 뒤로가기는 [나중에]. */
@Composable
fun BitConsultPopup(popup: EntryPopup, onYes: () -> Unit, onLater: () -> Unit) {
    ConsultDim(onDismiss = onLater, dismissOnOutside = false) {
        val pop = remember { Animatable(0f) }
        LaunchedEffect(Unit) { pop.animateTo(1f, tween(300, easing = CubicBezierEasing(.2f, .9f, .3f, 1f))) }
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 32.dp, vertical = 16.dp), contentAlignment = Alignment.Center) {
            Column(
                Modifier.fillMaxWidth()
                    .graphicsLayer {
                        alpha = pop.value
                        val s = .96f + .04f * pop.value
                        scaleX = s; scaleY = s
                        translationY = (1f - pop.value) * size.height * .04f
                    }
                    .clip(RoundedCornerShape(24.dp)).background(ConsultColors.bg)
                    .clickable(remember { MutableInteractionSource() }, indication = null) { }
                    .semantics { paneTitle = popup.title }
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BitCharacter(BitMood.EMPATHY, 124.dp, Modifier.padding(bottom = 8.dp), playful = true)
                KeepText(popup.title, consultText(20f, 27f, weight = FontWeight.Bold), textAlign = TextAlign.Center)
                KeepText(popup.body, consultText(15f, 22f, ConsultColors.sub), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp, bottom = 28.dp))
                CtaButton(popup.yes, filled = true, onClick = onYes, modifier = Modifier.testTag(ConsultTags.POPUP_YES))
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClick = onLater).testTag(ConsultTags.POPUP_LATER),
                    contentAlignment = Alignment.Center,
                ) { KeepText(popup.later, consultText(16f, 20f, ConsultColors.sub, FontWeight.SemiBold)) }
            }
        }
    }
}
