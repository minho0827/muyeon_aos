package com.muyeon.app.ui.earnloop.beet.invite

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.components.BenefitProgressBar
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.earnloop.SnackInvites
import com.muyeon.app.ui.earnloop.beet.grow.card.BeetButton
import com.muyeon.app.ui.earnloop.beet.grow.card.BeetButtonLook
import com.muyeon.app.ui.earnloop.beet.grow.store.BeetSnackArt
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions

@Composable
internal fun SnackInviteContent(d: SnackInvites) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingXL).testTag("snackInvite.content"), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXL),
) {
    SnackInviteHead(d)
    SnackInviteSteps(d)
    SnackInviteCount(d)
    SnackInviteFriends(d.friends)
    Text(stringResource(R.string.snack_invite_rule, d.monthMax), style = AppTypography.Sub13, color = AppColors.TextSub, modifier = Modifier.testTag("snackInvite.rule"))
}

@Composable
private fun SnackInviteHead(d: SnackInvites) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
        Text(stringResource(R.string.snack_invite_head, d.every), style = AppTypography.Title22, color = AppColors.TextHead)
        Text(stringResource(R.string.snack_invite_prize, d.snack.name), style = AppTypography.Title22, color = MuyeonTone.OR700, modifier = Modifier.testTag("snackInvite.prize"))
        Text(stringResource(R.string.beet_store_power, d.snack.power), style = AppTypography.Body14, color = AppColors.TextSub, modifier = Modifier.padding(top = Dimensions.spacingXS))
        if (!d.active) Text(stringResource(R.string.snack_invite_off), style = AppTypography.Body14SemiBold, color = MuyeonTone.OR700, modifier = Modifier.padding(top = Dimensions.spacingXS).testTag("snackInvite.off"))
    }
    Image(painterResource(BeetSnackArt.of(d.snack.code)), null, Modifier.size(92.dp))
}

@Composable
private fun SnackInviteSteps(d: SnackInvites) = Column(Modifier.fillMaxWidth().background(MuyeonTone.OR50, RoundedCornerShape(Dimensions.cardRadius)).padding(Dimensions.spacingL)) {
    SnackInviteStep(1, stringResource(R.string.snack_invite_step1), stringResource(R.string.snack_invite_step1_sub))
    SnackInviteStep(2, stringResource(R.string.snack_invite_step2), stringResource(R.string.snack_invite_step2_sub))
    SnackInviteStep(STEPS, stringResource(R.string.snack_invite_step3, d.every, d.snack.name), stringResource(R.string.snack_invite_step3_sub))
}

/** 번호와 이어지는 선 — 마지막은 진하게, 선 없이. */
@Composable
private fun SnackInviteStep(n: Int, title: String, sub: String) = Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    val last = n == STEPS
    Column(Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(28.dp).background(if (last) MuyeonTone.OR500 else MuyeonTone.OR100, CircleShape), contentAlignment = Alignment.Center) {
            Text("$n", style = AppTypography.Chip14Selected, color = if (last) AppColors.TextHead else MuyeonTone.OR800)
        }
        if (!last) Box(Modifier.weight(1f).width(2.dp).background(MuyeonTone.OR200))
    }
    Column(Modifier.weight(1f).padding(bottom = if (last) 0.dp else 14.dp)) {
        Text(title, style = AppTypography.CardTitle16, color = AppColors.TextHead)
        Text(sub, style = AppTypography.Sub13, color = AppColors.TextSub)
    }
}

/** 다음 간식까지 · 받은 간식 · 이번 달. */
@Composable
private fun SnackInviteCount(d: SnackInvites) = Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    SnackInviteLine(stringResource(R.string.snack_invite_next, d.snack.name), stringResource(R.string.snack_invite_next_n, d.towardNext, d.every), "snackInvite.next")
    BenefitProgressBar(d.towardNext.toFloat() / d.every)
    SnackInviteLine(stringResource(R.string.snack_invite_got, d.snack.name), stringResource(R.string.beet_grow_snack_n, d.cakes), "snackInvite.cakes")
    SnackInviteLine(stringResource(R.string.snack_invite_month), stringResource(R.string.snack_invite_next_n, d.monthCount, d.monthMax), "snackInvite.month")
}

@Composable
private fun SnackInviteLine(label: String, value: String, tag: String) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, style = AppTypography.Body15, color = AppColors.TextHead)
    Text(value, style = AppTypography.CardTitle16, color = MuyeonTone.OR700, modifier = Modifier.testTag(tag))
}

@Composable
private fun SnackInviteFriends(friends: List<SnackInvites.Friend>) = Column(Modifier.fillMaxWidth()) {
    Text(stringResource(R.string.snack_invite_friends), style = AppTypography.Section16, color = AppColors.TextHead)
    if (friends.isEmpty()) SnackInviteNobody()
    friends.forEachIndexed { i, f ->
        if (i > 0) HorizontalDivider(thickness = 1.dp, color = AppColors.Divider)
        SnackInviteFriendRow(f)
    }
}

@Composable
private fun SnackInviteNobody() = Column(Modifier.fillMaxWidth().padding(vertical = Dimensions.spacingXL).testTag("snackInvite.empty"), horizontalAlignment = Alignment.CenterHorizontally) {
    Text(stringResource(R.string.snack_invite_empty), style = AppTypography.Body15, color = AppColors.TextHead)
    Text(stringResource(R.string.snack_invite_empty_sub), style = AppTypography.Sub13, color = AppColors.TextSub)
}

@Composable
internal fun SnackInviteBar(onShare: () -> Unit, onCopy: () -> Unit) = Column(Modifier.fillMaxWidth().background(AppColors.Surface)) {
    HorizontalDivider(thickness = 1.dp, color = AppColors.Divider)
    Row(Modifier.padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingM), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BeetButton(stringResource(R.string.snack_invite_share), onShare, Modifier.weight(1f), tag = "snackInvite.share")
        BeetButton(stringResource(R.string.snack_invite_copy), onCopy, Modifier.weight(1f), BeetButtonLook.LINE, tag = "snackInvite.copy")
    }
}

private const val STEPS = 3
