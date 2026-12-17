package com.muyeon.app.ui.postingdetail

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.muyeon.app.R
import com.muyeon.app.ui.academy.AcademyProfileActivity
import com.muyeon.app.ui.common.jStr
import com.muyeon.app.ui.components.ChipOption
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.components.UnderlineTabs
import com.muyeon.app.ui.components.imageLoadingPainter
import com.muyeon.app.ui.format.ImageUrls
import com.muyeon.app.ui.lesson.openLessonNaverMap
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** 채용 공고 상세(보는 사람 · 작성자) — 웹 JobDetail. */
@Composable
fun JobDetailScreen(id: Int, nav: PostingDetailNav, vm: PostingDetailViewModel = koinViewModel { parametersOf(DetailKind.JOB, id) }) {
    PostingDetailHost(vm, nav, title = { it.jStr("title").orEmpty() }, mini = JobDetailBuilder::mini) { JobLoaded(it) }
}

@Composable
private fun JobLoaded(p: LoadedPosting) {
    val m = remember(p.json, p.now, p.pendingOwner) { JobDetailBuilder.build(p.json, p.now, p.pendingOwner) }
    val similar = remember(p.content.similar, p.now) { p.content.similar.map { JobDetailBuilder.mini(it, p.now) } }
    val academy = remember(p.content.academy, m.academyId) {
        p.content.academy?.let { a -> m.academyId?.let { JobDetailBuilder.academy(a, it, p.vm.id, m.academy) } }
    }
    val context = LocalContext.current
    val goAcademy = { m.academyId?.let { id -> p.once { AcademyProfileActivity.start(context, id) } }; Unit }
    val scope = rememberCoroutineScope()
    val pinned = rememberSaveable { mutableStateOf<String?>(null) }
    val tabs = remember(p.scroll) { JobTabs(p.scroll, scope, pinned) }
    val options = jobTabOptions(academy != null, similar.isNotEmpty())
    JobTabsDragEffect(tabs, p.scroll)

    PostingDetailFrame(
        p, JobDetailBuilder.button(m, p.state.applied), onAction = { p.vm.startApply(null) },
        overlay = { if (options.size > 1 && tabs.stuck) JobTabRow(tabs, options, Modifier.align(Alignment.TopCenter)) },
    ) {
        PostingImages(m.images)
        PostingHead(m.chips, m.title) {
            HeadLine(m.summary)
            JobAcademyLine(m, goAcademy)
        }
        PostingDeadlineCard(m.deadline, p.onTimeUp)
        if (options.size > 1) JobTabRow(tabs, options, Modifier.padding(top = Dimensions.spacingS).onPlaced(tabs::placeTabs))
        Column(Modifier.onPlaced { tabs.place(JobTab.RECRUIT, it.positionInParent().y) }) {
            JobBodyView(m.body, p)
            PostingLocationSection(m.location)
        }
        academy?.let { JobAcademySection(it, goAcademy, p::open, Modifier.onPlaced { c -> tabs.place(JobTab.ACADEMY, c.positionInParent().y) }) }
        SimilarSection(DetailKind.JOB, similar, p::open, Modifier.onPlaced { tabs.place(JobTab.SIMILAR, it.positionInParent().y) })
        JobOwnerOrReport(p)
    }
}

@Composable
private fun JobOwnerOrReport(p: LoadedPosting) {
    if (p.owner) ReceivedCard(p.content.applicantCount) { p.path("/receivedApplications?kind=JOB&postingId=${p.vm.id}") }
    else ReportRow(p.vm::askReport)
}

/** 학원명(누르면 학원 프로필) + 대표 이름. */
@Composable
private fun JobAcademyLine(m: JobDetailModel, onAcademy: () -> Unit) {
    val linked = m.academyId != null && m.academy != null
    val name = m.academy
    if (name != null) Text(
        buildAnnotatedString {
            withStyle(SpanStyle(textDecoration = if (linked) TextDecoration.Underline else null)) {
                append(if (linked) stringResource(R.string.posting_academy_link, name) else name)
            }
        },
        style = AppTypography.Body14, color = AppColors.TextHead,
        modifier = Modifier.clickable(enabled = linked, onClick = onAcademy).padding(vertical = Dimensions.spacingXS).testTag("posting.academy"),
    )
    m.representative?.let { Text(it, style = AppTypography.Body14, color = AppColors.TextHead) }
}

@Composable
private fun JobBodyView(body: JobBody, p: LoadedPosting) {
    val context = LocalContext.current
    when (body) {
        is JobBody.Images -> JobDetailImages(body.urls, p.vm.imageRatios)
        is JobBody.Membership -> PostingProfileItems(body.items)
        is JobBody.Fields -> PostingItems(body.items, { p.url(context, it) }, { p.vm.show(PostingOverlay.PayHistory(it)) })
        is JobBody.Blocks -> {
            if (body.membership) PostingProfileItems(body.items)
            else PostingItems(body.items, { p.url(context, it) }, { p.vm.show(PostingOverlay.PayHistory(it)) })
            if (com.muyeon.app.ui.blocks.ContentBlocks.hasContent(body.blocks)) PostingSection(stringResource(R.string.posting_f_desc)) {
                com.muyeon.app.ui.blocks.ContentBlocksView(
                    body.blocks, textStyle = AppTypography.Body14, textColor = AppColors.TextHead,
                    onImage = { i, urls -> com.muyeon.app.ui.common.ImageViewerActivity.start(context, org.json.JSONArray(urls).toString(), i, false) },
                )
            }
        }
    }
}

