package com.muyeon.app.ui.lessonstyle

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonTone

/**
 * 레슨 스타일 칩 줄(읽기 전용) — 공개 강사 상세 · 받은 견적 카드 · 견적 쓰기 화면이 같이 쓴다.
 *  칩: 바탕 #FDEEE3 · 높이 28 · 둥글기 8 · 굵은 12.5. 넘치면 다음 줄.
 *  ⚠️ 비어 있으면 부르는 쪽이 이 줄을 아예 넣지 않는다(빈 자리 남기지 않음).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LessonStyleChips(codes: List<String>, modifier: Modifier = Modifier) {
    FlowRow(
        modifier.testTag("lessonStyle.chips"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        codes.forEach { code ->
            Box(
                Modifier.height(CHIP_HEIGHT).clip(RoundedCornerShape(8.dp)).background(CHIP_BG).padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    LessonStyles.label(code),
                    fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.5.sp,
                    lineHeight = 15.sp, maxLines = 1, color = MuyeonTone.OR800,
                )
            }
        }
    }
}

private val CHIP_HEIGHT = 28.dp
private val CHIP_BG = Color(0xFFFDEEE3)
