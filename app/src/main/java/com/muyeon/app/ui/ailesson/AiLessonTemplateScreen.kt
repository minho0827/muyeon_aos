package com.muyeon.app.ui.ailesson

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.ailesson.components.AiBadge
import com.muyeon.app.ui.ailesson.components.AiBottomBar
import com.muyeon.app.ui.ailesson.components.AiEmptyView
import com.muyeon.app.ui.ailesson.components.AiErrorView
import com.muyeon.app.ui.ailesson.components.AiInk
import com.muyeon.app.ui.ailesson.components.AiPrimaryButton
import com.muyeon.app.ui.ailesson.components.AiSkeletonList
import com.muyeon.app.ui.ailesson.components.AiTopBar
import com.muyeon.app.ui.ailesson.components.aiClick
import com.muyeon.app.ui.ailesson.components.aiText
import com.muyeon.app.ui.ailesson.components.templateMeta
import kotlinx.coroutines.launch
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** L2 템플릿 고르기 — 장르 탭(가로 스크롤 · 좌우 밀기 동기화) · 타이틀 목록 · 배지 · 만듦. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiLessonTemplateScreen(vm: AiLessonViewModel, onBack: () -> Unit, onNext: () -> Unit, onProfile: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    // ★ 12-18 프로필 미등록 — 템플릿 대신 등록 안내 팝업(빈 바탕 위).
    if (s.needsProfile) {
        AiProfileGateScreen(onClose = onBack, onProfile = onProfile)
        return
    }
    Column(Modifier.fillMaxSize().background(Color.White)) {
        AiTopBar(stringResource(R.string.ai_lesson_templates_title), onClose = onBack)
        Box(Modifier.weight(1f)) {
            when (val c = s.catalog) {
                AiUiState.Loading -> AiSkeletonList()
                AiUiState.Empty -> AiEmptyView(stringResource(R.string.ai_lesson_templates_empty), stringResource(R.string.ai_lesson_templates_empty_desc))
                is AiUiState.Error -> AiErrorView(stringResource(R.string.ai_lesson_templates_error), c, onRetry = vm::loadTemplates)
                is AiUiState.Content -> {
                    var refreshing by remember { mutableStateOf(false) }
                    PullToRefreshBox(refreshing, onRefresh = { refreshing = true; vm.refreshTemplates { refreshing = false } }, modifier = Modifier.fillMaxSize().testTag("ai.templates.refresh")) {
                        TemplateTabs(c.value, s.genreIndex, s.selectedId, vm::selectGenre, vm::selectTemplate)
                    }
                }
            }
        }
        val chosen = s.selectedId != null && s.catalog is AiUiState.Content
        AiBottomBar {
            AiPrimaryButton(
                stringResource(if (chosen) R.string.ai_lesson_templates_use else R.string.ai_lesson_templates_pick),
                enabled = chosen, tag = "ai.templates.use", modifier = Modifier.weight(1f),
            ) { if (vm.confirmTemplate()) onNext() }
        }
    }
}

@Composable
private fun TemplateTabs(
    genres: List<TemplateGenre>,
    index: Int,
    selectedId: String?,
    onGenre: (Int) -> Unit,
    onPick: (String) -> Unit,
) {
    val pager = rememberPagerState(initialPage = index.coerceIn(0, genres.size - 1)) { genres.size }
    val scope = rememberCoroutineScope()
    LaunchedEffect(pager.settledPage) { onGenre(pager.settledPage) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            genres.forEachIndexed { i, g ->
                val on = i == pager.currentPage
                Column(
                    Modifier.aiClick { scope.launch { pager.animateScrollToPage(i) } }
                        .semantics { selected = on; role = Role.Tab }.testTag("ai.genre.${g.code}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(g.name, style = aiText(14, FontWeight.SemiBold), color = if (on) AiInk.head else AiInk.hint, modifier = Modifier.padding(vertical = 11.dp))
                    Box(Modifier.height(2.dp).fillMaxWidth().background(if (on) AiInk.head else Color.Transparent))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(AiInk.line))
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { genres[it].code }) { page ->
            LazyColumn(Modifier.fillMaxSize().testTag("ai.templates.list.${genres[page].code}"), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                items(genres[page].templates, key = { it.id }) { t -> TemplateRow(t, t.id == selectedId) { onPick(t.id) } }
            }
        }
    }
}

@Composable
private fun TemplateRow(t: LessonTemplate, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(10.dp))
            .background(if (selected) AiInk.or50 else Color.White)
            .aiClick(onClick = onClick).semantics { this.selected = selected }
            .padding(horizontal = 8.dp, vertical = 12.dp).testTag("ai.template.${t.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(t.title, style = aiText(15, FontWeight.SemiBold), color = AiInk.head)
            Text(templateMeta(t), style = aiText(12), color = AiInk.sub)
        }
        t.badge?.let { AiBadge(it, strong = true) }
        if (t.made) AiBadge(stringResource(R.string.ai_lesson_made), strong = false)
    }
}