/** 상세 이미지 — 화면 폭 그대로 세로로. 비율을 [ratios] 에 기억해 돌아왔을 때 자리가 그대로다. */
@Composable
private fun JobDetailImages(urls: List<String>, ratios: MutableMap<String, Float>) {
    Column(Modifier.fillMaxWidth().padding(top = Dimensions.spacingXXL)) {
        urls.forEach { JobDetailImage(it, ratios) }
    }
}

@Composable
private fun JobDetailImage(url: String, ratios: MutableMap<String, Float>) {
    var ratio by remember(url) { mutableStateOf(ratios[url]) }
    AsyncImage(
        ImageUrls.resolve(url), null, placeholder = imageLoadingPainter(), contentScale = ContentScale.FillWidth,
        onSuccess = { s ->
            val size = s.painter.intrinsicSize
            if (size.width > 0 && size.height > 0) { val r = size.width / size.height; ratios[url] = r; ratio = r }
        },
        modifier = Modifier.fillMaxWidth().aspectRatio(ratio ?: 1f),
    )
}

// ── 학원 정보 ──

@Composable
private fun JobAcademySection(a: AcademySummary, onAcademy: () -> Unit, onOpen: (Int) -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    PostingSection(stringResource(R.string.posting_tab_academy), modifier, more = stringResource(R.string.posting_academy_more), onMore = onAcademy) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onAcademy), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingM)) {
            RemoteImage(a.image, Modifier.size(52.dp).clip(CircleShape), fallbackRes = R.drawable.img_noimage, thumbnail = true)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimensions.spacingXS)) {
                Text(a.name ?: stringResource(R.string.posting_academy_unnamed), style = AppTypography.Section16, color = AppColors.TextHead)
                if (a.sub.isNotEmpty()) Text(a.sub, style = AppTypography.Body14, color = AppColors.TextSub)
            }
        }
        a.address?.let { address ->
            Row(Modifier.fillMaxWidth().clickable { openLessonNaverMap(context, a.name.orEmpty(), null, null, address) }.padding(vertical = Dimensions.spacingS),
                horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
                Text(address, style = AppTypography.Body14, color = AppColors.TextHead, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.posting_directions), style = AppTypography.Body14SemiBold, color = AppColors.Primary)
            }
        }
        if (a.jobs.isNotEmpty()) {
            Text(stringResource(R.string.posting_academy_jobs), style = AppTypography.Chip14Selected, color = AppColors.TextHead)
            MiniPostingList(a.jobs, onOpen)
        }
    }
}

// ── 화면 안 이동 탭 ──

private enum class JobTab(val label: Int) { RECRUIT(R.string.posting_tab_recruit), ACADEMY(R.string.posting_tab_academy), SIMILAR(R.string.posting_similar) }

@Composable
private fun jobTabOptions(academy: Boolean, similar: Boolean): List<ChipOption> =
    JobTab.entries.filter { it == JobTab.RECRUIT || (it == JobTab.ACADEMY && academy) || (it == JobTab.SIMILAR && similar) }
        .map { ChipOption(it.name, stringResource(it.label)) }

/** 탭 상태 — 섹션 자리(본문 안 세로 위치)와 스크롤로 고른 탭을 정한다. 누른 탭은 손으로 밀기 전까지 그대로 둔다. */
@Stable
private class JobTabs(private val scroll: ScrollState, private val scope: CoroutineScope, pinnedName: MutableState<String?>) {
    private val tops = mutableStateMapOf<JobTab, Int>()
    private var rowTop by mutableIntStateOf(Int.MAX_VALUE)
    private var rowHeight by mutableIntStateOf(0)
    private var pinned by pinnedName

    val stuck: Boolean by derivedStateOf { scroll.value > rowTop }
    val selected: JobTab by derivedStateOf {
        val at = scroll.value + rowHeight + SLOP
        JobTab.entries.firstOrNull { it.name == pinned }
            ?: tops.keys.maxByOrNull { it.ordinal }?.takeIf { scroll.maxValue in 1..<Int.MAX_VALUE && scroll.value >= scroll.maxValue }
            ?: tops.entries.filter { it.value <= at }.maxByOrNull { it.value }?.key
            ?: JobTab.RECRUIT
    }

    fun placeTabs(c: androidx.compose.ui.layout.LayoutCoordinates) { rowTop = c.positionInParent().y.toInt(); rowHeight = c.size.height }
    fun place(tab: JobTab, y: Float) { tops[tab] = y.toInt() }
    fun release() { pinned = null }

    fun go(tab: JobTab) {
        pinned = tab.name
        scope.launch {
            // 가는 동안 사진·지도로 자리가 바뀌면 바뀐 자리까지 다시 맞춘다.
            repeat(RETRY) {
                val target = ((tops[tab] ?: return@launch) - rowHeight).coerceIn(0, scroll.maxValue)
                if (scroll.value == target) return@launch
                scroll.animateScrollTo(target)
            }
        }
    }

    private companion object { const val SLOP = 8; const val RETRY = 3 }
}

@Composable
private fun JobTabsDragEffect(tabs: JobTabs, scroll: ScrollState) {
    LaunchedEffect(tabs) { scroll.interactionSource.interactions.collect { if (it is DragInteraction.Start) tabs.release() } }
}

@Composable
private fun JobTabRow(tabs: JobTabs, options: List<ChipOption>, modifier: Modifier) =
    Box(modifier) { UnderlineTabs(options, tabs.selected.name, { tabs.go(JobTab.valueOf(it)) }) }
