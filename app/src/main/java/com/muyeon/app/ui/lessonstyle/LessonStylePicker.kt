package com.muyeon.app.ui.lessonstyle

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.common.MuyeonTone

/**
 * 강사 프로필 등록·수정의 "내 레슨 스타일" 고르기 — 제목 + (n/3) · 설명 · 칩 8개.
 *  고른 칩: 바탕 #FFE4D2 · 테두리 #F58232 · 굵게. 3개를 고르면 나머지는 흐리게(.35) 눌리지 않는다. 안 골라도 저장된다.
 *  [loaded] = 프로필 값을 읽었음. 그전엔 자리는 그대로 두고 투명(0) · 누를 수 없다 → 읽으면 0.2초에 드러난다.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LessonStylePicker(
    selected: List<String>,
    onChange: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    loaded: Boolean = true,
) {
    val shown by animateFloatAsState(if (loaded) 1f else 0f, tween(200), label = "lessonStyle.picker.alpha")
    Column(modifier.fadeAlpha(shown).testTag("lessonStyle.picker"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.lesson_style_title),
                fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                lineHeight = 19.sp, color = MuyeonColors.textHead,
            )
            Text(
                stringResource(R.string.lesson_style_count, selected.size, LessonStyles.MAX),
                fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp,
                lineHeight = 16.sp, color = MuyeonColors.textSub,
                modifier = Modifier.testTag("lessonStyle.count"),
            )
        }
        Text(
            stringResource(R.string.lesson_style_desc),
            fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp,
            lineHeight = 16.sp, color = MuyeonColors.textSub,
        )
        FlowRow(
            Modifier.padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LessonStyles.codes.forEach { code ->
                PickerChip(
                    label = LessonStyles.label(code),
                    on = code in selected,
                    locked = LessonStyles.isLocked(selected, code),
                    enabled = loaded,
                    modifier = Modifier.testTag("lessonStyle.chip.$code"),
                ) { onChange(LessonStyles.toggle(selected, code)) }
            }
        }
    }
}

@Composable
private fun PickerChip(label: String, on: Boolean, locked: Boolean, enabled: Boolean, modifier: Modifier, onTap: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier
            .fadeAlpha(if (locked) LOCKED_ALPHA else 1f)
            .height(PICKER_CHIP_HEIGHT)
            .clip(shape)
            .background(if (on) SELECTED_BG else Color.White)
            .border(1.dp, if (on) MuyeonTone.OR500 else MuyeonColors.border, shape)
            .clickable(enabled = enabled && !locked, onClick = onTap)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontFamily = customFontFamily, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp,
            lineHeight = 16.sp, maxLines = 1, color = if (on) MuyeonTone.OR800 else MuyeonColors.textSub,
        )
    }
}

private val PICKER_CHIP_HEIGHT = 36.dp
private val SELECTED_BG = Color(0xFFFFE4D2)
private const val LOCKED_ALPHA = .35f
