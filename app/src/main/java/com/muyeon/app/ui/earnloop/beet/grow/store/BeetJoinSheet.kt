package com.muyeon.app.ui.earnloop.beet.grow.store

import androidx.annotation.ArrayRes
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.components.SnsProofPreview
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.earnloop.BeetGood
import com.muyeon.app.ui.earnloop.beet.grow.card.BeetButton
import com.muyeon.app.ui.earnloop.beet.grow.card.BeetButtonLook
import com.muyeon.app.ui.earnloop.beet.grow.card.BeetTextButton
import com.muyeon.app.ui.earnloop.beet.grow.sheet.BeetSheetFrame
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

/** 참여 시트에서 누르는 것. [onOpenApp] 이 null 이면 열 주소를 아직 모른다(버튼을 숨긴다). */
internal class BeetJoinActions(val onOpenApp: (() -> Unit)?, val onPick: () -> Unit, val onUpload: () -> Unit, val onInvite: () -> Unit, val onClose: () -> Unit)

/** 참여하고 간식 받기 — 방법([BeetGood.How])마다 안내와 버튼이 다르고, 캡처를 고르면 미리 보기로 바뀐다. */
@Composable
internal fun BeetJoinSheet(good: BeetGood, picked: String?, uploading: Boolean, toast: MuyeonToastData?, on: BeetJoinActions) = BeetSheetFrame("beet.join.sheet", on.onClose, locked = uploading) {
    Box(Modifier.weight(1f, fill = false)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            if (picked != null) BeetJoinPreview(good, picked, uploading, on) else BeetJoinGuide(good, on)
        }
        MuyeonToastHost(toast, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun BeetJoinPreview(good: BeetGood, picked: String, uploading: Boolean, on: BeetJoinActions) = Column(verticalArrangement = Arrangement.spacedBy(Dimensions.spacingL)) {
    SnsProofPreview(good.event, stringResource(R.string.beet_store_preview_hint), picked, uploading, on.onPick, on.onUpload, on.onClose)
}

@Composable
private fun BeetJoinGuide(good: BeetGood, on: BeetJoinActions) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(BeetSnackArt.of(good.code)), null, Modifier.size(92.dp))
        Text(stringResource(R.string.beet_store_good, good.name, good.amount), style = AppTypography.Title20, color = AppColors.TextHead, modifier = Modifier.padding(top = 6.dp).testTag("beet.join.title"))
        Text(good.event, style = AppTypography.Body14, color = AppColors.TextSub, textAlign = TextAlign.Center)
    }
    when (good.how) { BeetGood.How.PROOF -> BeetProofGuide(good, on); BeetGood.How.EACH -> BeetInviteGuide(on) }
    BeetTextButton(stringResource(R.string.beet_store_later), on.onClose, "beet.join.later")
}

@Composable
private fun BeetProofGuide(good: BeetGood, on: BeetJoinActions) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    BeetJoinSteps(R.array.beet_store_proof_steps, good.appName.orEmpty())
    BeetJoinLead(if (good.amount > 1) stringResource(R.string.beet_store_proof_lead, good.amount - 1) else stringResource(R.string.beet_store_proof_lead_one))
    on.onOpenApp?.let { BeetButton(stringResource(R.string.beet_store_open_app, good.appName.orEmpty()), it, look = BeetButtonLook.LINE, tag = "beet.join.open") }
    BeetButton(stringResource(R.string.beet_store_upload), on.onPick, tag = "beet.join.upload")
}

@Composable
private fun BeetInviteGuide(on: BeetJoinActions) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    BeetJoinSteps(R.array.beet_store_invite_steps)
    BeetJoinLead(stringResource(R.string.beet_store_invite_lead))
    BeetButton(stringResource(R.string.beet_store_invite), on.onInvite, tag = "beet.join.invite")
}

@Composable
private fun BeetJoinSteps(@ArrayRes steps: Int, app: String = "") = Column(Modifier.fillMaxWidth().padding(top = Dimensions.spacingL), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    stringArrayResource(steps).forEachIndexed { i, text ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(26.dp).background(MuyeonTone.OR100, CircleShape), contentAlignment = Alignment.Center) { Text("${i + 1}", style = AppTypography.Chip14Selected, color = MuyeonTone.OR700) }
            Text(text.replace("%s", app), style = AppTypography.Body15, color = AppColors.TextHead, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun BeetJoinLead(text: String) = Text(text, style = AppTypography.Body14, color = AppColors.TextSub, modifier = Modifier.padding(vertical = 4.dp).testTag("beet.join.lead"))
