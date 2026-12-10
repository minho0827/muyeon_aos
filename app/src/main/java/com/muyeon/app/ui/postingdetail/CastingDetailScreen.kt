package com.muyeon.app.ui.postingdetail

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.muyeon.app.R
import com.muyeon.app.ui.common.TypeGateHost
import com.muyeon.app.ui.common.jStr
import com.muyeon.app.ui.common.rememberTypeGate
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.member.TypeFeature
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** 공연 공고 상세(보는 사람 · 작성자) — 웹 CastingDetail. */
@Composable
fun CastingDetailScreen(id: Int, nav: PostingDetailNav, vm: PostingDetailViewModel = koinViewModel { parametersOf(DetailKind.CASTING, id) }) {
    PostingDetailHost(vm, nav, title = { it.jStr("title").orEmpty() }, mini = CastingDetailBuilder::mini) { CastingLoaded(it) }
}

@Composable
private fun CastingLoaded(p: LoadedPosting) {
    val m = remember(p.json, p.now, p.owner) { CastingDetailBuilder.build(p.json, p.now, p.owner) }
    val similar = remember(p.content.similar, p.now) { p.content.similar.map { CastingDetailBuilder.mini(it, p.now) } }
    val context = LocalContext.current
    // 지원은 무용수만 — 공통 유형 관문(비회원은 로그인으로, 마치면 이 공고로).
    val gate = rememberTypeGate()
    val onAction: (BarAction) -> Unit = { a ->
        if (a == BarAction.OPEN_LINK) m.externalUrl?.let { p.url(context, it) }
        else gate.require(TypeFeature.CASTING_APPLY, onLogin = p.nav.onLogin) { p.vm.startApply(null) }
    }
    PostingDetailFrame(p, CastingDetailBuilder.button(p.json, m, p.state.applied), onAction) {
        CastingImages(m.images)
        PostingHead(m.chips, m.title) { HeadLine(m.team) }
        PostingDeadlineCard(m.deadline, p.onTimeUp)
        PostingItems(m.items, { p.url(context, it) }, {})
        CastingReport(p)
        SimilarSection(DetailKind.CASTING, similar, p::open)
    }
    TypeGateHost(gate)
}

@Composable
private fun CastingReport(p: LoadedPosting) {
    if (!p.owner) ReportRow(p.vm::askReport)
}

/** 포스터 — 없으면 공연 기본 그림. */
@Composable
private fun CastingImages(images: List<String>) {
    if (images.isNotEmpty()) PostingImages(images)
    else Image(
        painterResource(R.drawable.stage_noimage_casting), null, contentScale = ContentScale.Crop,
        modifier = Modifier.padding(horizontal = Dimensions.gutter).padding(top = Dimensions.spacingM).fillMaxWidth()
            .clip(RoundedCornerShape(Dimensions.cardRadius)).aspectRatio(IMAGE_RATIO),
    )
}
