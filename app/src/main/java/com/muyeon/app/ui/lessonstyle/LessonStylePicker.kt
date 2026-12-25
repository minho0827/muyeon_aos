package com.muyeon.app.ui.lessonstyle

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.common.fadeAlpha
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

private val pageSaver = listSaver<androidx.compose.runtime.MutableState<LessonStylePage>, Any>(
    save = { listOf(it.value.next, *it.value.shown.toTypedArray()) },
    restore = { mutableStateOf(LessonStylePage(it.drop(1).map(Any::toString), it.first() as Int)) },
)

/**
 * ★ 2026-12-24 "내 레슨 스타일" 고르기(1안) — 강사 전공([genres])에 맞는 문구 8개 + [새로고침] · [전체 보기].
 *  고른 문구는 새로고침해도 맨 앞에 남는다. 3개를 고르면 나머지는 흐리게 눌리지 않는다. 안 골라도 저장된다.
 *  [loaded] = 프로필 값을 읽었음. 그전엔 자리는 그대로 두고 투명(0) · 누를 수 없다 → 읽으면 0.2초에 드러난다.
 */
@Composable
fun LessonStylePicker(
    selected: List<String>,
    onChange: (List<String>) -> Unit,
    genres: List<String>,
    modifier: Modifier = Modifier,
    loaded: Boolean = true,
) {
    val store = koinInject<LessonStyleStore>()
    val catalog by store.catalog.collectAsState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { store.load() }
    val pool = remember(catalog, genres) { catalog.pool(genres) }
    var page by rememberSaveable(catalog.ready, genres, loaded, saver = pageSaver) { mutableStateOf(LessonStylePage.first(pool, selected)) }
    var all by rememberSaveable { mutableStateOf(false) }
    val shown by animateFloatAsState(if (loaded) 1f else 0f, tween(200), label = "lessonStyle.picker.alpha")
    val toggle: (String) -> Unit = { onChange(LessonStyles.toggle(selected, it)) }

    Column(modifier.fillMaxWidth().fadeAlpha(shown).testTag("lessonStyle.picker"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LessonStyleHeader(selected.size)
        LessonStyleChipFlow(page.shown.mapNotNull { c -> catalog.label(c)?.let { LessonStyle(c, it) } }, selected, loaded, toggle, Modifier.padding(top = 4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LessonStyleAction(stringResource(R.string.lesson_style_refresh), "lessonStyle.refresh", loaded, Modifier.weight(1f)) {
                page = page.refresh(pool, selected)
                scope.launch { store.load() } // 목록을 아직 못 받았으면 다시 받는다
            }
            LessonStyleAction(stringResource(R.string.lesson_style_all, pool.size), "lessonStyle.all", loaded, Modifier.weight(1f)) { all = true }
        }
        LessonStylePreview(catalog.labels(selected))
    }
    if (all) LessonStyleSheet(catalog.groupsFor(genres), selected, toggle) { all = false; page = page.keep(selected) }
}

@Composable
internal fun LessonStyleHeader(count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.lesson_style_title),
            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 19.sp, color = MuyeonColors.textHead,
        )
        Text(
            stringResource(R.string.lesson_style_count, count, LessonStyles.MAX),
            fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 16.sp, color = MuyeonColors.textSub,
            modifier = Modifier.testTag("lessonStyle.count"),
        )
    }
    Text(
        stringResource(R.string.lesson_style_desc),
        fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp, color = MuyeonColors.textSub,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LessonStyleChipFlow(
    styles: List<LessonStyle>, selected: List<String>, enabled: Boolean, onToggle: (String) -> Unit, modifier: Modifier = Modifier, tag: String = "lessonStyle.chip",
) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        styles.forEach { s ->
            LessonStyleChip(s.label, s.code in selected, enabled, LessonStyles.isLocked(selected, s.code), Modifier.testTag("$tag.${s.code}")) { onToggle(s.code) }
        }
    }
}

/** 회색 칩(수업 대상과 같은 바탕). 고르면 연한 주황 바탕 + 굵은 글자 — 테두리 · 이모지 없음. */
@Composable
private fun LessonStyleChip(label: String, on: Boolean, enabled: Boolean, locked: Boolean, modifier: Modifier, onTap: () -> Unit) {
    Box(
        modifier
            .fadeAlpha(if (locked) LOCKED_ALPHA else 1f)
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (on) SELECTED_BG else MuyeonColors.tileIdle)
            .semantics { selected = on; role = Role.Checkbox }
            .clickable(enabled = enabled && !locked, onClick = onTap)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontFamily = customFontFamily, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, fontSize = 14.sp,
            lineHeight = 18.sp, color = if (on) MuyeonTone.OR800 else MuyeonColors.textHead,
        )
    }
}

@Composable
private fun LessonStyleAction(text: String, tag: String, enabled: Boolean, modifier: Modifier, onTap: () -> Unit) = Box(
    modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled = enabled, onClick = onTap).testTag(tag),
    contentAlignment = Alignment.Center,
) {
    Text(text, fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp, color = MuyeonColors.textHead)
}

/** 고른 문구가 회원에게 어떻게 보이는지. 안 골랐으면 안내 한 줄. */
@Composable
private fun LessonStylePreview(labels: List<String>) {
    Column(Modifier.fillMaxWidth().testTag("lessonStyle.preview"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            stringResource(R.string.lesson_style_preview),
            fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp, color = MuyeonColors.textSub,
        )
        LessonDotText(labels.ifEmpty { listOf(stringResource(R.string.lesson_style_preview_empty)) }, if (labels.isEmpty()) FontWeight.Normal else FontWeight.Bold)
    }
}

private val SELECTED_BG = Color(0xFFFDEEE3)
private const val LOCKED_ALPHA = .35f
