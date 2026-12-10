package com.muyeon.app.ui.postingdetail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import com.muyeon.app.ui.common.jStr
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** 대타 공고 상세(보는 사람 · 작성자) — 웹 SubDetail. */
@Composable
fun SubDetailScreen(id: Int, nav: PostingDetailNav, vm: PostingDetailViewModel = koinViewModel { parametersOf(DetailKind.SUB, id) }) {
    PostingDetailHost(vm, nav, title = { it.jStr("title") ?: it.jStr("academy").orEmpty() }, mini = SubDetailBuilder::mini) { SubLoaded(it) }
}

@Composable
private fun SubLoaded(p: LoadedPosting) {
    val m = remember(p.json, p.now, p.owner, p.pendingOwner, p.state.applied) { SubDetailBuilder.build(p.json, p.now, p.owner, p.pendingOwner, p.state.applied) }
    val similar = remember(p.content.similar, p.now) { p.content.similar.map { SubDetailBuilder.mini(it, p.now) } }
    val context = LocalContext.current
    PostingDetailFrame(p, m.button, onAction = { onSubAction(it, m.button, p) }) {
        PostingImages(m.images)
        PostingHead(m.chips, m.title) { HeadLine(m.place) }
        PostingDeadlineCard(m.deadline, p.onTimeUp)
        PostingItems(m.items, { p.url(context, it) }, { p.vm.show(PostingOverlay.PayHistory(it)) })
        PostingLocationSection(m.location)
        SubOwnerOrReport(p, m.hint)
        SimilarSection(DetailKind.SUB, similar, p::open)
    }
}

private fun onSubAction(action: BarAction, button: BarButton, p: LoadedPosting) = when (action) {
    BarAction.APPLY -> p.vm.startApply(button.arg)
    BarAction.WITHDRAW -> p.vm.show(PostingOverlay.Withdraw)
    BarAction.CANCEL_CONFIRMED -> p.vm.show(PostingOverlay.CancelConfirmed(p.json.optJSONObject("myOffer")?.optInt("applicationId", 0) ?: 0))
    BarAction.OPEN_LINK -> Unit
}

@Composable
private fun SubOwnerOrReport(p: LoadedPosting, hint: SubHint?) {
    if (p.owner) ReceivedCard(p.content.applicantCount) { p.path("/receivedApplications?kind=SUB&postingId=${p.vm.id}") }
    else {
        hint?.let { SubHintLine(it) { p.vm.show(PostingOverlay.DispatchHelp) } }
        ReportRow(p.vm::askReport)
    }
}

/** 지금 상태 한 줄 — 긴급 대타면 눌러서 도움말. */
@Composable
private fun SubHintLine(hint: SubHint, onHelp: () -> Unit) {
    Text(
        stringResource(hint.text, *hint.args.toTypedArray()),
        style = AppTypography.Sub13.copy(textDecoration = if (hint.help) TextDecoration.Underline else null),
        color = if (hint.danger) AppColors.Danger else AppColors.TextSub,
        modifier = Modifier.fillMaxWidth().padding(top = Dimensions.spacingM).clickable(enabled = hint.help, onClick = onHelp)
            .padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingS),
    )
}
