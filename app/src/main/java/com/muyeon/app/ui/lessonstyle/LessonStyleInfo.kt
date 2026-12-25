package com.muyeon.app.ui.lessonstyle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import org.koin.compose.koinInject

/** 코드 → 글자. 서버가 글자를 함께 줬으면 그대로, 아니면(지원자 이력서 등) 목록을 받아 바꾼다. */
@Composable
fun rememberLessonStyleLabels(codes: List<String>, server: List<String> = emptyList()): List<String> {
    if (codes.isEmpty() || server.size == codes.size) return server
    val store = koinInject<LessonStyleStore>()
    val catalog by store.catalog.collectAsState()
    LaunchedEffect(Unit) { store.load() }
    return catalog.labels(codes)
}

/**
 * ★ 2026-12-24 강사 프로필 "수업 대상 / 레슨 스타일" 두 줄(2안) — 이름은 회색, 레슨 스타일 글자만 굵게, 가운뎃점으로 잇는다.
 *  값이 없는 줄은 넣지 않는다.
 */
@Composable
fun TeacherLessonInfo(targets: List<String>, styles: List<String>, modifier: Modifier = Modifier) {
    if (targets.isEmpty() && styles.isEmpty()) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LessonInfoRow(stringResource(R.string.lesson_info_targets), targets, FontWeight.Normal, "lessonInfo.targets")
        LessonInfoRow(stringResource(R.string.lesson_info_styles), styles, FontWeight.Bold, "lessonInfo.styles")
    }
}

/** 이름 + 값 한 줄. 넘치면 문구 사이에서만 줄이 바뀐다(문구 중간에서 끊기지 않음). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LessonInfoRow(title: String, values: List<String>, weight: FontWeight, tag: String, modifier: Modifier = Modifier) {
    if (values.isEmpty()) return
    Row(
        modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$title ${values.joinToString(", ")}"; testTag = tag },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            title, fontFamily = customFontFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp,
            color = MuyeonColors.textSub, maxLines = 1, modifier = Modifier.widthIn(min = 64.dp),
        )
        LessonDotText(values, weight, Modifier.weight(1f))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LessonDotText(values: List<String>, weight: FontWeight, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        values.forEachIndexed { i, v ->
            Text(
                if (i < values.lastIndex) "$v ·" else v,
                fontFamily = customFontFamily, fontWeight = weight, fontSize = 14.sp, lineHeight = 21.sp, color = MuyeonColors.textHead,
            )
        }
    }
}
